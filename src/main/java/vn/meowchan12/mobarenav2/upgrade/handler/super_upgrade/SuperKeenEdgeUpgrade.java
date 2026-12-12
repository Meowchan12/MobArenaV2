package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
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
 * Super #1: SUPER: Keen Edge (Purifies incoming DMG penalty, +42% DMG, +35% First Strike, 45% Cleave 4m).
 */
public class SuperKeenEdgeUpgrade implements UpgradeHandler {

    private final Set<UUID> struckMobs = ConcurrentHashMap.newKeySet();

    @Override
    public String getType() {
        return "SUPER_KEEN_EDGE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double mult = 1.0 + (data.getStat("damage-percent", level, 42.0) / 100.0);

        if (struckMobs.add(victim.getUniqueId())) {
            AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
            double thresh = data.getStat("first-strike-hp-threshold", level, 85.0) / 100.0;
            if (maxHp > 0 && (victim.getHealth() / maxHp) >= thresh) {
                mult += data.getStat("first-strike-bonus", level, 35.0) / 100.0;
                victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 12, 0.3, 0.3, 0.3, 0.1);
            }
        }
        double newDmg = event.getDamage() * mult;
        event.setDamage(newDmg);

        if (!(event.getDamager() instanceof Projectile)) {
            double rad = data.getStat("cleave-radius", level, 4.0);
            double cleaveDmg = newDmg * (data.getStat("cleave-percent", level, 45.0) / 100.0);
            player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, victim.getLocation().add(0, 1.0, 0), 2);
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                mob.damage(cleaveDmg, player);
            }
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (victim != null) struckMobs.remove(victim.getUniqueId());
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            struckMobs.clear();
        }
    }
}
