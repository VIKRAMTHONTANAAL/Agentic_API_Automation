package utils;

import client.ClientHelper;
import deserializers.Config;

/**
 * Resolves secrets without ever hard-coding them.
 *
 * <p>Order: environment variable first, then the selected environment's {@code secrets:} block in
 * config.yml as a fallback (committed blank). Values are never logged.
 */
public final class RequiredEnv {

    private RequiredEnv() {
    }

    /** Returns the value or fails fast with the variable NAME only. */
    public static String get(String envName) {
        String value = optional(envName);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required secret '" + envName + "' is not set. "
                    + "Export it as an environment variable (never commit it).");
        }
        return value;
    }

    /** Returns the value, or null when neither the env var nor the YAML fallback is set. */
    public static String optional(String envName) {
        String value = System.getenv(envName);
        if (value != null && !value.isBlank()) {
            return value;
        }
        Config.ConfigHelper cfg = ymlReader.getConfig().getEnvironments().get(ClientHelper.environment);
        if (cfg != null && cfg.getSecrets() != null) {
            String fallback = cfg.getSecrets().get(envName.toLowerCase());
            if (fallback != null && !fallback.isBlank()) {
                return fallback;
            }
        }
        return null;
    }
}
