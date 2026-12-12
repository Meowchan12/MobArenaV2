package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #1 Keen Edge: Boosts weapon damage; Lv.5 adds First Strike; side-effect increases damage taken.
 */
public class KeenEdgeUpgrade implements UpgradeHandler {

    private final Set<UUID> struckMobs = ConcurrentHashMap.newKeySet();

    @Override
    public String getType() {
        return "KEEN_EDGE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || data == null) return;
        double dmgBonus = data.getStat("damage-percent", level, 6.0 * level) / 100.0;
        double mult = 1.0 + dmgBonus;

        double firstStrikeBonus = data.getStat("first-strike-bonus", level, 0.0);
        if (firstStrikeBonus > 0 && struckMobs.add(victim.getUniqueId())) {
            AttributeInstance maxAttr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (maxAttr != null) ? maxAttr.getValue() : victim.getHealth();
            double threshold = data.getStat("first-strike-hp-threshold", level, 90.0) / 100.0;
            if (maxHp > 0 && (victim.getHealth() / maxHp) >= threshold) {
                mult += (firstStrikeBonus / 100.0);
                victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1.0, 0), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }
        event.setDamage(event.getDamage() * mult);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        double extraPct = data.getSideEffect("incoming-damage-percent", level, 5.0) / 100.0;
        if (extraPct > 0) {
            event.setDamage(event.getDamage() * (1.0 + extraPct));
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
