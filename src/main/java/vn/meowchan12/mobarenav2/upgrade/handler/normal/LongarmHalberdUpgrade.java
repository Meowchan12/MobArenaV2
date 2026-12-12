package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * #4 Longarm Halberd: Extends melee reach + tipper poke; side-effect penalizes point-blank hits (<1.8m).
 */
public class LongarmHalberdUpgrade implements UpgradeHandler {

    private static final String MOD_KEY = "ma_longarm_halberd_reach";

    @Override
    public String getType() {
        return "LONGARM_HALBERD";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double bonusReach = data.getStat("bonus-reach", newLevel, newLevel * 0.35);
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ENTITY_INTERACTION_RANGE, MOD_KEY,
                bonusReach, AttributeModifier.Operation.ADD_NUMBER);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 0.7f, 1.5f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (event.getDamager() instanceof Projectile) return;

        double dist = player.getLocation().distance(victim.getLocation());
        double tipperMin = data.getStat("tipper-min-distance", level, 3.3);
        double tipperBonus = data.getStat("tipper-bonus-percent", level, 0.0);
        if (tipperBonus > 0 && dist >= tipperMin) {
            event.setDamage(event.getDamage() * (1.0 + tipperBonus / 100.0));
            victim.getWorld().spawnParticle(Particle.SWEEP_ATTACK, victim.getLocation().add(0, 1.0, 0), 2);
            UpgradeCombatUtils.pushAway(victim, player.getLocation(), 0.45, 0.15);
            return;
        }

        if (data.isSideEffectEnabled()) {
            double closeDist = data.getSideEffect("close-range-threshold", level, 1.8);
            double closePenalty = data.getSideEffect("close-range-penalty-percent", level, 10.0) / 100.0;
            if (dist < closeDist && closePenalty > 0) {
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - closePenalty));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ENTITY_INTERACTION_RANGE, MOD_KEY);
    }
}
