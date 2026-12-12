package vn.meowchan12.mobarenav2.upgrade.config;

import vn.meowchan12.mobarenav2.upgrade.model.UpgradeDefinition;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * [v8.4.10]: Centralized dynamic lore formatter.
 * Automatically resolves %stat:<key>%, %next:<key>%, %side:<key>%, and %next_side:<key>%
 * so configurers only need to change numeric values once in YAML.
 */
public final class UpgradeLoreFormatter {

    private static final Pattern STAT_PATTERN = Pattern.compile("%(stat|next|side|next_side):([a-zA-Z0-9_.-]+)%");

    private UpgradeLoreFormatter() {}

    public static String formatNumber(double val) {
        if (Math.abs(val - Math.round(val)) < 1e-6) {
            return String.valueOf(Math.round(val));
        }
        return String.format(java.util.Locale.US, "%.2f", val)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }

    public static String formatDisplayName(UpgradeDefinition def, int level) {
        if (def == null) return "";
        String raw = def.displayName != null ? def.displayName : ("&a" + def.id);
        int displayLvl = Math.max(1, level);
        int nextLvl = Math.min(Math.max(1, def.maxLevel), displayLvl + 1);
        return ColorUtils.colorize(raw
                .replace("%current_level%", String.valueOf(displayLvl))
                .replace("%next_level%", String.valueOf(nextLvl))
                .replace("%max_level%", String.valueOf(def.maxLevel)));
    }

    public static List<String> formatLore(UpgradeDefinition def, int currentLevel) {
        if (def == null || def.lore == null || def.lore.isEmpty()) {
            return Collections.emptyList();
        }
        int displayLvl = Math.max(1, currentLevel);
        int nextLvl = Math.min(Math.max(1, def.maxLevel), displayLvl + 1);
        double curVal = def.getCurrentValue(currentLevel);
        double nextVal = def.getNextValue(currentLevel);
        boolean sideEnabled = def.isSideEffectEnabled();

        List<String> out = new ArrayList<>(def.lore.size());
        for (String line : def.lore) {
            if (line == null) continue;
            if (!sideEnabled && (line.contains("%side:") || line.contains("%next_side:"))) {
                continue;
            }

            String resolved = line
                    .replace("%current_level%", String.valueOf(displayLvl))
                    .replace("%next_level%", String.valueOf(nextLvl))
                    .replace("%max_level%", String.valueOf(def.maxLevel))
                    .replace("%current_value%", formatNumber(curVal))
                    .replace("%next_value%", formatNumber(nextVal));

            resolved = resolveDynamicTokens(def, resolved, displayLvl, nextLvl);
            out.add(ColorUtils.colorize(resolved));
        }
        return out;
    }

    private static String resolveDynamicTokens(UpgradeDefinition def, String input, int curLvl, int nextLvl) {
        Matcher matcher = STAT_PATTERN.matcher(input);
        if (!matcher.find()) return input;

        StringBuilder sb = new StringBuilder();
        matcher.reset();
        while (matcher.find()) {
            String tokenType = matcher.group(1);
            String key = matcher.group(2);
            double value = switch (tokenType) {
                case "stat" -> def.getStat(key, curLvl, 0.0);
                case "next" -> def.getStat(key, nextLvl, 0.0);
                case "side" -> def.getSideEffect(key, curLvl, 0.0);
                case "next_side" -> def.getSideEffect(key, nextLvl, 0.0);
                default -> 0.0;
            };
            matcher.appendReplacement(sb, Matcher.quoteReplacement(formatNumber(value)));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
