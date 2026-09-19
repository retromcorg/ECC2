package org.retromc.evolutions.bukkit.models;

import org.jetbrains.annotations.Nullable;

public class ClientStatus {
    private final boolean isBetaEvolutions; // Stores if the player is using a Beta Evolutions V2 client
    private final String version;           // Stores the version of the client
    private final String javaVersion;       // Stores the Java version of the client

    // Constructor for Evolutions clients
    public ClientStatus(boolean isBetaEvolutions, String version, String javaVersion) {
        this.isBetaEvolutions = isBetaEvolutions;
        this.version = version;
        this.javaVersion = javaVersion;
    }

    // Default constructor for non-Evolutions clients
    public ClientStatus() {
        this.isBetaEvolutions = false;
        this.version = null;
        this.javaVersion = null;
    }

    public boolean isBetaEvolutions() {
        return isBetaEvolutions;
    }

    @Nullable
    public String getVersion() {
        return version;
    }

    @Nullable
    public String getJavaVersion() {
        return javaVersion;
    }
}
