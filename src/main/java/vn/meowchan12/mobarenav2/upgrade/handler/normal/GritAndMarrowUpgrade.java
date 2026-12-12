package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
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
 * #24 Grit & Marrow: Anti-one-shot damage stagger over 3-5s; side-effect reduces healing during stagger.
 */
public class GritAndMarrowUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldownExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> staggerTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "GRIT_AND_MARROW";
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now < cooldownExpiry.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double threshold = maxHp * (data.getStat("spike-threshold-percent", level, 25.0) / 100.0);

        double dmg = event.getDamage();
        if (dmg <= threshold) return;

        double excess = dmg - threshold;
        double staggerPct = data.getStat("stagger-percent", level, 30.0) / 100.0;
        double staggered = excess * staggerPct;
        event.setDamage(dmg - staggered);

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 15.0) * 1000L);
        cooldownExpiry.put(pid, now + cdMs);

        double mitPct = data.getStat("stagger-mitigation-percent", level, 0.0) / 100.0;
        double netStaggered = staggered * Math.max(0.1, 1.0 - mitPct);
        int seconds = Math.max(1, data.getStatInt("stagger-seconds", level, 3));
        double perTickDmg = netStaggered / seconds;

        BukkitTask old = staggerTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        BukkitTask task = new BukkitRunnable() {
            int ticksLeft = seconds;

            @Override
            public void run() {
                if (ticksLeft <= 0 || !player.isOnline() || player.isDead() || !arena.isRunning() || arena.getSpectators().contains(pid)) {
                    cancel();
                    staggerTasks.remove(pid);
                    return;
                }
                double nextHp = player.getHealth() - perTickDmg;
                player.setHealth(Math.max(1.0, nextHp)); // Non-lethal bleed gives player time to recover
                ticksLeft--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        staggerTasks.put(pid, task);
    }

    @Override
    public void onPlayerHeal(EntityRegainHealthEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || !data.isSideEffectEnabled()) return;
        if (staggerTasks.containsKey(player.getUniqueId())) {
            double pen = data.getSideEffect("heal-reduction-while-staggered", level, 25.0) / 100.0;
            event.setAmount(event.getAmount() * Math.max(0.25, 1.0 - pen));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = staggerTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
        cooldownExpiry.remove(player.getUniqueId());
    }
}
