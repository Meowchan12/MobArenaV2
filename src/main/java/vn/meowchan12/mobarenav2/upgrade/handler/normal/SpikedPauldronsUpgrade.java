package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #22 Spiked Pauldrons: Reflects melee damage & bursts AoE quills; side-effect takes extra ranged/magic damage.
 */
public class SpikedPauldronsUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> hitCount = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SPIKED_PAULDRONS";
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;

        boolean isProjectileOrMagic = event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE
                || event.getCause() == EntityDamageEvent.DamageCause.MAGIC
                || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || (event instanceof EntityDamageByEntityEvent edbe && edbe.getDamager() instanceof org.bukkit.entity.Projectile);

        if (isProjectileOrMagic && data.isSideEffectEnabled()) {
            double vuln = data.getSideEffect("ranged-magic-vulnerability-percent", level, 10.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + vuln));
            return;
        }

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        if (damager != null && damager.isValid() && !damager.isDead() && !isProjectileOrMagic) {
            double pct = data.getStat("reflect-percent", level, 15.0) / 100.0;
            double minDmg = data.getStat("min-reflect-damage", level, 2.0);
            double reflect = Math.max(minDmg, event.getFinalDamage() * pct);
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, damager, player, arena, reflect));
        }

        UUID pid = player.getUniqueId();
        int cur = hitCount.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("hits-for-burst", level, 5);
        if (cur >= req) {
            hitCount.put(pid, 0);
            double burstDmg = data.getStat("burst-damage", level, 8.0);
            double rad = data.getStat("burst-radius", level, 3.5);
            player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 25, 1.5, 0.5, 1.5, 0.1);
            player.playSound(player.getLocation(), Sound.ENTITY_ARROW_HIT, 0.9f, 0.6f);

            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, burstDmg);
                    if (level >= 3) {
                        mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, level >= 4 ? 1 : 0, false, false));
                    }
                }
            });
        } else {
            hitCount.put(pid, cur);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) hitCount.remove(player.getUniqueId());
    }
}
