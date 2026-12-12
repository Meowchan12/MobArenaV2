package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #9: Ranger's Snare (Quicksilver Quiver + Pinning Shot).
 */
public class FusionRangersSnareUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "FUSION_RANGERS_SNARE";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;

        if (victim.hasPotionEffect(PotionEffectType.SLOWNESS)) {
            double bonus = data.getStat("slowed-bonus-percent", level, 18.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + bonus));
        }

        if (event.getDamager() instanceof Projectile) {
            int spdTicks = (int) (data.getStat("speed-seconds", level, 2.5) * 20);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, spdTicks, 1, false, false));

            if (ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("refund-chance", level, 60.0)) {
                player.getInventory().addItem(new ItemStack(Material.ARROW, 1));
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.4f, 1.8f);
            }
        }

        if (ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("pin-chance", level, 65.0)) {
            int ticks = (int) (data.getStat("pin-seconds", level, 2.2) * 20);
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks,
                    UpgradeCombatUtils.isBoss(victim) ? 1 : 4, false, false));
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 0.3, 0), 8, 0.2, 0.1, 0.2, 0.02);
        }
    }
}
