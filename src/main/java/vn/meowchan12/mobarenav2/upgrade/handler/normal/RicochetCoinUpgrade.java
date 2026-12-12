package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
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

/**
 * #16 Ricochet Coin: Periodically bounces shots onto nearby foes (prioritizing Witches) + Vault gold.
 */
public class RicochetCoinUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "RICOCHET_COIN";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (now < cooldowns.getOrDefault(pid, 0L)) return;

        double radius = data.getStat("radius", level, 6.0);
        List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), radius, victim);
        if (nearby.isEmpty()) return;

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 8.0) * 1000L);
        cooldowns.put(pid, now + cdMs);

        // Prioritize Support Witches then lowest HP targets
        nearby.sort(Comparator
                .comparing((LivingEntity m) -> !UpgradeCombatUtils.isSupportWitch(m))
                .thenComparingDouble(LivingEntity::getHealth));

        if (data.isSideEffectEnabled()) {
            double priMult = data.getSideEffect("primary-hit-multiplier", level, 0.75);
            event.setDamage(event.getDamage() * priMult);
        }

        int bounces = data.getStatInt("bounces", level, 1);
        double bounceDmg = data.getStat("bounce-damage", level, 10.0);
        double cash = data.getStat("vault-bonus", level, 50.0);

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        LivingEntity prev = victim;
        for (int i = 0; i < Math.min(bounces, nearby.size()); i++) {
            LivingEntity target = nearby.get(i);
            UpgradeCombatUtils.spawnParticleLine(prev.getLocation().add(0, 1.0, 0),
                    target.getLocation().add(0, 1.0, 0), Particle.ELECTRIC_SPARK, 8);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, target, player, arena, bounceDmg));
            prev = target;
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

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) cooldowns.remove(player.getUniqueId());
    }
}
