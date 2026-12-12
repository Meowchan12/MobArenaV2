package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #21 Phoenix Ember: Emergency low-HP heal + Resistance; side-effect inflicts temporary Ash damage penalty afterward.
 */
public class PhoenixEmberUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldownExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, long[]> ashWindow = new ConcurrentHashMap<>(); // [startMs, endMs]

    @Override
    public String getType() {
        return "PHOENIX_EMBER";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || !data.isSideEffectEnabled()) return;
        long[] ash = ashWindow.get(player.getUniqueId());
        if (ash != null) {
            long now = System.currentTimeMillis();
            if (now >= ash[0] && now <= ash[1]) {
                double pen = data.getSideEffect("ash-debuff-damage-penalty-percent", level, 10.0) / 100.0;
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
            } else if (now > ash[1]) {
                ashWindow.remove(player.getUniqueId());
            }
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (now < cooldownExpiry.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double trigRatio = data.getStat("trigger-hp-percent", level, 30.0) / 100.0;
        double projected = Math.max(0.0, player.getHealth() - event.getFinalDamage());
        if ((projected / maxHp) > trigRatio) return;

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 50.0) * 1000L);
        cooldownExpiry.put(pid, now + cdMs);

        double heal = data.getStat("instant-heal", level, 4.0);
        int buffTicks = (int) (data.getStat("buff-seconds", level, 4.0) * 20);
        int resAmp = data.getStatInt("resistance-amplifier", level, 0);

        UpgradeCombatUtils.healPlayer(player, heal);
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, buffTicks, resAmp, false, false));
        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 30, 0.8, 0.5, 0.8, 0.08);
        player.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.2f);

        double kbRad = data.getStat("knockback-radius", level, 0.0);
        if (kbRad > 0) {
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), kbRad, null)) {
                if (level == 2) mob.setFireTicks(60);
                if (level >= 3) UpgradeCombatUtils.pushAway(mob, player.getLocation(), 0.9, 0.3);
            }
        }

        if (data.isSideEffectEnabled()) {
            long buffMs = buffTicks * 50L;
            long ashMs = (long) (data.getSideEffect("ash-debuff-seconds", level, 8.0) * 1000L);
            ashWindow.put(pid, new long[]{now + buffMs, now + buffMs + ashMs});
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        cooldownExpiry.remove(player.getUniqueId());
        ashWindow.remove(player.getUniqueId());
    }
}
