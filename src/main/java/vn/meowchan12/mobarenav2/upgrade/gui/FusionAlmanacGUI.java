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
import vn.meowchan12.mobarenav2.upgrade.model.FusionRecipeSpec;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * [v8.4.10]: Paginated Fusion Almanac displaying all 26 YAML-configured Fusion recipes
 * with filter modes (ALL / NORMAL / SUPER).
 */
public final class FusionAlmanacGUI {

    private static final int[] GRID_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private FusionAlmanacGUI() {}

    public static void open(Player player, MobArenav2 plugin) {
        open(player, plugin, 1, "ALL");
    }

    public static void open(Player player, MobArenav2 plugin, int page, String filter) {
        String currentFilter = (filter == null || filter.isBlank()) ? "ALL" : filter.toUpperCase();

        List<UpgradeData> fusions = new ArrayList<>();
        for (UpgradeData data : plugin.getUpgradeManager().getUpgradesByTier(UpgradeTier.FUSION)) {
            if (!data.enabled || data.getFusionSpec() == null) continue;
            boolean usesSuper = isSuperComponent(plugin, data.getFusionSpec().component1())
                    || isSuperComponent(plugin, data.getFusionSpec().component2());

            if ("ALL".equals(currentFilter)
                    || ("NORMAL".equals(currentFilter) && !usesSuper)
                    || ("SUPER".equals(currentFilter) && usesSuper)) {
                fusions.add(data);
            }
        }

        int itemsPerPage = GRID_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil((double) fusions.size() / itemsPerPage));
        page = Math.max(1, Math.min(totalPages, page));

        String title = ColorUtils.colorize("&#FFAA00&l⚡ FUSION ALMANAC &8(Page " + page + "/" + totalPages + ")");
        ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.ULTIMATE_PREVIEW, currentFilter, page);
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        StandardDirectoryGUI.fillBorders(inv, Material.BLACK_STAINED_GLASS_PANE);

        inv.setItem(0, StandardDirectoryGUI.makeItem(Material.BOOK, "&b&l⬅ Normal Upgrades", List.of(
                "&7Return to the Normal Upgrades directory."
        )));
        inv.setItem(4, StandardDirectoryGUI.makeItem(Material.HOPPER, "&#FFAA00&lFILTER: &b&l" + currentFilter, Arrays.asList(
                "&7&m----------------------------------------",
                "&fCombine two &eMax-Level &fupgrades via &e/ma fuse&f!",
                "&fFilter: &a" + switch (currentFilter) {
                    case "NORMAL" -> "Normal + Normal (20 Recipes)";
                    case "SUPER" -> "Super + Normal (6 Prestige Recipes)";
                    default -> "All Fusion Recipes (" + fusions.size() + ")";
                },
                "&b✔ Every Fusion frees +1 Upgrade Slot!",
                "&7&m----------------------------------------",
                "&e▶ Click to cycle: &fALL ➔ NORMAL ➔ SUPER"
        )));
        inv.setItem(8, StandardDirectoryGUI.makeItem(Material.AMETHYST_SHARD, "&d&lSuper Vault ➔", List.of(
                "&7Switch to the Super Upgrades Vault."
        )));

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        ArenaPlayerProfile profile = (arena != null) ? arena.getPlayerProfiles().get(player.getUniqueId()) : null;

        int start = (page - 1) * itemsPerPage;
        for (int i = 0; i < itemsPerPage && (start + i) < fusions.size(); i++) {
            UpgradeData fusion = fusions.get(start + i);
            FusionRecipeSpec spec = fusion.getFusionSpec();

            ItemStack item = new ItemStack(fusion.material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(UpgradeLoreFormatter.formatDisplayName(fusion, 1));
                List<String> lore = new ArrayList<>(UpgradeLoreFormatter.formatLore(fusion, 1));
                if (profile != null && spec != null) {
                    lore.add("");
                    lore.add(formatReqLine(plugin, profile, spec.component1(), spec.requireMaxLevel()));
                    lore.add(formatReqLine(plugin, profile, spec.component2(), spec.requireMaxLevel()));
                }
                meta.setLore(lore);
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
                item.setItemMeta(meta);
            }
            inv.setItem(GRID_SLOTS[i], item);
        }

        if (page > 1) {
            inv.setItem(45, StandardDirectoryGUI.makeItem(Material.ARROW, "&e◀ Previous Page &7(" + (page - 1) + ")", List.of()));
        }
        inv.setItem(49, StandardDirectoryGUI.makeItem(Material.BARRIER, "&c&lClose Almanac", List.of()));
        if (page < totalPages) {
            inv.setItem(53, StandardDirectoryGUI.makeItem(Material.ARROW, "&eNext Page ▶ &7(" + (page + 1) + ")", List.of()));
        }

        player.openInventory(inv);
    }

    private static boolean isSuperComponent(MobArenav2 plugin, String id) {
        if (id == null) return false;
        UpgradeData data = plugin.getUpgradeManager().getUpgradeData(id);
        return data != null && data.isSuper();
    }

    private static String formatReqLine(MobArenav2 plugin, ArenaPlayerProfile profile, String id, boolean reqMax) {
        UpgradeData data = plugin.getUpgradeManager().getUpgradeData(id);
        int max = (data != null) ? data.maxLevel : 1;
        int target = reqMax ? max : 1;
        int cur = profile.getUpgradeLevel(id);
        String name = (plugin.getFusionManager() != null)
                ? plugin.getFusionManager().getFusionService().formatIngredientName(data, id)
                : id;
        String status = (cur >= target) ? "&a✔ READY" : ("&c" + cur + "/" + target);
        return ColorUtils.colorize(" &8• &f" + name + " &8(" + status + "&8)");
    }
}
