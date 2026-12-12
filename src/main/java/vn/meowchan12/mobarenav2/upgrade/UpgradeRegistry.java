package vn.meowchan12.mobarenav2.upgrade;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.handler.fusion.*;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.CommandUpgrade;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.PotionEffectUpgrade;
import vn.meowchan12.mobarenav2.upgrade.handler.normal.*;
import vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade.*;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [v8.4.10 REFACTOR]: Centralized O(1) UpgradeHandler registry and safe lifecycle dispatcher.
 * Organized cleanly across Generic, Normal (40), Super (10), and Fusion (26) tiers.
 */
public class UpgradeRegistry {

    private final MobArenav2 plugin;
    private final Map<String, UpgradeHandler> handlers = new ConcurrentHashMap<>();

    private static final ThreadLocal<Boolean> IS_DISPATCHING_ATTACK = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> IS_DISPATCHING_DEFEND = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> IS_DISPATCHING_KILL = ThreadLocal.withInitial(() -> false);

    public static boolean isDispatchingAny() {
        return IS_DISPATCHING_ATTACK.get() || IS_DISPATCHING_DEFEND.get() || IS_DISPATCHING_KILL.get();
    }

    public UpgradeRegistry(MobArenav2 plugin) {
        this.plugin = plugin;
        registerDefaultHandlers();
    }

    public void registerDefaultHandlers() {
        registerGenericHandlers();
        registerNormalHandlers();
        registerSuperHandlers();
        registerFusionHandlers();
    }

    private void registerGenericHandlers() {
        registerHandler(new PotionEffectUpgrade());
        registerHandler(new CommandUpgrade());
    }

    private void registerNormalHandlers() {
        // Vanguard & Offense (#1 - #8)
        registerHandler(new KeenEdgeUpgrade());
        registerHandler(new HeartseekerUpgrade());
        registerHandler(new RelentlessFlurryUpgrade());
        registerHandler(new LongarmHalberdUpgrade());
        registerHandler(new ExecutionersTollUpgrade());
        registerHandler(new SunderArmorUpgrade());
        registerHandler(new CraterSlamUpgrade());
        registerHandler(new DuelistsRiposteUpgrade());

        // Marksman & Tactical Range (#9 - #16)
        registerHandler(new WindforceBowstringUpgrade());
        registerHandler(new SplinterBoltUpgrade());
        registerHandler(new BodkinPiercerUpgrade());
        registerHandler(new QuicksilverQuiverUpgrade());
        registerHandler(new FalconryMarkUpgrade());
        registerHandler(new PinningShotUpgrade());
        registerHandler(new ShatterflaskUpgrade());
        registerHandler(new RicochetCoinUpgrade());

        // Bulwark & Survivability (#17 - #24)
        registerHandler(new OakheartVitalityUpgrade());
        registerHandler(new DwarvenPlateUpgrade());
        registerHandler(new AegisPlatingUpgrade());
        registerHandler(new CrimsonLeechUpgrade());
        registerHandler(new PhoenixEmberUpgrade());
        registerHandler(new SpikedPauldronsUpgrade());
        registerHandler(new BastionStanceUpgrade());
        registerHandler(new GritAndMarrowUpgrade());

        // Alchemy, Elements & Control (#25 - #32)
        registerHandler(new CinderbladeUpgrade());
        registerHandler(new RimefrostSealUpgrade());
        registerHandler(new ArcCoilUpgrade());
        registerHandler(new VipersFangUpgrade());
        registerHandler(new GravityWellUpgrade());
        registerHandler(new HexbreakerSigilUpgrade());
        registerHandler(new SoulLinkUpgrade());
        registerHandler(new ShockwaveTotemUpgrade());

        // Utility, Mobility, Support & Economy (#33 - #40)
        registerHandler(new GaleStrideUpgrade());
        registerHandler(new PhantomStepUpgrade());
        registerHandler(new FieldMedicsLanternUpgrade());
        registerHandler(new WarlordsBannerUpgrade());
        registerHandler(new MidasPurseUpgrade());
        registerHandler(new TinkerersWhetstoneUpgrade());
        registerHandler(new ScavengersCharmUpgrade());
        registerHandler(new FortunesCoinUpgrade());
    }

    private void registerSuperHandlers() {
        registerHandler(new SuperKeenEdgeUpgrade());
        registerHandler(new SuperHeartseekerUpgrade());
        registerHandler(new SuperOverclockedFlurryUpgrade());
        registerHandler(new SuperWindforceBowstringUpgrade());
        registerHandler(new SuperExecutionersTollUpgrade());
        registerHandler(new SuperDwarvenPlateUpgrade());
        registerHandler(new SuperCrimsonLeechUpgrade());
        registerHandler(new SuperPhoenixEmberUpgrade());
        registerHandler(new SuperArcCoilUpgrade());
        registerHandler(new SuperTinkerersBlessingUpgrade());
    }

