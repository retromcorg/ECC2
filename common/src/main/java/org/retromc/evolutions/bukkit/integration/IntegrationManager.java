package org.retromc.evolutions.bukkit.integration;

import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.retrobridge.RetroBridge;
import org.retromc.retrobridge.bridge.BridgeModuleType;
import org.retromc.retrobridge.bridge.BridgeProvider;
import org.retromc.retrobridge.bridge.economy.EconomyBridge;
import org.retromc.retrobridge.bridge.fakequit.FakeQuitBridge;
import org.retromc.retrobridge.bridge.auth.AuthBridge;
import org.retromc.retrobridge.bridge.permission.PermissionBridge;
import org.retromc.retrobridge.bridge.vanish.VanishBridge;
import org.retromc.retrobridge.bridge.whois.WhoisBridge;

import java.util.Map;
import java.util.UUID;

public class IntegrationManager {
    private final EvolutionClientControl plugin;

    public IntegrationManager(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    public boolean isFakeQuit(UUID uuid) {
        FakeQuitBridge bridge = getFakeQuitBridge();
        if (bridge == null) {
            return false;
        }

        try {
            return bridge.isFakeQuit(uuid);
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isVanished(UUID uuid) {
        VanishBridge bridge = getVanishBridge();
        if (bridge == null) {
            return false;
        }

        try {
            return bridge.isVanished(uuid);
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public boolean setVanished(UUID uuid, boolean vanished) {
        VanishBridge bridge = getVanishBridge();
        if (bridge == null) {
            return false;
        }

        try {
            return bridge.setVanished(uuid, vanished);
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isAuthenticated(UUID uuid) {
        AuthBridge bridge = getAuthBridge();
        if (bridge == null) {
            return false;
        }

        try {
            return bridge.isAuthenticated(uuid);
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public Double getBalance(UUID uuid) {
        if (uuid == null) {
            return null;
        }

        EconomyBridge bridge = getEconomyBridge();
        if (bridge == null) {
            return null;
        }

        try {
            return bridge.getBalance(uuid);
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    public boolean isInGroup(UUID uuid, String groupName) {
        if (uuid == null || groupName == null || groupName.trim().isEmpty()) {
            return false;
        }

        PermissionBridge bridge = getPermissionBridge();
        if (bridge == null) {
            return false;
        }

        try {
            return bridge.isInGroup(uuid, groupName);
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public boolean hasActiveAuthProvider() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return false;
        }

        try {
            BridgeProvider provider = retroBridge.getBridgeManager().getActiveProvider(BridgeModuleType.AUTH);
            return provider != null && !"DummyAuth".equalsIgnoreCase(provider.getProviderName());
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    public String getCountryCode(Player player) {
        if (player == null) {
            return null;
        }

        WhoisBridge bridge = getWhoisBridge();
        if (bridge == null) {
            plugin.debugLogger(java.util.logging.Level.INFO, "WhoisBridge not available for country code lookup for " + player.getName());
            return null;
        }

        try {
            Map<String, String> whoisData = bridge.getWhoisData(player.getUniqueId());
            if (whoisData == null) {
                plugin.debugLogger(java.util.logging.Level.INFO, "WhoisBridge returned null data for " + player.getName());
                return null;
            }
            plugin.debugLogger(java.util.logging.Level.INFO, "WhoisBridge data for " + player.getName() + ": " + whoisData);
            String countryCode = whoisData.get("country_code");
            if (countryCode != null && !countryCode.trim().isEmpty()) {
                return countryCode;
            }
        }
        catch (Throwable e) {
            plugin.debugLogger(java.util.logging.Level.WARNING, "Exception getting WhoisBridge data for " + player.getName() + ": " + e.getMessage());
        }
        return null;
    }

    private EconomyBridge getEconomyBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getEconomyBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private PermissionBridge getPermissionBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getPermissionBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private WhoisBridge getWhoisBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getWhoisBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private AuthBridge getAuthBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getAuthBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private VanishBridge getVanishBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getVanishBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private FakeQuitBridge getFakeQuitBridge() {
        RetroBridge retroBridge = plugin.getRetroBridge();
        if (retroBridge == null) {
            return null;
        }

        try {
            return retroBridge.getBridgeManager().getFakeQuitBridge();
        }
        catch (Throwable ignored) {
            return null;
        }
    }
}
