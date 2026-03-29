package dev.betterclans.manager;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.model.Clan.ClanRole;
import dev.betterclans.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.stream.Collectors;
import java.util.SortedMap;

public class GUIManager {

    private final BetterClans plugin;
    private final Map<UUID, String> openInventories;
    private final Map<UUID, Runnable> pendingConfirmations;
    private final Set<UUID> awaitingClanName;
    private final Map<UUID, Boolean> awaitingBankAmount; // true = deposit, false = withdraw

    public GUIManager(BetterClans plugin) {
        this.plugin = plugin;
        this.openInventories = new HashMap<>();
        this.pendingConfirmations = new HashMap<>();
        this.awaitingClanName = new HashSet<>();
        this.awaitingBankAmount = new HashMap<>();
    }

    // ========== Menu Openers ==========

    /**
     * Opens the main clan menu showing all available options.
     */
    public void openMainMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.main-menu.title", "&8&l Main Menu"));
        int size = config.getInt("gui.main-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        Clan clan = plugin.getClanManager().getPlayerClan(player);

        // Create Clan button
        ConfigurationSection createSection = config.getConfigurationSection("gui.items.create-clan");
        if (createSection != null) {
            ItemStack item = buildConfigItem(createSection);
            inv.setItem(createSection.getInt("slot", 11), item);
        }

        // Manage Clan button
        if (clan != null) {
            ConfigurationSection manageSection = config.getConfigurationSection("gui.items.manage-clan");
            if (manageSection != null) {
                ItemStack item = buildConfigItem(manageSection);
                inv.setItem(manageSection.getInt("slot", 13), item);
            }

            // Clan Bank button
            ConfigurationSection bankSection = config.getConfigurationSection("gui.items.clan-bank");
            if (bankSection != null) {
                ItemStack item = buildConfigItem(bankSection,
                        "{balance}", String.format("%.2f", clan.getBalance()));
                inv.setItem(bankSection.getInt("slot", 15), item);
            }

            // Clan Homes button
            ConfigurationSection homesSection = config.getConfigurationSection("gui.items.clan-homes");
            if (homesSection != null) {
                ItemStack item = buildConfigItem(homesSection);
                inv.setItem(homesSection.getInt("slot", 31), item);
            }

            // Clan Chat button
            ConfigurationSection chatSection = config.getConfigurationSection("gui.items.clan-chat");
            if (chatSection != null) {
                ItemStack item = buildConfigItem(chatSection);
                inv.setItem(chatSection.getInt("slot", 33), item);
            }
        }

        // Top Clans button (always visible)
        ConfigurationSection topSection = config.getConfigurationSection("gui.items.top-clans");
        if (topSection != null) {
            ItemStack item = buildConfigItem(topSection);
            inv.setItem(topSection.getInt("slot", 29), item);
        }

        openInventories.put(player.getUniqueId(), "main");
        player.openInventory(inv);
    }

    /**
     * Opens the clan creation confirmation menu.
     */
    public void openCreateMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.create-menu.title", "&8 Create Clan"));
        int size = config.getInt("gui.create-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        double cost = config.getDouble("clan.creation-cost", 5000.0);

        ConfigurationSection confirmSection = config.getConfigurationSection("gui.items.confirm");
        if (confirmSection != null) {
            ItemStack item = buildConfigItem(confirmSection, "{cost}", String.format("%.2f", cost));
            inv.setItem(confirmSection.getInt("slot", 11), item);
        }

        ConfigurationSection cancelSection = config.getConfigurationSection("gui.items.cancel");
        if (cancelSection != null) {
            ItemStack item = buildConfigItem(cancelSection);
            inv.setItem(cancelSection.getInt("slot", 15), item);
        }

        openInventories.put(player.getUniqueId(), "create");
        player.openInventory(inv);
    }

