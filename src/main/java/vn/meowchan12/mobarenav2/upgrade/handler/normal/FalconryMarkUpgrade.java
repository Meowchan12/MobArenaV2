package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #13 Falconry Mark: Marks a priority target (+DMG); side-effect penalizes unmarked hits while active.
 */
public class FalconryMarkUpgrade implements UpgradeHandler {

    private final Map<UUID, UUID> markedTargetByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> markExpiryByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> markCooldownByPlayer = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FALCONRY_MARK";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        UUID markedId = markedTargetByPlayer.get(pid);
        Long expiry = markExpiryByPlayer.get(pid);
        boolean markActive = markedId != null && expiry != null && now <= expiry;

        if (!markActive && now >= markCooldownByPlayer.getOrDefault(pid, 0L)) {
            long durMs = (long) (data.getStat("mark-duration-seconds", level, 6.0) * 1000L);
            long cdMs = (long) (data.getStat("cooldown-seconds", level, 6.0) * 1000L);
            markedTargetByPlayer.put(pid, victim.getUniqueId());
            markExpiryByPlayer.put(pid, now + durMs);
            markCooldownByPlayer.put(pid, now + cdMs);
            victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) (durMs / 50L), 0, false, false));
            player.playSound(player.getLocation(), Sound.ENTITY_PARROT_IMITATE_PHANTOM, 0.6f, 1.8f);
            markedId = victim.getUniqueId();
            markActive = true;
        }

        if (markActive) {
            if (victim.getUniqueId().equals(markedId)) {
                double bonus = data.getStat("marked-bonus-percent", level, 12.0) / 100.0;
                event.setDamage(event.getDamage() * (1.0 + bonus));
            } else if (data.isSideEffectEnabled()) {
                double pen = data.getSideEffect("unmarked-penalty-percent", level, 8.0) / 100.0;
                event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
            }
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID pid = player.getUniqueId();
        UUID markedId = markedTargetByPlayer.get(pid);
        if (markedId == null || !markedId.equals(victim.getUniqueId())) return;

        double transferRadius = data.getStat("transfer-radius", level, 0.0);
        if (transferRadius > 0) {
            List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), transferRadius, victim);
            if (!nearby.isEmpty()) {
                LivingEntity next = nearby.get(0);
                long durMs = (long) (data.getStat("mark-duration-seconds", level, 6.0) * 1000L);
                markedTargetByPlayer.put(pid, next.getUniqueId());
                markExpiryByPlayer.put(pid, System.currentTimeMillis() + durMs);
                next.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) (durMs / 50L), 0, false, false));
                return;
            }
        }
        markedTargetByPlayer.remove(pid);
        markExpiryByPlayer.remove(pid);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        markedTargetByPlayer.remove(player.getUniqueId());
        markExpiryByPlayer.remove(player.getUniqueId());
        markCooldownByPlayer.remove(player.getUniqueId());
    }
}
