package vn.meowchan12.mobarenav2.upgrade.handler.normal;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.handler.generic.UpgradeCombatUtils;

/**
 * #37 Midas Purse: Increases Vault payouts + Witch/Boss cash drops; side-effect reduces combat damage.
 */
public class MidasPurseUpgrade implements UpgradeHandler {

    @Override
    public String getType() {
        return "MIDAS_PURSE";
    }

    @Override
    public double getVaultMultiplierPercent(Player player, int level, UpgradeData data) {
        if (level <= 0 || data == null) return 0.0;
        return data.getStat("vault-bonus-percent", level, 20.0 * level);
    }

    @Override
    public void onAttack(EntityDamageByEntityEvent event, Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || data == null || !data.isSideEffectEnabled()) return;
        double pen = data.getSideEffect("damage-penalty-percent", level, 5.0) / 100.0;
        if (pen > 0) {
            event.setDamage(event.getDamage() * Math.max(0.5, 1.0 - pen));
        }
    }

    @Override
    public void onKill(Player player, LivingEntity victim, int level, Arena arena, UpgradeData data) {
        if (level <= 0 || player == null || victim == null || data == null) return;
        MobArenav2 plugin = UpgradeCombatUtils.plugin(arena);
        if (plugin == null || plugin.getEconomy() == null) return;

        double bonus = 0.0;
        if (UpgradeCombatUtils.isBoss(victim)) {
            bonus = data.getStat("boss-bonus-cash", level, 0.0);
        } else if (UpgradeCombatUtils.isSupportWitch(victim)) {
            bonus = data.getStat("witch-bonus-cash", level, 0.0);
        }
        if (bonus > 0) {
            plugin.getEconomy().depositPlayer(player, bonus);
            if (arena != null) {
                ArenaPlayerProfile prof = arena.getPlayerProfiles().get(player.getUniqueId());
                if (prof != null) prof.addMidasGoldEarned(bonus);
            }
        }
    }
}
