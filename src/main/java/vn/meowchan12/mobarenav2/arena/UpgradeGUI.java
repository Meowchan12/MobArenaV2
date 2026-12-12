package vn.meowchan12.mobarenav2.arena;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.upgrade.gui.StandardDirectoryGUI;
import vn.meowchan12.mobarenav2.upgrade.gui.SuperVaultGUI;
import vn.meowchan12.mobarenav2.upgrade.gui.UpgradeDraftGUI;

/**
 * [v8.4.10 REFACTOR]: Thin compatibility facade delegating to modular upgrade/gui/* classes.
 */
public final class UpgradeGUI {

    private UpgradeGUI() {}

    public static void openStandardDirectory(Player player, MobArenav2 plugin, int page, String categoryFilter) {
        StandardDirectoryGUI.open(player, plugin, page, categoryFilter);
    }

    public static void openSuperVault(Player player, MobArenav2 plugin, int page) {
        SuperVaultGUI.open(player, plugin, page);
    }

    public static void openPreview(Player player, MobArenav2 plugin) {
        StandardDirectoryGUI.open(player, plugin, 1, "ALL");
    }

    public static void open(Player player, MobArenav2 plugin) {
        UpgradeDraftGUI.open(player, plugin);
    }

    public static void populateUpgradeChoices(Inventory inv, Player player, Arena arena, ArenaPlayerProfile profile, MobArenav2 plugin) {
        UpgradeDraftGUI.populateUpgradeChoices(inv, player, arena, profile, plugin);
    }

    public static void applyPinDisplay(ItemStack item, MobArenav2 plugin) {
        UpgradeDraftGUI.applyPinDisplay(item, plugin);
    }

    public static void removePinDisplay(ItemStack item, MobArenav2 plugin) {
        UpgradeDraftGUI.removePinDisplay(item, plugin);
    }
}
