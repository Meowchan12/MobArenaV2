package vn.meowchan12.mobarenav2.upgrade.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * [v8.4.10]: Displays the 10 ultra-rare Super Upgrades and their Normal evolutions.
 */
public final class SuperVaultGUI {

    private static final int[] SUPER_SLOTS = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

    private SuperVaultGUI() {}

    public static void open(Player player, MobArenav2 plugin, int page) {
        ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.SUPER_UPGRADES_VAULT, null, page);
        Inventory gui = Bukkit.createInventory(holder, 54, ColorUtils.colorize("&5&l⭐ SUPER UPGRADES VAULT"));
        holder.setInventory(gui);

        StandardDirectoryGUI.fillBorders(gui, Material.PURPLE_STAINED_GLASS_PANE);

        gui.setItem(0, StandardDirectoryGUI.makeItem(Material.BOOK, "&b&l⬅ Normal Upgrades Directory", List.of(
                "&7Return to the 40 Normal Upgrades directory."
        )));
        gui.setItem(4, StandardDirectoryGUI.makeItem(Material.NETHER_STAR, "&6&l✦ SUPER UPGRADES VAULT ✦", Arrays.asList(
                "&7&m----------------------------------",
                "&fUltra-rare evolved upgrades that immediately",
                "&freplace their paired Normal upgrade in-place,",
                "&fpurifying side effects & unlocking new powers!",
                "&7&m----------------------------------"
        )));
        gui.setItem(8, StandardDirectoryGUI.makeItem(Material.ENCHANTED_BOOK, "&#FFAA00&l⚡ Fusion Almanac ➔", List.of(
                "&7Browse all 26 Fusion upgrade recipes."
        )));

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        ArenaPlayerProfile profile = (arena != null) ? arena.getPlayerProfiles().get(player.getUniqueId()) : null;

        List<UpgradeData> supers = plugin.getUpgradeManager().getUpgradesByTier(UpgradeTier.SUPER);
        for (int i = 0; i < supers.size() && i < SUPER_SLOTS.length; i++) {
            UpgradeData data = supers.get(i);
            int ownedLvl = (profile != null) ? profile.getUpgradeLevel(data.id) : 0;

            ItemStack item = new ItemStack(data.material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(UpgradeLoreFormatter.formatDisplayName(data, Math.max(1, ownedLvl)));
                List<String> lore = new ArrayList<>(UpgradeLoreFormatter.formatLore(data, Math.max(1, ownedLvl)));
                lore.add("");
                if (data.getReplacesId() != null) {
                    UpgradeData base = plugin.getUpgradeManager().getUpgradeData(data.getReplacesId());
                    String baseName = (base != null) ? UpgradeLoreFormatter.formatDisplayName(base, 1) : data.getReplacesId();
                    lore.add(ColorUtils.colorize("&7Replaces: &e" + baseName));
                }
                if (profile != null) {
                    lore.add(ColorUtils.colorize(ownedLvl > 0 ? "&a★ EQUIPPED IN MATCH" : "&7Status: &eAvailable to draft"));
                }
                meta.setLore(lore);
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
                item.setItemMeta(meta);
            }
            gui.setItem(SUPER_SLOTS[i], item);
        }

        gui.setItem(49, StandardDirectoryGUI.makeItem(Material.BARRIER, "&c&lClose Vault", List.of()));
        player.openInventory(gui);
    }
}
