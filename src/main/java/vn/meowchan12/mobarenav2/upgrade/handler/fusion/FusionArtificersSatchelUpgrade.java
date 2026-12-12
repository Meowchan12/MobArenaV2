package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemDamageEvent;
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
 * Fusion #20: Artificer's Satchel (Tinkerer's Whetstone + Scavenger's Charm).
 */
public class FusionArtificersSatchelUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "FUSION_ARTIFICERS_SATCHEL";
    }

    @Override
    public void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        if (ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("durability-save-chance", level, 70.0)) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onWaveEnd(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UpgradeCombatUtils.repairAllInventory(player, data.getStatInt("wave-repair-amount", level, 75));
        if (arena != null) {
            ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
            if (prof != null) prof.addHephaestusRepairs(1);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.5f, 1.5f);
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        if (ThreadLocalRandom.current().nextDouble(100.0) > data.getStat("drop-chance", level, 50.0)) return;

        double maxRad = data.getStat("magnet-radius", level, 14.0);
        if (player.getLocation().distanceSquared(victim.getLocation()) > maxRad * maxRad) return;

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        Location start = victim.getLocation().add(0, 1.0, 0);
        double heal = data.getStat("heal-amount", level, 4.0);
        int food = data.getStatInt("food-amount", level, 4);
        int arrows = data.getStatInt("arrow-refund", level, 2);
        int repair = data.getStatInt("wisp-repair-amount", level, 4);

        new BukkitRunnable() {
            final Location orb = start.clone();
            int steps = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || steps++ > 25) {
                    cancel();
                    return;
                }
                Location target = player.getLocation().add(0, 1.0, 0);
                if (!orb.getWorld().equals(target.getWorld()) || orb.distanceSquared(target) <= 2.25) {
                    UpgradeCombatUtils.healPlayer(player, heal);
                    player.setFoodLevel(Math.min(20, player.getFoodLevel() + food));
                    player.setSaturation(Math.min(20f, player.getSaturation() + food));
                    UpgradeCombatUtils.repairAllEquipment(player, repair);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, false, false));
                    if (arrows > 0 && hasRangedWeapon(player)) {
                        player.getInventory().addItem(new ItemStack(Material.ARROW, arrows));
                    }
                    if (arena != null) {
                        ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
                        if (prof != null) prof.addSoulHarvesterSouls(1);
                    }
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.7f);
                    cancel();
                    return;
                }
                orb.add(target.toVector().subtract(orb.toVector()).normalize().multiply(1.5));
                orb.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, orb, 2, 0.05, 0.05, 0.05, 0);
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
