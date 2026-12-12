package vn.meowchan12.mobarenav2.upgrade.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * [v8.4.10]: Manages per-class, per-arena, and permission-based upgrade slot caps.
 */
public class UpgradeSlotService {

    private final MobArenav2 plugin;
    private final UpgradeRuleService ruleService;
    private int defaultMaxSlots = 3;
    private final Map<String, Integer> classSlots = new HashMap<>();

    public UpgradeSlotService(MobArenav2 plugin, UpgradeRuleService ruleService) {
        this.plugin = plugin;
        this.ruleService = ruleService;
    }

    public void reload() {
        classSlots.clear();
        ConfigurationSection defSec = ruleService.getDefaultUpgradeSection();
        if (defSec != null) {
            defaultMaxSlots = defSec.getInt("default-max-slots", 3);
            ConfigurationSection classSec = defSec.getConfigurationSection("class-slots");
            if (classSec != null) {
                for (String className : classSec.getKeys(false)) {
                    classSlots.put(className.toLowerCase(), classSec.getInt(className));
                }
            }
        }
    }

    public int getMaxSlots(Player player, String className, Arena arena) {
        if (player != null) {
            for (int i = 10; i >= 1; i--) {
                if (player.hasPermission("mobarenav2.upgradeslot." + i)) {
                    return i;
                }
            }
        }

        ConfigurationSection arenaSec = ruleService.getArenaUpgradeSection(arena);
        ConfigurationSection defSec = ruleService.getDefaultUpgradeSection();

        if (className != null) {
            if (arenaSec != null && arenaSec.isConfigurationSection("class-slots")) {
                Integer match = findIgnoreCase(arenaSec.getConfigurationSection("class-slots"), className);
                if (match != null && match > 0) return match;
            }
            if (defSec != null && defSec != arenaSec && defSec.isConfigurationSection("class-slots")) {
                Integer match = findIgnoreCase(defSec.getConfigurationSection("class-slots"), className);
                if (match != null && match > 0) return match;
            }
            if (classSlots.containsKey(className.toLowerCase())) {
                return classSlots.get(className.toLowerCase());
            }
        }

        int resolved = ruleService.getIntCascade(arenaSec, defSec, "default-max-slots", -1);
        return resolved > 0 ? resolved : defaultMaxSlots;
    }

    private Integer findIgnoreCase(ConfigurationSection cs, String className) {
        if (cs == null) return null;
        for (String key : cs.getKeys(false)) {
            if (key.equalsIgnoreCase(className)) {
                return cs.getInt(key, -1);
            }
        }
        return null;
    }

    public int getUsedSlots(ArenaPlayerProfile profile, Collection<UpgradeData> availableUpgrades) {
        if (profile == null) return 0;
        int count = 0;
        for (UpgradeData data : availableUpgrades) {
            if (profile.getUpgradeLevel(data.id) > 0) {
                count++;
            }
        }
        return count;
    }

    public void saveClassSlotLimit(String className, int slots) {
        if (plugin.getConfigManager() != null && plugin.getConfigManager().getSettings() != null) {
            plugin.getConfigManager().getSettings().set("upgrade-system.default.class-slots." + className, slots);
            plugin.getConfigManager().saveSettings();
        }
        classSlots.put(className.toLowerCase(), slots);
    }
}
