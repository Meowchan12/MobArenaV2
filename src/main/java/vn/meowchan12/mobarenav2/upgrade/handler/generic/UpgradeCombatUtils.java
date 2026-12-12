package vn.meowchan12.mobarenav2.upgrade.handler.generic;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * [v8.4.10]: Shared combat, attribute, anti-heal, true-damage, and durability helpers
 * used across Normal, Super, and Fusion upgrade handlers.
 */
public final class UpgradeCombatUtils {

    public static final String META_ANTI_HEAL_REDUCTION = "MA_ANTI_HEAL_REDUCTION";
    public static final String META_ANTI_HEAL_EXPIRY = "MA_ANTI_HEAL_EXPIRY";

    private UpgradeCombatUtils() {}

    public static MobArenav2 plugin(Arena arena) {
        return (arena != null && arena.getPlugin() != null) ? arena.getPlugin() : MobArenav2.getInstance();
    }

    public static void applyAttributeModifier(Player player, Attribute attribute, String keyName,
                                              double amount, AttributeModifier.Operation operation) {
        if (player == null || attribute == null || MobArenav2.getInstance() == null) return;
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;

        NamespacedKey key = new NamespacedKey(MobArenav2.getInstance(), keyName);
        removeExistingModifier(inst, key);

        if (Math.abs(amount) > 1e-6) {
            inst.addModifier(new AttributeModifier(key, amount, operation, EquipmentSlotGroup.ANY));
        }

        if (attribute == AttributeUtils.MAX_HEALTH && player.getHealth() > inst.getValue()) {
            player.setHealth(inst.getValue());
        }
    }

    public static void removeAttributeModifier(Player player, Attribute attribute, String keyName) {
        if (player == null || attribute == null || MobArenav2.getInstance() == null) return;
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;

        NamespacedKey key = new NamespacedKey(MobArenav2.getInstance(), keyName);
        removeExistingModifier(inst, key);

        if (attribute == AttributeUtils.MAX_HEALTH && player.getHealth() > inst.getValue()) {
            player.setHealth(Math.max(1.0, inst.getValue()));
        }
    }

    private static void removeExistingModifier(AttributeInstance inst, NamespacedKey key) {
        for (AttributeModifier mod : new ArrayList<>(inst.getModifiers())) {
            if (key.equals(mod.getKey())) {
                inst.removeModifier(mod);
            }
        }
    }

    public static boolean isArenaMob(LivingEntity entity) {
        return entity != null && entity.isValid() && !entity.isDead() && entity.hasMetadata("MA_MOB");
    }

    public static boolean isBoss(LivingEntity entity) {
        if (entity == null) return false;
        if (entity.hasMetadata("MA_BOSS")) return true;
        MobArenav2 pl = MobArenav2.getInstance();
        if (pl != null) {
            NamespacedKey k1 = new NamespacedKey(pl, "arena_boss_id");
            NamespacedKey k2 = new NamespacedKey(pl, "ma_boss_id");
            return entity.getPersistentDataContainer().has(k1, PersistentDataType.STRING)
                    || entity.getPersistentDataContainer().has(k2, PersistentDataType.STRING);
        }
        return false;
    }

    public static boolean isSupportWitch(LivingEntity entity) {
        return entity != null && entity.hasMetadata("MA_SUPPORT_MOB");
    }

