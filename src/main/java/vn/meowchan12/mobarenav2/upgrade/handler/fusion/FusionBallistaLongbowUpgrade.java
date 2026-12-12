package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.List;

/**
 * Fusion #7: Ballista Longbow (Windforce Bowstring + Bodkin Piercer).
 */
public class FusionBallistaLongbowUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "FUSION_BALLISTA_LONGBOW";
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double velBonus = data.getStat("velocity-bonus-percent", level, 55.0) / 100.0;
        event.getEntity().setVelocity(event.getEntity().getVelocity().multiply(1.0 + velBonus));
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile proj)) return;

        double mult = 1.0 + (data.getStat("projectile-damage-percent", level, 32.0) / 100.0);
        if (player.getLocation().distance(victim.getLocation()) >= 15.0) {
            mult += data.getStat("long-range-bonus-percent", level, 15.0) / 100.0;
        }
        double fullDmg = event.getDamage() * mult;
        event.setDamage(fullDmg);

        double armorPen = data.getStat("armor-ignore-percent", level, 55.0) / 100.0;
        double armor = 0.0;
        if (AttributeUtils.ARMOR != null) {
            AttributeInstance attr = victim.getAttribute(AttributeUtils.ARMOR);
            if (attr != null) armor = attr.getValue();
        }
        if (armor > 0) {
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            double trueBonus = Math.min(24.0, fullDmg * armorPen * 0.25);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, trueBonus));
        }

        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));

        int pierce = data.getStatInt("pierce-count", level, 3);
        double pierceRatio = data.getStat("pierce-damage-percent", level, 85.0) / 100.0;
        Vector dir = proj.getVelocity().clone();
        if (dir.lengthSquared() < 1e-4) dir = player.getLocation().getDirection();
        dir.normalize();

        List<LivingEntity> candidates = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 6.0, victim);
        int hit = 0;
        for (LivingEntity mob : candidates) {
            if (hit >= pierce) break;
            Vector toMob = mob.getLocation().toVector().subtract(victim.getLocation().toVector());
            if (toMob.lengthSquared() > 0.01 && toMob.clone().normalize().dot(dir) >= 0.4) {
                mob.damage(fullDmg * pierceRatio, player);
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));
                hit++;
            }
        }
    }
}
