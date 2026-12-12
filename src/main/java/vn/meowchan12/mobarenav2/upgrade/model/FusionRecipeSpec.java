package vn.meowchan12.mobarenav2.upgrade.model;

/**
 * [v8.4.10]: YAML-driven Fusion recipe specification.
 */
public record FusionRecipeSpec(
        String component1,
        String component2,
        boolean requireMaxLevel,
        int freeSlots
) {
    public boolean isValid() {
        return component1 != null && !component1.isBlank()
                && component2 != null && !component2.isBlank();
    }
}
