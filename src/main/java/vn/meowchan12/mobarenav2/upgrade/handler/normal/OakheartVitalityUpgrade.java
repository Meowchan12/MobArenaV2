package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * #17 Oakheart Vitality: +Max HP & Lv.5 wave heal; side-effect slightly slows movement.
 */
public class OakheartVitalityUpgrade implements UpgradeHandler {

    private static final String MOD_HP = "ma_oakheart_hp";
    private static final String MOD_SPD = "ma_oakheart_spd_pen";

    @Override
    public String getType() {
        return "OAKHEART_VITALITY";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double bonusHp = data.getStat("bonus-hp", newLevel, newLevel * 4.0);
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP,
                bonusHp, AttributeModifier.Operation.ADD_NUMBER);
        UpgradeCombatUtils.healPlayer(player, 4.0);

        if (data.isSideEffectEnabled()) {
            double spdPen = data.getSideEffect("move-speed-penalty-percent", newLevel, 4.0) / 100.0;
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                    -spdPen, AttributeModifier.Operation.ADD_SCALAR);
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
        }
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double pct = data.getStat("wave-missing-heal-percent", level, 0.0) / 100.0;
        if (pct > 0) {
            AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (attr != null) ? attr.getValue() : 20.0;
            double missing = Math.max(0.0, maxHp - player.getHealth());
            if (missing > 0) UpgradeCombatUtils.healPlayer(player, missing * pct);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
    }
}
