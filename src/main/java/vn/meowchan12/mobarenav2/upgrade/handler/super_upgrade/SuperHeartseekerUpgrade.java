package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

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
import java.util.concurrent.ThreadLocalRandom;

/**
 * Super #2: SUPER: Heartseeker (Purifies non-crit penalty, 42% Crit at 2.1x, Vital Rend +5% Current HP True DMG & heal).
 */
public class SuperHeartseekerUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastRendIcd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_HEARTSEEKER";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double chance = data.getStat("crit-chance", level, 42.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        double critMult = data.getStat("crit-multiplier", level, 2.10);
        event.setDamage(event.getDamage() * critMult);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 1.4f);
        victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1.0, 0), 20, 0.3, 0.3, 0.3, 0.15);

        long now = System.currentTimeMillis();
        long icdMs = (long) (data.getStat("icd-seconds", level, 0.8) * 1000L);
        if (now - lastRendIcd.getOrDefault(player.getUniqueId(), 0L) >= icdMs) {
            lastRendIcd.put(player.getUniqueId(), now);
            double rendPct = data.getStat("vital-rend-percent", level, 5.0) / 100.0;
            double trueDmg = victim.getHealth() * rendPct;
            if (UpgradeCombatUtils.isBoss(victim)) {
                trueDmg = Math.min(data.getStat("vital-rend-boss-cap", level, 25.0), trueDmg);
            }
            double finalTrue = trueDmg;
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, finalTrue));

            UpgradeCombatUtils.healPlayer(player, data.getStat("crit-heal", level, 1.0));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) lastRendIcd.remove(player.getUniqueId());
    }
}
