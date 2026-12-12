package vn.meowchan12.mobarenav2.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;

public class SupplyListener implements Listener {

    private final MobArenav2 plugin;

    public SupplyListener(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;
        if (holder.getType() != ArenaGuiHolder.GuiType.SUPPLY_EDITOR) return;

        if (!player.hasPermission("mobarenav2.admin.supply") && !player.hasPermission("mobarenav2.admin")) {
            player.sendMessage("§c[MobArenav2] You do not have permission to modify supplies!");
            return;
        }

        String supplyId = holder.getTargetId();
        if (supplyId != null && !supplyId.isEmpty()) {
            plugin.getSupplyManager().saveSupplyFromGUI(supplyId, event.getInventory());
            player.sendMessage("§a[MobArenav2] Successfully saved items for Supply: §e" + supplyId);
        }
    }
}
