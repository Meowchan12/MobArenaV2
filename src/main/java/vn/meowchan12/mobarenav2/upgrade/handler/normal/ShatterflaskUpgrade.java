package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #15 Shatterflask: Every N hits shatters an acid flask for AoE True DMG & Brittle vulnerability.
 */
public class ShatterflaskUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> hitCounter = new ConcurrentHashMap<>();
    private final Map<UUID, double[]> brittleMobs = new ConcurrentHashMap<>(); // [mult, expiryMs]

    @Override
    public String getType() {
        return "SHATTERFLASK";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        long now = System.currentTimeMillis();

        // Apply brittle damage boost if active on victim
        double[] brittle = brittleMobs.get(victim.getUniqueId());
        if (brittle != null) {
            if (now <= brittle[1]) {
                event.setDamage(event.getDamage() * brittle[0]);
            } else {
                brittleMobs.remove(victim.getUniqueId());
            }
        }

        UUID pid = player.getUniqueId();
        int count = hitCounter.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("hits-required", level, 6);
        if (count < req) {
            hitCounter.put(pid, count);
            return;
        }
        hitCounter.put(pid, 0);

        double radius = data.getStat("radius", level, 3.0);
        double trueDmg = data.getStat("aoe-true-damage", level, 6.0);
        double vulnMult = 1.0 + (data.getStat("vulnerability-percent", level, 8.0) / 100.0);
        long vulnExp = now + (long) (data.getStat("vulnerability-seconds", level, 4.0) * 1000L);

        victim.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, victim.getLocation().add(0, 1.0, 0), 20, 1.2, 0.5, 1.2, 0.1);
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 0.9f, 1.2f);

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
            UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, trueDmg);
            brittleMobs.put(victim.getUniqueId(), new double[]{vulnMult, vulnExp});
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), radius, victim)) {
                UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, trueDmg);
                brittleMobs.put(mob.getUniqueId(), new double[]{vulnMult, vulnExp});
            }
        });

        if (data.isSideEffectEnabled()) {
            double selfDist = data.getSideEffect("splash-self-distance", level, 2.0);
            double selfDmg = data.getSideEffect("self-damage", level, 1.5);
            if (selfDmg > 0 && player.getLocation().distance(victim.getLocation()) < selfDist && player.getHealth() > 2.5) {
                player.setHealth(Math.max(1.0, player.getHealth() - selfDmg));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) hitCounter.remove(player.getUniqueId());
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            brittleMobs.clear();
        }
    }
}
