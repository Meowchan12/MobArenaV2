package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;

import java.util.concurrent.ThreadLocalRandom;

/**
 * #2 Heartseeker: Grants Critical Chance; side-effect reduces non-critical strike damage.
 */
public class HeartseekerUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "HEARTSEEKER";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double chance = data.getStat("crit-chance", level, 8.0 + (level - 1) * 6.0);
        double critMult = data.getStat("crit-multiplier", level, level >= 5 ? 1.80 : 1.65);

        if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
            event.setDamage(event.getDamage() * critMult);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.8f, 1.3f);
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1.0, 0), 14, 0.3, 0.3, 0.3, 0.1);
        } else if (data.isSideEffectEnabled()) {
            double penalty = data.getSideEffect("non-crit-reduction-percent", level, 6.0) / 100.0;
            if (penalty > 0) {
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - penalty));
            }
        }
    }
}
