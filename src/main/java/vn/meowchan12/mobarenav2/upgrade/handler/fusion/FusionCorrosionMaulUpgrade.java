package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
 * Fusion #4: Corrosion Maul (Sunder Armor + Shatterflask).
 */
public class FusionCorrosionMaulUpgrade implements UpgradeHandler {

    private final Map<UUID, Integer> hitCounter = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> mobStacks = new ConcurrentHashMap<>();
    private final Map<UUID, Double> mobOriginalArmor = new ConcurrentHashMap<>();
    private final Map<UUID, double[]> brittleMobs = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_CORROSION_MAUL";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long now = System.currentTimeMillis();

        double[] br = brittleMobs.get(victim.getUniqueId());
        if (br != null) {
            if (now <= br[1]) event.setDamage(event.getDamage() * br[0]);
            else brittleMobs.remove(victim.getUniqueId());
        }

        shredArmor(victim, plugin, level, data, 1);

        double flatTrue = data.getStat("true-damage", level, 6.0);
        UpgradeCombatUtils.scheduleNextTick(plugin, () ->
                UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, flatTrue));

        UUID pid = player.getUniqueId();
        int cnt = hitCounter.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("hits-required", level, 4);
        if (cnt < req) {
            hitCounter.put(pid, cnt);
            return;
        }
        hitCounter.put(pid, 0);

        double rad = data.getStat("radius", level, 4.0);
        double acidDmg = data.getStat("aoe-true-damage", level, 18.0);
        double vulnMult = 1.0 + (data.getStat("vulnerability-percent", level, 18.0) / 100.0);
        long vulnExp = now + (long) (data.getStat("vulnerability-seconds", level, 5.0) * 1000L);

        victim.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, victim.getLocation().add(0, 1, 0), 30, 1.5, 0.5, 1.5, 0.1);
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 1.0f, 0.9f);

        UpgradeCombatUtils.scheduleNextTick(plugin, () -> {
            UpgradeCombatUtils.dealTrueDamage(plugin, victim, player, arena, acidDmg);
            brittleMobs.put(victim.getUniqueId(), new double[]{vulnMult, vulnExp});
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(victim.getLocation(), rad, victim)) {
                UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, acidDmg);
                brittleMobs.put(mob.getUniqueId(), new double[]{vulnMult, vulnExp});
                shredArmor(mob, plugin, level, data, 2);
            }
        });
    }

    private void shredArmor(LivingEntity mob, MobArenav2 plugin, int level, UpgradeData data, int add) {
        if (AttributeUtils.ARMOR == null) return;
        AttributeInstance attr = mob.getAttribute(AttributeUtils.ARMOR);
        if (attr == null) return;
        UUID mid = mob.getUniqueId();
        double base = mobOriginalArmor.computeIfAbsent(mid, k -> attr.getBaseValue());
        if (base <= 0) return;
        int max = data.getStatInt("max-stacks", level, 4);
        int st = Math.min(max, mobStacks.getOrDefault(mid, 0) + add);
        mobStacks.put(mid, st);
        double perStack = data.getStat("shred-per-stack-percent", level, 15.0) / 100.0;
        attr.setBaseValue(base * Math.max(0.1, 1.0 - st * perStack));

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (mob.isValid() && !mob.isDead()) {
                Double orig = mobOriginalArmor.remove(mid);
                mobStacks.remove(mid);
                if (orig != null) attr.setBaseValue(orig);
            } else {
                mobOriginalArmor.remove(mid);
                mobStacks.remove(mid);
            }
        }, 100L);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) hitCounter.remove(player.getUniqueId());
        if (arena == null || arena.getActivePlayers().isEmpty()) {
            mobStacks.clear();
            mobOriginalArmor.clear();
            brittleMobs.clear();
        }
    }
}
