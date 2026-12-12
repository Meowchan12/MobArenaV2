package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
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
 * #31 Soul Link: Chains struck foes together so damage shares across links; side-effect boosts linked mob hits.
 */
public class SoulLinkUpgrade implements UpgradeHandler {

    private final Map<UUID, List<UUID>> linkedPartners = new ConcurrentHashMap<>();
    private final Map<UUID, Long> linkExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SOUL_LINK";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        UUID vid = victim.getUniqueId();
        long now = System.currentTimeMillis();
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);

        List<UUID> partners = linkedPartners.get(vid);
        Long exp = linkExpiry.get(vid);

        if (partners == null || exp == null || now > exp) {
            double chance = data.getStat("proc-chance", level, 20.0);
            if (ThreadLocalRandom.current().nextDouble(100.0) <= chance) {
                double rad = data.getStat("link-radius", level, 5.0);
                int count = data.getStatInt("link-count", level, 1);
                List<LivingEntity> nearby = UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim);
                if (!nearby.isEmpty()) {
                    partners = new ArrayList<>();
                    for (int i = 0; i < Math.min(count, nearby.size()); i++) {
                        partners.add(nearby.get(i).getUniqueId());
                    }
                    linkedPartners.put(vid, partners);
                    linkExpiry.put(vid, now + 5000L);
                }
            }
        }

        if (partners != null && !partners.isEmpty()) {
            double sharePct = data.getStat("share-percent", level, 20.0) / 100.0;
            double sharedDmg = event.getDamage() * sharePct;
            List<UUID> copy = new ArrayList<>(partners);

            UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
                for (UUID pid : copy) {
                    Entity e = Bukkit.getEntity(pid);
                    if (e instanceof LivingEntity le && UpgradeCombatUtils.isArenaMob(le)) {
                        UpgradeCombatUtils.spawnParticleLine(victim.getLocation().add(0, 1, 0),
                                le.getLocation().add(0, 1, 0), Particle.SOUL_FIRE_FLAME, 6);
                        UpgradeCombatUtils.dealTrueDamage(plugin, le, player, arena, sharedDmg);
                    }
                }
            });
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || damager == null || data == null || !data.isSideEffectEnabled()) return;
        Long exp = linkExpiry.get(damager.getUniqueId());
        if (exp != null && System.currentTimeMillis() <= exp) {
            double boost = data.getSideEffect("linked-mob-damage-boost-percent", level, 5.0) / 100.0;
            event.setDamage(event.getDamage() * (1.0 + boost));
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || victim == null || data == null) return;
        List<UUID> partners = linkedPartners.remove(victim.getUniqueId());
        Long exp = linkExpiry.remove(victim.getUniqueId());
        if (partners == null || exp == null || System.currentTimeMillis() > exp) return;

        double burstDmg = data.getStat("death-burst-damage", level, 0.0);
        if (burstDmg > 0) {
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
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            linkedPartners.clear();
            linkExpiry.clear();
        }
    }
}
