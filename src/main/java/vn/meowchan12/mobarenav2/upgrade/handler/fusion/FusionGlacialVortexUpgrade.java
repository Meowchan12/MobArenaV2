package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #15: Glacial Vortex (Rimefrost Seal + Gravity Well).
 */
public class FusionGlacialVortexUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> vortexCd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_GLACIAL_VORTEX";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();

        // 3rd hit shatter
        int stacks = victim.hasMetadata("MA_FROST_STACKS") ? victim.getMetadata("MA_FROST_STACKS").get(0).asInt() : 0;
        stacks++;
        if (stacks >= 3) {
            victim.setMetadata("MA_FROST_STACKS", new FixedMetadataValue(plugin, 0));
            double hitShatter = data.getStat("hit-shatter-damage", level, 20.0);
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1, false, false));
            victim.getWorld().spawnParticle(Particle.SNOWFLAKE, victim.getLocation().add(0, 1, 0), 20, 0.4, 0.4, 0.4, 0.05);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, hitShatter));
        } else {
            victim.setMetadata("MA_FROST_STACKS", new FixedMetadataValue(plugin, stacks));
        }

        if (now >= vortexCd.getOrDefault(pid, 0L)) {
            vortexCd.put(pid, now + (long) (data.getStat("cooldown-seconds", level, 6.5) * 1000L));
            Location center = victim.getLocation().clone();
            double rad = data.getStat("radius", level, 6.0);
            int freezeTicks = (int) (data.getStat("freeze-seconds", level, 2.2) * 20);
            double vortexDmg = data.getStat("vortex-shatter-damage", level, 28.0);

            center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 0.9f, 0.7f);
            new BukkitRunnable() {
                int step = 0;

                @Override
                public void run() {
                    if (!player.isOnline() || (arena != null && !arena.isRunning())) {
                        cancel();
                        return;
                    }
                    center.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 25, 1.5, 0.6, 1.5, 0.05);
                    for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(center, rad, null)) {
                        if (!UpgradeCombatUtils.isBoss(mob)) {
                            Vector pull = center.toVector().subtract(mob.getLocation().toVector());
                            if (pull.lengthSquared() > 0.25) mob.setVelocity(pull.normalize().multiply(0.5));
                        }
                    }
                    step++;
                    if (step >= 5) {
                        cancel();
                        center.getWorld().spawnParticle(Particle.EXPLOSION, center.clone().add(0, 0.8, 0), 2);
                        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(center, rad, null)) {
                            int amp = UpgradeCombatUtils.isBoss(mob) ? 2 : 9;
                            mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, freezeTicks, amp, false, false));
                            mob.setFreezeTicks(freezeTicks + 40);
                            UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, vortexDmg);
                        }
                    }
                }
            }.runTaskTimer(plugin, 0L, 4L);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) vortexCd.remove(player.getUniqueId());
    }
}
