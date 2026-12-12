package vn.meowchan12.mobarenav2.upgrade.model;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/**
 * [v8.4.10]: YAML-driven Maxed-Out (Overcap) reward card model.
 */
public record MaxedOutCard(
        String id,
        String displayName,
        Material material,
        String actionType,
        List<String> lore,
        ConfigurationSection section
) {
    public double getDouble(String key, double def) {
        return (section != null && section.contains(key)) ? section.getDouble(key, def) : def;
    }

    public int getInt(String key, int def) {
        return (section != null && section.contains(key)) ? section.getInt(key, def) : def;
    }
}
