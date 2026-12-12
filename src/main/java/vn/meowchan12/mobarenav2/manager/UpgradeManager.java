package vn.meowchan12.mobarenav2.manager;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.upgrade.UpgradeDraftType;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeConfigLoader;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeRuleService;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeSlotService;
import vn.meowchan12.mobarenav2.upgrade.model.MaxedOutCard;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeDefinition;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [v8.4.10 REFACTOR]: Lean UpgradeManager facade delegating config loading,
 * wave rules, and slot calculations to modular config services.
 */
public class UpgradeManager {

    private final MobArenav2 plugin;
    private final UpgradeConfigLoader configLoader;
    private final UpgradeRuleService ruleService;
    private final UpgradeSlotService slotService;

    private final List<UpgradeData> availableUpgrades = new ArrayList<>();
    private final Map<String, UpgradeData> upgradeCache = new ConcurrentHashMap<>();
    private final Map<String, UpgradeData> superByReplacedNormal = new ConcurrentHashMap<>();
    private final List<MaxedOutCard> maxedOutCards = new ArrayList<>();

    public UpgradeManager(MobArenav2 plugin) {
        this.plugin = plugin;
        this.configLoader = new UpgradeConfigLoader(plugin);
        this.ruleService = new UpgradeRuleService(plugin);
        this.slotService = new UpgradeSlotService(plugin, ruleService);
        loadConfig();
    }

    public void loadConfig() {
        availableUpgrades.clear();
        upgradeCache.clear();
        superByReplacedNormal.clear();
        maxedOutCards.clear();

        ruleService.reload();
        slotService.reload();

        UpgradeConfigLoader.LoadResult result = configLoader.loadAll();
        availableUpgrades.addAll(result.upgrades());
        maxedOutCards.addAll(result.maxedOutCards());

        for (UpgradeData data : availableUpgrades) {
            if (data.id != null) {
                upgradeCache.put(data.id.toLowerCase(), data);
            }
            if (data.isSuper() && data.getReplacesId() != null && !data.getReplacesId().isBlank()) {
                superByReplacedNormal.put(data.getReplacesId().toLowerCase(), data);
            }
        }
    }

    public int getTriggerEvery() {
        return ruleService.getTriggerEvery();
    }

    public boolean isUpgradeSystemEnabled(Arena arena) {
        return ruleService.isUpgradeSystemEnabled(arena);
    }

    public boolean isStarterUpgradeEnabled(Arena arena) {
        return ruleService.isStarterUpgradeEnabled(arena);
    }

    public int getStarterUpgradeCount(Arena arena) {
        return ruleService.getStarterUpgradeCount(arena);
    }

    public boolean isStackWithInterval(Arena arena) {
        return ruleService.isStackWithInterval(arena);
    }

    public WaveDraftRule getWaveDraftRule(Arena arena, UpgradeDraftType draftType) {
        vn.meowchan12.mobarenav2.upgrade.model.WaveDraftRule r = ruleService.getWaveDraftRule(arena, draftType);
        return new WaveDraftRule(r.grantCount, r.normalChance, r.superChance,
                r.guaranteedSuperSlots, r.maxSuperSlots, r.pityThreshold);
    }

    public boolean isUpgradeWave(Arena arena, int wave) {
        return ruleService.isUpgradeWave(arena, wave);
    }

    public List<UpgradeData> getAvailableUpgrades() {
        return availableUpgrades;
    }

    public List<UpgradeData> getUpgradesByTier(UpgradeTier tier) {
        List<UpgradeData> list = new ArrayList<>();
        for (UpgradeData data : availableUpgrades) {
            if (data.getTier() == tier) {
                list.add(data);
            }
        }
        return list;
    }

    public UpgradeData getUpgradeData(String id) {
        if (id == null) return null;
        return upgradeCache.get(id.toLowerCase());
    }

    public UpgradeData findSuperReplacing(String normalUpgradeId) {
        if (normalUpgradeId == null) return null;
        return superByReplacedNormal.get(normalUpgradeId.toLowerCase());
    }

    public List<MaxedOutCard> getMaxedOutCards() {
        return Collections.unmodifiableList(maxedOutCards);
    }

    public int getMaxSlots(Player player, String className) {
        return getMaxSlots(player, className, null);
    }

    public int getMaxSlots(Player player, String className, Arena arena) {
        return slotService.getMaxSlots(player, className, arena);
    }

    public int getUsedSlots(ArenaPlayerProfile profile) {
        return slotService.getUsedSlots(profile, availableUpgrades);
    }

    public FileConfiguration getConfig() {
        if (plugin.getConfigManager() != null && plugin.getConfigManager().getSettings() != null) {
            return plugin.getConfigManager().getSettings();
        }
        return new YamlConfiguration();
    }

    public void saveClassSlotLimit(String className, int slots) {
        slotService.saveClassSlotLimit(className, slots);
    }

    public UpgradeRuleService getRuleService() {
        return ruleService;
    }

    public UpgradeSlotService getSlotService() {
        return slotService;
    }

    public static class WaveDraftRule extends vn.meowchan12.mobarenav2.upgrade.model.WaveDraftRule {
        public WaveDraftRule(int grantCount, double normalChance, double superChance,
                             int guaranteedSuperSlots, int maxSuperSlots, int pityThreshold) {
            super(grantCount, normalChance, superChance, guaranteedSuperSlots, maxSuperSlots, pityThreshold);
        }
    }

    public static class UpgradeData extends UpgradeDefinition {
    }
}
