package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.concurrent.ThreadLocalRandom;

/**
 * #12 Quicksilver Quiver: Arrow refund + kite Speed burst; side-effect lowers Max HP.
 */
public class QuicksilverQuiverUpgrade implements UpgradeHandler {

    private static final String MOD_KEY = "ma_quicksilver_quiver_hp_pen";

    @Override
    public String getType() {
        return "QUICKSILVER_QUIVER";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        if (data.isSideEffectEnabled()) {
            double hpPen = data.getSideEffect("max-hp-penalty", newLevel, 2.0);
            UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_KEY,
                    -hpPen, AttributeModifier.Operation.ADD_NUMBER);
        } else {
            UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_KEY);
        }
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        if (!(event.getDamager() instanceof Projectile)) return;

        int speedTicks = (int) (data.getStat("speed-seconds", level, 1.5) * 20);
        int amp = data.getStatInt("speed-amplifier", level, 0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, speedTicks, amp, false, false));

        double refundChance = data.getStat("refund-chance", level, 20.0);
        if (ThreadLocalRandom.current().nextDouble(100.0) <= refundChance) {
            player.getInventory().addItem(new ItemStack(Material.ARROW, 1));
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.4f, 1.8f);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MAX_HEALTH, MOD_KEY);
    }
}
