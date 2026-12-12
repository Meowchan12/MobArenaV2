package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Super #4: SUPER: Windforce Bowstring (Purifies melee penalty, +60% vel, +35% Proj DMG, 3rd-shot Gale Volley).
 */
public class SuperWindforceBowstringUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> shotHits = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_WINDFORCE_BOWSTRING";
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double velBonus = data.getStat("velocity-bonus-percent", level, 60.0) / 100.0;
        event.getEntity().setVelocity(event.getEntity().getVelocity().multiply(1.0 + velBonus));
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile proj)) return;
        if (proj.hasMetadata("MA_WIND_EXTRA_ARROW")) return;

        double dmgBonus = data.getStat("projectile-damage-percent", level, 35.0) / 100.0;
        double fullDmg = event.getDamage() * (1.0 + dmgBonus);
        event.setDamage(fullDmg);

        UUID pid = player.getUniqueId();
        int count = shotHits.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("volley-every-shots", level, 3);
        if (count >= req) {
            shotHits.put(pid, 0);
            int extraCount = data.getStatInt("bonus-arrows", level, 2);
            double extraDmg = fullDmg * (data.getStat("bonus-arrow-damage-percent", level, 45.0) / 100.0);

            Vector dir = player.getLocation().getDirection().normalize();
            double speed = Math.max(1.8, proj.getVelocity().length());
            for (int i = 0; i < extraCount; i++) {
                double yawOffset = (i == 0 ? -0.14 : 0.14);
                Vector angled = rotateY(dir, yawOffset).multiply(speed);
                Arrow extra = player.launchProjectile(Arrow.class, angled);
                extra.setDamage(extraDmg * 0.5);
                extra.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                extra.setMetadata("MA_WIND_EXTRA_ARROW", new org.bukkit.metadata.FixedMetadataValue(UpgradeCombatUtils.plugin(arena), true));
            }
            UpgradeCombatUtils.pushAway(victim, player.getLocation(), 0.55, 0.2);
            player.playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.7f, 1.4f);
        } else {
            shotHits.put(pid, count);
        }
    }

    private Vector rotateY(Vector v, double angleRad) {
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        return new Vector(v.getX() * cos - v.getZ() * sin, v.getY(), v.getX() * sin + v.getZ() * cos);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) shotHits.remove(player.getUniqueId());
    }
}
