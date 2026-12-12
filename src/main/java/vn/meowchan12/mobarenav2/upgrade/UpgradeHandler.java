package vn.meowchan12.mobarenav2.upgrade;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;

/**
 * [v8.4.10]: Unified Roguelike Upgrade lifecycle contract with decoupled combat/utility capabilities.
 */
public interface UpgradeHandler {

    String getType();

    default void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {}

    default void onWaveStart(Player player, int level, Arena arena) {}

    default void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        onWaveStart(player, level, arena);
    }

    default void onWaveEnd(Player player, int level, Arena arena, UpgradeData data) {}

    default void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena) {}

    default void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        onAttack(event, player, victim, level, arena);
    }

    default void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena) {}

    default void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        onDefend(event, player, damager, level, arena);
    }

    default void onKill(Player player, LivingEntity victim, int level, Arena arena) {}

    default void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        onKill(player, victim, level, arena);
    }

    default void onProjectileLaunch(ProjectileLaunchEvent event, Player player, int level, Arena arena, UpgradeData data) {}

    default void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {}

    default void onPlayerHeal(EntityRegainHealthEvent event, Player player, int level, Arena arena, UpgradeData data) {}

    default void onEnvironmentalDamage(EntityDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {}

    default void onShieldBlockOrDodge(Player player, LivingEntity attacker, int level, Arena arena, UpgradeData data) {}

    default double getBonusDodgeChance(Player player, int level, Arena arena, UpgradeData data) {
        return 0.0;
    }

    default int getCustomMobIFrameTicks(Player player, int level, Arena arena, UpgradeData data) {
        return -1;
    }

    default double getVaultMultiplierPercent(Player player, int level, UpgradeData data) {
        return 0.0;
    }

    default double getLuckBonus(Player player, int level, UpgradeData data) {
        return 0.0;
    }

    default double getDebuffDurationMultiplier(Player player, int level, UpgradeData data) {
        return 1.0;
    }

    default void onReset(Player player, Arena arena) {}
}
