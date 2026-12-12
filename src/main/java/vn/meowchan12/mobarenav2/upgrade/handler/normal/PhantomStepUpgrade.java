package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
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
 * #34 Phantom Step: Vanish + taunting Decoy below 30% HP; side-effect reduces damage while vanished.
 */
public class PhantomStepUpgrade implements UpgradeHandler {

    private final Map<UUID, Long> cooldownExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> stealthExpiry = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "PHANTOM_STEP";
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || !data.isSideEffectEnabled()) return;
        Long exp = stealthExpiry.get(player.getUniqueId());
        if (exp != null && System.currentTimeMillis() <= exp) {
            double pen = data.getSideEffect("stealth-damage-penalty-percent", level, 50.0) / 100.0;
            event.setDamage(event.getDamage() * Math.max(0.25, 1.0 - pen));
        }
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now < cooldownExpiry.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double thresh = data.getStat("trigger-hp-percent", level, 30.0) / 100.0;
        double projected = Math.max(0.0, player.getHealth() - event.getFinalDamage());
        if ((projected / maxHp) > thresh) return;

        long cdMs = (long) (data.getStat("cooldown-seconds", level, 35.0) * 1000L);
        cooldownExpiry.put(pid, now + cdMs);

        int invisTicks = (int) (data.getStat("invis-seconds", level, 1.8) * 20);
        long decoyTicks = (long) (data.getStat("decoy-seconds", level, 3.0) * 20L);
        stealthExpiry.put(pid, now + (invisTicks * 50L));

        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, invisTicks, 0, false, false));
        if (data.getStat("speed-bonus-percent", level, 0.0) > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, invisTicks, 1, false, false));
        }

        Location decoyLoc = player.getLocation().clone();
        player.getWorld().spawnParticle(Particle.LARGE_SMOKE, decoyLoc.clone().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.05);
        player.playSound(decoyLoc, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1.4f);

        ArmorStand decoy = (ArmorStand) decoyLoc.getWorld().spawnEntity(decoyLoc, EntityType.ARMOR_STAND);
        decoy.setCustomName("§e" + player.getName() + "'s Mirage");
        decoy.setCustomNameVisible(true);
        decoy.setInvulnerable(true);
        decoy.setBasePlate(false);
        decoy.setArms(true);
        if (player.getEquipment() != null && decoy.getEquipment() != null) {
            decoy.getEquipment().setArmorContents(player.getEquipment().getArmorContents());
        }

        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(decoyLoc, 14.0, null)) {
            if (mob instanceof Mob m) {
                m.setTarget(decoy);
            }
        }

        double boomDmg = data.getStat("explosion-damage", level, 0.0);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Location blastLoc = decoy.getLocation().clone();
            if (decoy.isValid()) decoy.remove();
            if (boomDmg > 0 && arena.isRunning()) {
                blastLoc.getWorld().spawnParticle(Particle.LARGE_SMOKE, blastLoc.add(0, 1, 0), 25, 1.0, 0.6, 1.0, 0.05);
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(blastLoc, 4.0, null)) {
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false));
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, boomDmg);
                }
            }
        }, decoyTicks);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        cooldownExpiry.remove(player.getUniqueId());
        stealthExpiry.remove(player.getUniqueId());
    }
}
