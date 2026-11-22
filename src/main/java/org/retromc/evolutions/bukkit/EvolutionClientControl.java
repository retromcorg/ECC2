package org.retromc.evolutions.bukkit;

import org.retromc.evolutions.bukkit.cookies.CookieService;
import org.retromc.evolutions.bukkit.modchannels.ModChannelRelay;
import com.johnymuffin.jban.beta.JohnyBans;
import com.legacyminecraft.poseidon.network.protocol.ProtocolManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.retromc.evolutions.bukkit.integration.IntegrationManager;
import org.retromc.retrobridge.RetroBridge;
import org.retromc.evolutions.bukkit.commands.ClientStatusCommand;
import org.retromc.evolutions.bukkit.commands.LBACommand;
import org.retromc.evolutions.bukkit.commands.NametagCommand;
import org.retromc.evolutions.bukkit.commands.PingCommand;
import org.retromc.evolutions.bukkit.commands.TransferCommand;
import org.retromc.evolutions.bukkit.events.EventTasks;
import org.retromc.evolutions.bukkit.listeners.ECCListener;
import org.retromc.evolutions.bukkit.listeners.LMBDListener;
import org.retromc.evolutions.bukkit.listeners.LMBDTokenListener;
import org.retromc.evolutions.bukkit.models.ClientStatus;
import org.retromc.evolutions.bukkit.nametag.NametagManager;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;
import org.retromc.evolutions.bukkit.painting.PaintingSelectorManager;
import org.retromc.evolutions.bukkit.ping.PingTracker;
import org.retromc.evolutions.bukkit.tasks.V1UpdateMessageTask;

import java.io.File;
import java.util.HashMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.bukkit.Bukkit.getLogger;

public class EvolutionClientControl extends JavaPlugin {
    private JavaPlugin plugin;
    private Logger log;
    private String pluginName;
    private PluginDescriptionFile pdf;

    private Config configuration;

    private EventTasks eventTasks;
    private IntegrationManager integrationManager;
    private NametagManager nametagManager;
    private PaintingSelectorManager paintingSelector;
    private ModChannelRelay modChannelRelay;
    private CookieService cookieService;

    private HashMap<UUID, ClientStatus> clientStatuses = new HashMap<>(); // Track the client info (if they are using beta evo, etc) for each player

    private RetroBridge retroBridge;
    private JohnyBans johnyBans;

    private boolean debugLogging = false;

    private EvolutionsAPI api;
    private PingTracker pingTracker;

