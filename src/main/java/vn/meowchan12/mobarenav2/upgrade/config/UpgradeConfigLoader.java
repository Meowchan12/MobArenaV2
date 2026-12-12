package vn.meowchan12.mobarenav2.upgrade.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.model.ClassRole;
import vn.meowchan12.mobarenav2.upgrade.model.FusionRecipeSpec;
import vn.meowchan12.mobarenav2.upgrade.model.MaxedOutCard;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeCategory;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * [v8.4.10]: Modular YAML loader for plugins/MobArenav2/upgrades/{normal,super,fusion}/.
 * Scans subdirectories recursively so configurers can organize or split YAML files freely.
 */
public class UpgradeConfigLoader {

    private static final List<String> DEFAULT_RESOURCES = Arrays.asList(
            "upgrades/maxed_out.yml",
            "upgrades/normal/vanguard.yml",
            "upgrades/normal/marksman.yml",
            "upgrades/normal/bulwark.yml",
            "upgrades/normal/alchemy_control.yml",
            "upgrades/normal/utility_support.yml",
            "upgrades/super/super_upgrades.yml",
            "upgrades/fusion/normal_fusions.yml",
            "upgrades/fusion/super_fusions.yml"
    );

    public static List<String> getDefaultResources() {
        return Collections.unmodifiableList(DEFAULT_RESOURCES);
    }

    public record LoadResult(
            List<UpgradeData> upgrades,
            List<MaxedOutCard> maxedOutCards
    ) {}

    private final MobArenav2 plugin;

