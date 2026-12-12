package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;

/**
 * #9 Windforce Bowstring: Boosts projectile speed & damage; side-effect reduces melee damage.
 */
public class WindforceBowstringUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "WINDFORCE_BOWSTRING";
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        Projectile proj = event.getEntity();
        double velBonus = data.getStat("velocity-bonus-percent", level, 15.0) / 100.0;
        proj.setVelocity(proj.getVelocity().multiply(1.0 + velBonus));
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (event.getDamager() instanceof Projectile) {
            double projBonus = data.getStat("projectile-damage-percent", level, 8.0) / 100.0;
            double mult = 1.0 + projBonus;
            double longBonus = data.getStat("long-range-bonus-percent", level, 0.0);
            if (longBonus > 0) {
                double minDist = data.getStat("long-range-distance", level, 15.0);
                if (player.getLocation().distance(victim.getLocation()) >= minDist) {
                    mult += (longBonus / 100.0);
                }
            }
            event.setDamage(event.getDamage() * mult);
        } else if (data.isSideEffectEnabled()) {
            double meleePen = data.getSideEffect("melee-damage-penalty-percent", level, 8.0) / 100.0;
            event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - meleePen));
        }
    }
}
