package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * #33 Gale Stride: Movement speed, fall mitigation & Lv.3 Dodge; side-effect increases knockback & -2 Max HP at Lv.3.
 */
public class GaleStrideUpgrade implements UpgradeHandler {

    private static final String MOD_SPD = "ma_gale_stride_spd";
    private static final String MOD_HP = "ma_gale_stride_hp_pen";

    @Override
    public String getType() {
        return "GALE_STRIDE";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double spd = data.getStat("move-speed-percent", newLevel, 10.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                spd, AttributeModifier.Operation.ADD_SCALAR);

        if (data.isSideEffectEnabled()) {
            double hpPen = data.getSideEffect("max-hp-penalty", newLevel, 0.0);
            if (hpPen > 0) {
                UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP,
                        -hpPen, AttributeModifier.Operation.ADD_NUMBER);
            } else {
                UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP);
            }
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP);
        }
    }

    @Override
    public void onEnvironmentalDamage(EntityDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        double fallRed = data.getStat("fall-reduction-percent", level, 40.0) / 100.0;
        if (fallRed >= 1.0) {
            event.setCancelled(true);
        } else {
            event.setDamage(event.getDamage() * Math.max(0.0, 1.0 - fallRed));
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || !data.isSideEffectEnabled()) return;
        double extraKb = data.getSideEffect("extra-knockback-percent", level, 15.0) / 100.0;
        UpgradeCombatUtils.scheduleNextTick(UpgradeCombatUtils.plugin(arena), () -> {
            if (player.isOnline()) {
                player.setVelocity(player.getVelocity().multiply(1.0 + extraKb));
            }
        });
    }

    @Override
    public double getBonusDodgeChance(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return 0.0;
        return data.getStat("dodge-chance", level, 0.0);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP);
    }
}
