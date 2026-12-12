package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #20 Crimson Leech: Capped reliable lifesteal + Lv.4 overheal shield; side-effect reduces external healing.
 */
public class CrimsonLeechUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> lastHealMs = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "CRIMSON_LEECH";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        long icdMs = (long) (data.getStat("icd-seconds", level, 0.4) * 1000L);
        if (now - lastHealMs.getOrDefault(player.getUniqueId(), 0L) < icdMs) return;
        lastHealMs.put(player.getUniqueId(), now);

        double pct = data.getStat("lifesteal-percent", level, 3.0) / 100.0;
        double cap = data.getStat("max-heal-per-hit", level, 1.5);
        double heal = Math.min(cap, event.getDamage() * pct);
        if (heal <= 0) return;

        double shieldCap = data.getStat("overheal-shield-cap", level, 0.0);
        UpgradeCombatUtils.healWithOverhealShield(player, heal, shieldCap);
        player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.8, 0), 2, 0.25, 0.25, 0.25, 0);
    }

    @Override
    public void onPlayerHeal(EntityRegainHealthEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        EntityRegainHealthEvent.RegainReason reason = event.getRegainReason();
        if (reason == EntityRegainHealthEvent.RegainReason.SATIATED
                || reason == EntityRegainHealthEvent.RegainReason.EATING
                || reason == EntityRegainHealthEvent.RegainReason.MAGIC
                || reason == EntityRegainHealthEvent.RegainReason.MAGIC_REGEN
                || reason == EntityRegainHealthEvent.RegainReason.REGEN) {
            double pen = data.getSideEffect("external-heal-penalty-percent", level, 25.0) / 100.0;
            event.setAmount(event.getAmount() * Math.max(0.2, 1.0 - pen));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) lastHealMs.remove(player.getUniqueId());
    }
}
