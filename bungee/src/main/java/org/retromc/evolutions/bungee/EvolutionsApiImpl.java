package org.retromc.evolutions.bungee;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.retromc.evolutions.core.cookies.CookieScope;
import org.retromc.evolutions.core.cookies.CookieState;
import org.retromc.evolutions.bungee.models.ClientStatus;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public class EvolutionsApiImpl implements EvolutionsAPI {

    private final EvolutionClientControlBungee plugin;

    EvolutionsApiImpl(EvolutionClientControlBungee plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isBetaEvoClient(UUID playerUUID) {
        ClientStatus status = plugin.getClientStatuses().get(playerUUID);
        return status != null && status.isBetaEvolutions();
    }

    @Override
    public Optional<ClientStatus> getClientStatus(UUID playerUUID) {
        return Optional.ofNullable(plugin.getClientStatuses().get(playerUUID));
    }

    @Override
    public boolean setCookie(ProxiedPlayer player, String key, String value, CookieScope scope, CookieState state, String domain, Long expiresAt) {
        return plugin.getCookieService().setCookie(player, key, value, scope, state, domain, expiresAt);
    }

    @Override
    public boolean deleteCookie(ProxiedPlayer player, String key, CookieScope scope, String domain) {
        return plugin.getCookieService().deleteCookie(player, key, scope, domain);
    }

    @Override
    public boolean requestCookie(ProxiedPlayer player, String key, Consumer<String> callback) {
        return plugin.getCookieService().requestCookie(player, key, callback);
    }
}
