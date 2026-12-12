package vn.meowchan12.mobarenav2.service;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeConfigLoader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * [v8.4.10]: Non-destructive inspection and migration service for servers upgrading
 * from v8.3.x–v8.4.9 to the v8.4.10 modular upgrade and configuration layout.
 */
public class ConfigMigrationService {

    private static final DateTimeFormatter BACKUP_TS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final String[] LEGACY_FLAT_UPGRADE_KEYS = {
            "enabled", "mode", "trigger-every-waves", "specific-waves",
            "stage-triggers", "default-max-slots", "class-slots", "stack-with-interval"
    };
    private static final String[] DRAFT_RATE_KEYS = {"normal", "swarm", "boss"};

    public record MigrationReport(
            boolean legacyUpgradesFilePresent,
            List<String> missingUpgradeFiles,
            int legacySettingsKeysCount,
            List<String> affectedSettingsArenas,
            List<String> classesMissingRole,
            int missingMessageKeysCount,
            List<String> arenasWithMatchBloat
    ) {
        public boolean hasPendingWork() {
            return totalPendingItems() > 0;
        }

        public int totalPendingItems() {
            return (legacyUpgradesFilePresent ? 1 : 0)
                    + missingUpgradeFiles.size()
                    + legacySettingsKeysCount
                    + classesMissingRole.size()
                    + missingMessageKeysCount
                    + arenasWithMatchBloat.size();
        }
    }

    public record MigrationResult(
            boolean success,
            String errorMessage,
            String backupRelativePath,
            boolean archivedLegacyUpgrades,
            int extractedUpgradeFiles,
            int migratedSettingsKeys,
            int updatedClassesCount,
            int addedMessageKeys,
            int cleanedArenasCount
    ) {
        public static MigrationResult failure(String error) {
            return new MigrationResult(false, error, null, false, 0, 0, 0, 0, 0);
        }
    }

    private final MobArenav2 plugin;

    public ConfigMigrationService(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    /**
     * Scans disk configs in read-only mode to detect any v8.3.x–v8.4.9 leftovers or missing v8.4.10 entries.
     */
    public MigrationReport inspect() {
        File dataFolder = plugin.getDataFolder();

        boolean legacyUpgradesPresent = new File(dataFolder, "upgrades.yml").exists();
        List<String> missingUpgradeFiles = new ArrayList<>();
        for (String resPath : UpgradeConfigLoader.getDefaultResources()) {
            if (!new File(dataFolder, resPath).exists()) {
                missingUpgradeFiles.add(resPath);
            }
        }

        SettingsScanResult settingsScan = scanSettings(new File(dataFolder, "settings.yml"));
        List<String> classesMissingRole = scanClassesMissingRole(new File(dataFolder, "classes.yml"));
        int missingMessages = countMissingMessageKeys(new File(dataFolder, "messages.yml"));
        List<String> bloatedArenas = scanArenasWithMatchBloat(new File(dataFolder, "arenas"));

        return new MigrationReport(
                legacyUpgradesPresent,
                List.copyOf(missingUpgradeFiles),
                settingsScan.pendingCount,
                List.copyOf(settingsScan.affectedScopes),
                List.copyOf(classesMissingRole),
                missingMessages,
                List.copyOf(bloatedArenas)
        );
    }

    /**
     * Creates a timestamped backup snapshot, migrates legacy keys/files non-destructively, and reloads managers.
     */
    public MigrationResult execute() {
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            return MigrationResult.failure("Could not create plugin data directory.");
        }

        String timestamp = LocalDateTime.now().format(BACKUP_TS_FORMAT);
        String backupRel = "backups/pre-v8.4.10-" + timestamp;
        File backupDir = new File(dataFolder, backupRel);

        try {
            createBackupSnapshot(dataFolder, backupDir);
        } catch (IOException ex) {
            return MigrationResult.failure("Backup snapshot failed; migration aborted: " + ex.getMessage());
        }

        UpgradeMigrationOutcome upgradeOutcome = migrateUpgrades(dataFolder, timestamp);
        int migratedSettings = migrateSettings(new File(dataFolder, "settings.yml"));
        int updatedClasses = migrateClasses(new File(dataFolder, "classes.yml"));
        int addedMessages = migrateMessages(new File(dataFolder, "messages.yml"));
        int cleanedArenas = migrateArenas(new File(dataFolder, "arenas"));

        reloadAllManagers();

        return new MigrationResult(
                true,
                null,
                backupRel,
                upgradeOutcome.archivedLegacy,
                upgradeOutcome.extractedFiles,
                migratedSettings,
                updatedClasses,
                addedMessages,
                cleanedArenas
        );
    }

