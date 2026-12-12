package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #16: Stormbinder Chains (Arc Coil + Soul Link).
 */
public class FusionStormbinderChainsUpgrade implements UpgradeHandler {

    private final Map<UUID, List<UUID>> links = new ConcurrentHashMap<>();
    private final Map<UUID, Long> linkExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_STORMBINDER_CHAINS";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID vid = victim.getUniqueId();
        long now = System.currentTimeMillis();
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        List<UUID> partners = links.get(vid);
        Long exp = linkExpiry.get(vid);
        if (partners == null || exp == null || now > exp) {
            if (ThreadLocalRandom.current().nextDouble(100.0) <= data.getStat("link-chance", level, 40.0)) {
                double rad = data.getStat("link-radius", level, 6.5);
                int maxCount = data.getStatInt("link-count", level, 3);
                List<LivingEntity> near = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim);
                if (!near.isEmpty()) {
                    partners = new ArrayList<>();
                    for (int i = 0; i < Math.min(maxCount, near.size()); i++) {
                        partners.add(near.get(i).getUniqueId());
                    }
                    links.put(vid, partners);
                    linkExpiry.put(vid, now + 6000L);
                }
            }
        }

        if (partners != null && !partners.isEmpty()) {
            double sharePct = data.getStat("share-percent", level, 40.0) / 100.0;
            double chainPct = data.getStat("chain-damage-percent", level, 55.0) / 100.0;
            double totalSpreadDmg = event.getDamage() * (sharePct + chainPct * 0.5);
            List<UUID> copy = new ArrayList<>(partners);

            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 1.8f);
            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (UUID pid : copy) {
                    Entity e = Bukkit.getEntity(pid);
                    if (e instanceof LivingEntity le && UpgradeCombatUtils.isArenaMob(le)) {
                        UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1, 0),
                                le.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 8);
                        UpgradeCombatUtils.dealTrueDamage(plugin, le, player, arena, totalSpreadDmg);
                    }
                }
            });
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || data == null) return;
        List<UUID> partners = links.remove(victim.getUniqueId());
        Long exp = linkExpiry.remove(victim.getUniqueId());
        if (partners == null || exp == null || System.currentTimeMillis() > exp) return;

        double burstDmg = data.getStat("death-burst-damage", level, 16.0);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
            for (UUID pid : partners) {
                Entity e = Bukkit.getEntity(pid);
                if (e instanceof LivingEntity le && UpgradeCombatUtils.isArenaMob(le)) {
                    UpgradeCombatUtils.dealTrueDamage(plugin, le, player, arena, burstDmg);
                }
            }
        });
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            links.clear();
            linkExpiry.clear();
        }
    }
}
