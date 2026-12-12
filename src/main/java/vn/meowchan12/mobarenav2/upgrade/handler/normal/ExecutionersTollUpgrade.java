package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * #5 Executioner's Toll: Bonus damage vs wounded foes (<40% HP); side-effect reduces damage vs >75% HP.
 */
public class ExecutionersTollUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "EXECUTIONERS_TOLL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || data == null) return;
        AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
        if (maxHp <= 0) return;

        double hpPct = (victim.getHealth() / maxHp) * 100.0;
        double lowThresh = data.getStat("low-hp-threshold", level, 40.0);
        if (hpPct < lowThresh) {
            double bonus = data.getStat("bonus-damage-percent", level, 10.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + bonus));
            return;
        }

        if (data.isSideEffectEnabled()) {
            double highThresh = data.getSideEffect("high-hp-threshold", level, 75.0);
            if (hpPct > highThresh) {
                double penalty = data.getSideEffect("high-hp-penalty-percent", level, 8.0) / 100.0;
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - penalty));
            }
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double speedPct = data.getStat("kill-speed-percent", level, 0.0);
        if (speedPct > 0) {
            int ticks = (int) (data.getStat("kill-speed-seconds", level, 2.0) * 20);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0, false, false));
        }
    }
}