    /**
     * Opens the clan management menu with info, members, homes, disband, and transfer options.
     */
    public void openManageMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        String title = ColorUtil.translate(config.getString("gui.manage-menu.title", "&8 Clan Management"));
        int size = config.getInt("gui.manage-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        // Clan Info item
        ConfigurationSection infoSection = config.getConfigurationSection("gui.items.info");
        if (infoSection != null) {
            int maxMembers = config.getInt("clan.max-members", 20);
            int level = getClanLevel(clan);

            ItemStack item = buildConfigItem(infoSection,
                    "{clan_name}", clan.getDisplayName(),
                    "{level}", String.valueOf(level),
                    "{members}", String.valueOf(clan.getMemberCount()),
                    "{max}", String.valueOf(maxMembers),
                    "{balance}", String.format("%.2f", clan.getBalance()),
                    "{kdr}", String.format("%.2f", clan.getClanKDR()));
            inv.setItem(infoSection.getInt("slot", 4), item);
        }

        // Members button (use PLAYER_HEAD)
        ItemStack membersItem = createItem(Material.PLAYER_HEAD,
                ColorUtil.translate("&c&lClan Members"),
                Arrays.asList(
                        ColorUtil.translate("&7Click to view and manage members"),
                        ColorUtil.translate("&7Members: &e" + clan.getMemberCount())
                ));
        inv.setItem(20, membersItem);

        // Homes button
        ConfigurationSection homesSection = config.getConfigurationSection("gui.items.clan-homes");
        if (homesSection != null) {
            ItemStack item = buildConfigItem(homesSection);
            inv.setItem(24, item);
        }

        // Disband button (owner only)
        if (clan.isOwner(player.getUniqueId())) {
            ConfigurationSection disbandSection = config.getConfigurationSection("gui.items.disband");
            if (disbandSection != null) {
                ItemStack item = buildConfigItem(disbandSection);
                inv.setItem(disbandSection.getInt("slot", 49), item);
            }

            // Transfer button
            ConfigurationSection transferSection = config.getConfigurationSection("gui.items.transfer");
            if (transferSection != null) {
                ItemStack item = buildConfigItem(transferSection);
                inv.setItem(transferSection.getInt("slot", 45), item);
            }
        }

        // Back button
        ConfigurationSection backSection = config.getConfigurationSection("gui.items.back");
        if (backSection != null) {
            ItemStack item = buildConfigItem(backSection);
            inv.setItem(backSection.getInt("slot", 22), item);
        }

        openInventories.put(player.getUniqueId(), "manage");
        player.openInventory(inv);
    }

    /**
     * Opens the clan bank menu with deposit/withdraw buttons and balance display.
     */
    public void openBankMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        String title = ColorUtil.translate(config.getString("gui.bank-menu.title", "&8 Clan Bank"));
        int size = config.getInt("gui.bank-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        // Balance display (center top)
        ItemStack balanceItem = createItem(Material.GOLD_BLOCK,
                ColorUtil.translate("&6&lClan Balance"),
                Collections.singletonList(
                        ColorUtil.translate("&7Balance: &e$" + String.format("%.2f", clan.getBalance()))
                ));
        inv.setItem(4, balanceItem);

        // Deposit button
        ConfigurationSection depositSection = config.getConfigurationSection("gui.items.deposit");
        if (depositSection != null) {
            ItemStack item = buildConfigItem(depositSection);
            inv.setItem(depositSection.getInt("slot", 11), item);
        }

        // Withdraw button
        ConfigurationSection withdrawSection = config.getConfigurationSection("gui.items.withdraw");
        if (withdrawSection != null) {
            ItemStack item = buildConfigItem(withdrawSection);
            inv.setItem(withdrawSection.getInt("slot", 15), item);
        }

        // Back button
        ConfigurationSection backSection = config.getConfigurationSection("gui.items.back");
        if (backSection != null) {
            ItemStack item = buildConfigItem(backSection);
            inv.setItem(backSection.getInt("slot", 22), item);
        }

        openInventories.put(player.getUniqueId(), "bank");
        player.openInventory(inv);
    }

