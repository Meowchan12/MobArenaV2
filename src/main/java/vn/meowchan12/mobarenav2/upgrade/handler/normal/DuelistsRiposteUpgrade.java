package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #8 Duelist's Riposte: Blocking or dodging primes an empowered counterattack within 2s.
 */
public class DuelistsRiposteUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> riposteWindowExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldownExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "DUELISTS_RIPOSTE";
    }

    @Override
    public void onShieldBlockOrDodge(Player player, LivingEntity attacker, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        if (now < cooldownExpiry.getOrDefault(player.getUniqueId(), 0L)) return;

        long windowMs = (long) (data.getStat("window-seconds", level, 2.0) * 1000L);
        riposteWindowExpiry.put(player.getUniqueId(), now + windowMs);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.8f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long readyUntil = riposteWindowExpiry.get(uuid);

        if (readyUntil != null && now <= readyUntil) {
            riposteWindowExpiry.remove(uuid);
            long cdMs = (long) (data.getStat("cooldown-seconds", level, 5.0) * 1000L);
            cooldownExpiry.put(uuid, now + cdMs);

            double bonus = data.getStat("riposte-bonus-percent", level, 30.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + bonus));

            double heal = data.getStat("riposte-heal", level, 0.0);
            if (heal > 0) UpgradeCombatUtils.healPlayer(player, heal);

            double stunSec = data.getStat("stun-seconds", level, 0.0);
            if (stunSec > 0 && !UpgradeCombatUtils.isBoss(victim)) {
                int ticks = (int) (stunSec * 20);
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 10, false, false));
                victim.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, ticks, 5, false, false));
            }

            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1.0, 0), 15, 0.3, 0.3, 0.3, 0.15);
            player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.6f);
            return;
        }

        if (data.isSideEffectEnabled()) {
            long cdUntil = cooldownExpiry.getOrDefault(uuid, 0L);
            if (now < cdUntil) {
                double pen = data.getSideEffect("cooldown-damage-penalty-percent", level, 6.0) / 100.0;
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
            }
            if (player.isBlocking()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 0, false, false));
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        riposteWindowExpiry.remove(player.getUniqueId());
        cooldownExpiry.remove(player.getUniqueId());
    }
}
