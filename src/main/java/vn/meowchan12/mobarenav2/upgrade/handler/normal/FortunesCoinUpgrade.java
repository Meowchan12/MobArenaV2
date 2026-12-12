package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * #40 Fortune's Coin: Periodic coin flip boons + Super roll luck; side-effect has 25% Tails mild curse.
 */
public class FortunesCoinUpgrade implements UpgradeHandler {

    private final Map<UUID, Double> waveDamageBonus = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FORTUNES_COIN";
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        waveDamageBonus.remove(pid);

        int interval = Math.max(1, data.getStatInt("wave-interval", level, 5));
        if (arena.getCurrentWave() % interval != 0) return;

        if (data.isSideEffectEnabled()) {
            double curseChance = data.getSideEffect("curse-chance", level, 25.0);
            if (ThreadLocalRandom.current().nextDouble(100.0) < curseChance) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 0, false, false));
                if (player.getAbsorptionAmount() > 0) {
                    player.setAbsorptionAmount(Math.max(0.0, player.getAbsorptionAmount() - 4.0));
                }
                player.sendMessage("§e[Fortune's Coin] §cFlipped Tails! Brief Slowness I applied for 5s.");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                return;
            }
        }

        int roll = ThreadLocalRandom.current().nextInt(3);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        if (roll == 0) {
            double prize = data.getStat("vault-prize", level, 2500.0);
            if (plugin != null && plugin.getEconomy() != null) {
                plugin.getEconomy().depositPlayer(player, prize);
                ArenaPlayerProfile prof = arena.getPlayerProfiles().get(pid);
                if (prof != null) prof.addMidasGoldEarned(prize);
            }
            player.sendMessage("§6[Fortune's Coin] §aHeads! Won §6$" + UpgradeLoreFormatter.formatNumber(prize) + " Vault Money§a!");
        } else if (roll == 1) {
            double shield = data.getStat("shield-prize", level, 6.0);
            player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), shield));
            player.sendMessage("§6[Fortune's Coin] §aHeads! Gained §6+" + UpgradeLoreFormatter.formatNumber(shield) + " Absorption Shield§a!");
        } else {
            double dmgPct = data.getStat("damage-prize-percent", level, 12.0);
            waveDamageBonus.put(pid, dmgPct / 100.0);
            player.sendMessage("§6[Fortune's Coin] §aHeads! Gained §c+" + UpgradeLoreFormatter.formatNumber(dmgPct) + "% Damage §athis wave!");
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.5f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (player == null) return;
        Double bonus = waveDamageBonus.get(player.getUniqueId());
        if (bonus != null && bonus > 0) {
            event.setDamage(event.getDamage() * (1.0 + bonus));
        }
    }

    @Override
    public double getLuckBonus(Player player, int level, UpgradeData data) {
        if (level <= 0 || data == null) return 0.0;
        return data.getStat("luck-bonus", level, 0.0);
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) waveDamageBonus.remove(player.getUniqueId());
    }
}
