package vn.meowchan12.mobarenav2.arena;

import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.upgrade.gui.FusionDraftMenu;

/**
 * [v8.4.10 REFACTOR]: Thin compatibility facade delegating to FusionDraftMenu.
 */
public final class FusionDraftGUI {

    private FusionDraftGUI() {}

    public static void open(Player player, MobArenav2 plugin) {
        FusionDraftMenu.open(player, plugin);
    }
}