    private void createBackupSnapshot(File dataFolder, File backupDir) throws IOException {
        Files.createDirectories(backupDir.toPath());
        String[] rootFiles = {"settings.yml", "classes.yml", "messages.yml", "upgrades.yml"};
        for (String name : rootFiles) {
            File src = new File(dataFolder, name);
            if (src.exists() && src.isFile()) {
                Files.copy(src.toPath(), new File(backupDir, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }

        String[] subDirs = {"upgrades", "arenas", "shops"};
        for (String dirName : subDirs) {
            File srcDir = new File(dataFolder, dirName);
            if (srcDir.exists() && srcDir.isDirectory()) {
                copyDirectory(srcDir.toPath(), new File(backupDir, dirName).toPath());
            }
        }
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        try (Stream<Path> walk = Files.walk(source)) {
            for (Path srcPath : (Iterable<Path>) walk::iterator) {
                Path relative = source.relativize(srcPath);
                Path destPath = target.resolve(relative);
                if (Files.isDirectory(srcPath)) {
                    Files.createDirectories(destPath);
                } else {
                    if (destPath.getParent() != null) {
                        Files.createDirectories(destPath.getParent());
                    }
                    Files.copy(srcPath, destPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private record UpgradeMigrationOutcome(boolean archivedLegacy, int extractedFiles) {}

    private UpgradeMigrationOutcome migrateUpgrades(File dataFolder, String timestamp) {
        File upgradesRoot = new File(dataFolder, "upgrades");
        new File(upgradesRoot, "normal").mkdirs();
        new File(upgradesRoot, "super").mkdirs();
        new File(upgradesRoot, "fusion").mkdirs();

        int extracted = 0;
        for (String resPath : UpgradeConfigLoader.getDefaultResources()) {
            File target = new File(dataFolder, resPath);
            if (!target.exists()) {
                try {
                    plugin.saveResource(resPath, false);
                    extracted++;
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().warning("[MobArenav2] Could not extract default resource: " + resPath);
                }
            }
        }

        boolean archived = false;
        File legacyUpgrades = new File(dataFolder, "upgrades.yml");
        if (legacyUpgrades.exists()) {
            File archiveTarget = new File(dataFolder, "upgrades.legacy-backup.yml");
            if (archiveTarget.exists()) {
                archiveTarget = new File(dataFolder, "upgrades.legacy-backup-" + timestamp + ".yml");
            }
            try {
                Files.move(legacyUpgrades.toPath(), archiveTarget.toPath(), StandardCopyOption.REPLACE_EXISTING);
                archived = true;
            } catch (IOException ex) {
                plugin.getLogger().warning("[MobArenav2] Failed to archive legacy upgrades.yml: " + ex.getMessage());
            }
        }

        return new UpgradeMigrationOutcome(archived, extracted);
    }

    private record SettingsScanResult(int pendingCount, List<String> affectedScopes) {}

    private SettingsScanResult scanSettings(File settingsFile) {
        if (!settingsFile.exists()) {
            return new SettingsScanResult(0, List.of());
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(settingsFile);
        int count = 0;
        Set<String> scopes = new LinkedHashSet<>();

        ConfigurationSection upgSec = yaml.getConfigurationSection("upgrade-system");
        if (upgSec != null) {
            for (String flatKey : LEGACY_FLAT_UPGRADE_KEYS) {
                if (upgSec.contains(flatKey)) {
                    count++;
                    scopes.add("upgrade-system (legacy flat)");
                }
            }

            ConfigurationSection defSec = upgSec.getConfigurationSection("default");
            if (defSec != null) {
                int delta = processUpgradeScope(defSec, false);
                if (delta > 0) {
                    count += delta;
                    scopes.add("default");
                }
            }

            ConfigurationSection arenasSec = upgSec.getConfigurationSection("arenas");
            if (arenasSec != null) {
                for (String arenaKey : arenasSec.getKeys(false)) {
                    ConfigurationSection arenaScope = arenasSec.getConfigurationSection(arenaKey);
                    if (arenaScope == null) continue;
                    int delta = processUpgradeScope(arenaScope, false);
                    if (delta > 0) {
                        count += delta;
                        scopes.add(arenaKey);
                    }
                }
            }
        }

        if (!yaml.contains("combat.overclock-max-cps")) {
            count++;
            scopes.add("combat");
        }

        return new SettingsScanResult(count, new ArrayList<>(scopes));
    }

    private int migrateSettings(File settingsFile) {
        if (!settingsFile.exists()) {
            return 0;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(settingsFile);
        int migrated = 0;

        ConfigurationSection upgSec = yaml.getConfigurationSection("upgrade-system");
        if (upgSec != null) {
            migrated += migrateLegacyFlatKeys(upgSec);

            ConfigurationSection defSec = upgSec.getConfigurationSection("default");
            if (defSec != null) {
                migrated += processUpgradeScope(defSec, true);
            }

            ConfigurationSection arenasSec = upgSec.getConfigurationSection("arenas");
            if (arenasSec != null) {
                for (String arenaKey : arenasSec.getKeys(false)) {
                    ConfigurationSection arenaScope = arenasSec.getConfigurationSection(arenaKey);
                    if (arenaScope != null) {
                        migrated += processUpgradeScope(arenaScope, true);
                    }
                }
            }
        }

        if (!yaml.contains("combat.overclock-max-cps")) {
            yaml.set("combat.overclock-max-cps", 20);
            migrated++;
        }

        if (migrated > 0) {
            try {
                yaml.save(settingsFile);
            } catch (IOException ex) {
                plugin.getLogger().warning("[MobArenav2] Failed to save migrated settings.yml: " + ex.getMessage());
            }
        }
        return migrated;
    }

    private int migrateLegacyFlatKeys(ConfigurationSection upgSec) {
        int count = 0;
        boolean hasAny = false;
        for (String key : LEGACY_FLAT_UPGRADE_KEYS) {
            if (upgSec.contains(key)) {
                hasAny = true;
                break;
            }
        }
        if (!hasAny) return 0;

        ConfigurationSection defaultSec = upgSec.getConfigurationSection("default");
        boolean populateDefault = (defaultSec == null);
        if (populateDefault) {
            defaultSec = upgSec.createSection("default");
        }

        for (String key : LEGACY_FLAT_UPGRADE_KEYS) {
            if (!upgSec.contains(key)) continue;
            if (populateDefault) {
                copyConfigValue(upgSec.get(key), defaultSec, key);
            }
            upgSec.set(key, null);
            count++;
        }
        return count;
    }

    private void copyConfigValue(Object value, ConfigurationSection target, String key) {
        if (value instanceof ConfigurationSection nested) {
            ConfigurationSection child = target.createSection(key);
            for (String subKey : nested.getKeys(false)) {
                copyConfigValue(nested.get(subKey), child, subKey);
            }
        } else if (value instanceof List<?> list) {
            target.set(key, new ArrayList<>(list));
        } else {
            target.set(key, value);
        }
    }

    private int processUpgradeScope(ConfigurationSection scope, boolean apply) {
        int changes = 0;

        ConfigurationSection starter = scope.getConfigurationSection("starter-upgrade");
        if (starter != null) {
            changes += processRateSection(starter, false, 0, apply);
        }

        ConfigurationSection draftRates = scope.getConfigurationSection("draft-rates");
        if (draftRates != null) {
            for (String rateKey : DRAFT_RATE_KEYS) {
                ConfigurationSection rateSec = draftRates.getConfigurationSection(rateKey);
                if (rateSec == null) continue;
                int defaultPity = "normal".equals(rateKey) ? 4 : 0;
                changes += processRateSection(rateSec, true, defaultPity, apply);
            }
        }
        return changes;
    }

    private int processRateSection(ConfigurationSection sec, boolean checkPity, int defaultPity, boolean apply) {
        int changes = 0;
        changes += renameLegacyKey(sec, "ultimate-chance", "super-chance", apply);
        changes += renameLegacyKey(sec, "max-ultimate-slots", "max-super-slots", apply);
        changes += renameLegacyKey(sec, "guaranteed-ultimate-slots", "guaranteed-super-slots", apply);

        if (checkPity && !sec.contains("pity-threshold")) {
            if (apply) {
                sec.set("pity-threshold", defaultPity);
            }
            changes++;
        }
        return changes;
    }

    private int renameLegacyKey(ConfigurationSection sec, String oldKey, String newKey, boolean apply) {
        if (!sec.contains(oldKey)) return 0;
        if (apply) {
            if (!sec.contains(newKey)) {
                sec.set(newKey, sec.get(oldKey));
            }
            sec.set(oldKey, null);
        }
        return 1;
    }

    private List<String> scanClassesMissingRole(File classesFile) {
        List<String> missing = new ArrayList<>();
        if (!classesFile.exists()) return missing;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(classesFile);
        ConfigurationSection classesSec = yaml.getConfigurationSection("classes");
        if (classesSec == null) return missing;

        for (String className : classesSec.getKeys(false)) {
            ConfigurationSection sec = classesSec.getConfigurationSection(className);
            if (sec != null && !sec.contains("role")) {
                missing.add(className);
            }
        }
        return missing;
    }

    private int migrateClasses(File classesFile) {
        if (!classesFile.exists()) return 0;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(classesFile);
        ConfigurationSection classesSec = yaml.getConfigurationSection("classes");
        if (classesSec == null) return 0;

        int updated = 0;
        for (String className : classesSec.getKeys(false)) {
            ConfigurationSection sec = classesSec.getConfigurationSection(className);
            if (sec != null && !sec.contains("role")) {
                String inferred = (plugin.getClassManager() != null)
                        ? plugin.getClassManager().getClassRole(className).name()
                        : "HYBRID";
                sec.set("role", inferred);
                updated++;
            }
        }

        if (updated > 0) {
            try {
                yaml.save(classesFile);
            } catch (IOException ex) {
                plugin.getLogger().warning("[MobArenav2] Failed to save migrated classes.yml: " + ex.getMessage());
            }
        }
        return updated;
    }

    private int countMissingMessageKeys(File messagesFile) {
        YamlConfiguration jarMessages = loadJarMessagesConfig();
        if (jarMessages == null) return 0;

        YamlConfiguration diskMessages = messagesFile.exists()
                ? YamlConfiguration.loadConfiguration(messagesFile)
                : new YamlConfiguration();

        int missing = 0;
        for (String key : jarMessages.getKeys(true)) {
            if (jarMessages.isConfigurationSection(key)) continue;
            if (!diskMessages.contains(key)) {
                missing++;
            }
        }
        return missing;
    }

    private int migrateMessages(File messagesFile) {
        YamlConfiguration jarMessages = loadJarMessagesConfig();
        if (jarMessages == null) return 0;

        if (!messagesFile.exists()) {
            try {
                plugin.saveResource("messages.yml", false);
            } catch (IllegalArgumentException ignored) {}
        }

        YamlConfiguration diskMessages = messagesFile.exists()
                ? YamlConfiguration.loadConfiguration(messagesFile)
                : new YamlConfiguration();

        int added = 0;
        for (String key : jarMessages.getKeys(true)) {
            if (jarMessages.isConfigurationSection(key)) continue;
            if (!diskMessages.contains(key)) {
                diskMessages.set(key, jarMessages.get(key));
                added++;
            }
        }

        if (added > 0) {
            try {
                diskMessages.save(messagesFile);
            } catch (IOException ex) {
                plugin.getLogger().warning("[MobArenav2] Failed to save migrated messages.yml: " + ex.getMessage());
            }
        }
        return added;
    }

    private YamlConfiguration loadJarMessagesConfig() {
        try (InputStream stream = plugin.getResource("messages.yml")) {
            if (stream == null) return null;
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            return null;
        }
    }

    private List<String> scanArenasWithMatchBloat(File arenasDir) {
        List<String> bloated = new ArrayList<>();
        File[] files = listArenaYamlFiles(arenasDir);
        if (files == null) return bloated;

        for (File f : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
            if (yaml.contains("last-match-summary") || yaml.contains("last-match")) {
                bloated.add(f.getName());
            }
        }
        return bloated;
    }

    private int migrateArenas(File arenasDir) {
        File[] files = listArenaYamlFiles(arenasDir);
        if (files == null) return 0;

        int cleaned = 0;
        for (File f : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
            boolean hasSummary = yaml.contains("last-match-summary");
            boolean hasLegacyMatch = yaml.contains("last-match");
            if (!hasSummary && !hasLegacyMatch) continue;

            String arenaName = yaml.getString("name", f.getName().replace(".yml", ""));
            ConfigurationSection summary = hasSummary
                    ? yaml.getConfigurationSection("last-match-summary")
                    : yaml.getConfigurationSection("last-match");

            if (summary != null && plugin.getDatabaseManager() != null) {
                plugin.getDatabaseManager().saveMatchHistoryAsync(arenaName, summary);
            }

            yaml.set("last-match-summary", null);
            yaml.set("last-match", null);
            try {
                yaml.save(f);
                cleaned++;
            } catch (IOException ex) {
                plugin.getLogger().warning("[MobArenav2] Failed to save cleaned arena file " + f.getName() + ": " + ex.getMessage());
            }
        }
        return cleaned;
    }

    private File[] listArenaYamlFiles(File arenasDir) {
        if (!arenasDir.exists() || !arenasDir.isDirectory()) return null;
        return arenasDir.listFiles((dir, name) ->
                name.toLowerCase().endsWith(".yml") && !name.equalsIgnoreCase("default.yml"));
    }

    private void reloadAllManagers() {
        if (plugin.getConfigManager() != null) plugin.getConfigManager().loadAllConfigs();
        if (plugin.getMessageManager() != null) plugin.getMessageManager().reload();
        if (plugin.getClassManager() != null) plugin.getClassManager().loadClasses();
        if (plugin.getSupplyManager() != null) plugin.getSupplyManager().loadConfig();
        if (plugin.getBossManager() != null) plugin.getBossManager().reloadConfigs();
        if (plugin.getArenaManager() != null) plugin.getArenaManager().reloadArenas();
        if (plugin.getUpgradeManager() != null) plugin.getUpgradeManager().loadConfig();
        if (plugin.getShopManager() != null) plugin.getShopManager().loadAllShops();
    }
}
