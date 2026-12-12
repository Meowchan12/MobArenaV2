package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #14 Pinning Shot: Snare slow on ranged or moving/backstep strikes; Lv.3 grounds leaping foes.
 */
public class PinningShotUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> mobPinCooldown = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "PINNING_SHOT";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        boolean isRanged = event.getDamager() instanceof Projectile;
        boolean isBackstep = !isRanged && player.getVelocity().lengthSquared() > 0.015;
        if (!isRanged && !isBackstep) return;

        long now = System.currentTimeMillis();
        long cdMs = (long) (data.getStat("per-mob-cooldown-seconds", level, 4.0) * 1000L);
        if (now < mobPinCooldown.getOrDefault(victim.getUniqueId(), 0L)) return;

        double chance = data.getStat("proc-chance", level, 25.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        mobPinCooldown.put(victim.getUniqueId(), now + cdMs);
        int ticks = (int) (data.getStat("root-seconds", level, 1.2) * 20);
        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, UpgradeCombatUtils.isBoss(victim) ? 1 : 3, false, false));
        victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 0.3, 0), 8, 0.2, 0.1, 0.2, 0.02);

        if (level >= 3 && victim.getVelocity().getY() > 0.05) {
            Vector vel = victim.getVelocity();
            victim.setVelocity(new Vector(vel.getX() * 0.3, -0.35, vel.getZ() * 0.3));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            mobPinCooldown.clear();
        }
    }
}
