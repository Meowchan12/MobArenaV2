package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
 * #36 Warlord's Banner: Grants self & nearby allies Damage, Attack Speed & Shield aura; side-effect draws aggro.
 */
public class WarlordsBannerUpgrade implements UpgradeHandler {

    private static final String MOD_AS = "ma_warlords_banner_as";
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, double[]> activeDamageBuff = new ConcurrentHashMap<>(); // [mult, expiryMs]

    @Override
    public String getType() {
        return "WARLORDS_BANNER";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();

        // Trigger aura on attack off-cooldown
        if (now >= cooldowns.getOrDefault(pid, 0L)) {
            long cdMs = (long) (data.getStat("cooldown-seconds", level, 12.0) * 1000L);
            cooldowns.put(pid, now + cdMs);
            activateBannerAura(player, arena, level, data, now);
        }

        double[] buff = activeDamageBuff.get(pid);
        if (buff != null && now <= buff[1]) {
            event.setDamage(event.getDamage() * buff[0]);
        }
    }

    private void activateBannerAura(Player caster, Arena arena, int level, UpgradeData data, long now) {
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        double rad = data.getStat("radius", level, 6.0);
        double radSq = rad * rad;
        double dmgMult = 1.0 + (data.getStat("damage-bonus-percent", level, 6.0) / 100.0);
        double asBoost = data.getStat("attack-speed-percent", level, 0.0) / 100.0;
        double shield = data.getStat("absorption-shield", level, 0.0);
        long durMs = (long) (data.getStat("duration-seconds", level, 5.0) * 1000L);

        List<Player> buffed = new ArrayList<>();
        for (Player ally : arena.getPlayers()) {
            if (!ally.isOnline() || ally.isDead() || !ally.getWorld().equals(caster.getWorld())) continue;
            if (ally.getLocation().distanceSquared(caster.getLocation()) <= radSq) {
                activeDamageBuff.put(ally.getUniqueId(), new double[]{dmgMult, now + durMs});
                if (asBoost > 0) {
                    UpgradeCombatUtils.applyAttributeModifier(ally, AttributeUtils.ATTACK_SPEED, MOD_AS,
                            asBoost, AttributeModifier.Operation.ADD_SCALAR);
                }
                if (shield > 0 && ally.getAbsorptionAmount() < shield) {
                    ally.setAbsorptionAmount(shield);
                }
                ally.getWorld().spawnParticle(Particle.FLAME, ally.getLocation().add(0, 2.2, 0), 5, 0.3, 0.1, 0.3, 0.01);
                buffed.add(ally);
            }
        }

        caster.playSound(caster.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, 0.6f, 1.3f);

        if (asBoost > 0 && plugin != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : buffed) {
                    if (p.isOnline()) {
                        UpgradeCombatUtils.removeAttributeModifier(p, AttributeUtils.ATTACK_SPEED, MOD_AS);
                    }
                }
            }, durMs / 50L);
        }

        if (data.isSideEffectEnabled()) {
            double aggroRad = data.getSideEffect("aggro-radius", level, 8.0);
            for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(caster.getLocation(), aggroRad, null)) {
                if (mob instanceof Mob m && !UpgradeCombatUtils.isBoss(mob)) {
                    m.setTarget(caster);
                }
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        cooldowns.remove(player.getUniqueId());
        activeDamageBuff.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_AS);
    }
}
