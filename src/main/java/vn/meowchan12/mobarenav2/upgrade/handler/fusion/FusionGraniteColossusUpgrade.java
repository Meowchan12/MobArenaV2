package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.attribute.AttributeInstance;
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
 * Fusion #11: Granite Colossus (Oakheart Vitality + Dwarven Plate).
 */
public class FusionGraniteColossusUpgrade implements UpgradeHandler {

    private static final String MOD_HP = "ma_fusion_granite_hp";
    private static final String MOD_KB = "ma_fusion_granite_kb";
    private static final String MOD_SPD = "ma_fusion_granite_spd";

    @Override
    public String getType() {
        return "FUSION_GRANITE_COLOSSUS";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP,
                data.getStat("bonus-hp", newLevel, 26.0), AttributeModifier.Operation.ADD_NUMBER);
        UpgradeCombatUtils.healPlayer(player, 10.0);
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB,
                data.getStat("knockback-resist-percent", newLevel, 60.0) / 100.0, AttributeModifier.Operation.ADD_NUMBER);
        double slow = data.getStat("move-speed-penalty-percent", newLevel, 6.0) / 100.0;
        if (slow > 0) {
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                    -slow, AttributeModifier.Operation.ADD_SCALAR);
        }
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double pct = data.getStat("wave-missing-heal-percent", level, 35.0) / 100.0;
        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double missing = Math.max(0.0, maxHp - player.getHealth());
        if (missing > 0) UpgradeCombatUtils.healPlayer(player, missing * pct);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double red = data.getStat("damage-reduction-percent", level, 26.0) / 100.0;
        event.setDamage(event.getDamage() * Math.max(0.3, 1.0 - red));
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_HP);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
    }
}