    private void registerFusionHandlers() {
        // Normal + Normal Fusions (#1 - #20)
        registerHandler(new FusionLonginusHalberdUpgrade());
        registerHandler(new FusionMercilessEdgeUpgrade());
        registerHandler(new FusionTempestWaltzUpgrade());
        registerHandler(new FusionCorrosionMaulUpgrade());
        registerHandler(new FusionEarthshakerTremorUpgrade());
        registerHandler(new FusionRoyalGuardUpgrade());
        registerHandler(new FusionBallistaLongbowUpgrade());
        registerHandler(new FusionTrickshotArsenalUpgrade());
        registerHandler(new FusionRangersSnareUpgrade());
        registerHandler(new FusionManticoreVenomUpgrade());
        registerHandler(new FusionGraniteColossusUpgrade());
        registerHandler(new FusionMirrorBulwarkUpgrade());
        registerHandler(new FusionUndyingThirstUpgrade());
        registerHandler(new FusionAshenHeartUpgrade());
        registerHandler(new FusionGlacialVortexUpgrade());
        registerHandler(new FusionStormbinderChainsUpgrade());
        registerHandler(new FusionMirageCloakUpgrade());
        registerHandler(new FusionCommandersStandardUpgrade());
        registerHandler(new FusionGoldenLedgerUpgrade());
        registerHandler(new FusionArtificersSatchelUpgrade());

        // Super + Normal Prestige Fusions (#21 - #26)
        registerHandler(new FusionWorldsplitterUpgrade());
        registerHandler(new FusionThunderfuryUpgrade());
        registerHandler(new FusionCycloneGreatbowUpgrade());
        registerHandler(new FusionDeathScytheUpgrade());
        registerHandler(new FusionMithrilBastionUpgrade());
        registerHandler(new FusionBloodlettersFangUpgrade());
    }

    public void registerHandler(UpgradeHandler handler) {
        if (handler == null || handler.getType() == null) return;
        handlers.put(handler.getType().toUpperCase(), handler);
    }

    public UpgradeHandler getHandler(String type) {
        return (type != null) ? handlers.get(type.toUpperCase()) : null;
    }

    public boolean hasHandler(String type) {
        return type != null && handlers.containsKey(type.toUpperCase());
    }

    public UpgradeHandler resolveHandler(UpgradeData data) {
        if (data == null) return null;
        UpgradeHandler h = getHandler(data.type);
        return (h != null) ? h : getHandler(data.id);
    }

