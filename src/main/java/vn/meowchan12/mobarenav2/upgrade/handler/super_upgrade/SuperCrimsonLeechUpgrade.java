package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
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
 * Super #7: SUPER: Crimson Leech (Purifies potion/apple penalty, 12% lifesteal 6 HP cap, 10 Abs shield overflow, kill burst).
 */
public class SuperCrimsonLeechUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastHealMs = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_CRIMSON_LEECH";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        long icdMs = (long) (data.getStat("icd-seconds", level, 0.25) * 1000L);
        if (now - lastHealMs.getOrDefault(player.getUniqueId(), 0L) < icdMs) return;
        lastHealMs.put(player.getUniqueId(), now);

        double pct = data.getStat("lifesteal-percent", level, 12.0) / 100.0;
        double cap = data.getStat("max-heal-per-hit", level, 6.0);
        double heal = Math.min(cap, event.getDamage() * pct);
        if (heal <= 0) return;

        double shieldCap = data.getStat("overheal-shield-cap", level, 10.0);
        UpgradeCombatUtils.healWithOverhealShield(player, heal, shieldCap);
        player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.8, 0), 3, 0.3, 0.3, 0.3, 0);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double burstDmg = data.getStat("kill-burst-damage", level, 10.0);
        double rad = data.getStat("kill-burst-radius", level, 3.5);
        victim.getWorld().spawnParticle(Particle.CRIMSON_SPORE, victim.getLocation().add(0, 1, 0), 20, 1.0, 0.5, 1.0, 0.05);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, burstDmg);
            }
        });
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) lastHealMs.remove(player.getUniqueId());
    }
}
