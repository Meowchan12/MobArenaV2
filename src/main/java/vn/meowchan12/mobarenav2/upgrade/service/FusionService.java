package vn.meowchan12.mobarenav2.upgrade.service;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.model.FusionRecipeSpec;
import vn.meowchan12.mobarenav2.upgrade.model.UpgradeTier;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * [v8.4.10]: Fully YAML-driven Fusion service replacing hardcoded recipes in FusionManager.
 * Supports Normal(Max) + Normal(Max) and Super + Normal(Max) recipes configured in upgrades/fusion/*.yml.
 */
public class FusionService {

    private final MobArenav2 plugin;

    public FusionService(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    public List<UpgradeData> getAllFusionUpgrades() {
        return plugin.getUpgradeManager().getUpgradesByTier(UpgradeTier.FUSION);
    }

    public UpgradeData getFusion(String id) {
        UpgradeData data = plugin.getUpgradeManager().getUpgradeData(id);
        return (data != null && data.isFusion()) ? data : null;
    }

    public List<UpgradeData> getEligibleFusions(ArenaPlayerProfile profile) {
        List<UpgradeData> eligible = new ArrayList<>();
        if (profile == null) return eligible;

        for (UpgradeData fusion : getAllFusionUpgrades()) {
            if (!fusion.enabled || fusion.getFusionSpec() == null || !fusion.getFusionSpec().isValid()) continue;
            if (profile.getUpgradeLevel(fusion.id) > 0) continue;

            if (meetsRequirements(profile, fusion.getFusionSpec())) {
                eligible.add(fusion);
            }
        }
        return eligible;
    }

    public boolean meetsRequirements(ArenaPlayerProfile profile, FusionRecipeSpec spec) {
        if (profile == null || spec == null || !spec.isValid()) return false;
        int req1 = getRequiredLevel(spec.component1(), spec.requireMaxLevel());
        int req2 = getRequiredLevel(spec.component2(), spec.requireMaxLevel());
        return profile.getUpgradeLevel(spec.component1()) >= req1
                && profile.getUpgradeLevel(spec.component2()) >= req2;
    }

    public int getRequiredLevel(String upgradeId, boolean requireMax) {
        UpgradeData data = plugin.getUpgradeManager().getUpgradeData(upgradeId);
        if (data == null) return 1;
        return requireMax ? Math.max(1, data.maxLevel) : 1;
    }

    public boolean fuse(Player player, ArenaPlayerProfile profile, UpgradeData fusion, Arena arena) {
        if (player == null || profile == null || fusion == null || fusion.getFusionSpec() == null) return false;

        FusionRecipeSpec spec = fusion.getFusionSpec();
        if (!meetsRequirements(profile, spec)) {
            player.sendMessage(ColorUtils.colorize("&c[MobArenav2] You do not meet the Max-Level requirements for this fusion!"));
            return false;
        }

        // Reset both ingredient handlers cleanly before swapping
        UpgradeData d1 = plugin.getUpgradeManager().getUpgradeData(spec.component1());
        UpgradeData d2 = plugin.getUpgradeManager().getUpgradeData(spec.component2());
        if (plugin.getUpgradeRegistry() != null) {
            resetIngredient(d1, player, arena);
            resetIngredient(d2, player, arena);
        }

        profile.getOwnedUpgrades().remove(spec.component1());
        profile.getOwnedUpgrades().remove(spec.component2());
        profile.addUpgradeLevel(fusion.id);

        if (plugin.getUpgradeRegistry() != null) {
            plugin.getUpgradeRegistry().dispatchApply(player, 1, fusion, arena);
        }

        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.2f);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.5f);

        String comp1Name = formatIngredientName(d1, spec.component1());
        String comp2Name = formatIngredientName(d2, spec.component2());
        String fusionName = UpgradeLoreFormatter.formatDisplayName(fusion, 1);

        player.sendMessage(" ");
        player.sendMessage(ColorUtils.colorize("&6&l✦ [FUSION UPGRADE UNLOCKED] ✦"));
        player.sendMessage(ColorUtils.colorize("&aMerged &e" + comp1Name + " &aand &e" + comp2Name));
        player.sendMessage(ColorUtils.colorize("&ainto &f" + fusionName));
        player.sendMessage(ColorUtils.colorize("&b&l✔ Slot Compression: +" + spec.freeSlots() + " Upgrade Slot freed!"));
        player.sendMessage(" ");
        return true;
    }

    private void resetIngredient(UpgradeData ingredient, Player player, Arena arena) {
        if (ingredient == null) return;
        UpgradeHandler handler = plugin.getUpgradeRegistry().resolveHandler(ingredient);
        if (handler != null) {
            try {
                handler.onReset(player, arena);
            } catch (Exception ignored) {}
        }
    }

    public String formatIngredientName(UpgradeData data, String fallbackId) {
        if (data == null || data.displayName == null) return fallbackId;
        String name = data.displayName
                .replace("%current_level%", String.valueOf(data.maxLevel))
                .replace("%max_level%", String.valueOf(data.maxLevel));
        name = name.replaceAll("(?i)\\s*(&#[a-fA-F0-9]{6}|[&§][0-9a-fk-orA-FK-OR])?\\s*\\[Lv[^\\]]*\\]", "");
        return ColorUtils.colorize(name.trim());
    }

    public void checkAndSendFusionPrompt(Player player, ArenaPlayerProfile profile) {
        if (player == null || profile == null) return;
        List<UpgradeData> eligible = getEligibleFusions(profile);
        if (eligible.isEmpty()) return;

        TextComponent prefix = new TextComponent(ColorUtils.colorize("&6&l[FUSION] &eYour upgrades are ready to combine! "));
        TextComponent button = new TextComponent(ColorUtils.colorize("&a&l&n[CLICK HERE TO FUSE]&r"));
        button.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(ColorUtils.colorize("&eClick to open the Fusion Draft Menu\n&7Fusing combines 2 max cards into 1 and frees +1 slot!")).create()));
        button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ma fuse"));

        prefix.addExtra(button);
        player.spigot().sendMessage(prefix);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
    }
}