    public UpgradeConfigLoader(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    public LoadResult loadAll() {
        File upgradesRoot = new File(plugin.getDataFolder(), "upgrades");
        ensureDirectoriesAndDefaults(upgradesRoot);

        List<UpgradeData> loaded = new ArrayList<>();
        loadTierFolder(new File(upgradesRoot, "normal"), UpgradeTier.NORMAL, loaded);
        loadTierFolder(new File(upgradesRoot, "super"), UpgradeTier.SUPER, loaded);
        loadTierFolder(new File(upgradesRoot, "fusion"), UpgradeTier.FUSION, loaded);

        List<MaxedOutCard> maxedCards = loadMaxedOutCards(new File(upgradesRoot, "maxed_out.yml"));
        plugin.getLogger().info("[MobArenav2] Loaded " + loaded.size() + " modular upgrades and "
                + maxedCards.size() + " overcap cards from upgrades/ directory.");
        return new LoadResult(loaded, maxedCards);
    }

    private void ensureDirectoriesAndDefaults(File upgradesRoot) {
        boolean firstSetup = !upgradesRoot.exists();
        if (firstSetup) {
            new File(upgradesRoot, "normal").mkdirs();
            new File(upgradesRoot, "super").mkdirs();
            new File(upgradesRoot, "fusion").mkdirs();

            for (String resPath : DEFAULT_RESOURCES) {
                try {
                    plugin.saveResource(resPath, false);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("[MobArenav2] Missing bundled resource: " + resPath);
                }
            }

            // Safely archive legacy v8.4.9 single-file upgrades.yml if present
            File legacyFile = new File(plugin.getDataFolder(), "upgrades.yml");
            if (legacyFile.exists()) {
                File backupFile = new File(plugin.getDataFolder(), "upgrades.legacy-backup.yml");
                if (!backupFile.exists()) {
                    try {
                        Files.move(legacyFile.toPath(), backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        plugin.getLogger().info("[MobArenav2] Migrated to v8.4.10 modular upgrades/ directory. Legacy upgrades.yml archived to upgrades.legacy-backup.yml.");
                    } catch (IOException ex) {
                        plugin.getLogger().warning("[MobArenav2] Could not archive legacy upgrades.yml: " + ex.getMessage());
                    }
                }
            }
        } else {
            new File(upgradesRoot, "normal").mkdirs();
            new File(upgradesRoot, "super").mkdirs();
            new File(upgradesRoot, "fusion").mkdirs();
            File maxedFile = new File(upgradesRoot, "maxed_out.yml");
            if (!maxedFile.exists()) {
                try {
                    plugin.saveResource("upgrades/maxed_out.yml", false);
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    private void loadTierFolder(File folder, UpgradeTier defaultTier, List<UpgradeData> out) {
        if (!folder.exists() || !folder.isDirectory()) return;
        List<File> ymlFiles = new ArrayList<>();
        collectYmlFiles(folder, ymlFiles);
        ymlFiles.sort(Comparator.comparing(File::getName));

        for (File file : ymlFiles) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection container = yaml.isConfigurationSection("upgrades")
                    ? yaml.getConfigurationSection("upgrades")
                    : yaml;
            if (container == null) continue;

            for (String id : container.getKeys(false)) {
                ConfigurationSection sec = container.getConfigurationSection(id);
                if (sec == null) continue;
                // Skip non-upgrade helper sections if user placed any
                if (!sec.contains("type") && !sec.contains("material") && !sec.contains("display-name")) {
                    continue;
                }
                if (!sec.getBoolean("enabled", true)) continue;

                UpgradeData data = parseUpgradeData(id, sec, defaultTier);
                out.add(data);
            }
        }
    }

    private void collectYmlFiles(File dir, List<File> out) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                collectYmlFiles(f, out);
            } else if (f.getName().toLowerCase().endsWith(".yml")) {
                out.add(f);
            }
        }
    }

    private UpgradeData parseUpgradeData(String id, ConfigurationSection sec, UpgradeTier defaultTier) {
        UpgradeData data = new UpgradeData();
        data.id = id;
        data.enabled = sec.getBoolean("enabled", true);
        data.tier = UpgradeTier.fromString(sec.getString("tier"), defaultTier);
        data.category = UpgradeCategory.fromString(sec.getString("category"));
        data.displayName = sec.getString("display-name", "&a" + id);

        Material mat = Material.matchMaterial(sec.getString("material", "BOOK"));
        data.material = (mat != null) ? mat : Material.BOOK;

        data.lore = new ArrayList<>(sec.getStringList("lore"));
        data.type = sec.getString("type", id).toUpperCase();
        data.maxLevel = Math.max(1, sec.getInt("max-level", 1));
        data.baseValue = sec.getDouble("base-value", sec.getDouble("value", 0.0));
        data.increment = sec.getDouble("increment", 0.0);
        data.eventsSection = sec.getConfigurationSection("events");
        data.effectType = sec.getString("effect", "SPEED");
        data.amplifier = sec.getInt("amplifier", 0);
        data.duration = sec.getInt("duration", 200);
        data.command = sec.getString("command", "");
        data.weight = Math.max(0, sec.getInt("weight", data.isFusion() ? 0 : 10));
        data.slot = sec.getInt("slot", -1);
        data.section = sec;

        data.replacesId = sec.getString("replaces", null);
        data.statsSection = sec.getConfigurationSection("stats");
        data.sideEffectSection = sec.getConfigurationSection("side-effect");

        ConfigurationSection roleSec = sec.getConfigurationSection("role-weights");
        if (roleSec != null) {
            for (String roleKey : roleSec.getKeys(false)) {
                ClassRole role = ClassRole.fromString(roleKey);
                data.roleWeights.put(role, roleSec.getDouble(roleKey, 1.0));
            }
        }

        ConfigurationSection fusionSec = sec.getConfigurationSection("fusion");
        if (fusionSec != null) {
            List<String> comps = fusionSec.getStringList("components");
            String c1 = comps.size() >= 1 ? comps.get(0) : fusionSec.getString("component-1");
            String c2 = comps.size() >= 2 ? comps.get(1) : fusionSec.getString("component-2");
            boolean reqMax = fusionSec.getBoolean("require-max-level", true);
            int freeSlots = Math.max(0, fusionSec.getInt("free-slots", 1));
            data.fusionSpec = new FusionRecipeSpec(c1, c2, reqMax, freeSlots);
        }

        return data;
    }

    private List<MaxedOutCard> loadMaxedOutCards(File file) {
        List<MaxedOutCard> cards = new ArrayList<>();
        if (!file.exists()) return cards;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yaml.isConfigurationSection("cards")
                ? yaml.getConfigurationSection("cards")
                : yaml;
        if (sec == null) return cards;

        for (String key : sec.getKeys(false)) {
            ConfigurationSection cardSec = sec.getConfigurationSection(key);
            if (cardSec == null || !cardSec.getBoolean("enabled", true)) continue;

            Material mat = Material.matchMaterial(cardSec.getString("material", "NETHER_STAR"));
            if (mat == null) mat = Material.NETHER_STAR;

            cards.add(new MaxedOutCard(
                    key,
                    cardSec.getString("display-name", "&e" + key),
                    mat,
                    cardSec.getString("action", "HEAL").toUpperCase(),
                    new ArrayList<>(cardSec.getStringList("lore")),
                    cardSec
            ));
        }
        return cards;
    }
}
