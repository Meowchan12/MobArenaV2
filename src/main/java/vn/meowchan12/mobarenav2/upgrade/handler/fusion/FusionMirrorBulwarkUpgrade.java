package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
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

/**
 * Fusion #12: Mirror Bulwark (Aegis Plating + Spiked Pauldrons).
 */
public class FusionMirrorBulwarkUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> hitsTaken = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDamaged = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> regenTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_MIRROR_BULWARK";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double shield = data.getStat("shield-hp", newLevel, 12.0);
        if (player.getAbsorptionAmount() < shield) player.setAbsorptionAmount(shield);
        startRegen(player, newLevel, data, arena);
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double shield = data.getStat("shield-hp", level, 12.0);
        if (player.getAbsorptionAmount() < shield) player.setAbsorptionAmount(shield);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        lastDamaged.put(pid, System.currentTimeMillis());
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        if (damager != null && damager.isValid() && !damager.isDead()) {
            double pct = data.getStat("reflect-percent", level, 45.0) / 100.0;
            double minD = data.getStat("min-reflect-damage", level, 5.0);
            double reflect = Math.max(minD, event.getFinalDamage() * pct);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, damager, player, arena, reflect));
        }

        double prevAbs = player.getAbsorptionAmount();
        boolean shieldBroke = prevAbs > 0 && event.getFinalDamage() >= prevAbs;
        int cur = hitsTaken.getOrDefault(pid, 0) + 1;

        if (shieldBroke || cur >= 3) {
            hitsTaken.put(pid, 0);
            double burstDmg = data.getStat("burst-damage", level, 26.0);
            double rad = data.getStat("burst-radius", level, 4.5);
            player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 30, 1.5, 0.5, 1.5, 0.15);
            player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BREAK, 0.9f, 1.2f);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, burstDmg);
                    UpgradeCombatUtils.pushAway(mob, player.getLocation(), 0.7, 0.25);
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));
                }
            });
        } else {
            hitsTaken.put(pid, cur);
        }
    }

    private void startRegen(Player player, int level, UpgradeData data, Arena arena) {
        UUID pid = player.getUniqueId();
        BukkitTask old = regenTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long waitMs = (long) (data.getStat("regen-seconds", level, 16.0) * 1000L);
        double maxShield = data.getStat("shield-hp", level, 12.0);
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || arena == null || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    regenTasks.remove(pid);
                    return;
                }
                if (System.currentTimeMillis() - lastDamaged.getOrDefault(pid, 0L) >= waitMs
                        && player.getAbsorptionAmount() < maxShield) {
                    player.setAbsorptionAmount(maxShield);
                    lastDamaged.put(pid, System.currentTimeMillis());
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
        hitsTaken.remove(pid);
        lastDamaged.remove(pid);
        player.setAbsorptionAmount(0.0);
    }
}
