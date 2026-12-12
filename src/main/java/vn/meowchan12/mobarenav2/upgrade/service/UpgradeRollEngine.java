package vn.meowchan12.mobarenav2.upgrade.service;

import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.WaveDraftRule;
import vn.meowchan12.mobarenav2.upgrade.UpgradeDraftType;
import vn.meowchan12.mobarenav2.upgrade.model.ClassRole;
import vn.meowchan12.mobarenav2.upgrade.model.FusionRecipeSpec;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * [v8.4.10]: Extracted smart upgrade roll engine.
 * Handles class-role weighted sampling, Super-replacement eligibility,
 * consumed-fusion exclusion, pity counters, and wave draft rates.
 */
public class UpgradeRollEngine {

    private final MobArenav2 plugin;

    public UpgradeRollEngine(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    public List<UpgradeData> buildEligiblePool(Player player, Arena arena, ArenaPlayerProfile profile, boolean superCapped) {
        List<UpgradeData> available = plugin.getUpgradeManager().getAvailableUpgrades();
        String playerClass = (profile != null) ? profile.getSelectedClass() : null;
        int maxSlots = plugin.getUpgradeManager().getMaxSlots(player, playerClass, arena);
        int usedSlots = (profile != null) ? plugin.getUpgradeManager().getUsedSlots(profile) : 0;
        boolean slotsFull = (usedSlots >= maxSlots);

        Set<String> consumedByFusions = collectConsumedComponents(profile);
        List<UpgradeData> pool = new ArrayList<>();

        for (UpgradeData data : available) {
            if (!data.enabled || data.isFusion()) continue;
            if (profile != null && profile.isBanished(data.id)) continue;

            int ownedLvl = (profile != null) ? profile.getUpgradeLevel(data.id) : 0;
            if (ownedLvl >= data.maxLevel) continue;

            // Do not re-offer ingredients already fused into an active Fusion card
            if (consumedByFusions.contains(data.id.toLowerCase())) continue;

            // If player already owns this Normal card's Super upgrade, lock the Normal version
            if (data.isNormal() && profile != null) {
                UpgradeData superVariant = plugin.getUpgradeManager().findSuperReplacing(data.id);
                if (superVariant != null && profile.getUpgradeLevel(superVariant.id) > 0) {
                    continue;
                }
            }

            if (data.isSuper() && superCapped) continue;

            if (slotsFull && ownedLvl == 0) {
                // Exception: Super upgrade replacing an already-owned Normal upgrade takes 0 extra slots
                boolean replacesOwned = data.isSuper()
                        && data.getReplacesId() != null
                        && profile != null
                        && profile.getUpgradeLevel(data.getReplacesId()) > 0;
                if (!replacesOwned) {
                    continue;
                }
            }

            pool.add(data);
        }
        return pool;
    }

    private Set<String> collectConsumedComponents(ArenaPlayerProfile profile) {
        Set<String> consumed = new HashSet<>();
        if (profile == null) return consumed;
        for (Map.Entry<String, Integer> entry : profile.getOwnedUpgrades().entrySet()) {
            if (entry.getValue() <= 0) continue;
            UpgradeData data = plugin.getUpgradeManager().getUpgradeData(entry.getKey());
            if (data != null && data.isFusion() && data.getFusionSpec() != null) {
                FusionRecipeSpec spec = data.getFusionSpec();
                if (spec.component1() != null) consumed.add(spec.component1().toLowerCase());
                if (spec.component2() != null) consumed.add(spec.component2().toLowerCase());
            }
        }
        return consumed;
    }

    public List<UpgradeData> rollChoices(
            Player player,
            Arena arena,
            ArenaPlayerProfile profile,
            List<UpgradeData> pool,
            int count,
            boolean pinnedIsSuper,
            boolean superCapped
    ) {
        List<UpgradeData> standardPool = new ArrayList<>();
        List<UpgradeData> superPool = new ArrayList<>();
        for (UpgradeData u : pool) {
            if (u.isSuper()) {
                if (!superCapped) superPool.add(u);
            } else {
                standardPool.add(u);
            }
        }

        UpgradeDraftType draftType = (profile != null) ? profile.peekPendingDraftType() : UpgradeDraftType.NORMAL;
        WaveDraftRule rule = plugin.getUpgradeManager().getWaveDraftRule(arena, draftType);

        int currentSuperCount = pinnedIsSuper ? 1 : 0;
        int maxAddableSuper = superCapped
                ? 0
                : Math.min(count, Math.min(superPool.size(), Math.max(0, rule.maxSuperSlots - currentSuperCount)));
        int guaranteedAddSuper = Math.min(maxAddableSuper, Math.max(0, rule.guaranteedSuperSlots - currentSuperCount));

        double superProb = rule.getNormalizedSuperProbability();
        if (plugin.getUpgradeRegistry() != null && profile != null) {
            double luckBonus = plugin.getUpgradeRegistry().getTotalLuckBonus(player, arena);
            if (luckBonus > 0) {
                superProb = Math.min(0.95, superProb * (1.0 + luckBonus));
            }
        }

        int superToAssign = guaranteedAddSuper;
        for (int i = guaranteedAddSuper; i < count; i++) {
            if (superToAssign < maxAddableSuper && ThreadLocalRandom.current().nextDouble() < superProb) {
                superToAssign++;
            }
        }

        if (rule.pityThreshold > 0 && profile != null) {
            if ((currentSuperCount + superToAssign) == 0 && maxAddableSuper > 0 && profile.getPityRollCounter() >= rule.pityThreshold) {
                superToAssign = 1;
            }
            if ((currentSuperCount + superToAssign) > 0) {
                profile.resetPityRollCounter();
            } else {
                profile.incrementPityRollCounter();
            }
        }

        List<Boolean> slotRollsSuper = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            slotRollsSuper.add(i < superToAssign);
        }
        java.util.Collections.shuffle(slotRollsSuper);

        ClassRole role = (plugin.getClassManager() != null && profile != null)
                ? plugin.getClassManager().getClassRole(profile.getSelectedClass())
                : ClassRole.HYBRID;

        List<UpgradeData> selected = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            UpgradeData picked = null;
            boolean wantSuper = slotRollsSuper.get(i);

            if (wantSuper && !superPool.isEmpty() && !superCapped) {
                picked = rollWeighted(superPool, role);
                if (picked != null) {
                    superPool.remove(picked);
                    pool.remove(picked);
                }
            }
            if (picked == null && !standardPool.isEmpty()) {
                picked = rollWeighted(standardPool, role);
                if (picked != null) {
                    standardPool.remove(picked);
                    pool.remove(picked);
                }
            }
            if (picked == null && !superPool.isEmpty() && !superCapped) {
                picked = rollWeighted(superPool, role);
                if (picked != null) {
                    superPool.remove(picked);
                    pool.remove(picked);
                }
            }
            if (picked == null && !pool.isEmpty()) {
                picked = rollWeighted(pool, role);
                if (picked != null) {
                    pool.remove(picked);
                }
            }
            if (picked != null) {
                selected.add(picked);
            }
        }
        return selected;
    }

    private UpgradeData rollWeighted(List<UpgradeData> list, ClassRole role) {
        if (list.isEmpty()) return null;
        int totalWeight = 0;
        int[] weights = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            UpgradeData u = list.get(i);
            int w = Math.max(1, (int) Math.round(Math.max(1, u.weight) * u.getRoleWeightMultiplier(role)));
            weights[i] = w;
            totalWeight += w;
        }
        int roll = ThreadLocalRandom.current().nextInt(Math.max(1, totalWeight));
        for (int i = 0; i < list.size(); i++) {
            roll -= weights[i];
            if (roll < 0) return list.get(i);
        }
        return list.get(0);
    }
}
