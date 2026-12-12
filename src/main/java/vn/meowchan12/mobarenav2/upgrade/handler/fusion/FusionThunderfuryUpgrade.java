package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #22 (Prestige): Thunderfury (SUPER: Heartseeker + Arc Coil).
 */
public class FusionThunderfuryUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> rendIcd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_THUNDERFURY";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        boolean isCrit = ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("crit-chance", level, 45.0);
        double hitDmg = event.getDamage();
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        if (isCrit) {
            hitDmg *= data.getStat("crit-multiplier", level, 2.25);
            event.setDamage(hitDmg);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 1.4f);
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 22, 0.35, 0.35, 0.35, 0.15);

            long now = System.currentTimeMillis();
            long icdMs = (long) (data.getStat("icd-seconds", level, 0.6) * 1000L);
            if (now - rendIcd.getOrDefault(player.getUniqueId(), 0L) >= icdMs) {
                rendIcd.put(player.getUniqueId(), now);
                double trueDmg = victim.getHealth() * (data.getStat("vital-rend-percent", level, 6.0) / 100.0);
                if (UpgradeCombatUtils.isBoss(victim)) {
                    trueDmg = Math.min(data.getStat("vital-rend-boss-cap", level, 30.0), trueDmg);
                }
                double finalTrue = trueDmg;
                UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                        UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, finalTrue));
                UpgradeCombatUtils.healPlayer(player, data.getStat("crit-heal", level, 1.5));
            }
        }

        boolean fireChain = isCrit || ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("normal-chain-chance", level, 40.0);
        if (fireChain) {
            double rad = data.getStat("chain-radius", level, 6.5);
            int maxT = data.getStatInt("chain-targets", level, 5);
            double arcDmg = hitDmg * (data.getStat("chain-damage-percent", level, 60.0) / 100.0);

            List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim);
            LivingEntity prev = victim;
            for (int i = 0; i < Math.min(maxT, near.size()); i++) {
                LivingEntity target = near.get(i);
                target.damage(arcDmg, player);
                UpgradeCombatUtils.spawnParticleLine(prev.getLocation().add(0, 1, 0),
                        target.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 9);
                prev = target;
            }
            if (!near.isEmpty()) {
                victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.45f, 1.7f);
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) rendIcd.remove(player.getUniqueId());
    }
}
