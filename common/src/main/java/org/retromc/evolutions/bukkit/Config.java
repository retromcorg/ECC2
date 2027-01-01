package org.retromc.evolutions.bukkit;

import org.bukkit.util.config.Configuration;

import java.io.File;

/**
 * A custom configuration class for managing plugin configuration files in a Bukkit environment.
 * Extends the {@link Configuration} class to provide additional utility methods for
 * reading and writing configuration options with defaults.
 */
public class Config extends Configuration {
    private final int configVersion = 1;


    private EvolutionClientControl plugin;

    /**
     * Constructs a new TemplateConfig instance.
     *
     * @param plugin     The plugin instance associated with this configuration.
     * @param configFile The configuration file to be managed.
     */
    public Config(EvolutionClientControl plugin, File configFile) {
        super(configFile);
        this.plugin = plugin;
        this.reload();
    }

    /**
     * Writes default configuration options to the file.
     * Ensures that default options are added when the file is loaded.
     */
    private void write() {
        // Convert old configuration keys to new keys if necessary
        if (this.getString("config-version") == null || Integer.valueOf(this.getString("config-version")) < configVersion) {
            this.plugin.logger(java.util.logging.Level.INFO, "Converting config to new version (" + configVersion + ")...");
            convertToNewConfig();
            this.setProperty("config-version", configVersion); // This should be handled by the conversion method but just in case
        }

        // Main options
        generateConfigOption("config-version", configVersion);

        // Plugin options

        generateConfigOption("settings.debug-logging.info", "Whether to enable debug logging for the plugin.");
        generateConfigOption("settings.debug-logging.value", false);


        generateConfigOption("settings.block-beta-evolutions-1.info", "Whether Beta Evolutions 1 clients should be blocked from connecting to the server.");
        generateConfigOption("settings.block-beta-evolutions-1.value", false);

        generateConfigOption("settings.v1-update-message.info", "Whether Beta Evolutions 1 clients should be periodically reminded to upgrade to Beta Evolutions 2.");
        generateConfigOption("settings.v1-update-message.value", true);

        generateConfigOption("settings.server-info.name.info", "The server name to display to clients.");
        generateConfigOption("settings.server-info.name.value", "RetroMC");

        generateConfigOption("settings.server-info.tablist-top-text.info", "The header shown above the client tab list.");
        generateConfigOption("settings.server-info.tablist-top-text.value", "§8[§aRetro§bMC§8]");

        generateConfigOption("settings.server-info.tablist-bottom-text.info", "The footer shown below the client tab list.");
        generateConfigOption("settings.server-info.tablist-bottom-text.value", "§7mc.retromc.org");

        generateConfigOption("settings.server-info.skin-server-url.info", "Optional custom skin server URL for Beta Evolutions clients. Must start with http:// or https:// and contain {username}, which the client replaces with the player's name (e.g. https://skins.example.com/api/skin/{username}). Leave blank to use the client default.");
        generateConfigOption("settings.server-info.skin-server-url.value", "");

        generateConfigOption("settings.server-info.cape-server-url.info", "Optional custom cape server URL for Beta Evolutions clients. Must start with http:// or https:// and contain {username}, which the client replaces with the player's name (e.g. https://skins.example.com/api/cape/{username}). Leave blank to use the client default.");
        generateConfigOption("settings.server-info.cape-server-url.value", "");

        // Set minimum semantic version for clients to connect with. This is used to block older clients that may not be compatible with the current server setup.
        generateConfigOption("settings.server-info.minimum-client-version.info", "The minimum semantic version of Beta Evolutions that is permitted to establish Beta Evolutions communication with the server. This is used to block older clients that may not be compatible with the current server setup. Should be in the format of X.Y.Z where X is the major version, Y is the minor version, and Z is the patch version.");
        generateConfigOption("settings.server-info.minimum-client-version.value", "2.0.0");


        generateConfigOption("settings.player-list.send-country.info", "Whether to send country information in the player list via RetroBridge WHOIS providers. Players still need the client privilege to see country information on the tab list.");
        generateConfigOption("settings.player-list.send-country.value", true);

        generateConfigOption("settings.ping-alias.info", "Whether to register /ping as an alias for /eping. Disable this if another plugin provides /ping.");
        generateConfigOption("settings.ping-alias.value", true);

        generateConfigOption("settings.logblock-ar.info", "Whether the /lba LogBlock augmented view is available. Requires a compatible LogBlock plugin to be installed.");
        generateConfigOption("settings.logblock-ar.value", true);

        generateConfigOption("settings.mod-channels.enabled.info", "Whether to relay mod channel messages between Beta Evolutions clients. Clients register any channel they like and the server forwards messages to other players on the same channel. Players need the evolutions.client.modchannels permission (default for everyone).");
        generateConfigOption("settings.mod-channels.enabled.value", true);

        generateConfigOption("settings.mod-channels.max-channels-per-player.info", "The maximum number of mod channels one player can register.");
        generateConfigOption("settings.mod-channels.max-channels-per-player.value", 16);

        generateConfigOption("settings.mod-channels.max-payload-chars.info", "The maximum size of one mod channel message payload, in JSON characters.");
        generateConfigOption("settings.mod-channels.max-payload-chars.value", 32768);

        generateConfigOption("settings.voip.enabled.info", "Whether to run the proximity voice chat relay for Beta Evolutions clients. Players need the evolutions.client.voip.connect permission to be offered it. Requires a restart to change.");
        generateConfigOption("settings.voip.enabled.value", false);

        generateConfigOption("settings.voip.address.info", "The address clients are told to send voice to. Must be reachable by players, so set this to the public hostname or IP of the server.");
        generateConfigOption("settings.voip.address.value", "localhost");

        generateConfigOption("settings.voip.port.info", "The UDP port the voice chat relay listens on. It must be open to players.");
        generateConfigOption("settings.voip.port.value", 25866);

        generateConfigOption("settings.voip.max-clients.info", "The maximum number of clients that can connect to the voice chat relay.");
        generateConfigOption("settings.voip.max-clients.value", 100);

        generateConfigOption("settings.voip.client-timeout.info", "The time in milliseconds before an inactive voice chat client is dropped.");
        generateConfigOption("settings.voip.client-timeout.value", 30000);

        generateConfigOption("settings.voip.buffer-size.info", "The size of the voice chat receive buffer in bytes. Minimum 4096.");
        generateConfigOption("settings.voip.buffer-size.value", 8192);

        generateConfigOption("settings.voip.logging.info", "Whether to log voice chat clients connecting and disconnecting.");
        generateConfigOption("settings.voip.logging.value", true);

        generateConfigOption("settings.voip.verbose-logging.info", "Whether to log every voice chat packet. Very noisy, only for debugging.");
        generateConfigOption("settings.voip.verbose-logging.value", false);

        this.removeProperty("settings.mod-channels.max-radius");
        this.removeProperty("settings.mod-channels.messages-per-second");
        this.removeProperty("settings.mod-channels.burst");

    }

