package vn.meowchan12.mobarenav2.command.sub;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.command.SubCommand;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * [v8.4.7 REWORK]: Clean, Categorized, Non-Cluttered /ma myupgrades Chat System.
 * - Categorized by Tier: Ultimate Fusions, Super Upgrades, Normal Upgrades.
 * - Strips duplicate tags and prefixes (no more '★ [SUPER] ★ SUPER:').
 * - Compact and non-wrapping status badges with full lore in Hover Tooltips.
 */
public class MyUpgradesCommand implements SubCommand {

    @Override
    public String getName() {
        return "myupgrades";
    }

    @Override
    public String getPermission() {
        return "mobarenav2.player.myupgrades";
    }

    @Override
    public String getUsage() {
        return "/ma myupgrades [player]";
    }

    @Override
    public String getDescription() {
        return "Inspect active match upgrades and live combat badges";
    }

    @Override
    public boolean isPlayerOnly() {
        return false;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args, MobArenav2 plugin) {
        Player player = (sender instanceof Player p) ? p : null;
        Player targetPlayer = player;

        if (args.length >= 2) {
            targetPlayer = Bukkit.getPlayer(args[1]);
            if (targetPlayer == null || !targetPlayer.isOnline()) {
                sender.sendMessage("§c[MobArenav2] Player '" + args[1] + "' not found or is offline!");
                return true;
            }
        } else if (player == null) {
            sender.sendMessage("§cConsole must specify a player: /ma myupgrades <player>");
            return true;
        }

        Arena arena = plugin.getArenaManager().getArenaByPlayer(targetPlayer);
        if (arena == null) {
            if (targetPlayer.equals(player)) {
                sender.sendMessage("§c[MobArenav2] You are not currently playing in an active arena match!");
            } else {
                sender.sendMessage("§c[MobArenav2] " + targetPlayer.getName() + " is not currently playing in an active arena match!");
            }
            return true;
        }
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(targetPlayer.getUniqueId());
        if (profile == null) {
            sender.sendMessage("§c[MobArenav2] No active profile found for this arena!");
            return true;
        }
        int maxSlots = plugin.getUpgradeManager().getMaxSlots(targetPlayer, profile.getSelectedClass(), arena);
        int usedSlots = plugin.getUpgradeManager().getUsedSlots(profile);
        Map<String, Integer> owned = profile.getOwnedUpgrades();

        String title = targetPlayer.equals(player) ? "YOUR" : (targetPlayer.getName().toUpperCase() + "'S");
        sender.sendMessage("§8§m--------------------------------------------------");
        sender.sendMessage("§6§l✦ " + title + " ACTIVE MATCH UPGRADES ✦");
        sender.sendMessage("§7Player: §f" + targetPlayer.getName() + " §8| §7Arena: §e" + arena.getName() + " §8| §7Class: §a" + (profile.getSelectedClass() != null ? profile.getSelectedClass() : "None") + " §8| §7Slots: §b" + usedSlots + "§7/§b" + maxSlots);
        sender.sendMessage("§8§m--------------------------------------------------");

        if (owned == null || owned.isEmpty()) {
            sender.sendMessage("§7  No upgrades selected yet.");
            sender.sendMessage("§8§m--------------------------------------------------");
            return true;
        }

        List<UpgradeDisplayItem> ultimates = new ArrayList<>();
        List<UpgradeDisplayItem> supers = new ArrayList<>();
        List<UpgradeDisplayItem> normals = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : owned.entrySet()) {
            String upgradeId = entry.getKey();
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(upgradeId);
            int level = entry.getValue();
            int maxLvl = (data != null) ? data.maxLevel : level;

            boolean isFusion = (data != null && data.isFusion());
            boolean isSuper = !isFusion && (data != null && data.isSuper());

            String dynamicBadge = "";
            String dynamicHoverExtra = "";
            if (profile.getHephaestusRepairs() > 0 && (upgradeId.contains("tinkerers") || upgradeId.contains("artificers"))) {
                dynamicBadge = " §8[§b" + profile.getHephaestusRepairs() + " Repairs§8]";
                dynamicHoverExtra = "\n§e⚒ Total Repairs Triggered: §b" + profile.getHephaestusRepairs() + " times";
            } else if (profile.getSoulHarvesterSouls() > 0 && (upgradeId.contains("scavengers") || upgradeId.contains("artificers"))) {
                dynamicBadge = " §8[§b" + profile.getSoulHarvesterSouls() + " Wisps§8]";
                dynamicHoverExtra = "\n§e✦ Supply Wisps Collected: §b" + profile.getSoulHarvesterSouls();
            } else if (profile.getMidasGoldEarned() > 0 && (upgradeId.contains("midas") || upgradeId.contains("golden_ledger") || upgradeId.contains("ricochet") || upgradeId.contains("trickshot") || upgradeId.contains("fortunes_coin"))) {
                dynamicBadge = " §8[§6+$" + (int) profile.getMidasGoldEarned() + "§8]";
                dynamicHoverExtra = "\n§e💰 Extra Gold Earned: §6+$" + (int) profile.getMidasGoldEarned();
            }

            UpgradeDisplayItem item = new UpgradeDisplayItem(upgradeId, data, level, maxLvl, dynamicBadge, dynamicHoverExtra);
            if (isFusion) {
                ultimates.add(item);
            } else if (isSuper) {
                supers.add(item);
            } else {
                normals.add(item);
            }
        }

