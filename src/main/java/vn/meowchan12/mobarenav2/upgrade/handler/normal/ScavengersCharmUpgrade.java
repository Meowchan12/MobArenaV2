package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * #39 Scavenger's Charm: Defeated mobs drop magnetic Supply Wisps restoring HP, Food, and Arrows.
 */
public class ScavengersCharmUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "SCAVENGERS_CHARM";
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double chance = data.getStat("drop-chance", level, 20.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        double maxRad = data.getStat("magnet-radius", level, 12.0);
        if (player.getLocation().distanceSquared(victim.getLocation()) > maxRad * maxRad) return;

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        Location start = victim.getLocation().add(0, 1.0, 0);
        double healAmt = data.getStat("heal-amount", level, 2.0);
        int foodAmt = data.getStatInt("food-amount", level, 2);
        int arrows = data.getStatInt("arrow-refund", level, 1);
        int spdTicks = (int) (data.getStat("speed-seconds", level, 0.0) * 20);

        new BukkitRunnable() {
            final Location orbLoc = start.clone();
            int steps = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || steps++ > 25) {
                    cancel();
                    return;
                }
                Location target = player.getLocation().add(0, 1.0, 0);
                if (!orbLoc.getWorld().equals(target.getWorld()) || orbLoc.distanceSquared(target) <= 2.25) {
                    UpgradeCombatUtils.healPlayer(player, healAmt);
                    player.setFoodLevel(Math.min(20, player.getFoodLevel() + foodAmt));
                    player.setSaturation(Math.min(20f, player.getSaturation() + foodAmt));
                    if (arrows > 0 && hasRangedWeapon(player)) {
                        player.getInventory().addItem(new ItemStack(Material.ARROW, arrows));
                    }
                    if (spdTicks > 0) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, spdTicks, 0, false, false));
                    }
                    if (arena != null) {
                        ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
                        if (prof != null) prof.addSoulHarvesterSouls(1);
                    }
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
                    cancel();
                    return;
                }
                orbLoc.add(target.toVector().subtract(orbLoc.toVector()).normalize().multiply(1.4));
                orbLoc.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, orbLoc, 2, 0.05, 0.05, 0.05, 0);
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    private boolean hasRangedWeapon(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;
            Material m = item.getType();
            if (m == Material.BOW || m == Material.CROSSBOW) return true;
        }
        return false;
    }
}
