package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Super #6: SUPER: Dwarven Plate (Purifies speed penalties, -30% DMG taken, +75% KB res, +10 shield, 12s Bastion Guard).
 */
public class SuperDwarvenPlateUpgrade implements UpgradeHandler {

    private static final String MOD_KB = "ma_super_dwarven_kb";
    private final Map<UUID, Long> guardCooldown = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_DWARVEN_PLATE";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double kbRes = data.getStat("knockback-resist-percent", newLevel, 75.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB,
                kbRes, AttributeModifier.Operation.ADD_NUMBER);
        double shield = data.getStat("wave-shield-hp", newLevel, 10.0);
        if (player.getAbsorptionAmount() < shield) {
            player.setAbsorptionAmount(shield);
        }
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double shield = data.getStat("wave-shield-hp", level, 10.0);
        if (player.getAbsorptionAmount() < shield) {
            player.setAbsorptionAmount(shield);
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        double red = data.getStat("damage-reduction-percent", level, 30.0) / 100.0;
        double dmg = event.getDamage() * Math.max(0.3, 1.0 - red);

        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (now >= guardCooldown.getOrDefault(pid, 0L)) {
            long cdMs = (long) (data.getStat("guard-cooldown-seconds", level, 12.0) * 1000L);
            guardCooldown.put(pid, now + cdMs);
            double guardMit = data.getStat("guard-mitigation-percent", level, 60.0) / 100.0;
            dmg *= Math.max(0.1, 1.0 - guardMit);
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.45f, 1.6f);
        }
        event.setDamage(dmg);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) guardCooldown.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.KNOCKBACK_RESISTANCE, MOD_KB);
    }
}
