package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #29 Gravity Well: Periodic vortex pulling mobs to epicenter; Lv.3 collapses for AoE damage.
 */
public class GravityWellUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "GRAVITY_WELL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (now < cooldowns.getOrDefault(pid, 0L)) return;

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 11.0) * 1000L);
        cooldowns.put(pid, now + cdMs);

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        Location center = victim.getLocation().clone();
        double rad = data.getStat("radius", level, 4.5);
        int steps = Math.max(2, (int) (data.getStat("pull-seconds", level, 1.0) * 4));
        double collapseDmg = data.getStat("collapse-damage", level, 0.0);
        double selfPullRad = data.getSideEffect("self-pull-radius", level, 2.5);

        center.getWorld().playSound(center, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.6f);

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!player.isOnline() || (arena != null && !arena.isRunning())) {
                    cancel();
                    return;
                }
                center.getWorld().spawnParticle(Particle.PORTAL, center.clone().add(0, 1, 0), 18, 1.2, 0.5, 1.2, 0.1);
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(center, rad, null)) {
                    if (UpgradeCombatUtils.isBoss(mob)) continue;
                    Vector pull = center.toVector().subtract(mob.getLocation().toVector());
                    if (pull.lengthSquared() > 0.25) {
                        mob.setVelocity(pull.normalize().multiply(0.45));
                    }
                }
                tick++;
                if (tick >= steps) {
                    cancel();
                    if (collapseDmg > 0) {
                        center.getWorld().spawnParticle(Particle.EXPLOSION, center.clone().add(0, 0.8, 0), 2);
                        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(center, rad, null)) {
                            UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, collapseDmg);
                            mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 5L);

        if (data.isSideEffectEnabled() && player.getLocation().distance(center) < selfPullRad) {
            Vector selfPull = center.toVector().subtract(player.getLocation().toVector());
            if (selfPull.lengthSquared() > 0.05) {
                player.setVelocity(selfPull.normalize().multiply(0.35));
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 0, false, false));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) cooldowns.remove(player.getUniqueId());
    }
}
