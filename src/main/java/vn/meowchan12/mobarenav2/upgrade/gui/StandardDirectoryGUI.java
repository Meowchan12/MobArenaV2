package vn.meowchan12.mobarenav2.upgrade.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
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
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeCategory;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * [v8.4.10]: Paginated directory browsing all Normal upgrades filtered by explicit UpgradeCategory.
 */
public final class StandardDirectoryGUI {

    private static final int[] GRID_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private StandardDirectoryGUI() {}

    public static void open(Player player, MobArenav2 plugin, int page, String categoryFilter) {
        String currentFilter = (categoryFilter == null || categoryFilter.isBlank()) ? "ALL" : categoryFilter.toUpperCase();

        List<UpgradeData> filtered = new ArrayList<>();
        for (UpgradeData u : plugin.getUpgradeManager().getUpgradesByTier(UpgradeTier.NORMAL)) {
            if (!u.enabled) continue;
            if ("ALL".equals(currentFilter) || u.getCategory().name().equals(currentFilter)) {
                filtered.add(u);
            }
        }

        int itemsPerPage = GRID_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil((double) filtered.size() / itemsPerPage));
        page = Math.max(1, Math.min(totalPages, page));

        String title = ColorUtils.colorize("&0&l📜 NORMAL UPGRADES &8(Page " + page + "/" + totalPages + ")");
        ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.STANDARD_UPGRADES, currentFilter, page);
        Inventory gui = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(gui);

        fillBorders(gui, Material.GRAY_STAINED_GLASS_PANE);

        // Slot 0: Current tab indicator
        gui.setItem(0, makeItem(Material.BOOK, "&a&l✔ NORMAL UPGRADES DIRECTORY", Arrays.asList(
                "&7Browse all 40 balanced Normal upgrades.",
                "&7Click the filter or navigation tabs to explore."
        )));

        // Slot 4: Explicit Category filter
        String catDesc = "ALL".equals(currentFilter) ? "All Categories" : UpgradeCategory.fromString(currentFilter).getDisplayName();
        gui.setItem(4, makeItem(Material.HOPPER, "&e&lCATEGORY: &b&l" + currentFilter, Arrays.asList(
                "&7&m----------------------------",
                "&fActive Filter: &a" + catDesc,
                "&7Showing &e" + filtered.size() + " &7upgrades.",
                "&7&m----------------------------",
                "&e▶ Click to cycle: &fALL ➔ VANGUARD ➔ MARKSMAN ➔ BULWARK ➔ ALCHEMY ➔ UTILITY"
        )));

        // Slot 7: Fusion Almanac
        gui.setItem(7, makeItem(Material.NETHER_STAR, "&#FFAA00&l⚡ Fusion Almanac ➔", Arrays.asList(
                "&7Browse all 26 Fusion upgrade recipes",
                "&7(20 Normal+Normal & 6 Super+Normal)."
        )));

        // Slot 8: Super Vault
        gui.setItem(8, makeItem(Material.AMETHYST_SHARD, "&d&lSuper Upgrades Vault ➔", Arrays.asList(
                "&7Inspect all 10 ultra-rare Super upgrades",
                "&7and see which Normal cards they evolve."
        )));

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        ArenaPlayerProfile profile = (arena != null) ? arena.getPlayerProfiles().get(player.getUniqueId()) : null;

        int startIdx = (page - 1) * itemsPerPage;
        for (int i = 0; i < itemsPerPage && (startIdx + i) < filtered.size(); i++) {
            UpgradeData data = filtered.get(startIdx + i);
            int ownedLvl = (profile != null) ? profile.getUpgradeLevel(data.id) : 0;
            int displayLvl = Math.max(1, ownedLvl);

            ItemStack item = new ItemStack(data.material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(UpgradeLoreFormatter.formatDisplayName(data, displayLvl));
                List<String> lore = new ArrayList<>(UpgradeLoreFormatter.formatLore(data, displayLvl));
                lore.add("");
                lore.add(ColorUtils.colorize("&8Category: &7" + data.getCategory().getDisplayName() + " &8| Weight: &e" + data.weight));
                if (profile != null) {
                    if (ownedLvl >= data.maxLevel) {
                        lore.add(ColorUtils.colorize("&a★ MAXED OUT (Lv." + ownedLvl + "/" + data.maxLevel + ")"));
                    } else if (ownedLvl > 0) {
                        lore.add(ColorUtils.colorize("&e✔ Owned: Lv." + ownedLvl + "/" + data.maxLevel));
                    } else {
                        lore.add(ColorUtils.colorize("&7Status: Not acquired yet"));
                    }
                }
                meta.setLore(lore);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                item.setItemMeta(meta);
            }
            gui.setItem(GRID_SLOTS[i], item);
        }

        if (page > 1) {
            gui.setItem(45, makeItem(Material.ARROW, "&e◀ Previous Page &7(" + (page - 1) + ")", List.of()));
        }
        gui.setItem(49, makeItem(Material.BARRIER, "&c&lClose Menu", List.of()));
        if (page < totalPages) {
            gui.setItem(53, makeItem(Material.ARROW, "&eNext Page ▶ &7(" + (page + 1) + ")", List.of()));
        }

        player.openInventory(gui);
    }

    static void fillBorders(Inventory gui, Material mat) {
        ItemStack border = makeItem(mat, " ", List.of());
        for (int i = 0; i < gui.getSize(); i++) {
            if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) {
                gui.setItem(i, border);
            }
        }
    }

    static ItemStack makeItem(Material mat, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.colorize(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<String> colored = new ArrayList<>(loreLines.size());
                for (String l : loreLines) colored.add(ColorUtils.colorize(l));
                meta.setLore(colored);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }
}
