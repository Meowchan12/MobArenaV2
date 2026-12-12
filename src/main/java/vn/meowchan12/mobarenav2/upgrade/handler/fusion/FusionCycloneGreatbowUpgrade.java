package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #23 (Prestige): Cyclone Greatbow (SUPER: Windforce Bowstring + Splinter Bolt).
 */
public class FusionCycloneGreatbowUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> shotHits = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_CYCLONE_GREATBOW";
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double velBonus = data.getStat("velocity-bonus-percent", level, 65.0) / 100.0;
        event.getEntity().setVelocity(event.getEntity().getVelocity().multiply(1.0 + velBonus));
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile proj)) return;

        double fullDmg = event.getDamage() * (1.0 + data.getStat("projectile-damage-percent", level, 40.0) / 100.0);
        event.setDamage(fullDmg);

        if (ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("splinter-chance", level, 75.0)) {
            double splitDmg = fullDmg * (data.getStat("shrapnel-damage-percent", level, 50.0) / 100.0);
            int maxT = data.getStatInt("splinter-targets", level, 3);
            List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 4.0, victim);
            for (int i = 0; i < Math.min(maxT, near.size()); i++) {
                LivingEntity t = near.get(i);
                t.damage(splitDmg, player);
                UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1, 0),
                        t.getLocation().add(0, 1, 0), Particle.CRIT, 6);
            }
        }

        if (proj.hasMetadata("MA_WIND_EXTRA_ARROW")) return;

        UUID pid = player.getUniqueId();
        int count = shotHits.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("volley-every-shots", level, 3);
        if (count >= req) {
            shotHits.put(pid, 0);
            int extraCount = data.getStatInt("bonus-arrows", level, 2);
            double extraDmg = fullDmg * (data.getStat("bonus-arrow-damage-percent", level, 50.0) / 100.0);
            Vector dir = player.getLocation().getDirection().normalize();
            double speed = Math.max(2.0, proj.getVelocity().length());

            for (int i = 0; i < extraCount; i++) {
                double yaw = (i == 0 ? -0.15 : 0.15);
                Vector angled = new Vector(
                        dir.getX() * Math.cos(yaw) - dir.getZ() * Math.sin(yaw),
                        dir.getY(),
                        dir.getX() * Math.sin(yaw) + dir.getZ() * Math.cos(yaw)
                ).multiply(speed);
                Arrow extra = player.launchProjectile(Arrow.class, angled);
                extra.setDamage(extraDmg * 0.5);
                extra.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                extra.setMetadata("MA_WIND_EXTRA_ARROW", new FixedMetadataValue(UpgradeCombatUtils.plugin(arena), true));
            }
            UpgradeCombatUtils.pushAway(victim, player.getLocation(), 0.7, 0.25);
            player.playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.8f, 1.3f);
        } else {
            shotHits.put(pid, count);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) shotHits.remove(player.getUniqueId());
    }
}
