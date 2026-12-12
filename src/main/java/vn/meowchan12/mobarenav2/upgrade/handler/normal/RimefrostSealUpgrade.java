package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

/**
 * #26 Rimefrost Seal: Builds frost stacks toward Deep Freeze + Shatter; side-effect slows AS & extinguishes burn.
 */
public class RimefrostSealUpgrade implements UpgradeHandler {

    private static final String MOD_AS = "ma_rimefrost_as_pen";

    @Override
    public String getType() {
        return "RIMEFROST_SEAL";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        if (data.isSideEffectEnabled()) {
            double pen = data.getSideEffect("attack-speed-penalty-percent", newLevel, 5.0) / 100.0;
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS,
                    -pen, AttributeModifier.Operation.ADD_SCALAR);
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
        }
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        if (data.isSideEffectEnabled() && data.getSideEffectBoolean("extinguishes-burn", true)) {
            victim.setFireTicks(0);
        }

        int curStacks = victim.hasMetadata("MA_FROST_STACKS")
                ? victim.getMetadata("MA_FROST_STACKS").get(0).asInt() : 0;
        curStacks++;

        int req = data.getStatInt("stacks-to-freeze", level, 4);
        if (curStacks >= req) {
            victim.setMetadata("MA_FROST_STACKS", new FixedMetadataValue(plugin, 0));
            int freezeTicks = (int) (data.getStat("freeze-seconds", level, 1.5) * 20);
            double shatterDmg = data.getStat("shatter-damage", level, 6.0);

            int amp = UpgradeCombatUtils.isBoss(victim) ? 2 : 9;
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, freezeTicks, amp, false, false));
            victim.setFreezeTicks(freezeTicks + 40);
            victim.getWorld().spawnParticle(Particle.SNOWFLAKE, victim.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.05);
            victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.9f, 1.5f);

            UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                    UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, shatterDmg));
        } else {
            victim.setMetadata("MA_FROST_STACKS", new FixedMetadataValue(plugin, curStacks));
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, Math.min(2, curStacks - 1), false, false));
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
    }
}
