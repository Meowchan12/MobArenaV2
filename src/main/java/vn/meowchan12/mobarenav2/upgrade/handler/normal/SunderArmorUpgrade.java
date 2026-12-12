package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Bukkit;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #6 Sunder Armor: Stacking armor shred (up to 4 stacks) + flat True DMG; side-effect hurts durability & attack speed.
 */
public class SunderArmorUpgrade implements UpgradeHandler {

    private static final String MOD_KEY = "ma_sunder_armor_as_penalty";
    private final Map<UUID, Integer> mobStacks = new ConcurrentHashMap<>();
    private final Map<UUID, Double> mobOriginalArmor = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUNDER_ARMOR";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        if (data.isSideEffectEnabled()) {
            double penalty = data.getSideEffect("attack-speed-penalty-percent", newLevel, 4.0) / 100.0;
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY,
                    -penalty, AttributeModifier.Operation.ADD_SCALAR);
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY);
        }
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || player == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        if (AttributeUtils.ARMOR != null) {
            AttributeInstance armorAttr = victim.getAttribute(AttributeUtils.ARMOR);
            if (armorAttr != null) {
                UUID mobId = victim.getUniqueId();
                double base = mobOriginalArmor.computeIfAbsent(mobId, k -> armorAttr.getBaseValue());
                if (base > 0) {
                    int maxStacks = data.getStatInt("max-stacks", level, 4);
                    int stacks = Math.min(maxStacks, mobStacks.getOrDefault(mobId, 0) + 1);
                    mobStacks.put(mobId, stacks);

                    double shredPerStack = data.getStat("shred-per-stack-percent", level, 5.0) / 100.0;
                    double remainRatio = Math.max(0.1, 1.0 - (stacks * shredPerStack));
                    armorAttr.setBaseValue(base * remainRatio);

                    long ticks = (long) (data.getStat("shred-duration-seconds", level, 5.0) * 20L);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (victim.isValid() && !victim.isDead()) {
                            Double orig = mobOriginalArmor.remove(mobId);
                            mobStacks.remove(mobId);
                            if (orig != null) armorAttr.setBaseValue(orig);
                        } else {
                            mobOriginalArmor.remove(mobId);
                            mobStacks.remove(mobId);
                        }
                    }, ticks);
                }
            }
        }

        double trueDmg = data.getStat("true-damage", level, 1.5);
        if (trueDmg > 0) {
            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, trueDmg));
        }
    }

    @Override
    public void onItemDamage(PlayerItemDamageEvent event, Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        double chance = data.getSideEffect("extra-durability-loss-chance", level, 50.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
            event.setDamage(event.getDamage() + 1);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY);
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            mobStacks.clear();
            mobOriginalArmor.clear();
        }
    }
}
