package vn.meowchan12.mobarenav2.listener;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.Arena;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;
import vn.meowchan12.mobarenav2.arena.ClassSetupGUI;
import vn.meowchan12.mobarenav2.arena.VoteGUI;
import vn.meowchan12.mobarenav2.utils.ColorUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GUIListener implements Listener {

    private final MobArenav2 plugin;

    public static final Map<UUID, String> pendingEffectAction = new ConcurrentHashMap<>();
    public static final Map<UUID, String> pendingEffectClass = new ConcurrentHashMap<>();

    // Tracks players who completed an upgrade pick so closing the GUI doesn't show the paused prompt
    public static final Set<UUID> completedUpgradeSelection = ConcurrentHashMap.newKeySet();

    public GUIListener(MobArenav2 plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!pendingEffectAction.containsKey(player.getUniqueId())) return;

        event.setCancelled(true);
        String action = pendingEffectAction.remove(player.getUniqueId());
        String className = pendingEffectClass.remove(player.getUniqueId());

        if (!player.hasPermission("mobarenav2.admin.setupclass") && !player.hasPermission("mobarenav2.admin")) {
            player.sendMessage("§c[MobArenav2] You do not have permission to configure classes!");
            return;
        }
        if (className == null || !className.matches("^[a-zA-Z0-9_-]+$")) {
            player.sendMessage("§c[MobArenav2] Invalid class identifier.");
            return;
        }

        String input = event.getMessage().trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (input.equalsIgnoreCase("cancel")) {
                player.sendMessage("§c[MobArenav2] Action cancelled.");
                ClassSetupGUI.open(player, plugin, className);
                return;
            }

            FileConfiguration config = plugin.getConfigManager().getClasses();
            String path = "classes." + className + ".effects";
            String currentEffects = config.getString(path, "");

            List<String> effList = new ArrayList<>();
            if (currentEffects != null && !currentEffects.isEmpty()) {
                for (String e : currentEffects.split(",")) {
                    String trimmed = e.trim();
                    if (!trimmed.isEmpty()) effList.add(trimmed);
                }
            }

            if ("ADD".equals(action)) {
                String[] parts = input.split(":");
                if (parts.length != 2) {
                    player.sendMessage("§c[MobArenav2] Invalid format! Use EFFECT:LEVEL (e.g., SPEED:1).");
                    ClassSetupGUI.open(player, plugin, className);
                    return;
                }
                String effName = parts[0].trim().toUpperCase();
                PotionEffectType effType = PotionEffectType.getByName(effName);
                if (effType == null) {
                    player.sendMessage("§c[MobArenav2] Unknown potion effect '" + effName + "'!");
                    ClassSetupGUI.open(player, plugin, className);
                    return;
                }
                int level;
                try {
                    level = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException e) {
                    player.sendMessage("§c[MobArenav2] Invalid effect level! Must be a number between 1 and 25.");
                    ClassSetupGUI.open(player, plugin, className);
                    return;
                }
                if (level < 1 || level > 25) {
                    player.sendMessage("§c[MobArenav2] Effect level must be between 1 and 25 for stability.");
                    ClassSetupGUI.open(player, plugin, className);
                    return;
                }

                String sanitized = effName + ":" + level;
                effList.removeIf(e -> e.toUpperCase().startsWith(effName + ":"));
                effList.add(sanitized);
                player.sendMessage("§a[MobArenav2] Successfully saved effect: §e" + sanitized);

            } else if ("REMOVE".equals(action)) {
                String effName = input.toUpperCase();
                boolean removed = effList.removeIf(e -> e.toUpperCase().startsWith(effName + ":") || e.toUpperCase().equals(effName));
                if (removed) {
                    player.sendMessage("§a[MobArenav2] Successfully removed effect: §e" + effName);
                } else {
                    player.sendMessage("§c[MobArenav2] Effect '" + effName + "' not found.");
                }
            }

            config.set(path, effList.isEmpty() ? null : String.join(", ", effList));
            try {
                config.save(new File(plugin.getDataFolder(), "classes.yml"));
                plugin.getClassManager().loadClasses();
            } catch (Exception ignored) {}

            ClassSetupGUI.open(player, plugin, className);
        });
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;

        if (holder.getType() == ArenaGuiHolder.GuiType.UPGRADE_SELECTION) {
            if (!completedUpgradeSelection.contains(player.getUniqueId())) {
                player.sendActionBar(ColorUtils.toAdventure("&e&l[⚡ Upgrade paused: Use &a&l/ma upgrade &e&lanytime to claim!]"));
            } else {
                completedUpgradeSelection.remove(player.getUniqueId());
            }
        } else if (holder.getType() == ArenaGuiHolder.GuiType.BACKUP_VIEWER) {
            if (!holder.isRefunded() && (player.hasPermission("mobarenav2.admin.inv") || player.hasPermission("mobarenav2.admin"))) {
                if (plugin.getInventoryBackupManager() != null) {
                    plugin.getInventoryBackupManager().syncBackupFromGUI(holder.getTargetUuid(), event.getInventory());
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ArenaGuiHolder.GuiType type = holder.getType();
        if (type == ArenaGuiHolder.GuiType.MATCH_DETAIL
                || type == ArenaGuiHolder.GuiType.SELECT_CLASS
                || type == ArenaGuiHolder.GuiType.ENDLESS_VOTE) {
            event.setCancelled(true);
            return;
        }

        if (type == ArenaGuiHolder.GuiType.BACKUP_VIEWER) {
            if (!player.hasPermission("mobarenav2.admin.inv") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
                return;
            }
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= 45 && rawSlot < 54) {
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.SETUP_CLASS) {
            if (!player.hasPermission("mobarenav2.admin.setupclass") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
                return;
            }
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= 45 && rawSlot < 54) {
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.SUPPLY_EDITOR) {
            if (!player.hasPermission("mobarenav2.admin.supply") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof ArenaGuiHolder holder)) return;

        ArenaGuiHolder.GuiType type = holder.getType();

        if (type == ArenaGuiHolder.GuiType.MATCH_DETAIL) {
            event.setCancelled(true);
            if (event.getClickedInventory() != event.getView().getTopInventory()) return;
            if (event.getCurrentItem() != null && (event.getCurrentItem().getType() == Material.BARRIER || event.getCurrentItem().getType() == Material.ARROW)) {
                player.closeInventory();
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.SELECT_CLASS) {
            event.setCancelled(true);
            if (event.getClickedInventory() != event.getView().getTopInventory()) return;
            if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 150L)) return;

            ItemStack clickedItem = event.getCurrentItem();
            if (clickedItem == null || !clickedItem.hasItemMeta()) return;

            boolean isAdminBypass = player.hasPermission("mobarenav2.bypass.class") || player.hasPermission("mobarenav2.admin");
            if (clickedItem.getType() == Material.BARRIER && !isAdminBypass) {
                player.sendMessage("§c[MobArenav2] This class is restricted or full!");
                return;
            }

            NamespacedKey key = new NamespacedKey(plugin, "class_id");
            if (clickedItem.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
                String className = clickedItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
                boolean success = plugin.getClassManager().equipClass(player, className);
                if (success) {
                    player.closeInventory();
                    player.sendMessage("§eType §a/ma ready §ewhen you are prepared to fight!");
                }
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.ENDLESS_VOTE) {
            event.setCancelled(true);
            if (event.getClickedInventory() != event.getView().getTopInventory()) return;
            if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 150L)) return;

            Arena arena = plugin.getArenaManager().getArenaByPlayer(player);
            if (arena == null || !arena.isVoting()) {
                player.closeInventory();
                return;
            }
            ItemStack clickedItem = event.getCurrentItem();
            if (clickedItem == null || !clickedItem.hasItemMeta()) return;

            NamespacedKey voteKey = new NamespacedKey(plugin, VoteGUI.VOTE_PDC_KEY);
            String choice = clickedItem.getItemMeta().getPersistentDataContainer().get(voteKey, PersistentDataType.STRING);

            if ("yes".equalsIgnoreCase(choice) || clickedItem.getType() == Material.EMERALD_BLOCK || clickedItem.getType() == Material.LIME_WOOL || event.getRawSlot() == 11) {
                plugin.getWaveManager().castVote(player, arena, true);
                player.closeInventory();
            } else if ("no".equalsIgnoreCase(choice) || clickedItem.getType() == Material.REDSTONE_BLOCK || clickedItem.getType() == Material.RED_WOOL || event.getRawSlot() == 15) {
                plugin.getWaveManager().castVote(player, arena, false);
                player.closeInventory();
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.BACKUP_VIEWER) {
            if (!player.hasPermission("mobarenav2.admin.inv") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
                player.closeInventory();
                player.sendMessage("§c[MobArenav2] You do not have permission to manage backup inventories!");
                return;
            }

            if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
                return;
            }

            int rawSlot = event.getRawSlot();
            if (rawSlot >= 45 && rawSlot < 54) {
                event.setCancelled(true);
                if (rawSlot == 49) {
                    if (!ArenaGuiHolder.tryConsumeClick(player.getUniqueId(), 250L)) return;
                    if (plugin.getInventoryBackupManager() != null) {
                        plugin.getInventoryBackupManager().refundBackupFromGUI(player, holder, event.getInventory());
                    }
                } else if (rawSlot == 53) {
                    player.closeInventory();
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
                }
            } else if (rawSlot >= 41 && rawSlot < 45 && event.getClickedInventory() == event.getView().getTopInventory()) {
                // Keep slots 41..44 untouched if admin only stores 0..40, or allow taking/moving safely
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.SUPPLY_EDITOR) {
            if (!player.hasPermission("mobarenav2.admin.supply") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
                player.closeInventory();
                player.sendMessage("§c[MobArenav2] You do not have permission to edit supplies!");
            }
            return;
        }

        if (type == ArenaGuiHolder.GuiType.SETUP_CLASS) {
            if (!player.hasPermission("mobarenav2.admin.setupclass") && !player.hasPermission("mobarenav2.admin")) {
                event.setCancelled(true);
                player.closeInventory();
                player.sendMessage("§c[MobArenav2] You do not have permission to configure classes!");
                return;
            }

            if (event.isShiftClick()) {
                event.setCancelled(true);
                player.sendMessage("§c[MobArenav2] Please drag and drop items manually instead of shift-clicking!");
                return;
            }

            if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
                return;
            }

            int slot = event.getRawSlot();
            if ((slot >= 0 && slot <= 44) || slot >= 54) {
                return;
            }

            event.setCancelled(true);
            ItemStack clickedItem = event.getCurrentItem();
            if (clickedItem == null || !clickedItem.hasItemMeta()) return;

            Inventory topInv = event.getView().getTopInventory();
            String className = holder.getTargetId();
            if (className == null || !className.matches("^[a-zA-Z0-9_-]+$")) {
                player.closeInventory();
                return;
            }

            if (slot == 45) {
                try {
                    String loreLine = ChatColor.stripColor(clickedItem.getItemMeta().getLore().get(0));
                    int currentLimit = Integer.parseInt(loreLine.split(":")[1].trim());
                    if (event.isLeftClick()) currentLimit++;
                    else if (event.isRightClick()) currentLimit--;
                    if (currentLimit < -1) currentLimit = -1;

                    ItemMeta meta = clickedItem.getItemMeta();
                    meta.setLore(Arrays.asList(
                            "§7Current Limit: §a" + currentLimit,
                            "§fLeft-Click: §a+1",
                            "§fRight-Click: §c-1",
                            "§7(Set to -1 for Unlimited)"
                    ));
                    clickedItem.setItemMeta(meta);
                    topInv.setItem(slot, clickedItem);
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
                } catch (Exception ignored) {}
            } else if (slot == 46) {
                try {
                    String loreLine = ChatColor.stripColor(clickedItem.getItemMeta().getLore().get(0));
                    int currentUpg = Integer.parseInt(loreLine.split(":")[1].trim());
                    if (event.isLeftClick()) currentUpg++;
                    else if (event.isRightClick()) currentUpg--;
                    if (currentUpg < 0) currentUpg = 0;

                    ItemMeta meta = clickedItem.getItemMeta();
                    meta.setLore(Arrays.asList(
                            "§7Current Slots: §a" + currentUpg,
                            "§fLeft-Click: §a+1",
                            "§fRight-Click: §c-1"
                    ));
                    clickedItem.setItemMeta(meta);
                    topInv.setItem(slot, clickedItem);
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
                } catch (Exception ignored) {}
            } else if (slot == 48) {
                saveLoadoutSilently(plugin, topInv, className);

                if (event.isLeftClick() || event.getClick() == org.bukkit.event.inventory.ClickType.MIDDLE) {
                    pendingEffectAction.put(player.getUniqueId(), "ADD");
                    pendingEffectClass.put(player.getUniqueId(), className);
                    player.closeInventory();
                    player.sendMessage("§a[MobArenav2] §bType the effect to ADD or EDIT in chat.");
                    player.sendMessage("§7Format: §fEFFECT_NAME:LEVEL §7(Example: SPEED:1, Max Level: 25)");
                    player.sendMessage("§cType 'cancel' to abort.");
                } else if (event.isRightClick()) {
                    pendingEffectAction.put(player.getUniqueId(), "REMOVE");
                    pendingEffectClass.put(player.getUniqueId(), className);
                    player.closeInventory();
                    player.sendMessage("§c[MobArenav2] §bType the effect name to REMOVE in chat.");
                    player.sendMessage("§7Example: SPEED");
                    player.sendMessage("§cType 'cancel' to abort.");
                }
            } else if (slot == 49) {
                boolean isCurrentlyEnabled = clickedItem.getType() == Material.ENCHANTED_GOLDEN_APPLE;
                boolean newState = !isCurrentlyEnabled;

                clickedItem.setType(newState ? Material.ENCHANTED_GOLDEN_APPLE : Material.APPLE);
                ItemMeta meta = clickedItem.getItemMeta();
                meta.setLore(Arrays.asList(
                        "§7Current: " + (newState ? "§aEnabled" : "§cDisabled"),
                        "",
                        "§7Fully restores health when",
                        "§7the player selects this class.",
                        "§7(Useful when using Health Boost)",
                        "",
                        "§fClick to toggle!"
                ));
                clickedItem.setItemMeta(meta);
                topInv.setItem(slot, clickedItem);
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.5f);
            } else if (slot == 53) {
                try {
                    saveLoadoutSilently(plugin, topInv, className);
                    player.closeInventory();
                    player.sendMessage("§a[MobArenav2] Successfully saved Class loadout for: §e" + className);
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
                } catch (Exception ex) {
                    player.sendMessage("§c[MobArenav2] An error occurred while saving! Please check the console.");
                    plugin.getLogger().warning("[MobArenav2] Error saving class setup for " + className + ": " + ex.getMessage());
                }
            }
        }
    }

    private void saveLoadoutSilently(MobArenav2 plugin, Inventory topInv, String className) {
        try {
            String limitLore = ChatColor.stripColor(topInv.getItem(45).getItemMeta().getLore().get(0));
            int limit = Integer.parseInt(limitLore.split(":")[1].trim());

            String upgLore = ChatColor.stripColor(topInv.getItem(46).getItemMeta().getLore().get(0));
            int upgSlots = Integer.parseInt(upgLore.split(":")[1].trim());

            boolean healOnStart = topInv.getItem(49) != null && topInv.getItem(49).getType() == Material.ENCHANTED_GOLDEN_APPLE;

            ItemStack[] armor = new ItemStack[4];
            armor[3] = topInv.getItem(0);
            armor[2] = topInv.getItem(1);
            armor[1] = topInv.getItem(2);
            armor[0] = topInv.getItem(3);

            List<ItemStack> items = new ArrayList<>();
            for (int i = 9; i <= 44; i++) {
                ItemStack it = topInv.getItem(i);
                if (it != null && it.getType() != Material.AIR) items.add(it);
            }

            if (items.isEmpty()) items.add(new ItemStack(Material.WOODEN_SWORD));

            plugin.getClassManager().saveClassSetup(className, armor, items, limit, healOnStart);
            plugin.getUpgradeManager().saveClassSlotLimit(className, upgSlots);
        } catch (Exception ignored) {}
    }
}
