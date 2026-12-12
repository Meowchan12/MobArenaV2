package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #25 Cinderblade: Custom True Burn DoT + flare detonation on burning targets; side-effect melts frost & wears gear.
 */
public class CinderbladeUpgrade implements UpgradeHandler {

    private final Map<UUID, BukkitTask> burnTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> flareIcd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "CINDERBLADE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        long now = System.currentTimeMillis();

        if (data.isSideEffectEnabled() && data.getSideEffectBoolean("melts-freeze", true)) {
            victim.removePotionEffect(PotionEffectType.SLOWNESS);
            victim.setFreezeTicks(0);
            victim.removeMetadata("MA_FROST_STACKS", plugin);
        }

        // Detonate if already burning
        if ((victim.getFireTicks() > 0 || burnTasks.containsKey(vid))
                && now >= flareIcd.getOrDefault(vid, 0L)) {
            long icdMs = (long) (data.getStat("detonate-icd-seconds", level, 2.0) * 1000L);
            flareIcd.put(vid, now + icdMs);

            double flareDmg = data.getStat("detonate-damage", level, 3.0);
            double rad = data.getStat("detonate-radius", level, 0.0);
            victim.getWorld().spawnParticle(Particle.FLAME, victim.getLocation().add(0, 1, 0), 15, 0.4, 0.4, 0.4, 0.05);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.5f, 1.4f);

            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, flareDmg);
                if (rad > 0) {
                    for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                        UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, flareDmg);
                    }
                }
            });
        }

        int burnSeconds = Math.max(1, data.getStatInt("burn-seconds", level, 3));
        double burnDps = data.getStat("burn-dps", level, 2.0);
        victim.setFireTicks(burnSeconds * 20);

        BukkitTask old = burnTasks.remove(vid);
        if (old != null) old.cancel();

        BukkitTask task = new BukkitRunnable() {
            int rem = burnSeconds;

            @Override
            public void run() {
                if (rem <= 0 || !victim.isValid() || victim.isDead() || victim.getFireTicks() <= 0) {
                    cancel();
                    burnTasks.remove(vid);
                    return;
                }
                UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, burnDps);
                rem--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        burnTasks.put(vid, task);
    }

    @Override
    public void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        double chance = data.getSideEffect("extra-durability-chance", level, 15.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
            event.setDamage(event.getDamage() + 1);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            burnTasks.values().forEach(BukkitTask::cancel);
            burnTasks.clear();
            flareIcd.clear();
        }
    }
}
