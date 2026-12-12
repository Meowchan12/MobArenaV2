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
 * #18 Dwarven Plate: Flat % damage reduction & Knockback resistance; side-effect reduces Speed & Attack Speed.
 */
public class DwarvenPlateUpgrade implements UpgradeHandler {

    private static final String MOD_KB = "ma_dwarven_plate_kb";
    private static final String MOD_SPD = "ma_dwarven_plate_spd";
    private static final String MOD_AS = "ma_dwarven_plate_as";

    @Override
    public String getType() {
        return "DWARVEN_PLATE";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double kbRes = data.getStat("knockback-resist-percent", newLevel, 10.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB,
                kbRes, AttributeModifier.Operation.ADD_NUMBER);

        if (data.isSideEffectEnabled()) {
            double spdPen = data.getSideEffect("move-speed-penalty-percent", newLevel, 5.0) / 100.0;
            double asPen = data.getSideEffect("attack-speed-penalty-percent", newLevel, 4.0) / 100.0;
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                    -spdPen, AttributeModifier.Operation.ADD_SCALAR);
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS,
                    -asPen, AttributeModifier.Operation.ADD_SCALAR);
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double red = data.getStat("damage-reduction-percent", level, 6.0) / 100.0;
        event.setDamage(event.getDamage() * Math.max(0.30, 1.0 - red));
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
    }
}
