package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Super #8: SUPER: Phoenix Ember (Purifies Ash penalty, -12% passive DMG, cheat-death 65% HP rebirth + 45 True DMG blast).
 */
public class SuperPhoenixEmberUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldownExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> invulnExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_PHOENIX_EMBER";
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        handleIncomingDamage(event, player, level, arena, data);
    }

    @Override
    public void onEnvironmentalDamage(EntityDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        handleIncomingDamage(event, player, level, arena, data);
    }

    private void handleIncomingDamage(EntityDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        if (now <= invulnExpiry.getOrDefault(pid, 0L)) {
            event.setCancelled(true);
            return;
        }

        double passiveRed = data.getStat("passive-reduction-percent", level, 12.0) / 100.0;
        event.setDamage(event.getDamage() * Math.max(0.4, 1.0 - passiveRed));

        if (player.getHealth() - event.getFinalDamage() <= 0 && now >= cooldownExpiry.getOrDefault(pid, 0L)) {
            event.setCancelled(true);

            long cdMs = (long) (data.getStat("cooldown-seconds", level, 90.0) * 1000L);
            long invMs = (long) (data.getStat("invuln-seconds", level, 2.5) * 1000L);
            cooldownExpiry.put(pid, now + cdMs);
            invulnExpiry.put(pid, now + invMs);

            AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
            double maxHp = (attr != null) ? attr.getValue() : 20.0;
            double healRatio = data.getStat("revive-heal-percent", level, 65.0) / 100.0;
            player.setHealth(Math.min(maxHp, Math.max(2.0, maxHp * healRatio)));
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 2, false, false));

            player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 40, 1.0, 1.0, 1.0, 0.2);
            player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 35, 1.5, 0.6, 1.5, 0.1);
            player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.2f);
            player.sendMessage("§6§l✦ [REBIRTH FLAME] §ePhoenix Ember saved you from fatal damage!");

            double blastDmg = data.getStat("shockwave-damage", level, 45.0);
            double blastRad = data.getStat("shockwave-radius", level, 7.0);
            MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(player.getLocation(), blastRad, null)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, blastDmg);
                    UpgradeCombatUtils.pushAway(mob, player.getLocation(), 1.1, 0.35);
                }
            });
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        cooldownExpiry.remove(player.getUniqueId());
        invulnExpiry.remove(player.getUniqueId());
    }
}
