package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #26 (Prestige): Bloodletter's Fang (SUPER: Crimson Leech + Viper's Fang).
 */
public class FusionBloodlettersFangUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastHealMs = new ConcurrentHashMap<>();
    private final Map<UUID, int[]> venomStacks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> poisonTasks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> syphonTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_BLOODLETTERS_FANG";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = syphonTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        double rad = data.getStat("syphon-radius", newLevel, 8.0);
        double healPerMob = data.getStat("syphon-heal-per-mob", newLevel, 0.4);
        double maxHeal = data.getStat("syphon-max-heal", newLevel, 2.0);
        double shieldCap = data.getStat("overheal-shield-cap", newLevel, 12.0);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    syphonTasks.remove(pid);
                    return;
                }
                int poisoned = 0;
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null)) {
                    if (poisonTasks.containsKey(mob.getUniqueId())) poisoned++;
                }
                if (poisoned > 0) {
                    UpgradeCombatUtils.healWithOverhealShield(player, Math.min(maxHeal, poisoned * healPerMob), shieldCap);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
        syphonTasks.put(pid, task);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        long now = System.currentTimeMillis();
        long icdMs = (long) (data.getStat("icd-seconds", level, 0.25) * 1000L);
        if (now - lastHealMs.getOrDefault(player.getUniqueId(), 0L) >= icdMs) {
            lastHealMs.put(player.getUniqueId(), now);
            double heal = Math.min(data.getStat("max-heal-per-hit", level, 7.0),
                    event.getDamage() * (data.getStat("lifesteal-percent", level, 14.0) / 100.0));
            if (heal > 0) {
                UpgradeCombatUtils.healWithOverhealShield(player, heal, data.getStat("overheal-shield-cap", level, 12.0));
                player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.8, 0), 3, 0.25, 0.25, 0.25, 0);
            }
        }

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        int maxStacks = data.getStatInt("max-stacks", level, 5);
        int[] st = venomStacks.computeIfAbsent(vid, k -> new int[]{0});
        st[0] = Math.min(maxStacks, st[0] + 1);
        UpgradeCombatUtils.applyAntiHeal(plugin, victim, data.getStat("anti-heal-percent", level, 75.0) / 100.0, 5000L);

        if (!poisonTasks.containsKey(vid)) {
            double dps = data.getStat("dps-per-stack", level, 4.0);
            BukkitTask task = new BukkitRunnable() {
                int rem = 5;

                @Override
                public void run() {
                    if (rem <= 0 || !victim.isValid() || victim.isDead()) {
                        cancel();
                        poisonTasks.remove(vid);
                        venomStacks.remove(vid);
                        return;
                    }
                    int count = venomStacks.getOrDefault(vid, new int[]{1})[0];
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, count * dps);
                    victim.getWorld().spawnParticle(Particle.CRIMSON_SPORE, victim.getLocation().add(0, 1, 0), 4, 0.25, 0.3, 0.25, 0.02);
                    rem--;
                }
            }.runTaskTimer(plugin, 20L, 20L);
            poisonTasks.put(vid, task);
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (victim == null) return;
        venomStacks.remove(victim.getUniqueId());
        BukkitTask t = poisonTasks.remove(victim.getUniqueId());
        if (t != null) t.cancel();
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) {
            lastHealMs.remove(player.getUniqueId());
            BukkitTask t = syphonTasks.remove(player.getUniqueId());
            if (t != null) t.cancel();
        }
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            poisonTasks.values().forEach(BukkitTask::cancel);
            poisonTasks.clear();
            venomStacks.clear();
        }
    }
}
