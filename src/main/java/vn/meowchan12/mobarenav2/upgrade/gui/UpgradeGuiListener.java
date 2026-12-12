package vn.meowchan12.mobarenav2.upgrade.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;
import vn.meowchan12.mobarenav2.arena.ArenaPlayerProfile;
import vn.meowchan12.mobarenav2.listener.GUIListener;
import vn.meowchan12.mobarenav2.manager.UpgradeManager.UpgradeData;
import vn.meowchan12.mobarenav2.upgrade.UpgradeDraftType;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

/**
 * [v8.4.10]: Consolidated InventoryClick/Drag listener for all 5 Upgrade GUIs.
 */
public class UpgradeGuiListener implements Listener {

    private final MobArenav2 plugin;

    public UpgradeGuiListener(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;
        switch (holder.getType()) {
            case STANDARD_UPGRADES, SUPER_UPGRADES_VAULT, UPGRADE_SELECTION, FUSION_DRAFT, ULTIMATE_PREVIEW ->
                    event.setCancelled(true);
            default -> {}
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;

        ArenaGuiHolder.GuiType type = holder.getType();
        if (type != ArenaGuiHolder.GuiType.STANDARD_UPGRADES
                && type != ArenaGuiHolder.GuiType.SUPER_UPGRADES_VAULT
                && type != ArenaGuiHolder.GuiType.UPGRADE_SELECTION
                && type != ArenaGuiHolder.GuiType.FUSION_DRAFT
                && type != ArenaGuiHolder.GuiType.ULTIMATE_PREVIEW) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        switch (type) {
            case STANDARD_UPGRADES -> handleStandardDirectoryClick(event, player, holder);
            case SUPER_UPGRADES_VAULT -> handleSuperVaultClick(event, player);
            case ULTIMATE_PREVIEW -> handleFusionAlmanacClick(event, player, holder);
            case FUSION_DRAFT -> handleFusionDraftClick(event, player);
            case UPGRADE_SELECTION -> handleUpgradeSelectionClick(event, player);
            default -> {}
        }
    }

    private void handleStandardDirectoryClick(InventoryClickEvent event, Player player, ArenaGuiHolder holder) {
        if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 120L)) return;

        int slot = event.getRawSlot();
        String currentCat = (holder.getTargetId() != null) ? holder.getTargetId() : "ALL";
        int curPage = holder.getPage();

