package dev.betterclans.listener;

import dev.betterclans.BetterClans;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.manager.BankManager;
import dev.betterclans.manager.ChatInputManager;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.manager.GUIManager;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.model.Clan.ClanRole;
import dev.betterclans.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Map;
import java.util.UUID;

public class GUIListener implements Listener {

    private final BetterClans plugin;

    public GUIListener(BetterClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        GUIManager gui = plugin.getGUIManager();
        String menuType = gui.getMenuType(uuid);

        if (menuType == null) {
            return;
        }

        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR
                || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }

        int slot = event.getRawSlot();
        ClickType clickType = event.getClick();

        switch (menuType) {
            case "main" -> handleMainMenu(player, slot, clicked);
            case "bank" -> handleBankMenu(player, slot, clickType);
            case "top" -> handleTopMenu(player, slot, clicked);
            case "members" -> handleMembersMenu(player, slot, clicked, clickType);
            case "homes" -> handleHomesMenu(player, slot, clicked, clickType);
            case "settings" -> handleSettingsMenu(player, slot);
            case "confirm" -> handleConfirmMenu(player, slot);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            plugin.getGUIManager().removePlayer(player.getUniqueId());
        }
    }

    // ==================== Menu Handlers ====================

    private void handleMainMenu(Player player, int slot, ItemStack clicked) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);

        if (clan == null) {
            // === No-clan menu ===
            switch (slot) {
                case GUIManager.NO_CLAN_CREATE_SLOT -> {
                    gui.playClickSound(player);
                    player.closeInventory();
                    player.sendMessage(ColorUtil.translate(
                            "&8[&6BetterClans&8] &eType the clan name in chat:"));
                    chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.CLAN_NAME, name -> {
                        handleClanCreation(player, name);
                    });
                }
                case GUIManager.NO_CLAN_TOP_SLOT -> {
                    gui.playClickSound(player);
                    gui.openTopMenu(player);
                }
                case GUIManager.NO_CLAN_INFO_SLOT -> {
                    gui.playClickSound(player);
                    // Info item, just a display - no action needed
                }
            }
        } else {
            // === Has-clan menu ===
            switch (slot) {
                case GUIManager.HAS_CLAN_INFO_SLOT -> {
                    gui.playClickSound(player);
                    player.closeInventory();
                    player.performCommand("clan info");
                }
                case GUIManager.HAS_CLAN_MEMBERS_SLOT -> {
                    gui.playClickSound(player);
                    gui.openMembersMenu(player);
                }
                case GUIManager.HAS_CLAN_BANK_SLOT -> {
                    gui.playClickSound(player);
                    gui.openBankMenu(player);
                }
                case GUIManager.HAS_CLAN_SETTINGS_SLOT -> {
                    gui.playClickSound(player);
                    gui.openSettingsMenu(player);
                }
                case GUIManager.HAS_CLAN_HOMES_SLOT -> {
                    gui.playClickSound(player);
                    gui.openHomesMenu(player);
                }
                case GUIManager.HAS_CLAN_TOP_SLOT -> {
                    gui.playClickSound(player);
                    gui.openTopMenu(player);
                }
                case GUIManager.HAS_CLAN_CHAT_SLOT -> {
                    gui.playClickSound(player);
                    player.closeInventory();
                    ClanCommand clanCommand = plugin.getClanCommand();
                    if (clanCommand != null) {
                        UUID uuid = player.getUniqueId();
                        if (clanCommand.getChatToggle().contains(uuid)) {
                            clanCommand.getChatToggle().remove(uuid);
                            plugin.getMessageUtil().send(player, "clan-chat-disabled");
                        } else {
                            clanCommand.getChatToggle().add(uuid);
                            plugin.getMessageUtil().send(player, "clan-chat-enabled");
                        }
                    }
                }
                case GUIManager.HAS_CLAN_LEAVE_SLOT -> {
                    gui.playClickSound(player);
                    if (clan.isOwner(player.getUniqueId())) {
                        // Disband
                        gui.openConfirmMenu(player, "Disband Clan", () -> {
                            plugin.getClanManager().disbandClan(clan.getName());
                            plugin.getMessageUtil().send(player, "clan-disbanded", "{clan}", clan.getDisplayName());
                            gui.playSuccessSound(player);
                        });
                    } else {
                        // Leave
                        gui.openConfirmMenu(player, "Leave Clan", () -> {
                            plugin.getClanManager().removeMember(clan, player.getUniqueId());
                            plugin.getMessageUtil().send(player, "clan-left", "{clan}", clan.getDisplayName());
                            gui.playSuccessSound(player);
                        });
                    }
                }
            }
        }
    }

    private void handleBankMenu(Player player, int slot, ClickType clickType) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        BankManager bankManager = plugin.getBankManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        switch (slot) {
            case 11 -> { // Deposit
                gui.playClickSound(player);
                if (clickType.isShiftClick()) {
                    player.closeInventory();
                    player.sendMessage(ColorUtil.translate(
                            "&8[&6BetterClans&8] &eType the amount to deposit in chat:"));
                    chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.BANK_DEPOSIT, input -> {
                        handleBankAmount(player, input, true);
                    });
                } else if (clickType.isRightClick()) {
                    bankManager.deposit(player, clan, 10000);
                    gui.openBankMenu(player);
                } else {
                    bankManager.deposit(player, clan, 1000);
                    gui.openBankMenu(player);
                }
            }
            case 15 -> { // Withdraw
                if (!clan.isModerator(player.getUniqueId())) {
                    gui.playErrorSound(player);
                    plugin.getMessageUtil().send(player, "clan-not-moderator");
                    return;
                }
                gui.playClickSound(player);
                if (clickType.isShiftClick()) {
                    player.closeInventory();
                    player.sendMessage(ColorUtil.translate(
                            "&8[&6BetterClans&8] &eType the amount to withdraw in chat:"));
                    chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.BANK_WITHDRAW, input -> {
                        handleBankAmount(player, input, false);
                    });
                } else if (clickType.isRightClick()) {
                    bankManager.withdraw(player, clan, 10000);
                    gui.openBankMenu(player);
                } else {
                    bankManager.withdraw(player, clan, 1000);
                    gui.openBankMenu(player);
                }
            }
            case 22 -> { // Back
                gui.playClickSound(player);
                gui.openMainMenu(player);
            }
        }
    }

    private void handleTopMenu(Player player, int slot, ItemStack clicked) {
        GUIManager gui = plugin.getGUIManager();

        if (slot == 49) { // Back
            gui.playClickSound(player);
            gui.openMainMenu(player);
            return;
        }

        // Click on a top clan head to view info
        if (clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
            gui.playClickSound(player);
            SkullMeta meta = (SkullMeta) clicked.getItemMeta();
            if (meta != null && meta.getOwningPlayer() != null) {
                // Find which clan this belongs to
                UUID ownerUUID = meta.getOwningPlayer().getUniqueId();
                for (Clan clan : plugin.getClanManager().getAllClans()) {
                    if (clan.getOwner().equals(ownerUUID)) {
                        player.closeInventory();
                        player.performCommand("clan info " + clan.getName());
                        return;
                    }
                }
            }
        }
    }

    private void handleMembersMenu(Player player, int slot, ItemStack clicked, ClickType clickType) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        // Back button
        if (slot == GUIManager.MEMBERS_BACK_SLOT) {
            gui.playClickSound(player);
            gui.openMainMenu(player);
            return;
        }

        // Invite button
        if (slot == GUIManager.MEMBERS_INVITE_SLOT && clicked.getType() == Material.EMERALD) {
            if (!clan.isModerator(player.getUniqueId())) {
                gui.playErrorSound(player);
                plugin.getMessageUtil().send(player, "clan-not-moderator");
                return;
            }

            // Check invite cooldown
            int cooldownSeconds = plugin.getConfig().getInt("clan.invite-cooldown", 10);
            if (chatInput.isOnInviteCooldown(player.getUniqueId(), cooldownSeconds)) {
                gui.playErrorSound(player);
                int remaining = chatInput.getRemainingCooldown(player.getUniqueId(), cooldownSeconds);
                plugin.getMessageUtil().send(player, "clan-invite-cooldown",
                        "{seconds}", String.valueOf(remaining));
                return;
            }

            gui.playClickSound(player);
            player.closeInventory();
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &eType the name of the player to invite:"));
            chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.INVITE_PLAYER, input -> {
                handleInvitePlayer(player, input);
            });
            return;
        }

        // Player head clicks - member management
        if (clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
            SkullMeta meta = (SkullMeta) clicked.getItemMeta();
            if (meta != null && meta.getOwningPlayer() != null) {
                UUID targetUUID = meta.getOwningPlayer().getUniqueId();

                if (targetUUID.equals(player.getUniqueId())) return;
                if (clan.isOwner(targetUUID)) return;

                ClanRole targetRole = clan.getRole(targetUUID);
                if (targetRole == null) return;

                boolean isOwner = clan.isOwner(player.getUniqueId());
                boolean isMod = clan.isModerator(player.getUniqueId());

                if (clickType.isLeftClick() && isOwner) {
                    gui.playClickSound(player);
                    if (targetRole == ClanRole.MEMBER) {
                        clan.setRole(targetUUID, ClanRole.MODERATOR);
                        plugin.getClanManager().saveClan(clan);
                        String targetName = meta.getOwningPlayer().getName();
                        plugin.getMessageUtil().send(player, "clan-promoted",
                                "{player}", targetName != null ? targetName : "Unknown");
                        gui.playSuccessSound(player);
                    } else if (targetRole == ClanRole.MODERATOR) {
                        clan.setRole(targetUUID, ClanRole.MEMBER);
                        plugin.getClanManager().saveClan(clan);
                        String targetName = meta.getOwningPlayer().getName();
                        plugin.getMessageUtil().send(player, "clan-demoted",
                                "{player}", targetName != null ? targetName : "Unknown");
                    }
                    gui.openMembersMenu(player);
                } else if (clickType.isRightClick() && (isOwner || (isMod && targetRole == ClanRole.MEMBER))) {
                    gui.playClickSound(player);
                    String targetName = meta.getOwningPlayer().getName();
                    gui.openConfirmMenu(player, "Kick " + (targetName != null ? targetName : "Member"), () -> {
                        plugin.getClanManager().removeMember(clan, targetUUID);
                        plugin.getMessageUtil().send(player, "clan-kick-success",
                                "{player}", targetName != null ? targetName : "Unknown");
                        gui.playSuccessSound(player);

                        Player target = Bukkit.getPlayer(targetUUID);
                        if (target != null) {
                            plugin.getMessageUtil().send(target, "clan-kicked",
                                    "{clan}", clan.getDisplayName());
                        }
                        gui.openMembersMenu(player);
                    });
                }
            }
        }
    }

    private void handleHomesMenu(Player player, int slot, ItemStack clicked, ClickType clickType) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        int size = plugin.getConfig().getInt("gui.homes-menu.size", 27);

        // Back button
        if (slot == size - 5) {
            gui.playClickSound(player);
            gui.openMainMenu(player);
            return;
        }

        // Set home button
        if (slot == size - 1 && clicked.getType() == Material.ENDER_PEARL) {
            if (!clan.isModerator(player.getUniqueId())) {
                gui.playErrorSound(player);
                plugin.getMessageUtil().send(player, "clan-not-moderator");
                return;
            }
            gui.playClickSound(player);
            player.closeInventory();
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &eType the home name in chat:"));
            chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.HOME_NAME, homeName -> {
                handleSetHome(player, homeName);
            });
            return;
        }

        // Click on existing home
        if (clicked.getType() == Material.RED_BED && clicked.hasItemMeta()) {
            Map<String, ClanHome> homes = clan.getHomes();
            int index = 0;
            ClanHome targetHome = null;
            String targetName = null;
            for (Map.Entry<String, ClanHome> entry : homes.entrySet()) {
                if (index == slot) {
                    targetHome = entry.getValue();
                    targetName = entry.getKey();
                    break;
                }
                index++;
            }

            if (targetHome == null) return;

            if (clickType.isRightClick() && clan.isModerator(player.getUniqueId())) {
                gui.playClickSound(player);
                String finalName = targetName;
                clan.removeHome(finalName);
                plugin.getClanManager().saveClan(clan);
                plugin.getMessageUtil().send(player, "clan-home-deleted", "{home}", finalName);
                gui.openHomesMenu(player);
            } else if (clickType.isLeftClick()) {
                gui.playClickSound(player);
                player.closeInventory();
                ClanHome finalHome = targetHome;
                String finalHomeName = targetName;
                org.bukkit.World world = Bukkit.getWorld(finalHome.world());
                if (world == null) {
                    gui.playErrorSound(player);
                    player.sendMessage(ColorUtil.translate("&cWorld not found: " + finalHome.world()));
                    return;
                }

                Location destination = new Location(world, finalHome.x(), finalHome.y(), finalHome.z(),
                        finalHome.yaw(), finalHome.pitch());
                int delay = plugin.getConfig().getInt("clan.home-teleport-delay", 3);

                if (delay <= 0) {
                    player.teleport(destination);
                    plugin.getMessageUtil().send(player, "clan-home-teleport", "{home}", finalHomeName);
                    gui.playSuccessSound(player);
                } else {
                    Location startLoc = player.getLocation().clone();
                    plugin.getMessageUtil().send(player, "clan-home-teleporting",
                            "{seconds}", String.valueOf(delay), "{home}", finalHomeName);

                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (!player.isOnline()) return;
                        if (player.getLocation().distanceSquared(startLoc) <= 0.25) {
                            player.teleport(destination);
                            plugin.getMessageUtil().send(player, "clan-home-teleport", "{home}", finalHomeName);
                            gui.playSuccessSound(player);
                        } else {
                            plugin.getMessageUtil().send(player, "clan-home-cancelled");
                            gui.playErrorSound(player);
                        }
                    }, delay * 20L);
                }
            }
        }
    }

    private void handleSettingsMenu(Player player, int slot) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        if (!clan.isModerator(player.getUniqueId())) {
            gui.playErrorSound(player);
            plugin.getMessageUtil().send(player, "clan-not-moderator");
            return;
        }

        switch (slot) {
            case GUIManager.SETTINGS_DESC_SLOT -> {
                gui.playClickSound(player);
                player.closeInventory();
                player.sendMessage(ColorUtil.translate(
                        "&8[&6BetterClans&8] &eType the new clan description in chat:"));
                chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.EDIT_DESCRIPTION, desc -> {
                    clan.setDescription(desc);
                    plugin.getClanManager().saveClan(clan);
                    plugin.getMessageUtil().send(player, "clan-description-updated", "{description}", desc);
                    gui.playSuccessSound(player);
                });
            }
            case GUIManager.SETTINGS_TAG_SLOT -> {
                gui.playClickSound(player);
                player.closeInventory();
                player.sendMessage(ColorUtil.translate(
                        "&8[&6BetterClans&8] &eType the new clan tag in chat (max 5 chars):"));
                chatInput.awaitInput(player.getUniqueId(), ChatInputManager.InputType.EDIT_TAG, tag -> {
                    int maxTagLen = plugin.getConfig().getInt("clan.max-tag-length", 5);
                    if (tag.length() > maxTagLen) {
                        plugin.getMessageUtil().send(player, "clan-tag-too-long", "{max}", String.valueOf(maxTagLen));
                        gui.playErrorSound(player);
                        return;
                    }
                    clan.setTag(tag);
                    plugin.getClanManager().saveClan(clan);
                    plugin.getMessageUtil().send(player, "clan-tag-updated", "{tag}", tag);
                    gui.playSuccessSound(player);
                });
            }
            case GUIManager.SETTINGS_BACK_SLOT -> {
                gui.playClickSound(player);
                gui.openMainMenu(player);
            }
        }
    }

    private void handleConfirmMenu(Player player, int slot) {
        GUIManager gui = plugin.getGUIManager();

        if (slot == 11) { // Confirm
            gui.playClickSound(player);
            Runnable action = gui.getPendingConfirmation(player.getUniqueId());
            player.closeInventory();
            if (action != null) {
                action.run();
            }
        } else if (slot == 15) { // Cancel
            gui.playClickSound(player);
            gui.clearPendingConfirmation(player.getUniqueId());
            player.closeInventory();
        }
    }

    // ==================== Input Handlers ====================

    private void handleClanCreation(Player player, String clanName) {
        GUIManager gui = plugin.getGUIManager();
        ClanManager clanManager = plugin.getClanManager();

        String validationError = clanManager.validateName(clanName);
        if (validationError != null) {
            plugin.getMessageUtil().send(player, validationError,
                    "{min}", String.valueOf(plugin.getConfig().getInt("clan.name-min-length", 3)),
                    "{max}", String.valueOf(plugin.getConfig().getInt("clan.name-max-length", 16)));
            gui.playErrorSound(player);
            return;
        }

        double cost = plugin.getConfig().getDouble("clan.creation-cost", 0.0);
        net.milkbowl.vault.economy.Economy economy = plugin.getBankManager().getEconomy();

        if (cost > 0 && economy != null) {
            if (!economy.has(player, cost)) {
                plugin.getMessageUtil().send(player, "clan-not-enough-money",
                        "{amount}", String.format("%.2f", cost));
                gui.playErrorSound(player);
                return;
            }
            economy.withdrawPlayer(player, cost);
        }

        boolean created = clanManager.createClan(clanName, clanName, player);
        if (created) {
            plugin.getMessageUtil().send(player, "clan-created", "{clan}", clanName);
            gui.playSuccessSound(player);
        } else {
            if (cost > 0 && economy != null) {
                economy.depositPlayer(player, cost);
            }
            plugin.getMessageUtil().send(player, "clan-already-exists");
            gui.playErrorSound(player);
        }
    }

    private void handleBankAmount(Player player, String input, boolean isDeposit) {
        GUIManager gui = plugin.getGUIManager();
        double amount;
        try {
            amount = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            player.sendMessage(ColorUtil.translate("&cInvalid amount. Please enter a number."));
            gui.playErrorSound(player);
            return;
        }

        if (amount <= 0) {
            player.sendMessage(ColorUtil.translate("&cAmount must be greater than zero."));
            gui.playErrorSound(player);
            return;
        }

        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }
        if (isDeposit) {
            plugin.getBankManager().deposit(player, clan, amount);
        } else {
            plugin.getBankManager().withdraw(player, clan, amount);
        }
    }

    private void handleInvitePlayer(Player player, String targetName) {
        GUIManager gui = plugin.getGUIManager();
        ChatInputManager chatInput = plugin.getChatInputManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }

        // Can't invite yourself
        if (targetName.equalsIgnoreCase(player.getName())) {
            plugin.getMessageUtil().send(player, "clan-invite-self");
            gui.playErrorSound(player);
            return;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            plugin.getMessageUtil().send(player, "clan-player-not-found", "{player}", targetName);
            gui.playErrorSound(player);
            return;
        }

        // Check if target already has a clan
        if (plugin.getClanManager().getPlayerClan(target) != null) {
            plugin.getMessageUtil().send(player, "clan-invite-already-in-clan", "{player}", target.getName());
            gui.playErrorSound(player);
            return;
        }

        // Check for existing pending invite
        ClanCommand clanCommand = plugin.getClanCommand();
        if (clanCommand != null) {
            if (clanCommand.getPendingInvites().containsKey(target.getUniqueId())) {
                plugin.getMessageUtil().send(player, "clan-invite-already-pending", "{player}", target.getName());
                gui.playErrorSound(player);
                return;
            }

            // Record invite cooldown
            chatInput.recordInvite(player.getUniqueId());

            // Create the invite via ClanCommand's system
            clanCommand.getPendingInvites().put(target.getUniqueId(), clan.getName());

            // Auto-expire after 60s
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                clanCommand.getPendingInvites().remove(target.getUniqueId());
            }, 1200L);

            plugin.getMessageUtil().send(player, "clan-invite-sent", "{player}", target.getName());
            plugin.getMessageUtil().send(target, "clan-invite-received",
                    "{clan}", clan.getDisplayName());
            gui.playSuccessSound(player);
        }
    }

    private void handleSetHome(Player player, String homeName) {
        GUIManager gui = plugin.getGUIManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        if (homeName.isEmpty()) {
            player.sendMessage(ColorUtil.translate("&cHome name cannot be empty."));
            gui.playErrorSound(player);
            return;
        }

        int maxHomes = plugin.getConfig().getInt("clan.max-homes", 3);
        if (clan.getHomes().size() >= maxHomes) {
            plugin.getMessageUtil().send(player, "clan-home-limit", "{max}", String.valueOf(maxHomes));
            gui.playErrorSound(player);
            return;
        }

        Location loc = player.getLocation();
        ClanHome home = new ClanHome(homeName, loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
        clan.addHome(home);
        plugin.getClanManager().saveClan(clan);
        plugin.getMessageUtil().send(player, "clan-home-set", "{home}", homeName);
        gui.playSuccessSound(player);
    }
}
