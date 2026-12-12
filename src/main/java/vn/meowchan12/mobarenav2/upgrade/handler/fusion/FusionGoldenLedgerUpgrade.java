package vn.meowchan12.mobarenav2.upgrade.handler.fusion;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fusion #19: Golden Ledger (Midas Purse + Fortune's Coin).
 */
public class FusionGoldenLedgerUpgrade implements UpgradeHandler {

    private final Map<UUID, Double> waveDamageBonus = new ConcurrentHashMap<>();

    @Override
    public String getType() {
        return "FUSION_GOLDEN_LEDGER";
    }

    @Override
    public double getVaultMultiplierPercent(Player player, int level, UpgradeData data) {
        return (level > 0 && data != null) ? data.getStat("vault-bonus-percent", level, 110.0) : 0.0;
    }

    @Override
    public double getLuckBonus(Player player, int level, UpgradeData data) {
        return (level > 0 && data != null) ? data.getStat("luck-bonus", level, 0.45) : 0.0;
    }

    @Override
    public void onWaveStart(Player player, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || arena == null || data == null) return;
        UUID pid = player.getUniqueId();
        waveDamageBonus.remove(pid);

        int interval = Math.max(1, data.getStatInt("wave-interval", level, 3));
        if (arena.getCurrentWave() % interval != 0) return;

        int skipIdx = ThreadLocalRandom.current().nextInt(3);
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        StringBuilder summary = new StringBuilder("§6[Golden Ledger] §aGuaranteed Boons: ");

        if (skipIdx != 0) {
            double prize = data.getStat("vault-prize", level, 8500.0);
            if (plugin != null && plugin.getEconomy() != null) {
                plugin.getEconomy().depositPlayer(player, prize);
                ArenaPlayerProfile prof = arena.getPlayerProfiles().get(pid);
                if (prof != null) prof.addMidasGoldEarned(prize);
            }
            summary.append("§6+$").append(UpgradeLoreFormatter.formatNumber(prize)).append(" ");
        }
        if (skipIdx != 1) {
            double shield = data.getStat("shield-prize", level, 10.0);
            player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), shield));
            summary.append("§e+").append(UpgradeLoreFormatter.formatNumber(shield)).append(" Shield ");
        }
        if (skipIdx != 2) {
            double pct = data.getStat("damage-prize-percent", level, 20.0);
            waveDamageBonus.put(pid, pct / 100.0);
            summary.append("§c+").append(UpgradeLoreFormatter.formatNumber(pct)).append("% DMG");
        }
        player.sendMessage(summary.toString().trim());
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.6f);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (player == null) return;
        Double b = waveDamageBonus.get(player.getUniqueId());
        if (b != null && b > 0) event.setDamage(event.getDamage() * (1.0 + b));
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        if (plugin == null || plugin.getEconomy() == null) return;

        double bonus = 0.0;
        if (UpgradeCombatUtils.isBoss(victim)) bonus = data.getStat("boss-bonus-cash", level, 3000.0);
        else if (UpgradeCombatUtils.isSupportWitch(victim)) bonus = data.getStat("witch-bonus-cash", level, 250.0);

        if (bonus > 0) {
            plugin.getEconomy().depositPlayer(player, bonus);
            if (arena != null) {
                ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
                if (prof != null) prof.addMidasGoldEarned(bonus);
            }
        }
    }

    @Override
    public void onReset(Player player, Arena arena) {
        if (player != null) waveDamageBonus.remove(player.getUniqueId());
    }
}
