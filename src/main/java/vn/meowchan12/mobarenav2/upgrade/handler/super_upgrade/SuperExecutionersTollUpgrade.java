package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * Super #5: SUPER: Executioner's Toll (Purifies high-HP penalty, +45% DMG <45% HP, Executes <15% mob / <8% Boss).
 */
public class SuperExecutionersTollUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "SUPER_EXECUTIONERS_TOLL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
        if (maxHp <= 0) return;

        double hpPct = (victim.getHealth() / maxHp) * 100.0;
        double lowThresh = data.getStat("low-hp-threshold", level, 45.0);
        if (hpPct < lowThresh) {
            event.setDamage(event.getDamage() * (1.0 + data.getStat("bonus-damage-percent", level, 45.0) / 100.0));
        }

        boolean isBoss = UpgradeCombatUtils.isBoss(victim);
        double execThresh = isBoss
                ? data.getStat("execute-boss-percent", level, 8.0)
                : data.getStat("execute-mob-percent", level, 15.0);

        if (hpPct <= execThresh) {
            event.setDamage(victim.getHealth() + 9999.0);
            victim.getWorld().strikeLightningEffect(victim.getLocation());
            victim.getWorld().spawnParticle(Particle.EXPLOSION, victim.getLocation().add(0, 1, 0), 3);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_WITHER_BREAK_BLOCK, 1.0f, 1.2f);

            double blastDmg = data.getStat("explosion-damage", level, 20.0);
            double blastRad = data.getStat("explosion-radius", level, 4.0);
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), blastRad, victim)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, blastDmg);
                }
            });
        }
    }
}