    public void dispatchApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UpgradeHandler handler = resolveHandler(data);
        if (handler != null) {
            try {
                handler.onApply(player, newLevel, data, arena);
            } catch (Exception e) {
                plugin.getLogger().severe("[MobArenav2] Error applying upgrade " + data.id + ": " + e.getMessage());
            }
        }
    }

    public void dispatchWaveStart(Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;

        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) {
                try {
                    handler.onWaveStart(player, level, arena, data);
                } catch (Exception e) {
                    plugin.getLogger().warning("[MobArenav2] Error in onWaveStart for " + entry.getKey() + ": " + e.getMessage());
                }
            }
        }
    }

    public void dispatchWaveEnd(Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;

        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) {
                try {
                    handler.onWaveEnd(player, level, arena, data);
                } catch (Exception e) {
                    plugin.getLogger().warning("[MobArenav2] Error in onWaveEnd for " + entry.getKey() + ": " + e.getMessage());
                }
            }
        }
    }

    public void dispatchAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, Arena arena) {
        if (player == null || victim == null || arena == null) return;
        if (IS_DISPATCHING_ATTACK.get() || IS_DISPATCHING_DEFEND.get()) return;

        IS_DISPATCHING_ATTACK.set(true);
        try {
            ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
            if (profile == null) return;
            for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
                int level = entry.getValue();
                if (level <= 0) continue;
                UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
                UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
                if (handler != null) {
                    try {
                        handler.onAttack(event, player, victim, level, arena, data);
                    } catch (Exception e) {
                        plugin.getLogger().warning("[MobArenav2] Error in onAttack for " + entry.getKey() + ": " + e.getMessage());
                    }
                }
            }
        } finally {
            IS_DISPATCHING_ATTACK.set(false);
        }
    }

    public void dispatchDefend(EntityDamageEvent event, Player player, LivingEntity damager, Arena arena) {
        if (player == null || arena == null) return;
        if (IS_DISPATCHING_DEFEND.get()) return;

        IS_DISPATCHING_DEFEND.set(true);
        try {
            ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
            if (profile == null) return;
            for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
                int level = entry.getValue();
                if (level <= 0) continue;
                UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
                UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
                if (handler != null) {
                    try {
                        handler.onDefend(event, player, damager, level, arena, data);
                    } catch (Exception e) {
                        plugin.getLogger().warning("[MobArenav2] Error in onDefend for " + entry.getKey() + ": " + e.getMessage());
                    }
                }
            }
        } finally {
            IS_DISPATCHING_DEFEND.set(false);
        }
    }

    public void dispatchKill(Player player, LivingEntity victim, Arena arena) {
        if (player == null || victim == null || arena == null) return;
        if (IS_DISPATCHING_KILL.get()) return;

        IS_DISPATCHING_KILL.set(true);
        try {
            ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
            if (profile == null) return;
            for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
                int level = entry.getValue();
                if (level <= 0) continue;
                UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
                UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
                if (handler != null) {
                    try {
                        handler.onKill(player, victim, level, arena, data);
                    } catch (Exception e) {
                        plugin.getLogger().warning("[MobArenav2] Error in onKill for " + entry.getKey() + ": " + e.getMessage());
                    }
                }
            }
        } finally {
            IS_DISPATCHING_KILL.set(false);
        }
    }

    public void dispatchProjectileLaunch(ProjectileLaunchEvent event, Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) handler.onProjectileLaunch(event, player, level, arena, data);
        }
    }

    public void dispatchItemDamage(PlayerItemDamageEvent event, Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) handler.onItemDamage(event, player, level, arena, data);
        }
    }

    public void dispatchPlayerHeal(EntityRegainHealthEvent event, Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) handler.onPlayerHeal(event, player, level, arena, data);
        }
    }

    public void dispatchEnvironmentalDamage(EntityDamageEvent event, Player player, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) handler.onEnvironmentalDamage(event, player, level, arena, data);
        }
    }

    public void dispatchShieldBlockOrDodge(Player player, LivingEntity attacker, Arena arena) {
        if (player == null || arena == null) return;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) handler.onShieldBlockOrDodge(player, attacker, level, arena, data);
        }
    }

    public double getTotalBonusDodge(Player player, Arena arena) {
        if (player == null || arena == null) return 0.0;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return 0.0;
        double total = 0.0;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) total += handler.getBonusDodgeChance(player, level, arena, data);
        }
        return total;
    }

    public int getLowestMobIFrameTicks(Player player, Arena arena) {
        if (player == null || arena == null) return -1;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return -1;
        int best = -1;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) {
                int custom = handler.getCustomMobIFrameTicks(player, level, arena, data);
                if (custom >= 0 && (best < 0 || custom < best)) {
                    best = custom;
                }
            }
        }
        return best;
    }

    public double getTotalVaultMultiplierPercent(Player player, Arena arena) {
        if (player == null || arena == null) return 0.0;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return 0.0;
        double bonus = 0.0;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) bonus += handler.getVaultMultiplierPercent(player, level, data);
        }
        return bonus;
    }

    public double getTotalLuckBonus(Player player, Arena arena) {
        if (player == null || arena == null) return 0.0;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return 0.0;
        double luck = 0.0;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) luck += handler.getLuckBonus(player, level, data);
        }
        return luck;
    }

    public double getCombinedDebuffDurationMultiplier(Player player, Arena arena) {
        if (player == null || arena == null) return 1.0;
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null) return 1.0;
        double mult = 1.0;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            int level = entry.getValue();
            if (level <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            UpgradeHandler handler = (data != null) ? resolveHandler(data) : getHandler(entry.getKey());
            if (handler != null) {
                mult *= handler.getDebuffDurationMultiplier(player, level, data);
            }
        }
        return Math.max(0.0, Math.min(1.0, mult));
    }

    public void dispatchReset(Player player, Arena arena) {
        if (player == null) return;
        for (UpgradeHandler handler : new HashSet<>(handlers.values())) {
            try {
                handler.onReset(player, arena);
            } catch (Exception e) {
                plugin.getLogger().warning("[MobArenav2] Error resetting upgrade handler " + handler.getType() + ": " + e.getMessage());
            }
        }
    }

    public Collection<UpgradeHandler> getRegisteredHandlers() {
        return handlers.values();
    }

    public void clear() {
        handlers.clear();
    }
}
