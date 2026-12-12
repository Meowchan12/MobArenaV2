package vn.meowchan12.mobarenav2.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;

import java.util.Set;

/**
 * [v8.4.10]: Dedicated combat/utility hook listener routing non-EntityDamageByEntity
 * events cleanly into UpgradeRegistry without bloating CombatPipeline.
 */
public class UpgradeCombatListener implements Listener {

    private static final Set<PotionEffectType> NEGATIVE_DEBUFFS = Set.of(
            PotionEffectType.BLINDNESS, PotionEffectType.SLOWNESS, PotionEffectType.POISON,
            PotionEffectType.WITHER, PotionEffectType.WEAKNESS, PotionEffectType.DARKNESS,
            PotionEffectType.NAUSEA, PotionEffectType.HUNGER
    );

    private final MobArenav2 plugin;
    private boolean applyingShortenedEffect = false;

    public UpgradeCombatListener(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || arena.getSpectators().contains(player.getUniqueId())) return;
        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchProjectileLaunch(event, player, arena);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerItemDamage(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();
        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || arena.getSpectators().contains(player.getUniqueId())) return;
        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchItemDamage(event, player, arena);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerRegainHealth(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || arena.getSpectators().contains(player.getUniqueId())) return;
        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchPlayerHeal(event, player, arena);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnvironmentalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent) return;
        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || arena.getSpectators().contains(player.getUniqueId())) return;
        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchEnvironmentalDamage(event, player, arena);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (applyingShortenedEffect) return;
        if (!(event.getEntity() instanceof Player player)) return;
        PotionEffect newEff = event.getNewEffect();
        if (newEff == null || !NEGATIVE_DEBUFFS.contains(newEff.getType())) return;
        if (event.getCause() == EntityPotionEffectEvent.Cause.PLUGIN && newEff.getDuration() <= 40) return;

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || arena.getSpectators().contains(player.getUniqueId())) return;
        if (plugin.getUpgradeRegistry() == null) return;

        double mult = plugin.getUpgradeRegistry().getCombinedDebuffDurationMultiplier(player, arena);
        if (mult >= 0.999) return;
        if (mult <= 0.01) {
            event.setCancelled(true);
            return;
        }

        int shortened = Math.max(1, (int) Math.round(newEff.getDuration() * mult));
        event.setCancelled(true);
        applyingShortenedEffect = true;
        try {
            player.addPotionEffect(new PotionEffect(
                    newEff.getType(), shortened, newEff.getAmplifier(),
                    newEff.isAmbient(), newEff.hasParticles(), newEff.hasIcon()
            ));
        } finally {
            applyingShortenedEffect = false;
        }
    }
}
