package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #8: Trickshot Arsenal (Splinter Bolt + Ricochet Coin).
 */
public class FusionTrickshotArsenalUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> coinCooldown = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_TRICKSHOT_ARSENAL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        if (event.getDamager() instanceof Projectile
                && ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("splinter-chance", level, 80.0)) {
            double splitDmg = event.getDamage() * (data.getStat("shrapnel-damage-percent", level, 55.0) / 100.0);
            int maxT = data.getStatInt("splinter-targets", level, 3);
            List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 4.0, victim);
            for (int i = 0; i < Math.min(maxT, near.size()); i++) {
                LivingEntity t = near.get(i);
                t.damage(splitDmg, player);
                UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1, 0),
                        t.getLocation().add(0, 1, 0), Particle.CRIT, 6);
            }
        }

        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now >= coinCooldown.getOrDefault(pid, 0L)) {
            List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), 7.0, victim);
            if (!near.isEmpty()) {
                coinCooldown.put(pid, now + (long) (data.getStat("coin-cooldown-seconds", level, 4.5) * 1000L));
                near.sort(Comparator
                        .comparing((LivingEntity m) -> !UpgradeCombatUtils.isSupportWitch(m))
                        .thenComparingDouble(LivingEntity::getHealth));

                int bounces = data.getStatInt("coin-bounces", level, 3);
                double dmg = data.getStat("coin-damage", level, 24.0);
                double cash = data.getStat("coin-vault", level, 200.0);
                LivingEntity prev = victim;
                for (int i = 0; i < Math.min(bounces, near.size()); i++) {
                    LivingEntity t = near.get(i);
                    UpgradeCombatUtils.spawnParticleLine(prev.getLocation().add(0, 1, 0),
                            t.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 8);
                    UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                            UpgradeCombatUtils.dealTrueDamage(plugin, t, player, arena, dmg));
                    prev = t;
                }
                if (cash > 0 && plugin != null && plugin.getEconomy() != null) {
                    plugin.getEconomy().depositPlayer(player, cash);
                    if (arena != null) {
                        ArenaPlayerProfile prof = arena.getPlayerProfiles().get(pid);
                        if (prof != null) prof.addMidasGoldEarned(cash);
                    }
                }
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.9f);
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) coinCooldown.remove(player.getUniqueId());
    }
}
