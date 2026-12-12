package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #5: Earthshaker Tremor (Crater Slam + Shockwave Totem).
 */
public class FusionEarthshakerTremorUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> slamCd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> pulseCd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_EARTHSHAKER_TREMOR";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        if (!(event.getDamager() instanceof Projectile) && player.getFallDistance() > 0.6f
                && now >= slamCd.getOrDefault(pid, 0L)) {
            slamCd.put(pid, now + (long) (data.getStat("slam-cooldown-seconds", level, 3.5) * 1000L));
            double rad = data.getStat("slam-radius", level, 4.5);
            double aoeDmg = event.getDamage() * (data.getStat("slam-damage-percent", level, 85.0) / 100.0);

            victim.getWorld().spawnParticle(Particle.EXPLOSION, victim.getLocation().add(0, 0.3, 0), 3);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.1f);
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                mob.damage(aoeDmg, player);
                UpgradeCombatUtils.pushAway(mob, victim.getLocation(), 0.5, 0.3);
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1, false, false));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 1, false, false));
            }
            return;
        }

        if (now >= pulseCd.getOrDefault(pid, 0L)) {
            pulseCd.put(pid, now + (long) (data.getStat("pulse-cooldown-seconds", level, 7.0) * 1000L));
            double rad = data.getStat("pulse-radius", level, 4.0);
            double dmg = data.getStat("pulse-damage", level, 15.0);
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.5, 0), 22, 1.5, 0.2, 1.5, 0.1);
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null)) {
                UpgradeCombatUtils.pushAway(mob, player.getLocation(), 0.8, 0.2);
                UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                        UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, dmg));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        slamCd.remove(player.getUniqueId());
        pulseCd.remove(player.getUniqueId());
    }
}
