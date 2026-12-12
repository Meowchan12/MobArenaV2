package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #35 Field Medic's Lantern: Pure Co-op ally healing aura at wave start and kill intervals.
 */
public class FieldMedicsLanternUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> killCounters = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FIELD_MEDICS_LANTERN";
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        double rad = data.getStat("wave-radius", level, 8.0);
        double heal = data.getStat("wave-ally-heal", level, 3.0);
        double radSq = rad * rad;

        boolean healedAny = false;
        for (Player ally : arena.getPlayers()) {
            if (ally.equals(player) || !ally.isOnline() || ally.isDead()) continue;
            if (!ally.getWorld().equals(player.getWorld())) continue;
            if (ally.getLocation().distanceSquared(player.getLocation()) <= radSq) {
                UpgradeCombatUtils.healPlayer(ally, heal);
                if (level >= 3) {
                    ally.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0, false, false));
                }
                ally.getWorld().spawnParticle(Particle.HEART, ally.getLocation().add(0, 2, 0), 4, 0.3, 0.3, 0.3, 0);
                healedAny = true;
            }
        }
        if (healedAny) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.7f, 1.5f);
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        int count = killCounters.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("kills-per-pulse", level, 5);
        if (count < req) {
            killCounters.put(pid, count);
            return;
        }
        killCounters.put(pid, 0);

        double rad = data.getStat("pulse-radius", level, 8.0);
        double heal = data.getStat("pulse-ally-heal", level, 1.5);
        double radSq = rad * rad;

        Player nearest = null;
        double bestDist = Double.MAX_VALUE;
        for (Player ally : arena.getPlayers()) {
            if (ally.equals(player) || !ally.isOnline() || ally.isDead()) continue;
            if (!ally.getWorld().equals(player.getWorld())) continue;
            double dSq = ally.getLocation().distanceSquared(player.getLocation());
            if (dSq <= radSq) {
                if (level >= 2) {
                    UpgradeCombatUtils.healPlayer(ally, heal);
                    ally.getWorld().spawnParticle(Particle.HEART, ally.getLocation().add(0, 2, 0), 3, 0.25, 0.25, 0.25, 0);
                } else if (dSq < bestDist) {
                    bestDist = dSq;
                    nearest = ally;
                }
            }
        }
        if (level == 1 && nearest != null) {
            UpgradeCombatUtils.healPlayer(nearest, heal);
            nearest.getWorld().spawnParticle(Particle.HEART, nearest.getLocation().add(0, 2, 0), 3, 0.25, 0.25, 0.25, 0);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) killCounters.remove(player.getUniqueId());
    }
}
