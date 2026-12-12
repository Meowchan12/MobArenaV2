package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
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
 * Fusion #13: Undying Thirst (Crimson Leech + Grit & Marrow).
 */
public class FusionUndyingThirstUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastHealMs = new ConcurrentHashMap<>();
    private final Map<UUID, Long> staggerCd = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> staggerTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_UNDYING_THIRST";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now - lastHealMs.getOrDefault(pid, 0L) < 280L) return;
        lastHealMs.put(pid, now);

        boolean staggered = staggerTasks.containsKey(pid);
        double pct = (staggered
                ? data.getStat("stagger-lifesteal-percent", level, 16.0)
                : data.getStat("lifesteal-percent", level, 11.0)) / 100.0;
        double cap = staggered
                ? data.getStat("stagger-max-heal-per-hit", level, 8.0)
                : data.getStat("max-heal-per-hit", level, 5.5);

        double heal = Math.min(cap, event.getDamage() * pct);
        if (heal > 0) {
            UpgradeCombatUtils.healWithOverhealShield(player, heal, data.getStat("overheal-shield-cap", level, 6.0));
            player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.8, 0), 2, 0.25, 0.25, 0.25, 0);
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now < staggerCd.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double thresh = maxHp * 0.25;
        if (event.getDamage() <= thresh) return;

        double excess = event.getDamage() - thresh;
        double staggered = excess * (data.getStat("stagger-percent", level, 65.0) / 100.0);
        event.setDamage(event.getDamage() - staggered);

        staggerCd.put(pid, now + (long) (data.getStat("cooldown-seconds", level, 9.0) * 1000L));
        double mit = data.getStat("stagger-mitigation-percent", level, 30.0) / 100.0;
        int sec = Math.max(1, data.getStatInt("stagger-seconds", level, 5));
        double perTick = (staggered * Math.max(0.1, 1.0 - mit)) / sec;

        BukkitTask old = staggerTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        BukkitTask task = new BukkitRunnable() {
            int left = sec;

            @Override
            public void run() {
                if (left <= 0 || !player.isOnline() || player.isDead() || !arena.isRunning() || arena.getSpectators().contains(pid)) {
                    cancel();
                    staggerTasks.remove(pid);
                    return;
                }
                player.setHealth(Math.max(1.0, player.getHealth() - perTick));
                left--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        staggerTasks.put(pid, task);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask t = staggerTasks.remove(pid);
        if (t != null) t.cancel();
        lastHealMs.remove(pid);
        staggerCd.remove(pid);
    }
}
