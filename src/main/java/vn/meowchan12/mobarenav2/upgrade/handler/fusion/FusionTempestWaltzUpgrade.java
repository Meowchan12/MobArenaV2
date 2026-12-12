package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #3: Tempest Waltz (Relentless Flurry + Gale Stride).
 */
public class FusionTempestWaltzUpgrade implements UpgradeHandler {

    private static final String MOD_AS = "ma_fusion_tempest_as";
    private static final String MOD_SPD = "ma_fusion_tempest_spd";
    private final Map<UUID, int[]> stacks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> expiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_TEMPEST_WALTZ";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double baseAs = data.getStat("base-attack-speed", newLevel, 32.0) / 100.0;
        double spd = data.getStat("move-speed-percent", newLevel, 28.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS,
                baseAs, AttributeModifier.Operation.ADD_SCALAR);
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                spd, AttributeModifier.Operation.ADD_SCALAR);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long winMs = (long) (data.getStat("stack-duration-seconds", level, 3.5) * 1000L);
        int max = data.getStatInt("max-stacks", level, 6);

        int[] st = stacks.computeIfAbsent(pid, k -> new int[]{0});
        Long exp = expiry.get(pid);
        st[0] = (exp == null || now > exp) ? 1 : Math.min(max, st[0] + 1);
        expiry.put(pid, now + winMs);

        double baseAs = data.getStat("base-attack-speed", level, 32.0) / 100.0;
        double perStack = data.getStat("stack-attack-speed", level, 4.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS,
                baseAs + (st[0] * perStack), AttributeModifier.Operation.ADD_SCALAR);
    }

    @Override
    public void onEnvironmentalDamage(EntityDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level > 0 && event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
        }
    }

    @Override
    public double getBonusDodgeChance(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return 0.0;
        UUID pid = player.getUniqueId();
        Long exp = expiry.get(pid);
        if (exp == null || System.currentTimeMillis() > exp) return 0.0;
        int cur = stacks.getOrDefault(pid, new int[]{0})[0];
        return cur * data.getStat("stack-dodge-percent", level, 2.5);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        stacks.remove(player.getUniqueId());
        expiry.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
    }
}
