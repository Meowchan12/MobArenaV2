package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #7 Crater Slam: Airborne melee plunge triggers AoE shockwave; side-effect deals recoil slow & 1 HP.
 */
public class CraterSlamUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "CRATER_SLAM";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (event.getDamager() instanceof Projectile) return;
        if (player.getFallDistance() <= 0.6f) return;

        long now = System.currentTimeMillis();
        long cdMs = (long) (data.getStat("cooldown-seconds", level, 4.0) * 1000L);
        if (now < cooldowns.getOrDefault(player.getUniqueId(), 0L)) return;
        cooldowns.put(player.getUniqueId(), now + cdMs);

        double radius = data.getStat("radius", level, 3.0);
        double aoePct = data.getStat("aoe-damage-percent", level, 35.0) / 100.0;
        double aoeDmg = event.getDamage() * aoePct;
        int slowTicks = (int) (data.getStat("slow-duration-seconds", level, 0.0) * 20);

        victim.getWorld().spawnParticle(Particle.EXPLOSION, victim.getLocation().add(0, 0.3, 0), 2);
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.3f);

        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), radius, victim)) {
            mob.damage(aoeDmg, player);
            UpgradeCombatUtils.pushAway(mob, victim.getLocation(), 0.35, 0.25);
            if (slowTicks > 0) {
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowTicks, 1, false, false));
            }
        }

        if (data.isSideEffectEnabled()) {
            int recoilSlow = (int) (data.getSideEffect("recoil-slow-seconds", level, 1.5) * 20);
            if (recoilSlow > 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, recoilSlow, 0, false, false));
            }
            double selfDmg = data.getSideEffect("self-damage", level, 1.0);
            if (selfDmg > 0 && player.getHealth() > 2.0) {
                player.setHealth(Math.max(1.0, player.getHealth() - selfDmg));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) cooldowns.remove(player.getUniqueId());
    }
}
