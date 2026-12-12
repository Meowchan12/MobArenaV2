package vn.meowchan12.mobarenav2.upgrade.handler.normal;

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
 * #11 Bodkin Piercer: Pierces lined-up mobs and bypasses armor; side-effect slows arrow velocity.
 */
public class BodkinPiercerUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "BODKIN_PIERCER";
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        double velPen = data.getSideEffect("velocity-penalty-percent", level, 10.0) / 100.0;
        if (velPen > 0) {
            event.getEntity().setVelocity(event.getEntity().getVelocity().multiply(Math.max(0.5, 1.0 - velPen)));
        }
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile proj)) return;

        // Armor ignore bonus True DMG
        double penPct = data.getStat("armor-ignore-percent", level, 15.0) / 100.0;
        double armor = 0.0;
        if (AttributeUtils.ARMOR != null) {
            AttributeInstance armorAttr = victim.getAttribute(AttributeUtils.ARMOR);
            if (armorAttr != null) armor = armorAttr.getValue();
        }
        double bonusTrue = (armor > 0) ? Math.min(18.0, event.getDamage() * penPct * 0.25) : 0.0;
        if (bonusTrue > 0) {
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, bonusTrue));
        }

        // Pierce targets behind victim along arrow trajectory
        int pierceCount = data.getStatInt("pierce-count", level, 1);
        double piercePct = data.getStat("pierce-damage-percent", level, 55.0) / 100.0;
        double slowSec = data.getStat("slow-seconds", level, 0.0);
        Vector dir = proj.getVelocity().clone();
        if (dir.lengthSquared() < 1e-4) dir = player.getLocation().getDirection();
        dir.normalize();

        List<LivingEntity> candidates = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 5.0, victim);
        int hit = 0;
        for (LivingEntity mob : candidates) {
            if (hit >= pierceCount) break;
            Vector toMob = mob.getLocation().toVector().subtract(victim.getLocation().toVector());
            if (toMob.lengthSquared() > 0.01 && toMob.clone().normalize().dot(dir) >= 0.45) {
                mob.damage(event.getDamage() * piercePct, player);
                if (slowSec > 0) {
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (slowSec * 20), 0, false, false));
                }
                hit++;
            }
        }
    }
}
