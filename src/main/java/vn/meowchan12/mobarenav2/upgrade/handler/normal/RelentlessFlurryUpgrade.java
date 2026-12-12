package vn.meowchan12.mobarenav2.upgrade.handler.normal;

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
 * #3 Relentless Flurry: Base attack speed + hit-stacking tempo; side-effect increases knockback & hunger at 4+ stacks.
 */
public class RelentlessFlurryUpgrade implements UpgradeHandler {

    private static final String MOD_KEY = "ma_relentless_flurry_as";
    private final Map<UUID, int[]> playerStacks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> stackExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "RELENTLESS_FLURRY";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double baseAs = data.getStat("base-attack-speed", newLevel, 8.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY,
                baseAs, AttributeModifier.Operation.ADD_SCALAR);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long windowMs = (long) (data.getStat("stack-duration-seconds", level, 3.0) * 1000L);
        int maxStacks = data.getStatInt("max-stacks", level, 5);

        int[] st = playerStacks.computeIfAbsent(uuid, k -> new int[]{0});
        Long exp = stackExpiry.get(uuid);
        if (exp == null || now > exp) {
            st[0] = 1;
        } else {
            st[0] = Math.min(maxStacks, st[0] + 1);
        }
        stackExpiry.put(uuid, now + windowMs);

        double baseAs = data.getStat("base-attack-speed", level, 8.0) / 100.0;
        double perStack = data.getStat("stack-attack-speed", level, 2.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY,
                baseAs + (st[0] * perStack), AttributeModifier.Operation.ADD_SCALAR);

        if (data.isSideEffectEnabled() && st[0] >= 4) {
            float drain = (float) data.getSideEffect("extra-hunger-drain", level, 0.2);
            player.setExhaustion(player.getExhaustion() + drain);
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || !data.isSideEffectEnabled()) return;
        UUID uuid = player.getUniqueId();
        Long exp = stackExpiry.get(uuid);
        int[] st = playerStacks.get(uuid);
        if (exp != null && System.currentTimeMillis() <= exp && st != null && st[0] >= 4) {
            double extraKb = data.getSideEffect("extra-knockback-percent", level, 10.0) / 100.0;
            UpgradeCombatUtils.scheduleNextTick(UpgradeCombatUtils.plugin(arena), () -> {
                if (player.isOnline()) {
                    player.setVelocity(player.getVelocity().multiply(1.0 + extraKb));
                }
            });
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        playerStacks.remove(player.getUniqueId());
        stackExpiry.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY);
    }
}
