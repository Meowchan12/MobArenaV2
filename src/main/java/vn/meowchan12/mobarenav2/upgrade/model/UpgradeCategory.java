package vn.meowchan12.mobarenav2.upgrade.model;

/**
 * [v8.4.10]: Explicit upgrade category for clean GUI filtering and organization.
 */
public enum UpgradeCategory {
    VANGUARD("Vanguard & Offense"),
    MARKSMAN("Marksman & Range"),
    BULWARK("Bulwark & Defense"),
    ALCHEMY("Alchemy & Control"),
    UTILITY("Utility & Support"),
    SPECIAL("Special");

    private final String displayName;

    UpgradeCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static UpgradeCategory fromString(String raw) {
        if (raw == null || raw.isBlank()) return UTILITY;
        String norm = raw.trim().toUpperCase();
        return switch (norm) {
            case "VANGUARD", "OFFENSIVE", "MELEE", "OFFENSE" -> VANGUARD;
            case "MARKSMAN", "RANGED", "ARCHERY", "RANGE" -> MARKSMAN;
            case "BULWARK", "DEFENSIVE", "DEFENSE", "TANK", "SURVIVABILITY" -> BULWARK;
            case "ALCHEMY", "ALCHEMY_CONTROL", "ELEMENTAL", "CONTROL" -> ALCHEMY;
            case "UTILITY", "UTILITY_SUPPORT", "SUPPORT", "MOBILITY", "ECONOMY" -> UTILITY;
            default -> SPECIAL;
        };
    }
}
