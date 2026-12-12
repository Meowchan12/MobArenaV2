package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * #38 Tinkerer's Whetstone: Protects gear durability & restores durability on wave end / Lv.3 kills.
 */
public class TinkerersWhetstoneUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "TINKERERS_WHETSTONE";
    }

    @Override
    public void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double chance = data.getStat("durability-save-chance", level, 25.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onWaveEnd(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        int amt = data.getStatInt("wave-repair-amount", level, 15);
        UpgradeCombatUtils.repairAllEquipment(player, amt);
        if (arena != null) {
            ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
            if (prof != null) prof.addHephaestusRepairs(1);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.5f, 1.4f);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        int killAmt = data.getStatInt("kill-repair-amount", level, 0);
        if (killAmt > 0) {
            UpgradeCombatUtils.repairItem(player.getInventory().getItemInMainHand(), killAmt);
        }
    }
}
