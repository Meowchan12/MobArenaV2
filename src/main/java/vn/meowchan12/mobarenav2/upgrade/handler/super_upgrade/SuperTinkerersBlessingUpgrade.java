package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Super #10: SUPER: Tinkerer's Blessing (90% durability save, +150 wave repair, +10% DMG & -10% DMG taken, 25% Forge Shards).
 */
public class SuperTinkerersBlessingUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "SUPER_TINKERERS_BLESSING";
    }

    @Override
    public void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double chance = data.getStat("durability-save-chance", level, 90.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onWaveEnd(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        int amt = data.getStatInt("wave-repair-amount", level, 150);
        UpgradeCombatUtils.repairAllInventory(player, amt);
        if (arena != null) {
            ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
            if (prof != null) prof.addHephaestusRepairs(1);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.3f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double bonus = data.getStat("bonus-damage-percent", level, 10.0) / 100.0;
        event.setDamage(event.getDamage() * (1.0 + bonus));
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return;
        double red = data.getStat("bonus-reduction-percent", level, 10.0) / 100.0;
        event.setDamage(event.getDamage() * Math.max(0.4, 1.0 - red));
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        double chance = data.getStat("shard-drop-chance", level, 25.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) > chance) return;

        UpgradeCombatUtils.repairMostDamaged(player, 0.10);
        UpgradeCombatUtils.healPlayer(player, data.getStat("shard-heal", level, 3.0));
        if (arena != null) {
            ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
            if (prof != null) prof.addHephaestusRepairs(1);
        }
        UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1, 0),
                player.getLocation().add(0, 1, 0), Particle.WAX_ON, 6);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.4f, 1.8f);
    }
}
