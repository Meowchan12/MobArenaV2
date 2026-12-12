package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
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
 * Fusion #6: Royal Guard (Duelist's Riposte + Bastion Stance).
 */
public class FusionRoyalGuardUpgrade implements UpgradeHandler {

    private static final String MOD_SPD = "ma_fusion_royal_guard_slow";
    private final Map<UUID, BukkitTask> stanceTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> riposteWindow = new ConcurrentHashMap<>();
    private final Map<UUID, Long> riposteCd = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_ROYAL_GUARD";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = stanceTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        double healAmt = data.getStat("regen-per-2s", newLevel, 1.5);
        double slowPen = data.getStat("stance-move-penalty-percent", newLevel, 10.0) / 100.0;

        BukkitTask task = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    stanceTasks.remove(pid);
                    UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
                    return;
                }
                boolean holding = player.isBlocking() || player.isSneaking();
                if (holding) {
                    UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD,
                            -slowPen, AttributeModifier.Operation.ADD_SCALAR);
                } else {
                    UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
                }
                ticks += 10;
                if (ticks >= 40) {
                    ticks = 0;
                    if (holding) UpgradeCombatUtils.healPlayer(player, healAmt);
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
        stanceTasks.put(pid, task);
    }

    @Override
    public void onShieldBlockOrDodge(Player player, LivingEntity attacker, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        long now = System.currentTimeMillis();
        if (now < riposteCd.getOrDefault(player.getUniqueId(), 0L)) return;
        riposteWindow.put(player.getUniqueId(), now + 2500L);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.9f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long exp = riposteWindow.get(pid);
        if (exp != null && now <= exp) {
            riposteWindow.remove(pid);
            riposteCd.put(pid, now + (long) (data.getStat("riposte-cooldown-seconds", level, 4.0) * 1000L));

            event.setDamage(event.getDamage() * (1.0 + data.getStat("riposte-bonus-percent", level, 90.0) / 100.0));
            UpgradeCombatUtils.healPlayer(player, data.getStat("riposte-heal", level, 4.0));
            int stunTicks = (int) (data.getStat("stun-seconds", level, 1.5) * 20);
            if (!UpgradeCombatUtils.isBoss(victim)) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, stunTicks, 10, false, false));
                victim.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, stunTicks, 5, false, false));
            }
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 18, 0.3, 0.3, 0.3, 0.15);
            player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.6f);
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        if (player.isBlocking() || player.isSneaking()) {
            double red = data.getStat("stance-reduction-percent", level, 28.0) / 100.0;
            if (UpgradeCombatUtils.isBoss(damager) && player.isBlocking()) {
                red += data.getStat("crushing-blow-extra-mitigation", level, 25.0) / 100.0;
            }
            event.setDamage(event.getDamage() * Math.max(0.25, 1.0 - red));
        }
    }

    @Override
    public double getDebuffDurationMultiplier(Player player, int level, UpgradeData data) {
        if (level <= 0 || data == null) return 1.0;
        return Math.max(0.25, 1.0 - data.getStat("debuff-reduction-percent", level, 50.0) / 100.0);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = stanceTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
        riposteWindow.remove(player.getUniqueId());
        riposteCd.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.MOVEMENT_SPEED, MOD_SPD);
    }
}
