package vn.meowchan12.mobarenav2.upgrade;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.*;

/**
 * [v8.4.10]: Lightweight Upgrade Synergy detector updated for the 40 Normal + 10 Super + 26 Fusion pool.
 */
public class SynergyManager {

    public record Synergy(String id, String name, String description, List<String> requiredUpgrades) {}

    private final MobArenav2 plugin;
    private final List<Synergy> synergies = new ArrayList<>();

    public SynergyManager(MobArenav2 plugin) {
        this.plugin = plugin;
        registerDefaults();
    }

    private void registerDefaults() {
        synergies.add(new Synergy(
                "elemental_storm",
                "&#FFFF55&l✦ ELEMENTAL TEMPEST ✦",
                "Arc Coil + Rimefrost Seal: Ice and lightning overwhelm clustered waves.",
                Arrays.asList("arc_coil", "rimefrost_seal")
        ));
        synergies.add(new Synergy(
                "vampiric_frenzy",
                "&#AA0000&l✦ CRIMSON FRENZY ✦",
                "Crimson Leech + Relentless Flurry: Rapid swings maximize lifesteal sustain.",
                Arrays.asList("crimson_leech", "relentless_flurry")
        ));
        synergies.add(new Synergy(
                "witch_hunter",
                "&#00CC44&l✦ WITCH SLAYER ✦",
                "Falconry Mark + Viper's Fang: Priority marks + 65% anti-heal shut down Support Witches.",
                Arrays.asList("falconry_mark", "vipers_fang")
        ));
        synergies.add(new Synergy(
                "living_fortress",
                "&#55FF55&l✦ LIVING FORTRESS ✦",
                "Oakheart Vitality + Dwarven Plate: High Max HP paired with heavy damage mitigation.",
                Arrays.asList("oakheart_vitality", "dwarven_plate")
        ));
        synergies.add(new Synergy(
                "team_vanguard",
                "&#FFD700&l✦ TEAM VANGUARD ✦",
                "Field Medic's Lantern + Warlord's Banner: Combined healing & offensive rally aura.",
                Arrays.asList("field_medics_lantern", "warlords_banner")
        ));
    }

    public List<Synergy> getActiveSynergies(ArenaPlayerProfile profile) {
        List<Synergy> active = new ArrayList<>();
        if (profile == null) return active;

        for (Synergy syn : synergies) {
            boolean allPresent = true;
            for (String req : syn.requiredUpgrades()) {
                if (profile.getUpgradeLevel(req) <= 0) {
                    allPresent = false;
                    break;
                }
            }
            if (allPresent) active.add(syn);
        }
        return active;
    }

    public void checkAndNotifyNewSynergies(Player player, ArenaPlayerProfile profile, Arena arena) {
        if (player == null || profile == null) return;
        for (Synergy syn : getActiveSynergies(profile)) {
            String tag = "synergy_notified_" + syn.id();
            if (!player.hasMetadata(tag)) {
                player.setMetadata(tag, new org.bukkit.metadata.FixedMetadataValue(plugin, true));
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.5f);
                player.sendMessage(" ");
                player.sendMessage(ColorUtils.colorize("&#FFAA00&l⚡ [UPGRADE SYNERGY UNLOCKED] ⚡"));
                player.sendMessage(ColorUtils.colorize(syn.name()));
                player.sendMessage(ColorUtils.colorize("&f" + syn.description()));
                player.sendMessage(" ");
            }
        }
    }
}