    private void convertToNewConfig() {
        // Convert old configuration keys to new keys

        // Convert from old config version 0 to new config version 1
        if (this.getString("config-version") == null || Integer.valueOf(this.getString("config-version")) < 1) {
            convertToNewAddress("settings.test-command-response.value", "settings.test-command.response.value", true);
            convertToNewAddress("settings.test-command.enabled", "settings.test-command.enabled.value", true);
        }
    }

    /**
     * Reloads the configuration by loading the file, writing defaults, and saving changes.
     */
    private void reload() {
        this.load();
        this.write();
        this.save();
    }

    /**
     * Converts an old configuration key to a new one.
     * If the old key exists and the new key does not, the old key's value is copied to the new key,
     * and the old key is removed.
     *
     * @param newKey The new configuration key.
     * @param oldKey The old configuration key.
     * @param log    Whether to log the conversion process.
     * @return True if the conversion was performed, false otherwise.
     */
    private boolean convertToNewAddress(String newKey, String oldKey, boolean log) {
        if (this.getString(newKey) != null) {
            return false;
        }
        if (this.getString(oldKey) == null) {
            return false;
        }
        if (log) {
            plugin.logger(java.util.logging.Level.INFO, "Converting Config: " + oldKey + " to " + newKey);
        }
        Object value = this.getProperty(oldKey);
        this.setProperty(newKey, value);
        this.removeProperty(oldKey);
        return true;
    }

    /**
     * Adds a default value for a configuration key if it is not already set.
     *
     * @param key          The configuration key.
     * @param defaultValue The default value to set.
     */
    public void generateConfigOption(String key, Object defaultValue) {
        if (this.getProperty(key) == null) {
            this.setProperty(key, defaultValue);
        }
        final Object value = this.getProperty(key);
        this.removeProperty(key);
        this.setProperty(key, value);
    }

    //Getters Start
    public Object getConfigOption(String key) {
        return this.getProperty(key);
    }

    public String getConfigString(String key) {
        return String.valueOf(getConfigOption(key));
    }

    public Integer getConfigInteger(String key) {
        return Integer.valueOf(getConfigString(key));
    }

    public Long getConfigLong(String key) {
        return Long.valueOf(getConfigString(key));
    }

    public Double getConfigDouble(String key) {
        return Double.valueOf(getConfigString(key));
    }

    public Boolean getConfigBoolean(String key) {
        return Boolean.valueOf(getConfigString(key));
    }

    /**
     * Reads a string verbatim.
     * Returns null when the option is unset or blank.
     *
     * @param key The configuration key.
     * @return The trimmed value, or null if the option is unset or blank.
     */
    public String getConfigOptionalString(String key) {
        final Object value = getConfigOption(key);
        if (value == null) {
            return null;
        }

        final String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Reads a display string, translating "&" colour codes to the section sign the client expects.
     * Returns null when the option is unset or blank so callers can fall back to a default.
     *
     * @param key The configuration key.
     * @return The translated value, or null if the option is unset or blank.
     */
    public String getConfigColouredString(String key) {
        final Object value = getConfigOption(key);
        if (value == null) {
            return null;
        }

        final String text = String.valueOf(value);
        if (text.trim().isEmpty()) {
            return null;
        }

        return translateColourCodes(text);
    }

    /**
     * Translates "&" followed by a valid colour or format code into the section sign form.
     * A "&" that is not part of a colour code is left alone, and text already using the
     * section sign passes through untouched.
     *
     * @param text The text to translate.
     * @return The translated text.
     */
    public static String translateColourCodes(String text) {
        final char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length - 1; i++) {
            if (chars[i] != '&') {
                continue;
            }
            if ("0123456789AaBbCcDdEeFfKkLlMmNnOoRr".indexOf(chars[i + 1]) < 0) {
                continue;
            }
            chars[i] = '§';
            chars[i + 1] = Character.toLowerCase(chars[i + 1]);
        }
        return new String(chars);
    }

    //Getters End
}
