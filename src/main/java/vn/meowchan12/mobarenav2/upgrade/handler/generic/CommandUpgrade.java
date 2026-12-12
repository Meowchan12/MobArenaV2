package vn.meowchan12.mobarenav2.upgrade.handler.generic;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;

/**
 * [v8.4.10]: Generic YAML-configured console command upgrade.
 */
public class CommandUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "COMMAND";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || data.command == null || data.command.isEmpty()) return;
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), data.command.replace("%player%", player.getName()));
    }
}
