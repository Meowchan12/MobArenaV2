package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #23 Bastion Stance: Guard bonuses while Blocking/Sneaking; side-effect slows movement during stance.
 */
public class BastionStanceUpgrade implements UpgradeHandler {

    private static final String MOD_STANCE_SPD = "ma_bastion_stance_slow";
    private final Map<UUID, BukkitTask> stanceTasks = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "BASTION_STANCE";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = stanceTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        double healAmt = data.getStat("regen-per-2s", newLevel, 0.5);
        double slowPen = data.getSideEffect("stance-move-penalty-percent", newLevel, 25.0) / 100.0;

        BukkitTask task = new BukkitRunnable() {
            private int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    stanceTasks.remove(pid);
                    UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_STANCE_SPD);
                    return;
                }
                boolean holding = player.isBlocking() || player.isSneaking();
                if (holding && data.isSideEffectEnabled()) {
                    UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_STANCE_SPD,
                            -slowPen, AttributeModifier.Operation.ADD_SCALAR);
                } else {
                    UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_STANCE_SPD);
                }
                ticks += 10;
                if (ticks >= 40) {
                    ticks = 0;
                    if (holding) {
                        UpgradeCombatUtils.healPlayer(player, healAmt);
                    }
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
        stanceTasks.put(pid, task);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        if (player.isBlocking() || player.isSneaking()) {
            double red = data.getStat("stance-reduction-percent", level, 12.0) / 100.0;
            if (UpgradeCombatUtils.isBoss(damager) && player.isBlocking()) {
                red += data.getStat("crushing-blow-extra-mitigation", level, 0.0) / 100.0;
            }
            event.setDamage(event.getDamage() * Math.max(0.3, 1.0 - red));
        }
    }

    @Override
    public double getDebuffDurationMultiplier(Player player, int level, UpgradeData data) {
        if (level <= 0 || data == null) return 1.0;
        double red = data.getStat("debuff-reduction-percent", level, 0.0) / 100.0;
        return Math.max(0.25, 1.0 - red);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = stanceTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_STANCE_SPD);
    }
}
