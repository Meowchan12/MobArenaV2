package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Super #9: SUPER: Arc Coil (Purifies 1v1 Boss penalty, 45% chain lightning 6 mobs 75%, periodic Orbital Discharge).
 */
public class SuperArcCoilUpgrade implements UpgradeHandler {

    private final Map<UUID, BukkitTask> orbitalTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_ARC_COIL";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = orbitalTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long intervalTicks = Math.max(40L, (long) (data.getStat("orbital-interval-seconds", newLevel, 6.0) * 20L));
        double orbRad = data.getStat("orbital-radius", newLevel, 14.0);
        int maxTargets = data.getStatInt("orbital-max-targets", newLevel, 4);
        double flatDmg = data.getStat("orbital-flat-damage", newLevel, 25.0);
        double hpPct = data.getStat("orbital-percent-hp", newLevel, 8.0) / 100.0;
        double bossCap = data.getStat("orbital-boss-cap", newLevel, 120.0);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    orbitalTasks.remove(pid);
                    return;
                }
                List<LivingEntity> mobs = UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), orbRad, null);
                if (mobs.isEmpty()) return;

                mobs.sort(Comparator
                        .comparing((LivingEntity m) -> !UpgradeCombatUtils.isBoss(m))
                        .thenComparing(m -> !UpgradeCombatUtils.isSupportWitch(m))
                        .thenComparingDouble(m -> m.getLocation().distanceSquared(player.getLocation())));

                for (int i = 0; i < Math.min(maxTargets, mobs.size()); i++) {
                    LivingEntity target = mobs.get(i);
                    double trueDmg = flatDmg + (target.getHealth() * hpPct);
                    if (UpgradeCombatUtils.isBoss(target)) {
                        trueDmg = Math.min(bossCap, trueDmg);
                    }
                    target.getWorld().strikeLightningEffect(target.getLocation());
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));
                    UpgradeCombatUtils.dealTrueDamage(plugin, target, player, arena, trueDmg);
                }
            }
        }.runTaskTimer(plugin, intervalTicks, intervalTicks);
        orbitalTasks.put(pid, task);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double chance = data.getStat("proc-chance", level, 45.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        double rad = data.getStat("chain-radius", level, 6.5);
        int maxTargets = data.getStatInt("chain-targets", level, 6);
        double pct = data.getStat("chain-damage-percent", level, 75.0) / 100.0;
        double arcDmg = event.getDamage() * pct;

        List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim);
        LivingEntity prev = victim;
        for (int i = 0; i < Math.min(maxTargets, nearby.size()); i++) {
            LivingEntity target = nearby.get(i);
            target.damage(arcDmg, player);
            UpgradeCombatUtils.spawnParticleLine(prev.getLocation().add(0, 1, 0),
                    target.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 8);
            prev = target;
        }
        if (!nearby.isEmpty()) {
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.4f, 1.7f);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = orbitalTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
    }
}
