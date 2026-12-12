package vn.meowchan12.mobarenav2.manager;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import vn.meowchan12.mobarenav2.MobArenav2;
import vn.meowchan12.mobarenav2.arena.ArenaGuiHolder;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class InventoryBackupManager {

    private final MobArenav2 plugin;
    private final File backupFolder;
    private final Set<UUID> pendingJoins = new HashSet<>();

    public InventoryBackupManager(MobArenav2 plugin) {
        this.plugin = plugin;
        this.backupFolder = new File(plugin.getDataFolder(), "backups");
        if (!backupFolder.exists()) {
            backupFolder.mkdirs();
        }
    }

    public boolean isPendingJoin(UUID uuid) {
        return pendingJoins.contains(uuid);
    }

    public void addPending(UUID uuid) {
        pendingJoins.add(uuid);
    }

    public void removePending(UUID uuid) {
        pendingJoins.remove(uuid);
    }

    public boolean hasBackup(UUID uuid) {
        return new File(backupFolder, uuid.toString() + ".yml").exists();
    }

    // --- ASYNC BACKUP SYSTEM ---
    public void backupAndClear(Player player, Runnable onComplete) {
        UUID uuid = player.getUniqueId();
        File file = new File(backupFolder, uuid.toString() + ".yml");

        // 1. Clone data safely on the Main Thread
        ItemStack[] invContents = player.getInventory().getContents().clone();
        ItemStack[] armorContents = player.getInventory().getArmorContents().clone();
        float xp = player.getExp();
        int level = player.getLevel();
        double health = player.getHealth();
        org.bukkit.Location origLoc = player.getLocation().clone();

        // 2. Clear player's inventory immediately
        player.getInventory().clear();
        player.updateInventory();

        // 3. Save data to YAML on an Async Thread to prevent server lag
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            config.set("inventory", invContents);
            config.set("armor", armorContents);
            config.set("xp", xp);
            config.set("level", level);
            config.set("health", health);
            config.set("location", origLoc);

            try {
                config.save(file);
            } catch (IOException e) {
                plugin.getLogger().severe("[MobArenav2] CRITICAL ERROR: Could not save backup for " + player.getName());
                e.printStackTrace();
            }

            // 4. Return to Main Thread to execute the callback (Teleporting to arena)
            Bukkit.getScheduler().runTask(plugin, onComplete);
        });
    }

    // --- RESTORE SYSTEM ---
    @SuppressWarnings("unchecked")
    public void restoreBackup(Player player) {
        restoreBackup(player, null);
    }

    public void restoreBackup(Player player, Runnable onComplete) {
        File file = new File(backupFolder, player.getUniqueId().toString() + ".yml");
        if (!file.exists()) {
            if (onComplete != null) onComplete.run();
            return;
        }

        // [v6.4 FIX] I/O Optimization: Read backup YAML file asynchronously
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            
            // Return to Main Thread to apply the items and stats
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                
                // Wash away Arena garbage before restoring
                player.getInventory().clear();

                if (config.contains("inventory")) {
                    Object obj = config.get("inventory");
                    if (obj instanceof List) {
                        List<ItemStack> list = (List<ItemStack>) obj;
                        player.getInventory().setContents(list.toArray(new ItemStack[0]));
                    }
                }

                if (config.contains("armor")) {
                    Object obj = config.get("armor");
                    if (obj instanceof List) {
                        List<ItemStack> list = (List<ItemStack>) obj;
                        player.getInventory().setArmorContents(list.toArray(new ItemStack[0]));
                    }
                }

                if (config.contains("xp")) player.setExp((float) config.getDouble("xp"));
                if (config.contains("level")) player.setLevel(config.getInt("level"));
                if (config.contains("health")) player.setHealth(Math.min(config.getDouble("health"), 20.0));

                if (config.contains("location")) {
                    Object locObj = config.get("location");
                    if (locObj instanceof org.bukkit.Location savedLoc && savedLoc.getWorld() != null) {
                        boolean inMatch = plugin.getArenaManager() != null &&
                                (plugin.getArenaManager().isPlaying(player) || plugin.getArenaManager().isSpectating(player));
                        if (!inMatch) {
                            savedLoc.getWorld().getChunkAt(savedLoc).load(true);
                            player.teleport(savedLoc);
                        }
                    }
                }

                player.updateInventory();

                // Delete backup file to prevent item duplication
                file.delete();
                if (onComplete != null) {
                    onComplete.run();
                }
            });
        });
    }

    // --- ADMIN GUI VIEWER ---
    @SuppressWarnings("unchecked")
    public void openBackupGUI(Player admin, UUID targetUUID, String targetName) {
        File file = new File(backupFolder, targetUUID.toString() + ".yml");
        if (!file.exists()) {
            admin.sendMessage("§c[MobArenav2] No backup found for " + targetName + ".");
            return;
        }

        // [v6.4 FIX] I/O Optimization: Read backup YAML file asynchronously
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!admin.isOnline()) return;

                ArenaGuiHolder holder = new ArenaGuiHolder(ArenaGuiHolder.GuiType.BACKUP_VIEWER, targetName, targetUUID, 1);
                Inventory gui = Bukkit.createInventory(holder, 54, Component.text("§8Backup: " + targetName));
                holder.setInventory(gui);

                if (config.contains("inventory")) {
                    Object obj = config.get("inventory");
                    if (obj instanceof List) {
                        List<ItemStack> list = (List<ItemStack>) obj;
                        ItemStack[] contents = list.toArray(new ItemStack[0]);
                        for (int i = 0; i < contents.length && i < 45; i++) {
                            if (contents[i] != null) gui.setItem(i, contents[i]);
                        }
                    }
                }

                // [v8.4.9]: Admin Control Bar (Row 6: slots 45..53)
                ItemStack border = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
                ItemMeta bMeta = border.getItemMeta();
                if (bMeta != null) {
                    bMeta.setDisplayName(" ");
                    border.setItemMeta(bMeta);
                }
                for (int i = 45; i < 54; i++) {
                    gui.setItem(i, border);
                }

                Player onlineTarget = Bukkit.getPlayer(targetUUID);
                boolean isOnline = onlineTarget != null && onlineTarget.isOnline();

                ItemStack returnBtn = new ItemStack(Material.EMERALD_BLOCK);
                ItemMeta rMeta = returnBtn.getItemMeta();
                if (rMeta != null) {
                    rMeta.setDisplayName("§a§lRETURN INVENTORY TO PLAYER");
                    rMeta.setLore(Arrays.asList(
                            "§7Target: §e" + targetName,
                            "§7Status: " + (isOnline ? "§aOnline" : "§cOffline"),
                            "",
                            "§fClick to safely refund & restore",
                            "§fthis backup inventory to the player.",
                            "§7(Syncs any items edited above,",
                            "§7restores XP/location & deletes backup)"
                    ));
                    returnBtn.setItemMeta(rMeta);
                }
                gui.setItem(49, returnBtn);

                ItemStack closeBtn = new ItemStack(Material.BARRIER);
                ItemMeta cMeta = closeBtn.getItemMeta();
                if (cMeta != null) {
                    cMeta.setDisplayName("§c§lCLOSE");
                    closeBtn.setItemMeta(cMeta);
                }
                gui.setItem(53, closeBtn);

                admin.openInventory(gui);
            });
        });
    }

    /**
     * [v8.4.9]: Syncs any items taken or modified by an admin in slots 0..40 back to the backup file
     * so manual retrieval never causes item duplication upon auto-recovery.
     */
    public void syncBackupFromGUI(UUID targetUUID, Inventory gui) {
        if (targetUUID == null || gui == null) return;
        File file = new File(backupFolder, targetUUID.toString() + ".yml");
        if (!file.exists()) return;

        ItemStack[] updatedContents = new ItemStack[41];
        for (int i = 0; i < 41; i++) {
            updatedContents[i] = gui.getItem(i);
        }
        ItemStack[] updatedArmor = new ItemStack[4];
        updatedArmor[0] = gui.getItem(36);
        updatedArmor[1] = gui.getItem(37);
        updatedArmor[2] = gui.getItem(38);
        updatedArmor[3] = gui.getItem(39);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (!file.exists()) return;
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            config.set("inventory", updatedContents);
            config.set("armor", updatedArmor);
            try {
                config.save(file);
            } catch (IOException e) {
                plugin.getLogger().warning("[MobArenav2] Failed to sync modified backup for " + targetUUID + ": " + e.getMessage());
            }
        });
    }

    /**
     * [v8.4.9]: Admin-triggered refund button in Backup GUI.
     * Restores the remaining inventory in slots 0..40 plus backed-up XP/health/location directly to the player.
     */
    public void refundBackupFromGUI(Player admin, ArenaGuiHolder holder, Inventory gui) {
        if (admin == null || holder == null || gui == null) return;
        UUID targetUUID = holder.getTargetUuid();
        String targetName = (holder.getTargetId() != null) ? holder.getTargetId() : "Player";
        if (targetUUID == null) return;

        Player target = Bukkit.getPlayer(targetUUID);
        if (target == null || !target.isOnline()) {
            admin.sendMessage("§c[MobArenav2] Player §e" + targetName + " §cis offline! Wait for them to log in (auto-recovery restores on join), or retrieve items manually from the slots above.");
            admin.playSound(admin.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        if (plugin.getArenaManager() != null && (plugin.getArenaManager().isPlaying(target) || plugin.getArenaManager().isSpectating(target))) {
            admin.sendMessage("§c[MobArenav2] Player §e" + target.getName() + " §cis currently inside an arena! Kick or wait until they leave before refunding.");
            admin.playSound(admin.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        File file = new File(backupFolder, targetUUID.toString() + ".yml");
        if (!file.exists()) {
            admin.sendMessage("§c[MobArenav2] Backup file no longer exists or has already been refunded!");
            holder.setRefunded(true);
            admin.closeInventory();
            return;
        }

        // Snapshot current GUI slots 0..40 so admin edits (taken/left items) are respected
        ItemStack[] guiContents = new ItemStack[41];
        for (int i = 0; i < 41; i++) {
            ItemStack item = gui.getItem(i);
            guiContents[i] = (item != null) ? item.clone() : null;
        }

        holder.setRefunded(true);
        admin.closeInventory();
        admin.playSound(admin.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!target.isOnline()) {
                    admin.sendMessage("§c[MobArenav2] Target disconnected before refund completed; backup file preserved.");
                    return;
                }
                if (plugin.getArenaManager() != null && (plugin.getArenaManager().isPlaying(target) || plugin.getArenaManager().isSpectating(target))) {
                    admin.sendMessage("§c[MobArenav2] Target entered an arena before refund completed; refund aborted.");
                    return;
                }

                target.getInventory().clear();
                target.getInventory().setContents(guiContents);

                if (config.contains("xp")) target.setExp((float) config.getDouble("xp"));
                if (config.contains("level")) target.setLevel(config.getInt("level"));
                if (config.contains("health")) target.setHealth(Math.min(config.getDouble("health"), 20.0));

                if (config.contains("location")) {
                    Object locObj = config.get("location");
                    if (locObj instanceof org.bukkit.Location savedLoc && savedLoc.getWorld() != null) {
                        savedLoc.getWorld().getChunkAt(savedLoc).load(true);
                        target.teleport(savedLoc);
                    }
                }

                target.updateInventory();
                file.delete();

                admin.sendMessage("§a[MobArenav2] Successfully returned backup inventory to §e" + target.getName() + "§a!");
                target.sendMessage("§a[MobArenav2] An administrator has restored your backed-up survival inventory!");
            });
        });
    }
}