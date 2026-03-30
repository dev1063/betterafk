package dev.betterclans.manager;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.model.Clan.ClanRole;
import dev.betterclans.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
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

    // Slot constants for dynamic main menu
    public static final int NO_CLAN_CREATE_SLOT = 11;
    public static final int NO_CLAN_TOP_SLOT = 13;
    public static final int NO_CLAN_INFO_SLOT = 15;

    public static final int HAS_CLAN_INFO_SLOT = 10;
    public static final int HAS_CLAN_MEMBERS_SLOT = 12;
    public static final int HAS_CLAN_BANK_SLOT = 14;
    public static final int HAS_CLAN_SETTINGS_SLOT = 16;
    public static final int HAS_CLAN_TOP_SLOT = 22;
    public static final int HAS_CLAN_HOMES_SLOT = 20;
    public static final int HAS_CLAN_CHAT_SLOT = 24;
    public static final int HAS_CLAN_LEAVE_SLOT = 40;

    // Members menu
    public static final int MEMBERS_INVITE_SLOT = 45;
    public static final int MEMBERS_BACK_SLOT = 49;

    // Settings menu
    public static final int SETTINGS_DESC_SLOT = 11;
    public static final int SETTINGS_TAG_SLOT = 15;
    public static final int SETTINGS_BACK_SLOT = 22;

    public GUIManager(BetterClans plugin) {
        this.plugin = plugin;
        this.openInventories = new HashMap<>();
        this.pendingConfirmations = new HashMap<>();
    }

    // ========== Menu Openers ==========

    /**
     * Opens the dynamic main clan menu.
     * Shows different layouts depending on whether the player has a clan.
     */
    public void openMainMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.main-menu.title", "&8&l Main Menu"));
        int size = config.getInt("gui.main-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        Clan clan = plugin.getClanManager().getPlayerClan(player);

        if (clan == null) {
            // === Player WITHOUT clan ===
            // Create Clan button (green)
            double cost = config.getDouble("clan.creation-cost", 5000.0);
            inv.setItem(NO_CLAN_CREATE_SLOT, createItem(Material.EMERALD,
                    ColorUtil.translate("&a&lCreate Clan"),
                    Arrays.asList(
                            ColorUtil.translate("&7Click to create a new clan"),
                            ColorUtil.translate("&7Cost: &e$" + String.format("%.2f", cost))
                    )));

            // Top Clans button
            inv.setItem(NO_CLAN_TOP_SLOT, createItem(Material.DIAMOND,
                    ColorUtil.translate("&d&lTop Clans"),
                    Collections.singletonList(
                            ColorUtil.translate("&7View the top ranked clans")
                    )));

            // Info button - how clans work
            inv.setItem(NO_CLAN_INFO_SLOT, createItem(Material.BOOK,
                    ColorUtil.translate("&e&lHow Clans Work"),
                    Arrays.asList(
                            ColorUtil.translate("&7Clans are groups of players"),
                            ColorUtil.translate("&7who work together."),
                            ColorUtil.translate(""),
                            ColorUtil.translate("&7Features:"),
                            ColorUtil.translate("&a- &7Shared bank"),
                            ColorUtil.translate("&a- &7Clan homes"),
                            ColorUtil.translate("&a- &7Private chat"),
                            ColorUtil.translate("&a- &7KDR leveling system"),
                            ColorUtil.translate(""),
                            ColorUtil.translate("&eCreate a clan to get started!")
                    )));
        } else {
            // === Player WITH clan ===
            int level = getClanLevel(clan);
            int maxMembers = config.getInt("clan.max-members", 20);

            // Clan Info
            inv.setItem(HAS_CLAN_INFO_SLOT, createItem(Material.BOOK,
                    ColorUtil.translate("&f&lClan Info"),
                    Arrays.asList(
                            ColorUtil.translate("&7Clan: &f" + clan.getDisplayName()),
                            ColorUtil.translate("&7Level: &a" + level),
                            ColorUtil.translate("&7Members: &e" + clan.getMemberCount() + "/" + maxMembers),
                            ColorUtil.translate("&7Balance: &6$" + String.format("%.2f", clan.getBalance())),
                            ColorUtil.translate("&7KDR: &c" + String.format("%.2f", clan.getClanKDR())),
                            ColorUtil.translate(""),
                            ColorUtil.translate("&eClick to view full info")
                    )));

            // Members
            inv.setItem(HAS_CLAN_MEMBERS_SLOT, createItem(Material.PLAYER_HEAD,
                    ColorUtil.translate("&c&lMembers"),
                    Arrays.asList(
                            ColorUtil.translate("&7Click to manage members"),
                            ColorUtil.translate("&7Members: &e" + clan.getMemberCount())
                    )));

            // Bank
            inv.setItem(HAS_CLAN_BANK_SLOT, createItem(Material.GOLD_INGOT,
                    ColorUtil.translate("&6&lClan Bank"),
                    Arrays.asList(
                            ColorUtil.translate("&7Click to access clan bank"),
                            ColorUtil.translate("&7Balance: &e$" + String.format("%.2f", clan.getBalance()))
                    )));

            // Settings
            inv.setItem(HAS_CLAN_SETTINGS_SLOT, createItem(Material.COMPARATOR,
                    ColorUtil.translate("&b&lSettings"),
                    Arrays.asList(
                            ColorUtil.translate("&7Edit clan description & tag"),
                            ColorUtil.translate("&7Description: &f" + (clan.getDescription().isEmpty() ? "&7None" : clan.getDescription())),
                            ColorUtil.translate("&7Tag: &f" + (clan.getTag().isEmpty() ? "&7None" : clan.getTag()))
                    )));

            // Homes
            inv.setItem(HAS_CLAN_HOMES_SLOT, createItem(Material.RED_BED,
                    ColorUtil.translate("&2&lClan Homes"),
                    Arrays.asList(
                            ColorUtil.translate("&7Teleport to clan homes"),
                            ColorUtil.translate("&7Homes: &e" + clan.getHomes().size())
                    )));

            // Top Clans
            inv.setItem(HAS_CLAN_TOP_SLOT, createItem(Material.DIAMOND,
                    ColorUtil.translate("&d&lTop Clans"),
                    Collections.singletonList(
                            ColorUtil.translate("&7View the top ranked clans")
                    )));

            // Clan Chat
            inv.setItem(HAS_CLAN_CHAT_SLOT, createItem(Material.WRITABLE_BOOK,
                    ColorUtil.translate("&e&lClan Chat"),
                    Collections.singletonList(
                            ColorUtil.translate("&7Toggle clan chat mode")
                    )));

            // Leave Clan (red)
            if (!clan.isOwner(player.getUniqueId())) {
                inv.setItem(HAS_CLAN_LEAVE_SLOT, createItem(Material.BARRIER,
                        ColorUtil.translate("&c&lLeave Clan"),
                        Arrays.asList(
                                ColorUtil.translate("&7Click to leave your clan"),
                                ColorUtil.translate("&c&oThis action cannot be undone!")
                        )));
            } else {
                // Owner sees disband instead
                inv.setItem(HAS_CLAN_LEAVE_SLOT, createItem(Material.TNT,
                        ColorUtil.translate("&4&lDisband Clan"),
                        Arrays.asList(
                                ColorUtil.translate("&7Click to disband your clan"),
                                ColorUtil.translate("&c&oThis action cannot be undone!")
                        )));
            }
        }

        openInventories.put(player.getUniqueId(), "main");
        player.openInventory(inv);
    }

    /**
     * Opens the clan settings menu for editing description and tag.
     */
    public void openSettingsMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        String title = ColorUtil.translate(config.getString("gui.settings-menu.title", "&8&l Settings"));
        int size = config.getInt("gui.settings-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        // Edit Description
        String currentDesc = clan.getDescription().isEmpty() ? "&7None set" : clan.getDescription();
        inv.setItem(SETTINGS_DESC_SLOT, createItem(Material.WRITABLE_BOOK,
                ColorUtil.translate("&a&lEdit Description"),
                Arrays.asList(
                        ColorUtil.translate("&7Current: &f" + currentDesc),
                        ColorUtil.translate(""),
                        ColorUtil.translate("&eClick to edit via chat")
                )));

        // Edit Tag
        String currentTag = clan.getTag().isEmpty() ? "&7None set" : clan.getTag();
        inv.setItem(SETTINGS_TAG_SLOT, createItem(Material.NAME_TAG,
                ColorUtil.translate("&a&lEdit Tag"),
                Arrays.asList(
                        ColorUtil.translate("&7Current: &f" + currentTag),
                        ColorUtil.translate(""),
                        ColorUtil.translate("&eClick to edit via chat")
                )));

        // Back
        inv.setItem(SETTINGS_BACK_SLOT, createItem(Material.ARROW,
                ColorUtil.translate("&c&lBack"),
                Collections.singletonList(ColorUtil.translate("&7Return to main menu"))));

        openInventories.put(player.getUniqueId(), "settings");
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
        inv.setItem(4, createItem(Material.GOLD_BLOCK,
                ColorUtil.translate("&6&lClan Balance"),
                Collections.singletonList(
                        ColorUtil.translate("&7Balance: &e$" + String.format("%.2f", clan.getBalance()))
                )));

        // Deposit button (green)
        inv.setItem(11, createItem(Material.HOPPER,
                ColorUtil.translate("&a&lDeposit"),
                Arrays.asList(
                        ColorUtil.translate("&7Click to deposit money"),
                        ColorUtil.translate("&7Left-click: &e$1,000"),
                        ColorUtil.translate("&7Right-click: &e$10,000"),
                        ColorUtil.translate("&7Shift-click: &eCustom amount")
                )));

        // Withdraw button (red)
        inv.setItem(15, createItem(Material.CHEST_MINECART,
                ColorUtil.translate("&c&lWithdraw"),
                Arrays.asList(
                        ColorUtil.translate("&7Click to withdraw money"),
                        ColorUtil.translate("&7Left-click: &e$1,000"),
                        ColorUtil.translate("&7Right-click: &e$10,000"),
                        ColorUtil.translate("&7Shift-click: &eCustom amount")
                )));

        // Back button
        inv.setItem(22, createItem(Material.ARROW,
                ColorUtil.translate("&c&lBack"),
                Collections.singletonList(ColorUtil.translate("&7Return to main menu"))));

        openInventories.put(player.getUniqueId(), "bank");
        player.openInventory(inv);
    }

    /**
     * Opens the top clans menu showing top-ranked clans with player heads.
     * Clickable to view clan info.
     */
    public void openTopMenu(Player player) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.top-menu.title", "&8 Top Clans"));
        int size = config.getInt("gui.top-menu.size", 54);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        TopClanManager topManager = plugin.getTopClanManager();
        List<Clan> topClans = topManager.getTopClans();

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21};
        for (int i = 0; i < topClans.size() && i < slots.length; i++) {
            Clan clan = topClans.get(i);
            int position = i + 1;
            String medal = topManager.getMedal(position);
            int level = getClanLevel(clan);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            if (skullMeta != null) {
                skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(clan.getOwner()));

                String displayPrefix = medal.isEmpty() ? "" : medal + " ";
                skullMeta.setDisplayName(ColorUtil.translate(
                        displayPrefix + "&e#" + position + " &f" + clan.getDisplayName()));

                List<String> lore = new ArrayList<>();
                lore.add(ColorUtil.translate("&7Level: &a" + level));
                lore.add(ColorUtil.translate("&7Members: &e" + clan.getMemberCount()));
                lore.add(ColorUtil.translate("&7Balance: &6$" + String.format("%.2f", clan.getBalance())));
                lore.add(ColorUtil.translate("&7KDR: &c" + String.format("%.2f", clan.getClanKDR())));
                lore.add(ColorUtil.translate(""));
                lore.add(ColorUtil.translate("&eClick to view clan info"));
                skullMeta.setLore(lore);

                head.setItemMeta(skullMeta);
            }
            inv.setItem(slots[i], head);
        }

        // Sort indicator
        String sortBy = config.getString("top.sort-by", "level");
        inv.setItem(4, createItem(Material.HOPPER,
                ColorUtil.translate("&e&lSorted by: &f" + sortBy),
                Collections.singletonList(ColorUtil.translate("&7Showing top clans by " + sortBy))));

        // Back button
        inv.setItem(49, createItem(Material.ARROW,
                ColorUtil.translate("&c&lBack"),
                Collections.singletonList(ColorUtil.translate("&7Return to main menu"))));

        openInventories.put(player.getUniqueId(), "top");
        player.openInventory(inv);
    }

    /**
     * Opens the members menu with player heads, management, and invite button.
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
            if (slot >= size - 9) break;

            UUID memberUUID = entry.getKey();
            ClanRole role = entry.getValue();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            if (skullMeta != null) {
                skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(memberUUID));

                String playerName = Bukkit.getOfflinePlayer(memberUUID).getName();
                if (playerName == null) playerName = memberUUID.toString().substring(0, 8);

                String roleColor = switch (role) {
                    case OWNER -> "&6";
                    case MODERATOR -> "&b";
                    default -> "&7";
                };

                skullMeta.setDisplayName(ColorUtil.translate(roleColor + playerName));

                List<String> lore = new ArrayList<>();
                lore.add(ColorUtil.translate("&7Role: " + roleColor + role.name()));
                lore.add(ColorUtil.translate("&7Kills: &a" + clan.getKills(memberUUID)));
                lore.add(ColorUtil.translate("&7Deaths: &c" + clan.getDeaths(memberUUID)));
                lore.add(ColorUtil.translate("&7KDR: &e" + String.format("%.2f", clan.getKDR(memberUUID))));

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

        // Invite Player button (green, moderators+)
        if (isOwner || isModerator) {
            inv.setItem(MEMBERS_INVITE_SLOT, createItem(Material.EMERALD,
                    ColorUtil.translate("&a&lInvite Player"),
                    Arrays.asList(
                            ColorUtil.translate("&7Click to invite a player"),
                            ColorUtil.translate("&7to your clan via chat input")
                    )));
        }

        // Back button
        inv.setItem(MEMBERS_BACK_SLOT, createItem(Material.ARROW,
                ColorUtil.translate("&c&lBack"),
                Collections.singletonList(ColorUtil.translate("&7Return to main menu"))));

        openInventories.put(player.getUniqueId(), "members");
        player.openInventory(inv);
    }

    /**
     * Opens the clan homes menu.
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
        int homeSlot = 0;
        for (Map.Entry<String, ClanHome> entry : homes.entrySet()) {
            if (homeSlot >= size - 9) break;

            ClanHome home = entry.getValue();
            inv.setItem(homeSlot, createItem(Material.RED_BED,
                    ColorUtil.translate("&a&l" + home.name()),
                    Arrays.asList(
                            ColorUtil.translate("&7World: &f" + home.world()),
                            ColorUtil.translate("&7Location: &f" + String.format("%.1f, %.1f, %.1f", home.x(), home.y(), home.z())),
                            "",
                            ColorUtil.translate("&aLeft-click to teleport"),
                            ColorUtil.translate("&cRight-click to delete")
                    )));
            homeSlot++;
        }

        // Set Home button
        boolean isModerator = clan.isModerator(player.getUniqueId());
        if (isModerator) {
            int maxHomes = config.getInt("clan.max-homes", 3);
            if (homes.size() < maxHomes) {
                inv.setItem(size - 1, createItem(Material.ENDER_PEARL,
                        ColorUtil.translate("&a&lSet Home"),
                        Arrays.asList(
                                ColorUtil.translate("&7Click to set a clan home"),
                                ColorUtil.translate("&7at your current location")
                        )));
            }
        }

        // Back button
        inv.setItem(size - 5, createItem(Material.ARROW,
                ColorUtil.translate("&c&lBack"),
                Collections.singletonList(ColorUtil.translate("&7Return to main menu"))));

        openInventories.put(player.getUniqueId(), "homes");
        player.openInventory(inv);
    }

    /**
     * Opens a generic confirmation menu.
     */
    public void openConfirmMenu(Player player, String action, Runnable onConfirm) {
        FileConfiguration config = plugin.getConfig();
        String title = ColorUtil.translate(config.getString("gui.confirm-menu.title", "&8 Confirm Action"));
        int size = config.getInt("gui.confirm-menu.size", 27);

        Inventory inv = Bukkit.createInventory(null, size, title);
        fillEmpty(inv);

        inv.setItem(4, createItem(Material.PAPER,
                ColorUtil.translate("&e&l" + action),
                Collections.singletonList(ColorUtil.translate("&7Please confirm or cancel this action."))));

        inv.setItem(11, createItem(Material.LIME_WOOL,
                ColorUtil.translate("&a&lConfirm"),
                Collections.singletonList(ColorUtil.translate("&7Click to confirm"))));

        inv.setItem(15, createItem(Material.RED_WOOL,
                ColorUtil.translate("&c&lCancel"),
                Collections.singletonList(ColorUtil.translate("&7Click to cancel"))));

        pendingConfirmations.put(player.getUniqueId(), onConfirm);
        openInventories.put(player.getUniqueId(), "confirm");
        player.openInventory(inv);
    }

    // ========== Helper Methods ==========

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
     * Plays a click sound for the player.
     */
    public void playClickSound(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
    }

    /**
     * Plays a success sound for the player.
     */
    public void playSuccessSound(Player player) {
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
    }

    /**
     * Plays an error sound for the player.
     */
    public void playErrorSound(Player player) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
    }

    public String getMenuType(UUID uuid) {
        return openInventories.get(uuid);
    }

    public void removePlayer(UUID uuid) {
        openInventories.remove(uuid);
    }

    public Runnable getPendingConfirmation(UUID uuid) {
        return pendingConfirmations.remove(uuid);
    }

    public void clearPendingConfirmation(UUID uuid) {
        pendingConfirmations.remove(uuid);
    }

    public void removeMenuType(UUID uuid) {
        removePlayer(uuid);
    }

    public void removePendingConfirmation(UUID uuid) {
        clearPendingConfirmation(uuid);
    }

    // ========== Public Level Computation ==========

    public int getClanLevelPublic(Clan clan) {
        return getClanLevel(clan);
    }

    int getClanLevel(Clan clan) {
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
