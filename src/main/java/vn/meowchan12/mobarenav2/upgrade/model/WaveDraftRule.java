package vn.meowchan12.mobarenav2.upgrade.model;

/**
 * [v8.4.0 / v8.4.10]: Immutable value object describing upgrade draft rules for a specific wave type.
 */
public class WaveDraftRule {

    public final int grantCount;
    public final double normalChance;
    public final double superChance;
    public final int guaranteedSuperSlots;
    public final int maxSuperSlots;
    public final int pityThreshold;

    public WaveDraftRule(int grantCount, double normalChance, double superChance,
                         int guaranteedSuperSlots, int maxSuperSlots, int pityThreshold) {
        this.grantCount = grantCount;
        this.normalChance = normalChance;
        this.superChance = superChance;
        this.guaranteedSuperSlots = guaranteedSuperSlots;
        this.maxSuperSlots = maxSuperSlots;
        this.pityThreshold = pityThreshold;
    }

    public double getNormalizedSuperProbability() {
        double total = normalChance + superChance;
        if (total <= 0.0) return 0.0;
        return Math.max(0.0, Math.min(1.0, superChance / total));
    }
}
