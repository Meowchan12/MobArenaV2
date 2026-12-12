package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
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

/**
 * #19 Aegis Plating: Wave Absorption shield + out-of-combat recharge; side-effect exposes player for 4s on break.
 */
public class AegisPlatingUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastDamagedAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> brokenVulnUntil = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> regenTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "AEGIS_PLATING";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double shield = data.getStat("shield-hp", newLevel, 4.0);
        if (player.getAbsorptionAmount() < shield) {
            player.setAbsorptionAmount(shield);
        }
        startRegenTask(player, newLevel, data, arena);
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double shield = data.getStat("shield-hp", level, 4.0);
        if (player.getAbsorptionAmount() < shield) {
            player.setAbsorptionAmount(shield);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.8f);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        lastDamagedAt.put(pid, now);

        Long vulnExp = brokenVulnUntil.get(pid);
        if (vulnExp != null && now <= vulnExp && data.isSideEffectEnabled()) {
            double vuln = data.getSideEffect("broken-vulnerability-percent", level, 12.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + vuln));
        }

        double prevAbs = player.getAbsorptionAmount();
        if (prevAbs > 0) {
            double dmg = event.getFinalDamage();
            if (dmg >= prevAbs) {
                if (data.isSideEffectEnabled()) {
                    long secMs = (long) (data.getSideEffect("broken-vulnerability-seconds", level, 4.0) * 1000L);
                    brokenVulnUntil.put(pid, now + secMs);
                }
                double kbRadius = data.getStat("shatter-knockback-radius", level, 0.0);
                if (kbRadius > 0) {
                    player.getWorld().spawnParticle(Particle.EXPLOSION, player.getLocation().add(0, 1, 0), 1);
                    for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), kbRadius, null)) {
                        UpgradeCombatUtils.pushAway(mob, player.getLocation(), 0.7, 0.25);
                    }
                }
            }
        }
    }

    private void startRegenTask(Player player, int level, UpgradeData data, Arena arena) {
        UUID pid = player.getUniqueId();
        BukkitTask old = regenTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long regenWaitMs = (long) (data.getStat("regen-seconds", level, 25.0) * 1000L);
        double maxShield = data.getStat("shield-hp", level, 4.0);
        double regenPct = data.getStat("regen-percent", level, 50.0) / 100.0;

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || arena == null || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    regenTasks.remove(pid);
                    return;
                }
                long lastHit = lastDamagedAt.getOrDefault(pid, 0L);
                if (System.currentTimeMillis() - lastHit >= regenWaitMs) {
                    double target = maxShield * regenPct;
                    if (player.getAbsorptionAmount() < target) {
                        player.setAbsorptionAmount(target);
                        lastDamagedAt.put(pid, System.currentTimeMillis());
                        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.5f);
                    }
                }
            }
        }.runTaskTimer(plugin, 40L, 40L);
        regenTasks.put(pid, task);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask t = regenTasks.remove(pid);
        if (t != null) t.cancel();
        lastDamagedAt.remove(pid);
        brokenVulnUntil.remove(pid);
        player.setAbsorptionAmount(0.0);
    }
}
