package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #21 (Prestige): Worldsplitter (SUPER: Keen Edge + Crater Slam).
 */
public class FusionWorldsplitterUpgrade implements UpgradeHandler {

    private final Set<UUID> struckMobs = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> slamCd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_WORLDSPLITTER";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double mult = 1.0 + data.getStat("damage-percent", level, 50.0) / 100.0;

        if (struckMobs.add(victim.getUniqueId())) {
            AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
            double thresh = data.getStat("first-strike-hp-threshold", level, 85.0) / 100.0;
            if (maxHp > 0 && (victim.getHealth() / maxHp) >= thresh) {
                mult += data.getStat("first-strike-bonus", level, 40.0) / 100.0;
            }
        }

        double dmg = event.getDamage() * mult;
        event.setDamage(dmg);

        if (event.getDamager() instanceof Projectile) return;

        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (player.getFallDistance() > 0.6f && now >= slamCd.getOrDefault(pid, 0L)) {
            slamCd.put(pid, now + (long) (data.getStat("slam-cooldown-seconds", level, 3.0) * 1000L));
            double slamRad = data.getStat("slam-radius", level, 4.8);
            double slamDmg = dmg * (data.getStat("slam-damage-percent", level, 100.0) / 100.0);
            int stunTicks = (int) (data.getStat("stun-seconds", level, 1.2) * 20);

            victim.getWorld().spawnParticle(Particle.EXPLOSION, victim.getLocation().add(0, 0.4, 0), 4);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.9f);
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), slamRad, victim)) {
                mob.damage(slamDmg, player);
                UpgradeCombatUtils.pushAway(mob, victim.getLocation(), 0.7, 0.35);
                if (!UpgradeCombatUtils.isBoss(mob)) {
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, stunTicks, 10, false, false));
                }
            }
            return;
        }

        double cleaveRad = data.getStat("cleave-radius", level, 4.2);
        double cleaveDmg = dmg * (data.getStat("cleave-percent", level, 55.0) / 100.0);
        victim.getWorld().spawnParticle(Particle.SWEEP_ATTACK, victim.getLocation().add(0, 1, 0), 3);
        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), cleaveRad, victim)) {
            mob.damage(cleaveDmg, player);
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (victim != null) struckMobs.remove(victim.getUniqueId());
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) slamCd.remove(player.getUniqueId());
        if (arena == null || arena.getActivePlayers().isEmpty()) struckMobs.clear();
    }
}
