package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #10: Manticore Venom (Falconry Mark + Viper's Fang).
 */
public class FusionManticoreVenomUpgrade implements UpgradeHandler {

    private final Map<UUID, UUID> markedTarget = new ConcurrentHashMap<>();
    private final Map<UUID, Long> markExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> markCd = new ConcurrentHashMap<>();
    private final Map<UUID, int[]> venomStacks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> poisonTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_MANTICORE_VENOM";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        UUID curMark = markedTarget.get(pid);
        Long exp = markExpiry.get(pid);
        if (curMark == null || exp == null || now > exp) {
            if (now >= markCd.getOrDefault(pid, 0L)) {
                long cdMs = (long) (data.getStat("cooldown-seconds", level, 5.0) * 1000L);
                markedTarget.put(pid, victim.getUniqueId());
                markExpiry.put(pid, now + 6000L);
                markCd.put(pid, now + cdMs);
                victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0, false, false));
                curMark = victim.getUniqueId();
            }
        }
        if (victim.getUniqueId().equals(curMark)) {
            event.setDamage(event.getDamage() * (1.0 + data.getStat("marked-bonus-percent", level, 32.0) / 100.0));
        }

        applyVenom(player, victim, arena, level, data, 1);
    }

    private void applyVenom(Player player, LivingEntity victim, Arena arena, int level, UpgradeData data, int add) {
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        int max = data.getStatInt("max-stacks", level, 5);
        int[] st = venomStacks.computeIfAbsent(vid, k -> new int[]{0});
        st[0] = Math.min(max, st[0] + add);

        double antiHeal = data.getStat("anti-heal-percent", level, 75.0) / 100.0;
        UpgradeCombatUtils.applyAntiHeal(plugin, victim, antiHeal, 5000L);

        if (poisonTasks.containsKey(vid)) return;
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
                victim.getWorld().spawnParticle(Particle.ITEM_SLIME, victim.getLocation().add(0, 1, 0), 4, 0.25, 0.3, 0.25, 0.02);
                rem--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        poisonTasks.put(vid, task);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        venomStacks.remove(victim.getUniqueId());
        BukkitTask t = poisonTasks.remove(victim.getUniqueId());
        if (t != null) t.cancel();

        double spreadRad = data.getStat("spread-radius", level, 7.0);
        int spreadCount = data.getStatInt("spread-count", level, 2);
        List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), spreadRad, victim);
        for (int i = 0; i < Math.min(spreadCount, near.size()); i++) {
            LivingEntity target = near.get(i);
            applyVenom(player, target, arena, level, data, 3);
            if (i == 0 && victim.getUniqueId().equals(markedTarget.get(player.getUniqueId()))) {
                markedTarget.put(player.getUniqueId(), target.getUniqueId());
                markExpiry.put(player.getUniqueId(), System.currentTimeMillis() + 6000L);
                target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0, false, false));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) {
            markedTarget.remove(player.getUniqueId());
            markExpiry.remove(player.getUniqueId());
            markCd.remove(player.getUniqueId());
        }
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            poisonTasks.values().forEach(BukkitTask::cancel);
            poisonTasks.clear();
            venomStacks.clear();
        }
    }
}
