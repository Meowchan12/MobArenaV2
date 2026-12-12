package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
 * #32 Shockwave Totem: Periodically repels crowded mobs around the player and applies Weakness.
 */
public class ShockwaveTotemUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SHOCKWAVE_TOTEM";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        UUID pid = player.getUniqueId();
        if (now < cooldowns.getOrDefault(pid, 0L)) return;

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 10.0) * 1000L);
        cooldowns.put(pid, now + cdMs);

        double rad = data.getStat("radius", level, 3.5);
        double dmg = data.getStat("wave-damage", level, 0.0);
        int amp = data.getStatInt("weakness-amplifier", level, 0);
        int ticks = (int) (data.getStat("weakness-seconds", level, 2.0) * 20);

        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.6, 0), 20, 1.5, 0.2, 1.5, 0.1);
        player.playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.8f, 0.8f);

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), rad, null)) {
            UpgradeCombatUtils.pushAway(mob, player.getLocation(), 0.75, 0.2);
            mob.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, ticks, amp, false, false));
            if (dmg > 0) {
                UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                        UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, dmg));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) cooldowns.remove(player.getUniqueId());
    }
}
