package vn.meowchan12.mobarenav2.upgrade.service;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.model.MaxedOutCard;
import vn.meowchan12.mobarenav2.utils.AttributeUtils;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

/**
 * [v8.4.10]: Applies selected upgrades, executes instant Normal -> Super evolution replacements,
 * and handles YAML-configured Maxed-Out overcap reward cards.
 */
public class UpgradeApplierService {

    private final MobArenav2 plugin;

    public UpgradeApplierService(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    public boolean applyUpgrade(Player player, Arena arena, ArenaPlayerProfile profile, String upgradeId) {
        if (player == null || arena == null || profile == null || upgradeId == null) return false;
        UpgradeData targetData = plugin.getUpgradeManager().getUpgradeData(upgradeId);
        if (targetData == null) return false;

        // [v8.4.10]: Automatic Super -> Normal Replacement (replaces base card in-place, strips side effects)
        boolean evolvedFromNormal = false;
        String replacedDisplay = null;
        if (targetData.isSuper() && targetData.getReplacesId() != null && !targetData.getReplacesId().isBlank()) {
            String baseId = targetData.getReplacesId();
            if (profile.getUpgradeLevel(baseId) > 0) {
                UpgradeData oldData = plugin.getUpgradeManager().getUpgradeData(baseId);
                if (oldData != null && plugin.getUpgradeRegistry() != null) {
                    UpgradeHandler oldHandler = plugin.getUpgradeRegistry().resolveHandler(oldData);
                    if (oldHandler != null) {
                        try {
                            oldHandler.onReset(player, arena);
                        } catch (Exception ignored) {}
                    }
                    replacedDisplay = UpgradeLoreFormatter.formatDisplayName(oldData, profile.getUpgradeLevel(baseId));
                }
                profile.getOwnedUpgrades().remove(baseId);
                evolvedFromNormal = true;
            }
        }

        profile.addUpgradeLevel(upgradeId);
        int newLevel = profile.getUpgradeLevel(upgradeId);

        if (targetData.isSuper()) {
            profile.incrementSuperUpgradesChosen();
        }

        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchApply(player, newLevel, targetData, arena);
        }

        if (evolvedFromNormal) {
            String superName = UpgradeLoreFormatter.formatDisplayName(targetData, newLevel);
            player.sendMessage(ColorUtils.colorize("&#FFAA00&l✦ [SUPER EVOLUTION] &f"
                    + (replacedDisplay != null ? replacedDisplay : targetData.getReplacesId())
                    + " &aevolved into &f" + superName + "&a! &7(Side effects purified!)"));
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.5f);
        }

        if (plugin.getSynergyManager() != null) {
            plugin.getSynergyManager().checkAndNotifyNewSynergies(player, profile, arena);
        }
        if (plugin.getFusionManager() != null) {
            plugin.getFusionManager().checkAndSendFusionPrompt(player, profile);
        }
        return true;
    }

    public boolean applyMaxedOutCard(Player player, ArenaPlayerProfile profile, String cardId) {
        MaxedOutCard card = null;
        for (MaxedOutCard c : plugin.getUpgradeManager().getMaxedOutCards()) {
            if (c.id().equalsIgnoreCase(cardId)) {
                card = c;
                break;
            }
        }
        if (card == null) return false;

        switch (card.actionType()) {
            case "HEAL" -> {
                double maxHp = 20.0;
                AttributeInstance hpAttr = player.getAttribute(AttributeUtils.MAX_HEALTH);
                if (hpAttr != null) maxHp = hpAttr.getValue();
                player.setHealth(maxHp);
                int dur = card.getInt("duration-ticks", 200);
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, dur, card.getInt("absorption-amplifier", 3)));
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, dur, card.getInt("resistance-amplifier", 1)));
                player.sendMessage("§a[MobArenav2] §eEmergency Recovery claimed! Full health restored.");
                player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.2f);
            }
            case "FULL_REPAIR" -> {
                repairInventory(player);
                player.sendMessage("§6§l⚒ [ARMORY RESTORED] §aAll equipped armor & inventory gear repaired to 100% durability!");
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
                player.getWorld().spawnParticle(Particle.SCRAPE, player.getLocation().add(0, 1.2, 0), 20, 0.4, 0.4, 0.4, 0.05);
            }
            case "OVERPOWER" -> {
                double pct = card.getDouble("damage-bonus-percent", 4.0);
                profile.addOvercapDamageBonusPercent(pct);
                player.sendMessage("§c§l[LIMIT BREAK] §eOverpower Mastery claimed! +" + UpgradeLoreFormatter.formatNumber(pct)
                        + "% Damage (Total: +" + UpgradeLoreFormatter.formatNumber(profile.getOvercapDamageBonusPercent()) + "%).");
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.8f);
                player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 25, 0.4, 0.4, 0.4, 0.05);
            }
            case "TRUE_STRIKE" -> {
                double td = card.getDouble("flat-true-damage", 2.0);
                profile.addOvercapFlatTrueDmg(td);
                player.sendMessage("§d§l[LIMIT BREAK] §eTrue Strike Essence claimed! +" + UpgradeLoreFormatter.formatNumber(td)
                        + " True DMG (Total: +" + UpgradeLoreFormatter.formatNumber(profile.getOvercapFlatTrueDmg()) + ").");
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.5f);
                player.getWorld().spawnParticle(Particle.ENCHANTED_HIT, player.getLocation().add(0, 1, 0), 25, 0.4, 0.4, 0.4, 0.1);
            }
            case "AGILITY" -> {
                double speedDelta = card.getDouble("speed-attribute-bonus", 0.004);
                double dispPct = card.getDouble("display-percent", 3.0);
                profile.addOvercapBonusSpeed(speedDelta);
                AttributeInstance speedAttr = player.getAttribute(AttributeUtils.MOVEMENT_SPEED);
                if (speedAttr != null) speedAttr.setBaseValue(speedAttr.getBaseValue() + speedDelta);
                player.sendMessage("§b§l[LIMIT BREAK] §eWindwalker Agility claimed! +" + UpgradeLoreFormatter.formatNumber(dispPct) + "% Movement Speed.");
                player.playSound(player.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1.0f, 1.6f);
                player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.5, 0), 20, 0.4, 0.2, 0.4, 0.05);
            }
            case "BOUNTY" -> {
                double cash = card.getDouble("money", 50000.0);
                if (plugin.getEconomy() != null && cash > 0) {
                    plugin.getEconomy().depositPlayer(player, cash);
                }
                java.text.DecimalFormat df = new java.text.DecimalFormat("#,###");
                player.sendMessage("§6§l[BOUNTY CLAIMED] §a+$" + df.format(cash) + " Vault Money deposited!");
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);
                player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.1);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void repairInventory(Player player) {
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            repairItem(armor);
        }
        repairItem(player.getInventory().getItemInMainHand());
        repairItem(player.getInventory().getItemInOffHand());
        for (ItemStack item : player.getInventory().getStorageContents()) {
            repairItem(item);
        }
    }

    private void repairItem(ItemStack item) {
        if (item != null && item.getItemMeta() instanceof Damageable dmg && dmg.hasDamage()) {
            dmg.setDamage(0);
            item.setItemMeta(dmg);
        }
    }
}