    public static List<LivingEntity> findNearbyArenaMobs(Location center, double radius, LivingEntity exclude) {
        List<LivingEntity> out = new ArrayList<>();
        if (center == null || center.getWorld() == null) return out;
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, Math.max(4.0, radius), radius)) {
            if (e instanceof LivingEntity le && !le.equals(exclude) && isArenaMob(le)) {
                out.add(le);
            }
        }
        out.sort(Comparator.comparingDouble(m -> m.getLocation().distanceSquared(center)));
        return out;
    }

    public static void dealTrueDamage(MobArenav2 plugin, LivingEntity victim, Player attacker, Arena arena, double trueDmg) {
        if (victim == null || !victim.isValid() || victim.isDead() || trueDmg <= 0) return;

        if (arena != null && attacker != null) {
            ArenaPlayerProfile prof = arena.getPlayerProfiles().get(attacker.getUniqueId());
            if (prof != null) prof.addDamageDealt(trueDmg);
            if (plugin != null && plugin.getBossRewardManager() != null
                    && plugin.getBossRewardManager().isTracking(victim.getUniqueId())) {
                plugin.getBossRewardManager().recordDamage(victim.getUniqueId(), attacker.getUniqueId(), trueDmg);
            }
        }

        double remaining = victim.getHealth() - trueDmg;
        if (remaining <= 0) {
            victim.setHealth(Math.min(victim.getHealth(), 0.5));
            if (attacker != null) {
                victim.damage(1000.0, attacker);
            } else {
                victim.damage(1000.0);
            }
        } else {
            victim.setHealth(remaining);
            try {
                victim.playHurtAnimation(0f);
            } catch (Throwable ignored) {}
        }
    }

    public static void healPlayer(Player player, double amount) {
        if (player == null || !player.isOnline() || player.isDead() || amount <= 0) return;
        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        player.setHealth(Math.min(maxHp, player.getHealth() + amount));
    }

    public static double healWithOverhealShield(Player player, double amount, double maxAbsorption) {
        if (player == null || !player.isOnline() || player.isDead() || amount <= 0) return 0.0;
        AttributeInstance attr = player.getAttribute(AttributeUtils.MAX_HEALTH);
        double maxHp = (attr != null) ? attr.getValue() : 20.0;
        double cur = player.getHealth();
        double missing = Math.max(0.0, maxHp - cur);
        double directHeal = Math.min(amount, missing);
        double overheal = amount - directHeal;

        if (directHeal > 0) {
            player.setHealth(cur + directHeal);
        }
        if (overheal > 0 && maxAbsorption > 0) {
            double curAbs = player.getAbsorptionAmount();
            double gained = Math.min(maxAbsorption - curAbs, overheal * 0.5);
            if (gained > 0) {
                player.setAbsorptionAmount(curAbs + gained);
            }
        }
        return amount;
    }

    public static void applyAntiHeal(MobArenav2 plugin, LivingEntity target, double reductionFraction, long durationMs) {
        if (plugin == null || target == null || !target.isValid()) return;
        double existing = target.hasMetadata(META_ANTI_HEAL_REDUCTION)
                ? target.getMetadata(META_ANTI_HEAL_REDUCTION).get(0).asDouble()
                : 0.0;
        double best = Math.max(existing, Math.max(0.0, Math.min(1.0, reductionFraction)));
        target.setMetadata(META_ANTI_HEAL_REDUCTION, new FixedMetadataValue(plugin, best));
        target.setMetadata(META_ANTI_HEAL_EXPIRY, new FixedMetadataValue(plugin, System.currentTimeMillis() + durationMs));
    }

    public static void spawnParticleLine(Location from, Location to, Particle particle, int steps) {
        if (from == null || to == null || from.getWorld() == null || !from.getWorld().equals(to.getWorld())) return;
        Vector dir = to.toVector().subtract(from.toVector());
        int count = Math.max(2, steps);
        Vector step = dir.multiply(1.0 / count);
        Location cur = from.clone();
        for (int i = 0; i <= count; i++) {
            from.getWorld().spawnParticle(particle, cur, 1, 0, 0, 0, 0);
            cur.add(step);
        }
    }

    public static void repairAllEquipment(Player player, int amountPerItem) {
        if (player == null || amountPerItem <= 0) return;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            repairItem(armor, amountPerItem);
        }
        repairItem(player.getInventory().getItemInMainHand(), amountPerItem);
        repairItem(player.getInventory().getItemInOffHand(), amountPerItem);
    }

    public static void repairAllInventory(Player player, int amountPerItem) {
        if (player == null || amountPerItem <= 0) return;
        repairAllEquipment(player, amountPerItem);
        for (ItemStack item : player.getInventory().getStorageContents()) {
            repairItem(item, amountPerItem);
        }
    }

    public static boolean repairMostDamaged(Player player, double percentOfMax) {
        if (player == null) return false;
        ItemStack best = null;
        int highestDamage = 0;
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item != null && item.getItemMeta() instanceof Damageable dmg && dmg.getDamage() > highestDamage) {
                highestDamage = dmg.getDamage();
                best = item;
            }
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        if (main.getItemMeta() instanceof Damageable dmg && dmg.getDamage() > highestDamage) {
            highestDamage = dmg.getDamage();
            best = main;
        }
        if (best == null) return false;
        int maxDura = best.getType().getMaxDurability();
        int repair = Math.max(1, (int) Math.round(maxDura * percentOfMax));
        return repairItem(best, repair);
    }

    public static boolean repairItem(ItemStack item, int amount) {
        if (item == null || amount <= 0) return false;
        if (item.getItemMeta() instanceof Damageable dmg && dmg.getDamage() > 0) {
            dmg.setDamage(Math.max(0, dmg.getDamage() - amount));
            item.setItemMeta(dmg);
            return true;
        }
        return false;
    }

    public static void pushAway(LivingEntity mob, Location origin, double horizontalStrength, double verticalBoost) {
        if (mob == null || origin == null || isBoss(mob)) return;
        Vector vec = mob.getLocation().toVector().subtract(origin.toVector());
        vec.setY(0);
        if (vec.lengthSquared() < 1e-4) {
            vec = new Vector(1, 0, 0);
        } else {
            vec.normalize();
        }
        vec.multiply(horizontalStrength).setY(verticalBoost);
        mob.setVelocity(vec);
    }

    public static void scheduleNextTick(MobArenav2 plugin, Runnable task) {
        if (plugin != null && plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }
}
