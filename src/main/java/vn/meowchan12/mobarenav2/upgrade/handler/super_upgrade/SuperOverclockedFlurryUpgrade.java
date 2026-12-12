package vn.meowchan12.mobarenav2.upgrade.handler.super_upgrade;

import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Super #3: SUPER: Overclocked Flurry (Purifies KB/hunger, +55% Attack Speed, 2-tick mob i-frames, 5-hit Tempo Surge).
 */
public class SuperOverclockedFlurryUpgrade implements UpgradeHandler {

    private static final String MOD_KEY = "ma_super_overclock_flurry_as";
    private final Map<UUID, Integer> hitCount = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "SUPER_OVERCLOCKED_FLURRY";
    }

    @Override
    public void onApply(Player player, int newLevel, UpgradeData data, Arena arena) {
        if (player == null || data == null) return;
        double asBoost = data.getStat("attack-speed-percent", newLevel, 55.0) / 100.0;
        UpgradeCombatUtils.applyAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY,
                asBoost, AttributeModifier.Operation.ADD_SCALAR);
    }

    @Override
    public int getCustomMobIFrameTicks(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null) return -1;
        return Math.max(0, data.getStatInt("target-i-frame-ticks", level, 2));
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || data == null) return;
        UUID pid = player.getUniqueId();
        int count = hitCount.getOrDefault(pid, 0) + 1;
        int req = data.getStatInt("hits-per-surge", level, 5);
        if (count >= req) {
            hitCount.put(pid, 0);
            int ticks = (int) (data.getStat("surge-seconds", level, 2.5) * 20);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0, false, false));
        } else {
            hitCount.put(pid, count);
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) hitCount.remove(player.getUniqueId());
        UpgradeCombatUtils.removeAttributeModifier(player, AttributeUtils.ATTACK_SPEED, MOD_KEY);
    }
}
