package vn.meowchan12.mobarenav2.upgrade.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.WaveDraftRule;
import vn.meowchan12.mobarenav2.upgrade.UpgradeDraftType;

import java.util.List;

/**
 * [v8.4.10]: Reads arena/default upgrade wave triggers and draft rates from settings.yml.
 */
public class UpgradeRuleService {

    private final MobArenav2 plugin;
    private int defaultTriggerEvery = 5;

    public UpgradeRuleService(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        ConfigurationSection defSec = getDefaultUpgradeSection();
        if (defSec != null) {
            defaultTriggerEvery = defSec.getInt("trigger-every-waves", defSec.getInt("trigger-every", 5));
        }
    }

    public int getTriggerEvery() {
        ConfigurationSection defSec = getDefaultUpgradeSection();
        if (defSec != null) {
            return defSec.getInt("trigger-every-waves", defSec.getInt("trigger-every", defaultTriggerEvery));
        }
        return defaultTriggerEvery;
    }

    public ConfigurationSection getDefaultUpgradeSection() {
        if (plugin.getConfigManager() == null || plugin.getConfigManager().getSettings() == null) return null;
        FileConfiguration settings = plugin.getConfigManager().getSettings();
        ConfigurationSection defSec = settings.getConfigurationSection("upgrade-system.default");
        return (defSec != null) ? defSec : settings.getConfigurationSection("upgrade-system");
    }

    public ConfigurationSection getArenaUpgradeSection(Arena arena) {
        if (plugin.getConfigManager() == null || plugin.getConfigManager().getSettings() == null) return null;
        FileConfiguration settings = plugin.getConfigManager().getSettings();
        if (arena != null && arena.getName() != null) {
            ConfigurationSection arenasSec = settings.getConfigurationSection("upgrade-system.arenas");
            if (arenasSec != null) {
                for (String key : arenasSec.getKeys(false)) {
                    if (key.equalsIgnoreCase(arena.getName())) {
                        ConfigurationSection matched = arenasSec.getConfigurationSection(key);
                        if (matched != null) return matched;
                    }
                }
            }
        }
        return getDefaultUpgradeSection();
    }

    public boolean isUpgradeSystemEnabled(Arena arena) {
        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();
        if (arenaSec != null && arenaSec.contains("enabled")) return arenaSec.getBoolean("enabled", true);
        if (defSec != null && defSec.contains("enabled")) return defSec.getBoolean("enabled", true);
        return true;
    }

    public boolean isStarterUpgradeEnabled(Arena arena) {
        if (!isUpgradeSystemEnabled(arena)) return false;
        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();
        ConfigurationSection arenaStarter = (arenaSec != null) ? arenaSec.getConfigurationSection("starter-upgrade") : null;
        ConfigurationSection defStarter = (defSec != null) ? defSec.getConfigurationSection("starter-upgrade") : null;
        if (arenaStarter != null && arenaStarter.contains("enabled")) return arenaStarter.getBoolean("enabled", true);
        if (defStarter != null && defStarter.contains("enabled")) return defStarter.getBoolean("enabled", true);
        return false;
    }

    public int getStarterUpgradeCount(Arena arena) {
        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();
        ConfigurationSection arenaStarter = (arenaSec != null) ? arenaSec.getConfigurationSection("starter-upgrade") : null;
        ConfigurationSection defStarter = (defSec != null) ? defSec.getConfigurationSection("starter-upgrade") : null;
        return getIntCascade(arenaStarter, defStarter, "upgrade-count", 1);
    }

    public boolean isStackWithInterval(Arena arena) {
        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();
        if (arenaSec != null && arenaSec.contains("stack-with-interval")) return arenaSec.getBoolean("stack-with-interval", false);
        if (defSec != null && defSec.contains("stack-with-interval")) return defSec.getBoolean("stack-with-interval", false);
        return false;
    }

