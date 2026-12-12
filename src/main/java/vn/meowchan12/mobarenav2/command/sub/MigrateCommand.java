package vn.meowchan12.mobarenav2.command.sub;

import org.bukkit.command.CommandSender;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.command.SubCommand;
import vn.meowchan12.mobarenav2.service.ConfigMigrationService;
import vn.meowchan12.mobarenav2.service.ConfigMigrationService.MigrationReport;
import vn.meowchan12.mobarenav2.service.ConfigMigrationService.MigrationResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * [v8.4.10]: Administrative migration utility (/ma migrate [check|confirm]) to safely upgrade
 * pre-v8.4.10 configurations to the modular upgrades/ layout and v8.4.10 settings schema.
 */
public class MigrateCommand implements SubCommand {

    @Override
    public String getName() {
        return "migrate";
    }

    @Override
    public List<String> getAliases() {
        return List.of("mirgate");
    }

    @Override
    public String getPermission() {
        return "mobarenav2.admin.migrate";
    }

    @Override
    public String getUsage() {
        return "/ma migrate [check|confirm]";
    }

    @Override
    public String getDescription() {
        return "Inspect and migrate legacy configs to the v8.4.10 modular structure";
    }

    @Override
    public boolean isPlayerOnly() {
        return false;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args, MobArenav2 plugin) {
        if (!hasPermission(sender, args[0])) {
            sender.sendMessage("§cYou do not have permission to use admin commands.");
            return true;
        }

        ConfigMigrationService service = new ConfigMigrationService(plugin);

        if (args.length < 2 || args[1].equalsIgnoreCase("check")) {
            printInspectionReport(sender, service.inspect());
            return true;
        }

        String mode = args[1].toLowerCase();
        if (mode.equals("confirm") || mode.equals("run")) {
            List<String> activeArenas = findRunningArenas(plugin);
            if (!activeArenas.isEmpty()) {
                sender.sendMessage("§c[MobArenav2] Cannot run migration while arena(s) are active: §e"
                        + String.join(", ", activeArenas));
                sender.sendMessage("§7Please stop active matches first using §e/ma forceend <arena>§7.");
                return true;
            }

            sender.sendMessage("§e[MobArenav2] Creating backup snapshot and migrating configurations to v8.4.10...");
            MigrationResult result = service.execute();
            if (!result.success()) {
                sender.sendMessage("§c[MobArenav2] Migration failed: " + result.errorMessage());
                return true;
            }

            sender.sendMessage("§a§l=== MobArenav2 v8.4.10 Migration Complete ===");
            sender.sendMessage("§7Backup Snapshot: §bplugins/MobArenav2/" + result.backupRelativePath() + "/");
            sender.sendMessage("§7Legacy upgrades.yml Archived: " + (result.archivedLegacyUpgrades() ? "§aYes" : "§7No (none present)"));
            sender.sendMessage("§7Missing Upgrade Files Extracted: §e" + result.extractedUpgradeFiles());
            sender.sendMessage("§7Settings Keys Migrated: §e" + result.migratedSettingsKeys());
            sender.sendMessage("§7Classes Tagged With Role: §e" + result.updatedClassesCount());
            sender.sendMessage("§7Message Keys Added: §e" + result.addedMessageKeys());
            sender.sendMessage("§7Arena Files Cleaned (Match History -> DB): §e" + result.cleanedArenasCount());
            sender.sendMessage("§aAll plugin managers have been reloaded automatically!");
            return true;
        }

        sender.sendMessage("§cUsage: §e" + getUsage());
        return true;
    }

    private void printInspectionReport(CommandSender sender, MigrationReport report) {
        sender.sendMessage("§6§l=== MobArenav2 v8.4.10 Migration Check ===");

        String legacyUpgStatus = report.legacyUpgradesFilePresent()
                ? "§eFound legacy upgrades.yml (will archive to upgrades.legacy-backup.yml)"
                : "§aClean (no legacy upgrades.yml)";
        sender.sendMessage("§7- Legacy Upgrades File: " + legacyUpgStatus);

        if (report.missingUpgradeFiles().isEmpty()) {
            sender.sendMessage("§7- Modular Upgrade Files: §aAll 9 default files present");
        } else {
            sender.sendMessage("§7- Modular Upgrade Files: §e" + report.missingUpgradeFiles().size()
                    + " missing §7(" + String.join(", ", report.missingUpgradeFiles()) + ")");
        }

        if (report.legacySettingsKeysCount() == 0) {
            sender.sendMessage("§7- settings.yml Schema: §aUp-to-date");
        } else {
            sender.sendMessage("§7- settings.yml Schema: §e" + report.legacySettingsKeysCount()
                    + " legacy/missing key(s) in §f" + String.join(", ", report.affectedSettingsArenas()));
        }

        if (report.classesMissingRole().isEmpty()) {
            sender.sendMessage("§7- classes.yml Roles: §aAll classes have an explicit role");
        } else {
            sender.sendMessage("§7- classes.yml Roles: §e" + report.classesMissingRole().size()
                    + " class(es) missing role §7(" + String.join(", ", report.classesMissingRole()) + ")");
        }

        if (report.missingMessageKeysCount() == 0) {
            sender.sendMessage("§7- messages.yml Keys: §aUp-to-date");
        } else {
            sender.sendMessage("§7- messages.yml Keys: §e" + report.missingMessageKeysCount() + " missing default key(s)");
        }

        if (report.arenasWithMatchBloat().isEmpty()) {
            sender.sendMessage("§7- Arena Match Bloat: §aClean");
        } else {
            sender.sendMessage("§7- Arena Match Bloat: §e" + report.arenasWithMatchBloat().size()
                    + " arena file(s) contain legacy match logs §7(" + String.join(", ", report.arenasWithMatchBloat()) + ")");
        }

        if (report.hasPendingWork()) {
            sender.sendMessage("§eRun §a/ma migrate confirm §eto create a backup snapshot and apply these migrations.");
        } else {
            sender.sendMessage("§aYour configuration is already aligned with MobArenav2 v8.4.10!");
        }
    }

    private List<String> findRunningArenas(MobArenav2 plugin) {
        List<String> running = new ArrayList<>();
        if (plugin.getArenaManager() == null) return running;
        for (Arena arena : plugin.getArenaManager().getAllArenas()) {
            if (arena != null && arena.isRunning()) {
                running.add(arena.getName());
            }
        }
        return running;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args, MobArenav2 plugin) {
        if (args.length == 2) {
            List<String> options = List.of("check", "confirm");
            return options.stream()
                    .filter(opt -> opt.startsWith(args[1].toLowerCase()))
                    .toList();
        }
        return Collections.emptyList();
    }
}
