package org.retromc.evolutions.bukkit.platform;

/**
 * Checks that this jar is running on the Poseidon line it was built for.
 * <p>
 * Poseidon V1 variant. This class must not reference any server class: it has to load on the wrong
 * server, where the types used by Platform may be missing.
 */
public final class PoseidonLine {
    public static final String NAME = "Project Poseidon V1";

    private PoseidonLine() {
    }

    /**
     * @return why this jar cannot run on the current server, or null if the server matches.
     */
    public static String mismatchReason() {
        // HandlerList only exists on Poseidon V2.
        if (classExists("org.bukkit.event.HandlerList")) {
            return "this is the Poseidon V1 jar (ECC-2-Poseidon-V1) and the server is Poseidon V2. Install ECC-2-Poseidon-V2-<version>.jar instead.";
        }
        return null;
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, PoseidonLine.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
