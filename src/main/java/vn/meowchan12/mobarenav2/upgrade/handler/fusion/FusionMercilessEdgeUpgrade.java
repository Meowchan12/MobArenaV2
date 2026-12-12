package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #2: Merciless Edge (Heartseeker + Executioner's Toll).
 */
public class FusionMercilessEdgeUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "FUSION_MERCILESS_EDGE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        AttributeInstance attr = victim.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : victim.getHealth();
        double hpPct = (maxHp > 0) ? (victim.getHealth() / maxHp) * 100.0 : 100.0;
        boolean lowHp = hpPct < data.getStat("low-hp-threshold", level, 45.0);

        double mult = 1.0;
        if (lowHp) {
            mult += data.getStat("low-hp-bonus-percent", level, 40.0) / 100.0;
        }

        double critChance = data.getStat("crit-chance", level, 36.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= critChance) {
            double critMult = lowHp
                    ? data.getStat("low-hp-crit-multiplier", level, 2.35)
                    : data.getStat("crit-multiplier", level, 2.0);
            mult *= critMult;
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 1.3f);
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 18, 0.3, 0.3, 0.3, 0.15);
        }
        event.setDamage(event.getDamage() * mult);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        int ticks = (int) (data.getStat("kill-speed-seconds", level, 2.5) * 20);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0, false, false));
    }
}
