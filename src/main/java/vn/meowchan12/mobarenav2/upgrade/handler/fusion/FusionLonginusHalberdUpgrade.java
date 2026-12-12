package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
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

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #1: Longinus Halberd (Longarm Halberd + Keen Edge).
 */
public class FusionLonginusHalberdUpgrade implements UpgradeHandler {

    private static final String MOD_REACH = "ma_fusion_longinus_reach";
    private final Set<UUID> struckMobs = ConcurrentHashMap.newKeySet();

    @Override
    public String getType() {
        return "FUSION_LONGINUS_HALBERD";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double bonusReach = data.getStat("bonus-reach", newLevel, 1.25);
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ENTITY_INTERACTION_RANGE, MOD_REACH,
                bonusReach, AttributeModifier.Operation.ADD_NUMBER);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.4f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double mult = 1.0 + (data.getStat("damage-percent", level, 36.0) / 100.0);

        if (struckMobs.add(victim.getUniqueId())) {
            AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
            double thresh = data.getStat("first-strike-hp-threshold", level, 85.0) / 100.0;
            if (maxHp > 0 && (victim.getHealth() / maxHp) >= thresh) {
                mult += data.getStat("first-strike-bonus", level, 25.0) / 100.0;
            }
        }
        double dmg = event.getDamage() * mult;
        event.setDamage(dmg);

        if (!(event.getDamager() instanceof Projectile)) {
            double minDist = data.getStat("sweep-min-distance", level, 3.0);
            if (player.getLocation().distance(victim.getLocation()) >= minDist) {
                double rad = data.getStat("sweep-radius", level, 3.5);
                double sweepDmg = dmg * (data.getStat("sweep-percent", level, 50.0) / 100.0);
                victim.getWorld().spawnParticle(Particle.SWEEP_ATTACK, victim.getLocation().add(0, 1, 0), 3);
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                    mob.damage(sweepDmg, player);
                }
            }
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (victim != null) struckMobs.remove(victim.getUniqueId());
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ENTITY_INTERACTION_RANGE, MOD_REACH);
        if (arena == null || arena.getActivePlayers().isEmpty()) struckMobs.clear();
    }
}
