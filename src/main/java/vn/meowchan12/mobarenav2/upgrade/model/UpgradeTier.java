package vn.meowchan12.mobarenav2.upgrade.model;

/**
 * [v8.4.10]: Explicit upgrade tier classification replacing fragile string prefix checks.
 */
public enum UpgradeTier {
    NORMAL,
    SUPER,
    FUSION;

    public static UpgradeTier fromString(String raw, UpgradeTier fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String norm = raw.trim().toUpperCase();
        if (norm.equals("ULTIMATE") || norm.equals("FUSION")) return FUSION;
        if (norm.equals("SUPER")) return SUPER;
        if (norm.equals("NORMAL") || norm.equals("STANDARD")) return NORMAL;
        return fallback;
    }
}
