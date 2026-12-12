package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fusion #17: Mirage Cloak (Hexbreaker Sigil + Phantom Step).
 */
public class FusionMirageCloakUpgrade implements UpgradeHandler {

    private static final List<PotionEffectType> NEGATIVE_EFFECTS = List.of(
            PotionEffectType.BLINDNESS, PotionEffectType.SLOWNESS, PotionEffectType.POISON,
            PotionEffectType.WITHER, PotionEffectType.WEAKNESS, PotionEffectType.DARKNESS,
            PotionEffectType.NAUSEA, PotionEffectType.HUNGER
    );

    private final Map<UUID, BukkitTask> cleanseTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> immunityUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Long> vanishCooldown = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_MIRAGE_CLOAK";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        BukkitTask old = cleanseTasks.remove(pid);
        if (old != null) old.cancel();

        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        long intervalTicks = Math.max(40L, (long) (data.getStat("cleanse-interval-seconds", newLevel, 8.0) * 20L));
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !arena.isRunning() || !arena.getActivePlayers().contains(pid)) {
                    cancel();
                    cleanseTasks.remove(pid);
                    return;
                }
                if (purgeDebuffs(player)) {
                    immunityUntil.put(pid, System.currentTimeMillis() + 2500L);
                }
            }
        }.runTaskTimer(plugin, intervalTicks, intervalTicks);
        cleanseTasks.put(pid, task);
    }

    @Override
    public void onDefend(EntityDamageEvent event, Player player, LivingEntity damager, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null || arena == null) return;
        UUID pid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now < vanishCooldown.getOrDefault(pid, 0L)) return;

        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double thresh = data.getStat("trigger-hp-percent", level, 35.0) / 100.0;
        if (Math.max(0.0, player.getHealth() - event.getFinalDamage()) / maxHp > thresh) return;

        vanishCooldown.put(pid, now + (long) (data.getStat("cooldown-seconds", level, 20.0) * 1000L));
        purgeDebuffs(player);
        immunityUntil.put(pid, now + 2500L);

        int ticks = (int) (data.getStat("invis-seconds", level, 2.5) * 20);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, ticks, 0, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 1, false, false));

        Location loc = player.getLocation().clone();
        player.playSound(loc, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.9f, 1.4f);

        ArmorStand decoy = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        decoy.setCustomName("§d" + player.getName() + "'s Mirage");
        decoy.setCustomNameVisible(true);
        decoy.setInvulnerable(true);
        decoy.setBasePlate(false);
        decoy.setArms(true);
        if (player.getEquipment() != null && decoy.getEquipment() != null) {
            decoy.getEquipment().setArmorContents(player.getEquipment().getArmorContents());
        }
        for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(loc, 14.0, null)) {
            if (mob instanceof Mob m) m.setTarget(decoy);
        }

        double boomDmg = data.getStat("decoy-damage", level, 22.0);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Location blastLoc = decoy.getLocation().clone();
            if (decoy.isValid()) decoy.remove();
            if (arena.isRunning()) {
                blastLoc.getWorld().spawnParticle(Particle.LARGE_SMOKE, blastLoc.add(0, 1, 0), 25, 1.0, 0.6, 1.0, 0.05);
                for (LivingEntity mob : UpgradeCombatUtils.findNearbyArenaMobs(blastLoc, 4.5, null)) {
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false));
                    UpgradeCombatUtils.dealTrueDamage(plugin, mob, player, arena, boomDmg);
                }
            }
        }, 80L);
    }

    private boolean purgeDebuffs(Player player) {
        boolean found = false;
        for (PotionEffectType t : NEGATIVE_EFFECTS) {
            if (player.hasPotionEffect(t)) {
                player.removePotionEffect(t);
                found = true;
            }
        }
        return found;
    }

    @Override
    public double getDebuffDurationMultiplier(Player player, int level, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return 1.0;
        if (System.currentTimeMillis() <= immunityUntil.getOrDefault(player.getUniqueId(), 0L)) return 0.0;
        return Math.max(0.1, 1.0 - data.getStat("debuff-reduction-percent", level, 65.0) / 100.0);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player == null) return;
        BukkitTask t = cleanseTasks.remove(player.getUniqueId());
        if (t != null) t.cancel();
        immunityUntil.remove(player.getUniqueId());
        vanishCooldown.remove(player.getUniqueId());
    }
}