    /**
     * Opens the top clans menu showing top-ranked clans with player heads.
     */
    public void openTopMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.top-menu.title", "&8 Top Clans"));
        int size = config.getInt("gui.top-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        TopClanManager topManager = plugin.getTopClanManager();
        List<Clan> topClans = topManager.getTopClans();

        // Place top clans in slots 10-16 (first row center) and 19-25 (second row center)
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21};
        for (int i = 0; i < topClans.size() && i < slots.length; i++) {
            Clan clan = topClans.get(i);
            int position = i + 1;
            String medal = topManager.getMedal(position);
            int level = getClanLevel(clan);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            if (skullMeta != null) {
                // Set the skull owner to the clan owner for their skin
                skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(clan.getOwner()));

                String displayPrefix = medal.isEmpty() ? "" : medal + " ";
                skullMeta.setDisplayName(ColorUtil.translate(
                        displayPrefix + "&e#" + position + " &f" + clan.getDisplayName()));

                List<String> lore = new ArrayList<>();
                lore.add(ColorUtil.translate("&7Level: &a" + level));
                lore.add(ColorUtil.translate("&7Members: &e" + clan.getMemberCount()));
                lore.add(ColorUtil.translate("&7Balance: &6$" + String.format("%.2f", clan.getBalance())));
                lore.add(ColorUtil.translate("&7KDR: &c" + String.format("%.2f", clan.getClanKDR())));
                skullMeta.setLore(lore);

                head.setItemMeta(skullMeta);
            }
            inv.setItem(slots[i], head);
        }

        // Back button
        ConfigurationSection backSection = config.getConfigurationSection("gui.items.back");
        if (backSection != null) {
            ItemStack item = buildConfigItem(backSection);
            inv.setItem(backSection.getInt("slot", 22) + 27, item); // Offset for larger inventory
        }

        openInventories.put(player.getUniqueId(), "top");
        player.openInventory(inv);
    }

    /**
     * Opens the members menu showing all clan members with role management options.
     */
    public void openMembersMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        String title = ColorUtil.translate(config.getString("gui.members-menu.title", "&8 Clan Members"));
        int size = config.getInt("gui.members-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        Map<UUID, ClanRole> members = clan.getMembers();
        boolean isOwner = clan.isOwner(player.getUniqueId());
        boolean isModerator = clan.isModerator(player.getUniqueId());

        int slot = 0;
        for (Map.Entry<UUID, ClanRole> entry : members.entrySet()) {
            if (slot >= size - 9) break; // Reserve last row for navigation

            UUID memberUUID = entry.getKey();
            ClanRole role = entry.getValue();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            if (skullMeta != null) {
                skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(memberUUID));

                String playerName = Bukkit.getOfflinePlayer(memberUUID).getName();
                if (playerName == null) playerName = memberUUID.toString().substring(0, 8);

                String roleColor;
                switch (role) {
                    case OWNER:
                        roleColor = "&6";
                        break;
                    case MODERATOR:
                        roleColor = "&b";
                        break;
                    default:
                        roleColor = "&7";
                        break;
                }

                skullMeta.setDisplayName(ColorUtil.translate(roleColor + playerName));

                List<String> lore = new ArrayList<>();
                lore.add(ColorUtil.translate("&7Role: " + roleColor + role.name()));
                lore.add(ColorUtil.translate("&7Kills: &a" + clan.getKills(memberUUID)));
                lore.add(ColorUtil.translate("&7Deaths: &c" + clan.getDeaths(memberUUID)));
                lore.add(ColorUtil.translate("&7KDR: &e" + String.format("%.2f", clan.getKDR(memberUUID))));

                // Show management options in lore
                if (role != ClanRole.OWNER) {
                    lore.add("");
                    if (isOwner) {
                        if (role == ClanRole.MEMBER) {
                            lore.add(ColorUtil.translate("&aLeft-click to promote"));
                        } else if (role == ClanRole.MODERATOR) {
                            lore.add(ColorUtil.translate("&eLeft-click to demote"));
                        }
                        lore.add(ColorUtil.translate("&cRight-click to kick"));
                    } else if (isModerator && role == ClanRole.MEMBER) {
                        lore.add(ColorUtil.translate("&cRight-click to kick"));
                    }
                }

                skullMeta.setLore(lore);
                head.setItemMeta(skullMeta);
            }
            inv.setItem(slot, head);
            slot++;
        }

        // Back button in last row
        ConfigurationSection backSection = config.getConfigurationSection("gui.items.back");
        if (backSection != null) {
            ItemStack item = buildConfigItem(backSection);
            inv.setItem(size - 5, item); // Center of last row
        }

        openInventories.put(player.getUniqueId(), "members");
        player.openInventory(inv);
    }

    /**
     * Opens the clan homes menu showing all homes with teleport/set/delete options.
     */
    public void openHomesMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        String title = ColorUtil.translate(config.getString("gui.homes-menu.title", "&8 Clan Homes"));
        int size = config.getInt("gui.homes-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        Map<String, ClanHome> homes = clan.getHomes();
        int slot = 0;
        for (Map.Entry<String, ClanHome> entry : homes.entrySet()) {
            if (slot >= size - 9) break; // Reserve last row

            ClanHome home = entry.getValue();
            ItemStack item = createItem(Material.RED_BED,
                    ColorUtil.translate("&a&l" + home.name()),
                    Arrays.asList(
                            ColorUtil.translate("&7World: &f" + home.world()),
                            ColorUtil.translate("&7Location: &f" + String.format("%.1f, %.1f, %.1f", home.x(), home.y(), home.z())),
                            "",
                            ColorUtil.translate("&aLeft-click to teleport"),
                            ColorUtil.translate("&cRight-click to delete")
                    ));
            inv.setItem(slot, item);
            slot++;
        }

        // Set Home button
        boolean isModerator = clan.isModerator(player.getUniqueId());
        if (isModerator) {
            int maxHomes = config.getInt("clan.max-homes", 3);
            if (homes.size() < maxHomes) {
                ConfigurationSection setHomeSection = config.getConfigurationSection("gui.items.set-home");
                if (setHomeSection != null) {
                    ItemStack item = buildConfigItem(setHomeSection);
                    inv.setItem(size - 1, item); // Last slot of last row
                }
            }
        }

        // Back button
        ConfigurationSection backSection = config.getConfigurationSection("gui.items.back");
        if (backSection != null) {
            ItemStack item = buildConfigItem(backSection);
            inv.setItem(size - 5, item);
        }

        openInventories.put(player.getUniqueId(), "homes");
        player.openInventory(inv);
    }

    /**
     * Opens a generic confirmation menu with confirm and cancel buttons.
     *
     * @param player    the player to show the menu to
     * @param action    a description of the action being confirmed
     * @param onConfirm the runnable to execute on confirmation
     */
    public void openConfirmMenu(Player player, String action, Runnable onConfirm) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.confirm-menu.title", "&8 Confirm Action"));
        int size = config.getInt("gui.confirm-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        // Action description item in center
        ItemStack actionItem = createItem(Material.PAPER,
                ColorUtil.translate("&e&l" + action),
                Collections.singletonList(ColorUtil.translate("&7Please confirm or cancel this action.")));
        inv.setItem(4, actionItem);

        // Confirm button
        ConfigurationSection confirmSection = config.getConfigurationSection("gui.items.confirm");
        if (confirmSection != null) {
            ItemStack item = buildConfigItem(confirmSection);
            inv.setItem(confirmSection.getInt("slot", 11), item);
        }

        // Cancel button
        ConfigurationSection cancelSection = config.getConfigurationSection("gui.items.cancel");
        if (cancelSection != null) {
            ItemStack item = buildConfigItem(cancelSection);
            inv.setItem(cancelSection.getInt("slot", 15), item);
        }

        pendingConfirmations.put(player.getUniqueId(), onConfirm);
        openInventories.put(player.getUniqueId(), "confirm");
        player.openInventory(inv);
    }

    // ========== Helper Methods ==========

    /**
     * Creates an ItemStack with a display name and lore.
     *
     * @param material the material type
     * @param name     the display name (should already be color-translated)
     * @param lore     the lore lines (should already be color-translated)
     * @return the constructed ItemStack
     */
    public ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Fills all empty slots in the inventory with the configured filler item.
     *
     * @param inventory the inventory to fill
     */
    public void fillEmpty(Inventory inventory) {
        FileConfiguration config = plugin.getConfig();
        String materialName = config.getString("gui.filler.material", "GRAY_STAINED_GLASS_PANE");
        String fillerName = ColorUtil.translate(config.getString("gui.filler.name", " "));

        Material material;
        try {
            material = Material.valueOf(materialName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }

        ItemStack filler = createItem(material, fillerName, Collections.emptyList());

        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }

    /**
     * Gets the menu type a player currently has open.
     *
     * @param uuid the player's UUID
     * @return the menu type string, or null if no tracked menu is open
     */
    public String getMenuType(UUID uuid) {
        return openInventories.get(uuid);
    }

    /**
     * Removes the player from the tracked open inventories.
     *
     * @param uuid the player's UUID
     */
    public void removePlayer(UUID uuid) {
        openInventories.remove(uuid);
    }

    /**
     * Retrieves and removes the pending confirmation for a player.
     *
     * @param uuid the player's UUID
     * @return the pending Runnable, or null if none
     */
    public Runnable getPendingConfirmation(UUID uuid) {
        return pendingConfirmations.remove(uuid);
    }

    /**
     * Clears any pending confirmation for a player without executing it.
     *
     * @param uuid the player's UUID
     */
    public void clearPendingConfirmation(UUID uuid) {
        pendingConfirmations.remove(uuid);
    }

    /**
     * Alias for removePlayer, used by listeners.
     */
    public void removeMenuType(UUID uuid) {
        removePlayer(uuid);
    }

    /**
     * Alias for clearPendingConfirmation, used by listeners.
     */
    public void removePendingConfirmation(UUID uuid) {
        clearPendingConfirmation(uuid);
    }

    // ========== Awaiting Input State ==========

    public boolean isAwaitingClanName(UUID uuid) {
        return awaitingClanName.contains(uuid);
    }

    public void setAwaitingClanName(UUID uuid, boolean awaiting) {
        if (awaiting) {
            awaitingClanName.add(uuid);
        } else {
            awaitingClanName.remove(uuid);
        }
    }

    public boolean isAwaitingBankAmount(UUID uuid) {
        return awaitingBankAmount.containsKey(uuid);
    }

    /**
     * @param isDeposit true if awaiting a deposit amount, false for withdrawal
     */
    public void setAwaitingBankAmount(UUID uuid, boolean awaiting, boolean isDeposit) {
        if (awaiting) {
            awaitingBankAmount.put(uuid, isDeposit);
        } else {
            awaitingBankAmount.remove(uuid);
        }
    }

    /**
     * Returns true if the awaited bank operation is a deposit, false for withdrawal.
     */
    public boolean isAwaitingDeposit(UUID uuid) {
        return awaitingBankAmount.getOrDefault(uuid, true);
    }

    // ========== Public Level Computation ==========

    /**
     * Computes the clan level using the current config thresholds.
     * Exposed publicly for use by PlaceholderAPI expansion.
     */
    public int getClanLevelPublic(Clan clan) {
        return getClanLevel(clan);
    }

    // ========== Private Helpers ==========

    /**
     * Builds an ItemStack from a config section with optional placeholder replacements.
     */
    private ItemStack buildConfigItem(ConfigurationSection section, String... replacements) {
        String materialName = section.getString("material", "STONE");
        Material material;
        try {
            material = Material.valueOf(materialName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            material = Material.STONE;
        }

        String name = section.getString("name", "");
        name = applyReplacements(name, replacements);
        name = ColorUtil.translate(name);

        List<String> lore = section.getStringList("lore");
        List<String> translatedLore = lore.stream()
                .map(line -> applyReplacements(line, replacements))
                .map(ColorUtil::translate)
                .collect(Collectors.toList());

        return createItem(material, name, translatedLore);
    }

    /**
     * Applies alternating key-value replacements to a string.
     */
    private String applyReplacements(String text, String... replacements) {
        if (replacements == null || replacements.length < 2) {
            return text;
        }
        for (int i = 0; i < replacements.length - 1; i += 2) {
            if (replacements[i] != null && replacements[i + 1] != null) {
                text = text.replace(replacements[i], replacements[i + 1]);
            }
        }
        return text;
    }

    /**
     * Computes the clan level using the current config thresholds.
     */
    private int getClanLevel(Clan clan) {
        FileConfiguration config = plugin.getConfig();
        SortedMap<Double, Integer> thresholds = new TreeMap<>();
        ConfigurationSection section = config.getConfigurationSection("levels.thresholds");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    int level = Integer.parseInt(key);
                    double kdr = section.getDouble(key);
                    thresholds.put(kdr, level);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (thresholds.isEmpty()) {
            thresholds.put(0.0, 1);
        }

        double bankPerLevel = config.getDouble("levels.bank-bonus.amount-per-level", 10000.0);
        int maxBankBonus = config.getBoolean("levels.bank-bonus.enabled", true)
                ? config.getInt("levels.bank-bonus.max-bonus", 5)
                : 0;

        return clan.getLevel(thresholds, bankPerLevel, maxBankBonus);
    }
}