    @Override
    public void onEnable() {
        plugin = this;
        log = this.getServer().getLogger();
        pdf = this.getDescription();
        pluginName = pdf.getName();
        log.info("[" + pluginName + "] Is Loading, Version: " + pdf.getVersion());

        // ---- Register API as a Bukkit service ----
        this.api = new EvolutionsApiImpl(this);
        Bukkit.getServicesManager().register(EvolutionsAPI.class, this.api, this, ServicePriority.Normal);

        // RetroBridge is a hard dependency, so it is always loaded and enabled before ECC
        retroBridge = (RetroBridge) Bukkit.getPluginManager().getPlugin("RetroBridge");
        getLogger().info("[ECC] RetroBridge hooked successfully.");

        // Load configuration
        configuration = new Config(this, new File(getDataFolder(), "config.yml")); // Load the configuration file from the plugin's data folder

        integrationManager = new IntegrationManager(this);
        eventTasks = new EventTasks(this);
        nametagManager = new NametagManager(this);
        pingTracker = new PingTracker(this);
        paintingSelector = new PaintingSelectorManager(this);
        modChannelRelay = new ModChannelRelay(this);
        cookieService = new CookieService(this);

        // Register the commands
        getCommand("clientstatus").setExecutor(new ClientStatusCommand(this));
        getCommand("nametag").setExecutor(new NametagCommand(this));
        getCommand("ping").setExecutor(new PingCommand(this));
        getCommand("transfer").setExecutor(new TransferCommand(this));

        // The LogBlock augmented view is optional and requires a compatible LogBlock plugin to be installed. If the config option is disabled or LogBlock is not found, the /lba command will not be registered.
        if (!configuration.getConfigBoolean("settings.logblock-ar.value")) {
            logger(Level.INFO, "The /lba augmented view is disabled in the config.");
        } else if (Bukkit.getPluginManager().getPlugin("LogBlock") == null) {
            logger(Level.INFO, "LogBlock not found. The /lba augmented view will be unavailable.");
        } else {
            getCommand("lba").setExecutor(new LBACommand(this));
        }

        // Register the JSON event packets with Poseidon's protocol manager
        ProtocolManager protocolManager = Bukkit.getProtocolManager();
        boolean jsonRegistered = protocolManager.registerDuplexPacket(Packet221JsonEvent.PACKET_ID, Packet221JsonEvent.class, Packet221JsonEvent.CODEC);
        boolean pingRegistered = protocolManager.registerDuplexPacket(Packet222Ping.PACKET_ID, Packet222Ping.class, Packet222Ping.CODEC);

        if (!jsonRegistered || !pingRegistered) {
            // registerDuplexPacket returns false rather than throwing when an id or class is taken
            logger(Level.SEVERE, "Failed to register the ECC packets (json: " + jsonRegistered + ", ping: " + pingRegistered + "). Another plugin may already hold packet id 221 or 222; client communication will not work.");
        }

        // Register the listeners
        ECCListener ECCListener = new ECCListener(this);
        getServer().getPluginManager().registerEvents(ECCListener, this);
        getServer().getPluginManager().registerEvents(paintingSelector, this);

        // Optional JBans integration for LMBD ban events and evidence tokens. If JBans is not installed, the plugin will still function but these features will be unavailable.
        if (Bukkit.getPluginManager().getPlugin("JBans") != null) {
            getServer().getPluginManager().registerEvents(new LMBDListener(this), this);
            getServer().getPluginManager().registerEvents(new LMBDTokenListener(this), this);
        } else {
            logger(Level.INFO, "JBans not found. LMBD ban events and evidence tokens will not be sent to clients.");
        }

        debugLogging = this.configuration.getConfigBoolean("settings.debug-logging.value");

        // Scheduled Tasks
        Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, new V1UpdateMessageTask(this),  18000L,  18000L); // Message Beta Evo 1 clients every 5 minutes (6000 ticks)
        Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> pingTracker.sendPings(), 20L, 20L);

        log.info("[" + pluginName + "] Is Loaded, Version: " + pdf.getVersion());

    }

    @Override
    public void onDisable() {
        log.info("[" + pluginName + "] Is Unloading, Version: " + pdf.getVersion());

        // Release the packet ids so the plugin can be re-enabled without a server restart
        ProtocolManager protocolManager = Bukkit.getProtocolManager();
        protocolManager.unregisterDuplexPacket(Packet221JsonEvent.class);
        protocolManager.unregisterDuplexPacket(Packet222Ping.class);

        // Save configuration
        //config.save(); // Save the configuration file to disk. This should only be necessary if the configuration cam be modified during runtime.

        // Unregister API service
        if (this.api != null) {
            Bukkit.getServicesManager().unregister(EvolutionsAPI.class, this.api);
            this.api = null;
        }

        log.info("[" + pluginName + "] Is Unloaded, Version: " + pdf.getVersion());
    }

    public JohnyBans getJohnyBans() {
        if (johnyBans == null) {
            if (Bukkit.getPluginManager().isPluginEnabled("JBans")) {
                johnyBans = (JohnyBans) Bukkit.getPluginManager().getPlugin("JBans");
                logger(Level.INFO, "JohnyBans plugin found and hooked successfully.");
            }
        }
        return johnyBans;
    }

    public void logger(Level level, String message) {
        Bukkit.getLogger().log(level, "[" + plugin.getDescription().getName() + "] " + message);
    }

    public void debugLogger(Level level, String message) {
        if (debugLogging) {
            Bukkit.getLogger().log(level, "[" + plugin.getDescription().getName() + "][DEBUG] " + message);
        }
    }

    public Config getConfig() {
        return configuration;
    }


    boolean isBetaEvoClient(UUID playerUUID) {
        ClientStatus status = clientStatuses.get(playerUUID);
        return status != null && status.isBetaEvolutions();
    }

    public void setClientStatus(UUID playerUUID, ClientStatus status) {
        clientStatuses.put(playerUUID, status);
    }

    public void removeClientStatus(UUID playerUUID) {
        clientStatuses.remove(playerUUID);
    }

    public HashMap<UUID, ClientStatus> getClientStatuses() {
        return clientStatuses;
    }

    public EventTasks getEventTasks() {
        return eventTasks;
    }

    public NametagManager getNametagManager() {
        return nametagManager;
    }

    public PaintingSelectorManager getPaintingSelector() {
        return paintingSelector;
    }

    public ModChannelRelay getModChannelRelay() {
        return modChannelRelay;
    }

    public CookieService getCookieService() {
        return cookieService;
    }

    public IntegrationManager getIntegrationManager() {
        return integrationManager;
    }

    public RetroBridge getRetroBridge() {
        return retroBridge;
    }

    public void setRetroBridge(RetroBridge retroBridge) {
        this.retroBridge = retroBridge;
    }

    public boolean isDebugLogging() {
        return debugLogging;
    }

    public EvolutionsAPI getApi() {
        return api;
    }

    public PingTracker getPingTracker() {
        return pingTracker;
    }
}