        // Render Tier Sections
        if (!ultimates.isEmpty()) {
            sender.sendMessage("§6§l✦ FUSION UPGRADES (" + ultimates.size() + "):");
            for (UpgradeDisplayItem item : ultimates) {
                sendUpgradeLine(sender, player, item, "ultimate");
            }
        }

        if (!supers.isEmpty()) {
            sender.sendMessage("§d§l★ SUPER UPGRADES (" + supers.size() + "):");
            for (UpgradeDisplayItem item : supers) {
                sendUpgradeLine(sender, player, item, "super");
            }
        }

        if (!normals.isEmpty()) {
            sender.sendMessage("§a§l✔ NORMAL UPGRADES (" + normals.size() + "):");
            for (UpgradeDisplayItem item : normals) {
                sendUpgradeLine(sender, player, item, "normal");
            }
        }

        sender.sendMessage("§8§m--------------------------------------------------");
        sender.sendMessage("§7💡 §oHover over any upgrade name to view stats & lore.");
        return true;
    }

    private void sendUpgradeLine(CommandSender sender, Player player, UpgradeDisplayItem item, String tier) {
        String cleanName;
        if (item.data != null && item.data.displayName != null) {
            cleanName = item.data.displayName
                    .replace("%current_level%", String.valueOf(item.level))
                    .replace("%max_level%", String.valueOf(item.maxLevel))
                    .replaceAll("(?i)\\s*(&#[a-fA-F0-9]{6}|[&§][0-9a-fk-orA-FK-OR])?\\s*\\[Lv[^\\]]*\\]", "")
                    .replaceAll("(?i)[✦★✔]", "")
                    .replaceAll("(?i)\\[FUSION\\]|\\[ULTIMATE\\]|\\[SUPER\\]|SUPER:|ULTIMATE:|FUSION:", "")
                    .trim();
        } else {
            cleanName = item.id;
        }

        String bullet;
        String levelText;

        if ("ultimate".equals(tier)) {
            bullet = "  §6✦ §6§l[FUSION] ";
            levelText = "§6(MAX)";
        } else if ("super".equals(tier)) {
            bullet = "  §d★ §d§l[SUPER] ";
            levelText = (item.level >= item.maxLevel) ? "§bLv." + item.level + " §6(MAX)" : "§bLv." + item.level + "§7/§b" + item.maxLevel;
        } else {
            bullet = "  §a✔ ";
            levelText = (item.level >= item.maxLevel) ? "§eLv." + item.level + " §6(MAX)" : "§eLv." + item.level + "§7/§e" + item.maxLevel;
        }

        String fullLine = bullet + ColorUtils.colorize(cleanName) + " §7- " + levelText + item.dynamicBadge;
        BaseComponent[] components = TextComponent.fromLegacyText(fullLine);

        if (item.data != null && item.data.lore != null && !item.data.lore.isEmpty()) {
            List<String> coloredLore = new ArrayList<>(item.data.getFormattedLore(item.level));
            if (!item.dynamicHoverExtra.isEmpty()) {
                coloredLore.add(ColorUtils.colorize(item.dynamicHoverExtra));
            }
            HoverEvent hover = new HoverEvent(
                    HoverEvent.Action.SHOW_TEXT,
                    new ComponentBuilder(String.join("\n", coloredLore)).create()
            );
            for (BaseComponent comp : components) {
                comp.setHoverEvent(hover);
            }
        }

        if (player != null) {
            player.spigot().sendMessage(components);
        } else {
            sender.sendMessage(fullLine);
        }
    }

    private static class UpgradeDisplayItem {
        final String id;
        final UpgradeData data;
        final int level;
        final int maxLevel;
        final String dynamicBadge;
        final String dynamicHoverExtra;

        UpgradeDisplayItem(String id, UpgradeData data, int level, int maxLevel, String dynamicBadge, String dynamicHoverExtra) {
            this.id = id;
            this.data = data;
            this.level = level;
            this.maxLevel = maxLevel;
            this.dynamicBadge = dynamicBadge;
            this.dynamicHoverExtra = dynamicHoverExtra;
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args, MobArenav2 plugin) {
        if (args.length == 2) {
            List<String> list = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    list.add(p.getName());
                }
            }
            return list;
        }
        return Collections.emptyList();
    }
}
