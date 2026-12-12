package vn.meowchan12.mobarenav2.upgrade.fusion;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeHandler;
import vn.meowchan12.mobarenav2.upgrade.config.UpgradeLoreFormatter;
import vn.meowchan12.mobarenav2.upgrade.model.FusionRecipeSpec;
import vn.meowchan12.mobarenav2.upgrade.service.FusionService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * [v8.4.10 REFACTOR]: Backward-compatible facade over YAML-driven FusionService.
 */
public class FusionManager {

    public record UltimateRecipe(
            String id,
            String displayName,
            Material material,
            String comp1,
            String comp2,
            String type,
            UpgradeHandler handler,
            List<String> description
    ) {}

    private final MobArenav2 plugin;
    private final FusionService fusionService;

    public FusionManager(MobArenav2 plugin) {
        this.plugin = plugin;
        this.fusionService = new FusionService(plugin);
    }

    public FusionService getFusionService() {
        return fusionService;
    }

    public Collection<UltimateRecipe> getAllRecipes() {
        List<UltimateRecipe> out = new ArrayList<>();
        for (UpgradeData data : fusionService.getAllFusionUpgrades()) {
            out.add(toRecipe(data));
        }
        return out;
    }

    public UltimateRecipe getRecipe(String id) {
        UpgradeData data = fusionService.getFusion(id);
        return (data != null) ? toRecipe(data) : null;
    }

    public List<UltimateRecipe> getEligibleFusions(ArenaPlayerProfile profile) {
        List<UltimateRecipe> out = new ArrayList<>();
        for (UpgradeData data : fusionService.getEligibleFusions(profile)) {
            out.add(toRecipe(data));
        }
        return out;
    }

    public boolean fuse(Player player, ArenaPlayerProfile profile, UltimateRecipe recipe, Arena arena) {
        if (recipe == null) return false;
        UpgradeData data = fusionService.getFusion(recipe.id());
        return fusionService.fuse(player, profile, data, arena);
    }

    public void checkAndSendFusionPrompt(Player player, ArenaPlayerProfile profile) {
        fusionService.checkAndSendFusionPrompt(player, profile);
    }

    private UltimateRecipe toRecipe(UpgradeData data) {
        FusionRecipeSpec spec = data.getFusionSpec();
        String c1 = (spec != null) ? spec.component1() : "";
        String c2 = (spec != null) ? spec.component2() : "";
        UpgradeHandler handler = (plugin.getUpgradeRegistry() != null)
                ? plugin.getUpgradeRegistry().resolveHandler(data)
                : null;
        return new UltimateRecipe(
                data.id,
                data.displayName,
                data.material,
                c1,
                c2,
                data.type,
                handler,
                UpgradeLoreFormatter.formatLore(data, 1)
        );
    }
}
