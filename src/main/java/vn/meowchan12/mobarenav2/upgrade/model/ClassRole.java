package vn.meowchan12.mobarenav2.upgrade.model;

/**
 * [v8.4.10]: Combat class archetype used for Smart Roll Weighting.
 */
public enum ClassRole {
    MELEE,
    RANGED,
    TANK,
    SUPPORT,
    HYBRID;

    public static ClassRole fromString(String raw) {
        if (raw == null || raw.isBlank()) return HYBRID;
        try {
            return ClassRole.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return HYBRID;
        }
    }
}
