package vn.meowchan12.mobarenav2.upgrade.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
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
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * [v8.4.10]: Interactive Fusion Draft menu allowing players to combine eligible Max-Level upgrades.
 */
public final class FusionDraftMenu {

    private FusionDraftMenu() {}

    public static void open(Player player, MobArenav2 plugin) {
        if (player == null || plugin == null) return;

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null) {
            player.sendMessage(ColorUtils.colorize("&c[MobArenav2] You must be in an active arena to perform a Fusion!"));
            return;
        }
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;

        List<UpgradeData> eligible = plugin.getFusionManager().getFusionService().getEligibleFusions(profile);
        if (eligible.isEmpty()) {
            player.sendMessage(ColorUtils.colorize("&c[MobArenav2] You do not have any eligible Max-Level pairs ready to fuse yet!"));
            player.sendMessage(ColorUtils.colorize("&7Type &e/ma upgrades preview &7to browse all Fusion recipes."));
            return;
        }

        ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.FUSION_DRAFT);
        Inventory inv = Bukkit.createInventory(holder, 27, ColorUtils.colorize("&#FFAA00&l⚡ FUSION DRAFT MENU ⚡"));
        holder.setInventory(inv);

        ItemStack border = StandardDirectoryGUI.makeItem(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 27; i++) inv.setItem(i, border);

        inv.setItem(4, StandardDirectoryGUI.makeItem(Material.NETHER_STAR, "&#FFAA00&l⚡ FUSION SLOT COMPRESSION ⚡", Arrays.asList(
                "&7&m----------------------------------------",
                "&fMerging two &eMax-Level &fupgrades creates a",
                "&6[Fusion] &fcard and purifies their penalties.",
                "&b✔ Combining 2 cards frees +1 Upgrade Slot!",
                "&7&m----------------------------------------"
        )));

        int[] slots = {11, 13, 15, 12, 14};
        NamespacedKey fusionKey = new NamespacedKey(plugin, "fusion_recipe_id");

        for (int i = 0; i < Math.min(eligible.size(), slots.length); i++) {
            UpgradeData fusion = eligible.get(i);
            ItemStack item = new ItemStack(fusion.material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(UpgradeLoreFormatter.formatDisplayName(fusion, 1));
                List<String> lore = new ArrayList<>(UpgradeLoreFormatter.formatLore(fusion, 1));
                lore.add("");
                lore.add(ColorUtils.colorize("&a&l▶ CLICK TO FUSE NOW!"));
                meta.setLore(lore);
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
                meta.getPersistentDataContainer().set(fusionKey, PersistentDataType.STRING, fusion.id);
                item.setItemMeta(meta);
            }
            inv.setItem(slots[i], item);
        }

        inv.setItem(22, StandardDirectoryGUI.makeItem(Material.CLOCK, "&e&lSave For Later (Close)", Arrays.asList(
                "&7Close without sacrificing your eligibility.",
                "&7Type &e/ma fuse &7whenever you are ready!"
        )));

        player.openInventory(inv);
    }
}
