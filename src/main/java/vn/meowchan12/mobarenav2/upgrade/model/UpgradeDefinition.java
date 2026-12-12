package vn.meowchan12.mobarenav2.upgrade.model;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * [v8.4.10]: Unified Upgrade definition model supporting per-level stat arrays,
 * configurable side-effects, class-role weights, Super replacements, and YAML Fusion specs.
 */
public class UpgradeDefinition {

    public String id;
    public String displayName;
    public Material material;
    public List<String> lore;
    public String type;
    public int maxLevel;
    public double baseValue;
    public double increment;
    public ConfigurationSection eventsSection;
    public String effectType;
    public int amplifier;
    public int duration;
    public String command;
    public int weight;
    public int slot;
    public ConfigurationSection section;

    // [v8.4.10] Rich architecture fields
    public UpgradeTier tier = UpgradeTier.NORMAL;
    public UpgradeCategory category = UpgradeCategory.UTILITY;
    public boolean enabled = true;
    public String replacesId;
    public FusionRecipeSpec fusionSpec;
    public final Map<ClassRole, Double> roleWeights = new EnumMap<>(ClassRole.class);
    public ConfigurationSection statsSection;
    public ConfigurationSection sideEffectSection;

    public UpgradeTier getTier() {
        return tier != null ? tier : UpgradeTier.NORMAL;
    }

    public UpgradeCategory getCategory() {
        return category != null ? category : UpgradeCategory.UTILITY;
    }

    public boolean isNormal() {
        return getTier() == UpgradeTier.NORMAL;
    }

    public boolean isSuper() {
        return getTier() == UpgradeTier.SUPER;
    }

    public boolean isFusion() {
        return getTier() == UpgradeTier.FUSION;
    }

    public String getReplacesId() {
        return replacesId;
    }

    public FusionRecipeSpec getFusionSpec() {
        return fusionSpec;
    }

    public double getRoleWeightMultiplier(ClassRole role) {
        if (role == null) return 1.0;
        return roleWeights.getOrDefault(role, 1.0);
    }

    public boolean isSideEffectEnabled() {
        return sideEffectSection != null && sideEffectSection.getBoolean("enabled", true);
    }

    /**
     * Reads a numeric stat at the given 1-based level from statsSection (or root section fallback).
     * Supports both scalar values and YAML lists ([v1, v2, v3, ...]).
     */
    public double getStat(String key, int level, double def) {
        ConfigurationSection src = (statsSection != null && statsSection.contains(key)) ? statsSection : section;
        return readLevelDouble(src, key, level, def);
    }

    public int getStatInt(String key, int level, int def) {
        return (int) Math.round(getStat(key, level, def));
    }

    public boolean getStatBoolean(String key, boolean def) {
        if (statsSection != null && statsSection.contains(key)) {
            return statsSection.getBoolean(key, def);
        }
        return getBoolean(key, def);
    }

    /**
     * Reads a side-effect parameter at the given 1-based level. Returns 0.0 (or def when disabled? Wait: returns def if absent when enabled, 0.0 when disabled).
     */
    public double getSideEffect(String key, int level, double def) {
        if (!isSideEffectEnabled() || sideEffectSection == null || !sideEffectSection.contains(key)) {
            return isSideEffectEnabled() ? def : 0.0;
        }
        return readLevelDouble(sideEffectSection, key, level, def);
    }

    public boolean getSideEffectBoolean(String key, boolean def) {
        if (!isSideEffectEnabled() || sideEffectSection == null) return false;
        return sideEffectSection.getBoolean(key, def);
    }

    public static double readLevelDouble(ConfigurationSection sec, String key, int level, double def) {
        if (sec == null || key == null || !sec.contains(key)) return def;
        Object raw = sec.get(key);
        if (raw instanceof List<?> list && !list.isEmpty()) {
            int idx = Math.max(0, Math.min(list.size() - 1, level - 1));
            Object val = list.get(idx);
            if (val instanceof Number n) {
                return n.doubleValue();
            }
            try {
                return Double.parseDouble(String.valueOf(val));
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        if (raw instanceof Number n) {
            return n.doubleValue();
        }
        return sec.getDouble(key, def);
    }

    public double getValueAtLevel(int currentLevel) {
        return getCurrentValue(currentLevel);
    }

    public double getDouble(String key, double def) {
        if (statsSection != null && statsSection.contains(key)) {
            return readLevelDouble(statsSection, key, 1, def);
        }
        if (section != null && section.contains(key)) {
            return readLevelDouble(section, key, 1, def);
        }
        return def;
    }

    public int getInt(String key, int def) {
        if (statsSection != null && statsSection.contains(key)) {
            return (int) Math.round(readLevelDouble(statsSection, key, 1, def));
        }
        if (section != null && section.contains(key)) {
            return (int) Math.round(readLevelDouble(section, key, 1, def));
        }
        return def;
    }

    public boolean getBoolean(String key, boolean def) {
        if (statsSection != null && statsSection.contains(key)) {
            return statsSection.getBoolean(key, def);
        }
        if (section != null && section.contains(key)) {
            return section.getBoolean(key, def);
        }
        return def;
    }

    public String getString(String key, String def) {
        if (statsSection != null && statsSection.contains(key)) {
            return statsSection.getString(key, def);
        }
        if (section != null && section.contains(key)) {
            return section.getString(key, def);
        }
        return def;
    }

    public String formatVal(double val) {
        return UpgradeLoreFormatter.formatNumber(val);
    }

    public double getCurrentValue(int currentLevel) {
        if (currentLevel <= 0) return baseValue;
        return baseValue + (currentLevel - 1) * increment;
    }

    public double getNextValue(int currentLevel) {
        if (currentLevel >= maxLevel) return getCurrentValue(currentLevel);
        return baseValue + currentLevel * increment;
    }

    public List<String> getFormattedLore(int currentLevel) {
        return UpgradeLoreFormatter.formatLore(this, currentLevel);
    }
}
