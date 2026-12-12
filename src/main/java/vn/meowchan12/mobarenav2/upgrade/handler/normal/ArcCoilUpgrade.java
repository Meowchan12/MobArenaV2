package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #27 Arc Coil: Chain lightning across crowds; side-effect reduces isolated 1v1 Boss damage.
 */
public class ArcCoilUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "ARC_COIL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double rad = data.getStat("chain-radius", level, 4.0);
        List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim);

        if (nearby.isEmpty()) {
            if (data.isSideEffectEnabled() && UpgradeCombatUtils.isBoss(victim)) {
                double pen = data.getSideEffect("isolated-boss-penalty-percent", level, 8.0) / 100.0;
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
            }
            return;
        }

        double chance = data.getStat("proc-chance", level, 20.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        int maxTargets = data.getStatInt("chain-targets", level, 2);
        double pct = data.getStat("chain-damage-percent", level, 35.0) / 100.0;
        double arcDmg = event.getDamage() * pct;

        LivingEntity prev = victim;
        for (int i = 0; i < Math.min(maxTargets, nearby.size()); i++) {
            LivingEntity target = nearby.get(i);
            target.damage(arcDmg, player);
            UpgradeCombatUtils.spawnParticleLine(prev.getLocation().add(0, 1.0, 0),
                    target.getLocation().add(0, 1.0, 0), Particle.ELECTRIC_SPARK, 8);
            prev = target;
        }
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 1.8f);
    }
}
