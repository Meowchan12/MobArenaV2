package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #24 (Prestige): Death Scythe (SUPER: Executioner's Toll + Cinderblade).
 */
public class FusionDeathScytheUpgrade implements UpgradeHandler {

    private final Map<UUID, BukkitTask> burnTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> flareIcd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_DEATH_SCYTHE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        long now = System.currentTimeMillis();

        AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
        double hpPct = (maxHp > 0) ? (victim.getHealth() / maxHp) * 100.0 : 100.0;

        if (hpPct < data.getStat("low-hp-threshold", level, 50.0)) {
            event.setDamage(event.getDamage() * (1.0 + data.getStat("bonus-damage-percent", level, 50.0) / 100.0));
        }

        boolean isBoss = UpgradeCombatUtils.isBoss(victim);
        double execThresh = isBoss
                ? data.getStat("execute-boss-percent", level, 10.0)
                : data.getStat("execute-mob-percent", level, 18.0);

        if (hpPct <= execThresh) {
            event.setDamage(victim.getHealth() + 9999.0);
            victim.getWorld().strikeLightningEffect(victim.getLocation());
            victim.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, victim.getLocation().add(0, 1, 0), 35, 1.5, 0.8, 1.5, 0.1);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.5f);

            double novaDmg = data.getStat("death-nova-damage", level, 35.0);
            double novaRad = data.getStat("death-nova-radius", level, 5.0);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), novaRad, victim)) {
                    mob.setFireTicks(100);
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, novaDmg);
                }
            });
            return;
        }

        if ((victim.getFireTicks() > 0 || burnTasks.containsKey(vid)) && now >= flareIcd.getOrDefault(vid, 0L)) {
            flareIcd.put(vid, now + (long) (data.getStat("detonate-icd-seconds", level, 1.2) * 1000L));
            double flareDmg = data.getStat("detonate-damage", level, 14.0);
            victim.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, victim.getLocation().add(0, 1, 0), 18, 0.5, 0.5, 0.5, 0.06);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, flareDmg));
        }

        int burnSec = Math.max(1, data.getStatInt("burn-seconds", level, 5));
        double burnDps = data.getStat("burn-dps", level, 6.0);
        victim.setFireTicks(burnSec * 20);

        BukkitTask old = burnTasks.remove(vid);
        if (old != null) old.cancel();
        BukkitTask task = new BukkitRunnable() {
            int rem = burnSec;

            @Override
            public void run() {
                if (rem <= 0 || !victim.isValid() || victim.isDead()) {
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
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            burnTasks.values().forEach(BukkitTask::cancel);
            burnTasks.clear();
            flareIcd.clear();
        }
    }
}
