package vn.meowchan12.mobarenav2.arena;

import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.upgrade.gui.FusionAlmanacGUI;

/**
 * [v8.4.10 REFACTOR]: Thin compatibility facade delegating to FusionAlmanacGUI.
 */
public final class UltimatePreviewGUI {

    private UltimatePreviewGUI() {}

    public static void open(Player player, MobArenav2 plugin) {
        FusionAlmanacGUI.open(player, plugin);
    }
}
