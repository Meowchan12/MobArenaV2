package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #18: Commander's Standard (Field Medic's Lantern + Warlord's Banner).
 */
public class FusionCommandersStandardUpgrade implements UpgradeHandler {

    private static final String MOD_AS = "ma_fusion_commander_as";
    private final Map<UUID, Long> auraCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> killCount = new ConcurrentHashMap<>();
    private final Map<UUID, double[]> activeDamageBuff = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_COMMANDERS_STANDARD";
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        double rad = data.getStat("wave-radius", level, 14.0);
        double heal = data.getStat("wave-heal", level, 8.0);
        double radSq = rad * rad;

        for (Player ally : arena.getPlayers()) {
            if (!ally.isOnline() || ally.isDead() || !ally.getWorld().equals(player.getWorld())) continue;
            if (ally.getLocation().distanceSquared(player.getLocation()) <= radSq) {
                UpgradeCombatUtils.healPlayer(ally, heal);
                ally.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 0, false, false));
                ally.getWorld().spawnParticle(Particle.HEART, ally.getLocation().add(0, 2, 0), 5, 0.3, 0.3, 0.3, 0);
            }
        }
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        if (now >= auraCooldown.getOrDefault(pid, 0L)) {
            auraCooldown.put(pid, now + (long) (data.getStat("aura-cooldown-seconds", level, 8.0) * 1000L));
            triggerRally(player, arena, level, data, now);
        }

        double[] buff = activeDamageBuff.get(pid);
        if (buff != null && now <= buff[1]) {
            event.setDamage(event.getDamage() * buff[0]);
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        int cnt = killCount.getOrDefault(pid, 0) + 1;
        if (cnt >= 3) {
            killCount.put(pid, 0);
            triggerRally(player, arena, level, data, System.currentTimeMillis());
        } else {
            killCount.put(pid, cnt);
        }
    }

    private void triggerRally(Player caster, Arena arena, int level, UpgradeData data, long now) {
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        double rad = data.getStat("aura-radius", level, 12.0);
        double radSq = rad * rad;
        double dmgMult = 1.0 + data.getStat("aura-damage-percent", level, 16.0) / 100.0;
        double asBoost = data.getStat("aura-attack-speed-percent", level, 14.0) / 100.0;
        double shield = data.getStat("aura-absorption", level, 3.0);
        double heal = data.getStat("aura-heal", level, 3.0);
        long durMs = (long) (data.getStat("aura-duration-seconds", level, 6.0) * 1000L);

        List<Player> buffed = new ArrayList<>();
        for (Player ally : arena.getPlayers()) {
            if (!ally.isOnline() || ally.isDead() || !ally.getWorld().equals(caster.getWorld())) continue;
            if (ally.getLocation().distanceSquared(caster.getLocation()) <= radSq) {
                activeDamageBuff.put(ally.getUniqueId(), new double[]{dmgMult, now + durMs});
                UpgradeCombatUtils.applyAttributeModifier(ally, AttributeUtils.ATTACK_SPEED, MOD_AS,
                        asBoost, AttributeModifier.Operation.ADD_SCALAR);
                UpgradeCombatUtils.healPlayer(ally, heal);
                if (ally.getAbsorptionAmount() < shield) ally.setAbsorptionAmount(shield);
                ally.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, ally.getLocation().add(0, 2, 0), 5, 0.3, 0.2, 0.3, 0);
                buffed.add(ally);
            }
        }
        caster.playSound(caster.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, 0.6f, 1.4f);

        if (plugin != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : buffed) {
                    if (p.isOnline()) UpgradeCombatUtils.removeAttributeModifier(p, AttributeUtils.ATTACK_SPEED, MOD_AS);
                }
            }, durMs / 50L);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        auraCooldown.remove(player.getUniqueId());
        killCount.remove(player.getUniqueId());
        activeDamageBuff.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
    }
}
