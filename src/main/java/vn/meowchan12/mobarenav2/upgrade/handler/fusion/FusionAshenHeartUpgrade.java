package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #14: Ashen Heart (Phoenix Ember + Cinderblade).
 */
public class FusionAshenHeartUpgrade implements UpgradeHandler {

    private final Map<UUID, BukkitTask> burnTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> flareIcd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> novaCd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_ASHEN_HEART";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UUID vid = victim.getUniqueId();
        long now = System.currentTimeMillis();

        if ((victim.getFireTicks() > 0 || burnTasks.containsKey(vid)) && now >= flareIcd.getOrDefault(vid, 0L)) {
            flareIcd.put(vid, now + 1200L);
            double flareDmg = data.getStat("detonate-damage", level, 14.0);
            double rad = data.getStat("detonate-radius", level, 3.5);
            victim.getWorld().spawnParticle(Particle.FLAME, victim.getLocation().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.06);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, flareDmg);
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, flareDmg);
                }
            });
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
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now < novaCd.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double thresh = data.getStat("trigger-hp-percent", level, 35.0) / 100.0;
        if (Math.max(0.0, player.getHealth() - event.getFinalDamage()) / maxHp > thresh) return;

        novaCd.put(pid, now + (long) (data.getStat("cooldown-seconds", level, 30.0) * 1000L));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1, false, false));

        double rad = data.getStat("nova-radius", level, 5.5);
        List<LivingEntity> mobs = UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null);
        double bonusHeal = Math.min(6.0, mobs.size() * data.getStat("heal-per-burned-mob", level, 1.0));
        UpgradeCombatUtils.healPlayer(player, data.getStat("instant-heal", level, 10.0) + bonusHeal);

        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 40, 1.5, 0.5, 1.5, 0.1);
        player.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.0f);
        for (LivingEntity mob : mobs) {
            mob.setFireTicks(100);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) novaCd.remove(player.getUniqueId());
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            burnTasks.values().forEach(BukkitTask::cancel);
            burnTasks.clear();
            flareIcd.clear();
        }
    }
}
