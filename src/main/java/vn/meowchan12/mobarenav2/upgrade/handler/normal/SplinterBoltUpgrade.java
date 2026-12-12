package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #10 Splinter Bolt: Projectiles shatter to nearby targets; side-effect reduces primary target hit slightly.
 */
public class SplinterBoltUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "SPLINTER_BOLT";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile)) return;

        double chance = data.getStat("proc-chance", level, 35.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        double radius = data.getStat("radius", level, 3.5);
        int maxTargets = data.getStatInt("max-targets", level, 2);
        double pct = data.getStat("shrapnel-damage-percent", level, 30.0) / 100.0;
        double splitDmg = event.getDamage() * pct;

        if (data.isSideEffectEnabled()) {
            double priRed = data.getSideEffect("primary-reduction-percent", level, 10.0) / 100.0;
            event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - priRed));
        }

        List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), radius, victim);
        for (int i = 0; i < Math.min(maxTargets, nearby.size()); i++) {
            LivingEntity target = nearby.get(i);
            target.damage(splitDmg, player);
            UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1.0, 0),
                    target.getLocation().add(0, 1.0, 0), Particle.CRIT, 6);
        }
    }
}
