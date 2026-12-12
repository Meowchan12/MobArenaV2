package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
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
 * #30 Hexbreaker Sigil: Reduces negative debuff duration & periodically cleanses debuffs.
 */
public class HexbreakerSigilUpgrade implements UpgradeHandler {

    private static final List<PotionEffectType> NEGATIVE_EFFECTS = List.of(
            PotionEffectType.BLINDNESS, PotionEffectType.SLOWNESS, PotionEffectType.POISON,
            PotionEffectType.WITHER, PotionEffectType.WEAKNESS, PotionEffectType.DARKNESS,
            PotionEffectType.NAUSEA, PotionEffectType.HUNGER
    );

    private final Map<UUID, BukkitTask> cleanseTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> immunityUntil = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "HEXBREAKER_SIGIL";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = cleanseTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long intervalTicks = Math.max(40L, (long) (data.getStat("cleanse-interval-seconds", newLevel, 16.0) * 20L));
        boolean purgeAll = newLevel >= data.getStatInt("cleanse-all-at-level", newLevel, 3);
        long immMs = (long) (data.getStat("immunity-seconds", newLevel, 0.0) * 1000L);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    cleanseTasks.remove(pid);
                    return;
                }
                boolean cleansed = false;
                for (PotionEffectType type : NEGATIVE_EFFECTS) {
                    if (player.hasPotionEffect(type)) {
                        player.removePotionEffect(type);
                        cleansed = true;
                        if (!purgeAll) break;
                    }
                }
                if (cleansed) {
                    if (immMs > 0) immunityUntil.put(pid, System.currentTimeMillis() + immMs);
                    player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0.05);
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.8f);
                }
            }
        }.runTaskTimer(plugin, intervalTicks, intervalTicks);
        cleanseTasks.put(pid, task);
    }

    @Override
    public double getDebuffDurationMultiplier(Player player, int level, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return 1.0;
        if (System.currentTimeMillis() <= immunityUntil.getOrDefault(player.getUniqueId(), 0L)) {
            return 0.0;
        }
        double red = data.getStat("debuff-reduction-percent", level, 25.0) / 100.0;
        return Math.max(0.1, 1.0 - red);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = cleanseTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
        immunityUntil.remove(player.getUniqueId());
    }
}