        if (slot == 49) {
            player.closeInventory();
        } else if (slot == 8) {
            SuperVaultGUI.open(player, plugin, 1);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        } else if (slot == 7) {
            FusionAlmanacGUI.open(player, plugin);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.2f);
        } else if (slot == 4) {
            String next = switch (currentCat) {
                case "ALL" -> "VANGUARD";
                case "VANGUARD" -> "MARKSMAN";
                case "MARKSMAN" -> "BULWARK";
                case "BULWARK" -> "ALCHEMY";
                case "ALCHEMY" -> "UTILITY";
                default -> "ALL";
            };
            StandardDirectoryGUI.open(player, plugin, 1, next);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.5f);
        } else if (slot == 45 && isArrow(event.getCurrentItem())) {
            StandardDirectoryGUI.open(player, plugin, Math.max(1, curPage - 1), currentCat);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        } else if (slot == 53 && isArrow(event.getCurrentItem())) {
            StandardDirectoryGUI.open(player, plugin, curPage + 1, currentCat);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        }
    }

    private void handleSuperVaultClick(InventoryClickEvent event, Player player) {
        if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 120L)) return;

        int slot = event.getRawSlot();
        if (slot == 49) {
            player.closeInventory();
        } else if (slot == 0) {
            StandardDirectoryGUI.open(player, plugin, 1, "ALL");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        } else if (slot == 8) {
            FusionAlmanacGUI.open(player, plugin);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.2f);
        }
    }

    private void handleFusionAlmanacClick(InventoryClickEvent event, Player player, ArenaGuiHolder holder) {
        if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 120L)) return;

        int slot = event.getRawSlot();
        String currentFilter = (holder.getTargetId() != null) ? holder.getTargetId() : "ALL";
        int curPage = holder.getPage();

        if (slot == 49) {
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
        } else if (slot == 0) {
            StandardDirectoryGUI.open(player, plugin, 1, "ALL");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        } else if (slot == 8) {
            SuperVaultGUI.open(player, plugin, 1);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
        } else if (slot == 4) {
            String next = switch (currentFilter) {
                case "ALL" -> "NORMAL";
                case "NORMAL" -> "SUPER";
                default -> "ALL";
            };
            FusionAlmanacGUI.open(player, plugin, 1, next);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.5f);
        } else if (slot == 45 && isArrow(event.getCurrentItem())) {
            FusionAlmanacGUI.open(player, plugin, Math.max(1, curPage - 1), currentFilter);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        } else if (slot == 53 && isArrow(event.getCurrentItem())) {
            FusionAlmanacGUI.open(player, plugin, curPage + 1, currentFilter);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        }
    }

    private void handleFusionDraftClick(InventoryClickEvent event, Player player) {
        if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 150L)) return;

        int slot = event.getRawSlot();
        if (slot == 22) {
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
            player.sendMessage(ColorUtils.colorize("&e[MobArenav2] Fusion saved for later. Type &a/ma fuse &ewhenever ready!"));
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        NamespacedKey key = new NamespacedKey(plugin, "fusion_recipe_id");
        String fusionId = clicked.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (fusionId == null) return;

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning()) {
            player.closeInventory();
            return;
        }
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        UpgradeData fusion = plugin.getFusionManager().getFusionService().getFusion(fusionId);
        if (profile != null && fusion != null) {
            player.closeInventory();
            plugin.getFusionManager().getFusionService().fuse(player, profile, fusion, arena);
        }
    }

    private void handleUpgradeSelectionClick(InventoryClickEvent event, Player player) {
        ItemStack current = event.getCurrentItem();
        if (current == null || !current.hasItemMeta()) return;
        if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 150L)) return;

        Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
        if (arena == null || !arena.isRunning() || !arena.getActivePlayers().contains(player.getUniqueId())) {
            player.closeInventory();
            return;
        }
        ArenaPlayerProfile profile = arena.getPlayerProfiles().get(player.getUniqueId());
        if (profile == null || profile.getPendingUpgradeChoices() <= 0) {
            GUIListener.completedUpgradeSelection.add(player.getUniqueId());
            player.closeInventory();
            return;
        }

        NamespacedKey rerollKey = new NamespacedKey(plugin, "ma_reroll_btn");
        if (current.getItemMeta().getPersistentDataContainer().has(rerollKey, PersistentDataType.BYTE)) {
            if (plugin.getUpgradeRerollService() != null) {
                plugin.getUpgradeRerollService().handleRerollClick(player, arena, profile, event.getInventory());
            }
            return;
        }

        NamespacedKey key = new NamespacedKey(plugin, "upgrade_id");
        String upgradeId = current.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (upgradeId == null) return;

        int rawSlot = event.getRawSlot();
        if ((event.getClick() == ClickType.MIDDLE || (event.isRightClick() && event.isShiftClick()))
                && (rawSlot == 11 || rawSlot == 13 || rawSlot == 15)) {
            UpgradeDraftGUI.handleCardBanish(player, arena, profile, event.getInventory(), rawSlot, upgradeId, plugin);
            return;
        }
        if (event.isRightClick() && (rawSlot == 11 || rawSlot == 13 || rawSlot == 15)) {
            UpgradeDraftGUI.handleCardPinToggle(player, arena, profile, event.getInventory(), rawSlot, plugin);
            return;
        }

        profile.clearPinnedUpgrade();

        if (upgradeId.startsWith("MAXED_OUT_")) {
            plugin.getUpgradeApplierService().applyMaxedOutCard(player, profile, upgradeId);
        } else {
            plugin.getUpgradeApplierService().applyUpgrade(player, arena, profile, upgradeId);
            String playerClass = profile.getSelectedClass() != null ? profile.getSelectedClass() : "None";
            int mSlots = plugin.getUpgradeManager().getMaxSlots(player, playerClass, arena);
            int uSlots = plugin.getUpgradeManager().getUsedSlots(profile);
            String itemName = current.getItemMeta().getDisplayName();
            player.sendMessage("§a§l✔ UPGRADED: §f" + itemName + " §7• §eSlots: §b" + uSlots + "§7/§b" + mSlots);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 2.0f);
        }

        profile.resetWaveRerolls();
        if (profile.getPendingUpgradeChoices() > 0) {
            profile.decrementPendingUpgradeChoices();
            if (profile.getPendingUpgradeChoices() > 0) {
                int remaining = profile.getPendingUpgradeChoices();
                UpgradeDraftType nextType = profile.peekPendingDraftType();
                String tag = switch (nextType) {
                    case BOSS -> "&6&l✦ BOSS REWARD ✦";
                    case SWARM -> "&d&l✦ SWARM REWARD ✦";
                    case STARTER -> "&#00FFFF&l✦ STARTER REWARD ✦";
                    default -> "&b&l✦ UPGRADE REWARD ✦";
                };
                player.sendActionBar(ColorUtils.toAdventure(tag + " &e&l" + remaining + " choice" + (remaining > 1 ? "s" : "") + " remaining! &f&l(Opening menu...)"));
                GUIListener.completedUpgradeSelection.add(player.getUniqueId());
                player.closeInventory();
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && arena.isRunning() && arena.getActivePlayers().contains(player.getUniqueId())) {
                        UpgradeDraftGUI.open(player, plugin);
                    }
                }, 5L);
                return;
            }
        }

        GUIListener.completedUpgradeSelection.add(player.getUniqueId());
        player.closeInventory();
    }

    private boolean isArrow(ItemStack item) {
        return item != null && item.getType() == Material.ARROW;
    }
}