    public WaveDraftRule getWaveDraftRule(Arena arena, UpgradeDraftType draftType) {
        UpgradeDraftType type = (draftType != null) ? draftType : UpgradeDraftType.NORMAL;
        String key = type.getConfigKey();

        int defGrant = switch (type) {
            case BOSS -> 3;
            case SWARM -> 2;
            case STARTER, NORMAL -> 1;
        };
        double defNormal = switch (type) {
            case BOSS -> 35.0;
            case SWARM -> 75.0;
            case STARTER, NORMAL -> 90.0;
        };
        double defSuper = switch (type) {
            case BOSS -> 65.0;
            case SWARM -> 25.0;
            case STARTER, NORMAL -> 10.0;
        };
        int defGuaranteed = (type == UpgradeDraftType.BOSS) ? 1 : 0;
        int defMaxSuper = switch (type) {
            case BOSS -> 3;
            case SWARM -> 2;
            case STARTER, NORMAL -> 1;
        };
        int defPity = (type == UpgradeDraftType.NORMAL) ? 4 : 0;

        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();

        if (type == UpgradeDraftType.STARTER) {
            ConfigurationSection arenaStarter = (arenaSec != null) ? arenaSec.getConfigurationSection("starter-upgrade") : null;
            ConfigurationSection defStarter = (defSec != null) ? defSec.getConfigurationSection("starter-upgrade") : null;
            if (arenaStarter != null || defStarter != null) {
                int grantCount = Math.max(0, getIntCascade(arenaStarter, defStarter, "upgrade-count", defGrant));
                double normalChance = Math.max(0.0, getDoubleCascade(arenaStarter, defStarter, "normal-chance", defNormal));
                double superChance = Math.max(0.0, getDoubleCascade(arenaStarter, defStarter, "super-chance", defSuper));
                int maxSuper = Math.max(0, Math.min(3, getIntCascade(arenaStarter, defStarter, "max-super-slots", defMaxSuper)));
                int guaranteedSuper = Math.max(0, Math.min(maxSuper, getIntCascade(arenaStarter, defStarter, "guaranteed-super-slots", defGuaranteed)));
                int pityThreshold = Math.max(0, getIntCascade(arenaStarter, defStarter, "pity-threshold", defPity));
                return new WaveDraftRule(grantCount, normalChance, superChance, guaranteedSuper, maxSuper, pityThreshold);
            }
        }

        ConfigurationSection arenaRuleSec = (arenaSec != null) ? arenaSec.getConfigurationSection("draft-rates." + key) : null;
        ConfigurationSection defRuleSec = (defSec != null) ? defSec.getConfigurationSection("draft-rates." + key) : null;

        int grantCount = Math.max(0, getIntCascade(arenaRuleSec, defRuleSec, "grant-count", defGrant));
        double normalChance = Math.max(0.0, getDoubleCascade(arenaRuleSec, defRuleSec, "normal-chance", defNormal));
        double superChance = Math.max(0.0, getDoubleCascade(arenaRuleSec, defRuleSec, "super-chance", defSuper));
        int maxSuper = Math.max(0, Math.min(3, getIntCascade(arenaRuleSec, defRuleSec, "max-super-slots", defMaxSuper)));
        int guaranteedSuper = Math.max(0, Math.min(maxSuper, getIntCascade(arenaRuleSec, defRuleSec, "guaranteed-super-slots", defGuaranteed)));
        int pityThreshold = Math.max(0, getIntCascade(arenaRuleSec, defRuleSec, "pity-threshold", defPity));
        return new WaveDraftRule(grantCount, normalChance, superChance, guaranteedSuper, maxSuper, pityThreshold);
    }

    public boolean isUpgradeWave(Arena arena, int wave) {
        if (wave <= 0 || !isUpgradeSystemEnabled(arena)) return false;

        ConfigurationSection arenaSec = getArenaUpgradeSection(arena);
        ConfigurationSection defSec = getDefaultUpgradeSection();
        if (arenaSec == null && defSec == null) {
            return defaultTriggerEvery > 0 && wave % defaultTriggerEvery == 0;
        }

        String mode = "INTERVAL";
        if (arenaSec != null && arenaSec.contains("mode")) {
            mode = arenaSec.getString("mode", "INTERVAL").toUpperCase();
        } else if (defSec != null && defSec.contains("mode")) {
            mode = defSec.getString("mode", "INTERVAL").toUpperCase();
        }

        return switch (mode) {
            case "SPECIFIC_WAVES" -> {
                List<Integer> specificWaves = (arenaSec != null && arenaSec.contains("specific-waves"))
                        ? arenaSec.getIntegerList("specific-waves")
                        : (defSec != null ? defSec.getIntegerList("specific-waves") : List.of());
                yield specificWaves.contains(wave);
            }
            case "STAGE_BASED" -> {
                ConfigurationSection stages = (arenaSec != null && arenaSec.contains("stage-triggers"))
                        ? arenaSec.getConfigurationSection("stage-triggers")
                        : (defSec != null ? defSec.getConfigurationSection("stage-triggers") : null);
                if (stages != null) {
                    for (String key : stages.getKeys(false)) {
                        ConfigurationSection stage = stages.getConfigurationSection(key);
                        if (stage == null) continue;
                        int min = stage.getInt("min-wave", 1);
                        int max = stage.getInt("max-wave", 999);
                        int interval = stage.getInt("interval", 5);
                        if (wave >= min && wave <= max) {
                            yield interval > 0 && (wave - min + 1) % interval == 0;
                        }
                    }
                }
                yield false;
            }
            default -> {
                int interval = getIntCascade(arenaSec, defSec, "trigger-every-waves", defaultTriggerEvery);
                yield interval > 0 && wave % interval == 0;
            }
        };
    }

    public int getIntCascade(ConfigurationSection primary, ConfigurationSection fallback, String key, int defVal) {
        if (primary != null && primary.contains(key)) return primary.getInt(key, defVal);
        if (fallback != null && fallback.contains(key)) return fallback.getInt(key, defVal);
        return defVal;
    }

    public double getDoubleCascade(ConfigurationSection primary, ConfigurationSection fallback, String key, double defVal) {
        if (primary != null && primary.contains(key)) return primary.getDouble(key, defVal);
        if (fallback != null && fallback.contains(key)) return fallback.getDouble(key, defVal);
        return defVal;
    }
}
