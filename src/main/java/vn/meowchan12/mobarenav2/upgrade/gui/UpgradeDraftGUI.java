package vn.meowchan12.mobarenav2.upgrade.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeDraftType;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.model.MaxedOutCard;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * [v8.4.10]: Lean Draft Menu UI delegating pool sampling & application to UpgradeRollEngine.
 */
public final class UpgradeDraftGUI {

    private static final int[] CHOICE_SLOTS = {11, 13, 15};

    private UpgradeDraftGUI() {}

    public static void open(Player player, MobArenav2 plugin) {
        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null) return;

        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;

        profile.clearPinnedUpgrade();

        UpgradeDraftType draftType = profile.peekPendingDraftType();
        int remainingChoices = Math.max(1, profile.getPendingUpgradeChoices());
        String waveStr = String.valueOf(arena.getCurrentWave());
        String leftStr = String.valueOf(remainingChoices);

        FileConfiguration settings = (plugin.getConfigManager() != null) ? plugin.getConfigManager().getSettings() : null;
        String rawTitle = switch (draftType) {
            case BOSS -> (settings != null)
                    ? settings.getString("gui.upgrade.boss-title", "&#FFAA00&l✦ BOSS VICTORY UPGRADE ✦ &8(%left% Left)")
                    : "&#FFAA00&l✦ BOSS VICTORY UPGRADE ✦ &8(%left% Left)";
            case SWARM -> (settings != null)
                    ? settings.getString("gui.upgrade.swarm-title", "&#FF55FF&l✦ SWARM VICTORY UPGRADE ✦ &8(%left% Left)")
                    : "&#FF55FF&l✦ SWARM VICTORY UPGRADE ✦ &8(%left% Left)";
            case STARTER -> (settings != null)
                    ? settings.getString("gui.upgrade.starter-title", "&#00FFFF&l✦ STARTER UPGRADE ✦ &8(%left% Left)")
                    : "&#00FFFF&l✦ STARTER UPGRADE ✦ &8(%left% Left)";
            default -> (settings != null)
                    ? settings.getString("gui.upgrade.title", "Choose Upgrade (Wave %wave%)")
                    : "Choose Upgrade (Wave %wave%)";
        };
        String title = ColorUtils.colorize(rawTitle.replace("%wave%", waveStr).replace("%left%", leftStr));

        ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.UPGRADE_SELECTION);
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inv);
        populateUpgradeChoices(inv, player, arena, profile, plugin);

        if (plugin.getUpgradeRerollService() != null && plugin.getUpgradeRerollService().isEnabled()) {
            int rSlot = plugin.getUpgradeRerollService().getRerollSlot();
            if (rSlot >= 0 && rSlot < 27) {
                inv.setItem(rSlot, plugin.getUpgradeRerollService().buildRerollButton(player, arena, profile));
            }
        }

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0f, 1.2f);
    }

    public static void populateUpgradeChoices(Inventory inv, Player player, Arena arena, ArenaPlayerProfile profile, MobArenav2 plugin) {
        List<UpgradeData> pool = plugin.getUpgradeRollEngine().buildEligiblePool(player, arena, profile, false);

        if (pool.isEmpty()) {
            populateMaxedOutCards(inv, profile, plugin);
            return;
        }

        int pinnedSlot = (profile != null) ? profile.getPinnedUpgradeSlot() : -1;
        ItemStack pinnedItem = (pinnedSlot != -1) ? inv.getItem(pinnedSlot) : null;
        String pinnedId = null;

        if (pinnedItem != null && pinnedItem.hasItemMeta()) {
            NamespacedKey upKey = new NamespacedKey(plugin, "upgrade_id");
            pinnedId = pinnedItem.getItemMeta().getPersistentDataContainer().get(upKey, PersistentDataType.STRING);
            if (pinnedId != null && !pinnedId.startsWith("MAXED_OUT_")) {
                final String finalPinnedId = pinnedId;
                pool.removeIf(u -> u.id.equalsIgnoreCase(finalPinnedId));
            } else {
                pinnedId = null;
                if (profile != null) profile.clearPinnedUpgrade();
                pinnedSlot = -1;
            }
        } else {
            if (profile != null) profile.clearPinnedUpgrade();
            pinnedSlot = -1;
        }

        List<Integer> slotsToFill = new ArrayList<>();
        for (int s : CHOICE_SLOTS) {
            if (s != pinnedSlot) {
                inv.setItem(s, null);
                slotsToFill.add(s);
            }
        }

        boolean pinnedIsSuper = false;
        if (pinnedId != null) {
            UpgradeData pinnedData = plugin.getUpgradeManager().getUpgradeData(pinnedId);
            pinnedIsSuper = pinnedData != null && pinnedData.isSuper();
        }

        List<UpgradeData> rolled = plugin.getUpgradeRollEngine().rollChoices(
                player, arena, profile, pool, slotsToFill.size(), pinnedIsSuper, false);

        NamespacedKey key = new NamespacedKey(plugin, "upgrade_id");
        for (int i = 0; i < rolled.size(); i++) {
            UpgradeData data = rolled.get(i);
            int slot = slotsToFill.get(i);
            inv.setItem(slot, buildDraftCard(data, profile, key));
        }
    }

    private static ItemStack buildDraftCard(UpgradeData data, ArenaPlayerProfile profile, NamespacedKey key) {
        ItemStack item = new ItemStack(data.material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        int ownedLvl = (profile != null) ? profile.getUpgradeLevel(data.id) : 0;
        int nextLvl = Math.min(data.maxLevel, ownedLvl + 1);

        meta.setDisplayName(UpgradeLoreFormatter.formatDisplayName(data, nextLvl));
        List<String> lore = new ArrayList<>(UpgradeLoreFormatter.formatLore(data, nextLvl));
        lore.add("");

        boolean willReplaceNormal = data.isSuper()
                && data.getReplacesId() != null
                && profile != null
                && profile.getUpgradeLevel(data.getReplacesId()) > 0;

        if (willReplaceNormal) {
            lore.add(ColorUtils.colorize("&#FFAA00&l⚡ EVOLUTION: &aReplaces your Normal card in-place (0 extra slots)!"));
        } else if (ownedLvl > 0) {
            lore.add(ColorUtils.colorize("&a✔ Owned Rank: Lv." + ownedLvl + " ➔ Lv." + nextLvl));
        } else {
            lore.add(ColorUtils.colorize("&e✦ New Upgrade: Claim Level 1"));
        }

        lore.add(ColorUtils.colorize("&a➡ Left-Click to Select"));
        lore.add(ColorUtils.colorize("&6📌 Right-Click to Pin/Lock (Preserve on Reroll)"));
        lore.add(ColorUtils.colorize("&c✖ Shift-Right-Click to Banish"));

        meta.setLore(lore);
        if (data.isSuper()) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, data.id);
        item.setItemMeta(meta);
        return item;
    }

    private static void populateMaxedOutCards(Inventory inv, ArenaPlayerProfile profile, MobArenav2 plugin) {
        NamespacedKey key = new NamespacedKey(plugin, "upgrade_id");
        List<MaxedOutCard> cards = new ArrayList<>(plugin.getUpgradeManager().getMaxedOutCards());
        Collections.shuffle(cards);

        for (int i = 0; i < Math.min(cards.size(), CHOICE_SLOTS.length); i++) {
            MaxedOutCard card = cards.get(i);
            ItemStack item = new ItemStack(card.material());
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ColorUtils.colorize(card.displayName()));
                List<String> lore = new ArrayList<>();
                for (String line : card.lore()) {
                    lore.add(ColorUtils.colorize(line));
                }
                if ("OVERPOWER".equals(card.actionType()) && profile != null) {
                    lore.add(ColorUtils.colorize("&7Current Bonus: &c+" + UpgradeLoreFormatter.formatNumber(profile.getOvercapDamageBonusPercent()) + "%"));
                } else if ("TRUE_STRIKE".equals(card.actionType()) && profile != null) {
                    lore.add(ColorUtils.colorize("&7Current Bonus: &d+" + UpgradeLoreFormatter.formatNumber(profile.getOvercapFlatTrueDmg()) + " True DMG"));
                }
                meta.setLore(lore);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, card.id());
                item.setItemMeta(meta);
            }
            inv.setItem(CHOICE_SLOTS[i], item);
        }
    }

    public static void handleCardPinToggle(Player player, Arena arena, ArenaPlayerProfile profile, Inventory inv, int slot, MobArenav2 plugin) {
        ItemStack item = inv.getItem(slot);
        if (item == null || !item.hasItemMeta()) return;

        NamespacedKey upKey = new NamespacedKey(plugin, "upgrade_id");
        String upId = item.getItemMeta().getPersistentDataContainer().get(upKey, PersistentDataType.STRING);
        if (upId == null || upId.startsWith("MAXED_OUT_")) return;

        boolean hasPermit = false;
        if (plugin.getShopManager() != null) {
            var sData = plugin.getShopManager().getPlayerData(player.getUniqueId());
            if (sData != null && sData.hasPinPermit()) hasPermit = true;
        }
        if (!hasPermit) {
            player.sendMessage("§c[MobArenav2] You must purchase the §6Upgrade Pin License §cin §e/ma shop §cto pin cards!");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        int currentlyPinned = profile.getPinnedUpgradeSlot();
        if (currentlyPinned == slot) {
            profile.clearPinnedUpgrade();
            removePinDisplay(item, plugin);
            player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 1.0f, 0.8f);
            player.sendMessage("§e[MobArenav2] Unpinned upgrade. All cards will reroll normally.");
        } else {
            if (currentlyPinned != -1) {
                ItemStack oldItem = inv.getItem(currentlyPinned);
                if (oldItem != null) removePinDisplay(oldItem, plugin);
            }
            if (profile.getRemainingPins() <= 0) {
                player.sendMessage("§c[MobArenav2] You have used all 10 Pin uses for this match!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
            profile.usePin();
            profile.setPinnedUpgradeSlot(slot);
            applyPinDisplay(item, plugin);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.8f);
            player.sendMessage("§a§l[PINNED] §eCard locked! (" + profile.getRemainingPins() + "/10 remaining)");
        }

        if (plugin.getUpgradeRerollService() != null && plugin.getUpgradeRerollService().isEnabled()) {
            int rSlot = plugin.getUpgradeRerollService().getRerollSlot();
            if (rSlot >= 0 && rSlot < inv.getSize()) {
                inv.setItem(rSlot, plugin.getUpgradeRerollService().buildRerollButton(player, arena, profile));
            }
        }
    }

    public static void handleCardBanish(Player player, Arena arena, ArenaPlayerProfile profile, Inventory inv, int slot, String upgradeId, MobArenav2 plugin) {
        if (upgradeId == null || upgradeId.startsWith("MAXED_OUT_")) return;
        if (profile == null || !profile.banishUpgrade(upgradeId)) {
            player.sendMessage("§c[MobArenav2] You have used all 10 Banishes for this match!");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }
        if (profile.getPinnedUpgradeSlot() == slot) {
            profile.clearPinnedUpgrade();
        }
        player.playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.6f);
        player.sendMessage("§c§l[BANISHED] §7Upgrade §e" + upgradeId + " §7banished for this match! (" + profile.getRemainingBanishes() + "/10 left)");
        populateUpgradeChoices(inv, player, arena, profile, plugin);
    }

    public static void applyPinDisplay(ItemStack item, MobArenav2 plugin) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        String currentName = meta.getDisplayName();
        if (!currentName.contains("PINNED")) {
            meta.setDisplayName(currentName + ColorUtils.colorize(" &#FFD700&l[📌 PINNED]"));
        }
        List<String> lore = meta.getLore();
        if (lore == null) lore = new ArrayList<>();
        lore.add(0, ColorUtils.colorize("&#FFD700&l★ PINNED: &ePreserved upon reroll!"));
        meta.setLore(lore);
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
    }

    public static void removePinDisplay(ItemStack item, MobArenav2 plugin) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        String currentName = meta.getDisplayName();
        if (currentName.contains("[📌 PINNED]")) {
            meta.setDisplayName(currentName.replace(ColorUtils.colorize(" &#FFD700&l[📌 PINNED]"), "").replace(" [📌 PINNED]", ""));
        }
        List<String> lore = meta.getLore();
        if (lore != null) {
            lore.removeIf(l -> l.contains("★ PINNED:"));
            meta.setLore(lore);
        }
        NamespacedKey upKey = new NamespacedKey(plugin, "upgrade_id");
        String upId = meta.getPersistentDataContainer().get(upKey, PersistentDataType.STRING);
        UpgradeData data = (upId != null) ? plugin.getUpgradeManager().getUpgradeData(upId) : null;
        if (data == null || !data.isSuper()) {
            meta.removeEnchant(Enchantment.UNBREAKING);
        }
        item.setItemMeta(meta);
    }
}
