package vn.meowchan12.mobarenav2.upgrade.handler.normal;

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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #28 Viper's Fang: Stacking poison + Anti-Heal (counters Healer Witches); side-effect slightly trims upfront burst.
 */
public class VipersFangUpgrade implements UpgradeHandler {

    private final Map<UUID, int[]> venomStacks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> poisonTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "VIPERS_FANG";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (data.isSideEffectEnabled()) {
            double pen = data.getSideEffect("upfront-damage-penalty-percent", level, 8.0) / 100.0;
            event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
        }

        applyVenom(player, victim, arena, level, data, 1);
    }

    private void applyVenom(Player player, LivingEntity victim, Arena arena, int level, UpgradeData data, int addStacks) {
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        int maxStacks = data.getStatInt("max-stacks", level, 3);
        int[] st = venomStacks.computeIfAbsent(vid, k -> new int[]{0});
        st[0] = Math.min(maxStacks, st[0] + addStacks);

        long durMs = (long) (data.getStat("duration-seconds", level, 4.0) * 1000L);
        double antiHeal = data.getStat("anti-heal-percent", level, 20.0) / 100.0;
        UpgradeCombatUtils.applyAntiHeal(plugin, victim, antiHeal, durMs);

        if (poisonTasks.containsKey(vid)) return;

        int seconds = Math.max(1, data.getStatInt("duration-seconds", level, 4));
        double dpsPerStack = data.getStat("dps-per-stack", level, 1.5);
        BukkitTask task = new BukkitRunnable() {
            int rem = seconds;

            @Override
            public void run() {
                if (rem <= 0 || !victim.isValid() || victim.isDead()) {
                    cancel();
                    poisonTasks.remove(vid);
                    venomStacks.remove(vid);
                    return;
                }
                int stacks = venomStacks.getOrDefault(vid, new int[]{1})[0];
                UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, stacks * dpsPerStack);
                victim.getWorld().spawnParticle(Particle.ITEM_SLIME, victim.getLocation().add(0, 1, 0), 4, 0.25, 0.3, 0.25, 0.02);
                rem--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        poisonTasks.put(vid, task);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || data == null) return;
        venomStacks.remove(victim.getUniqueId());
        BukkitTask t = poisonTasks.remove(victim.getUniqueId());
        if (t != null) t.cancel();

        if (data.getStatInt("spread-on-death", level, 0) > 0) {
            List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 6.0, victim);
            if (!nearby.isEmpty()) {
                applyVenom(player, nearby.get(0), arena, level, data, 2);
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            poisonTasks.values().forEach(BukkitTask::cancel);
            poisonTasks.clear();
            venomStacks.clear();
        }
    }
}
