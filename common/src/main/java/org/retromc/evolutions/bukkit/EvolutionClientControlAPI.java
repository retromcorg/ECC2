package org.retromc.evolutions.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;

public final class EvolutionClientControlAPI {
    private EvolutionClientControlAPI() {}

    public static Optional<EvolutionsAPI> getOptional() {
        RegisteredServiceProvider<EvolutionsAPI> rsp =
                Bukkit.getServicesManager().getRegistration(EvolutionsAPI.class);

        if (rsp != null && rsp.getProvider() != null) {
            return Optional.of(rsp.getProvider());
        }
        return Optional.empty();
    }

    public static EvolutionsAPI get() {
        return getOptional().orElseThrow(() ->
                new IllegalStateException("EvolutionsApi service not registered. Is EvolutionClientControl enabled?")
        );
    }
}