package vn.meowchan12.mobarenav2.arena;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [v8.4.9 SECURITY]: Typed InventoryHolder to eliminate Title-Spoofing / Anvil-Rename GUI exploits,
 * paired with a centralized per-player GUI click rate limiter to prevent packet-spam race conditions.
 */
public class ArenaGuiHolder implements InventoryHolder {

    public enum GuiType {
        SELECT_CLASS,
        SETUP_CLASS,
        ENDLESS_VOTE,
        MATCH_DETAIL,
        STANDARD_UPGRADES,
        SUPER_UPGRADES_VAULT,
        UPGRADE_SELECTION,
        FUSION_DRAFT,
        ULTIMATE_PREVIEW,
        SUPPLY_EDITOR,
        BACKUP_VIEWER
    }

    private static final Map<UUID, Long> GUI_CLICK_COOLDOWNS = new ConcurrentHashMap<>();

    private final GuiType type;
    private final String targetId;
    private final UUID targetUuid;
    private final int page;
    private Inventory inventory;
    private boolean refunded = false;

    public ArenaGuiHolder(GuiType type) {
        this(type, null, null, 1);
    }

    public ArenaGuiHolder(GuiType type, String targetId) {
        this(type, targetId, null, 1);
    }

    public ArenaGuiHolder(GuiType type, String targetId, int page) {
        this(type, targetId, null, page);
    }

    public ArenaGuiHolder(GuiType type, String targetId, UUID targetUuid, int page) {
        this.type = type;
        this.targetId = targetId;
        this.targetUuid = targetUuid;
        this.page = page;
    }

    public GuiType getType() {
        return type;
    }

    public String getTargetId() {
        return targetId;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public int getPage() {
        return page;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public boolean isRefunded() {
        return refunded;
    }

    public void setRefunded(boolean refunded) {
        this.refunded = refunded;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /**
     * Checks and updates per-player GUI action cooldown.
     * @return true if the action is allowed; false if the player is clicking too fast.
     */
    public static boolean tryConsumeClick(UUID playerUuid, long cooldownMs) {
        if (playerUuid == null || cooldownMs <= 0L) return true;
        long now = System.currentTimeMillis();
        Long last = GUI_CLICK_COOLDOWNS.get(playerUuid);
        if (last != null && (now - last) < cooldownMs) {
            return false;
        }
        GUI_CLICK_COOLDOWNS.put(playerUuid, now);
        return true;
    }

    public static void clearCooldown(UUID playerUuid) {
        if (playerUuid != null) {
            GUI_CLICK_COOLDOWNS.remove(playerUuid);
        }
    }
}
