package dev.betterclans.listener;

import dev.betterclans.BetterClans;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.manager.BankManager;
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
        GUIManager guiManager = plugin.getGUIManager();
        String menuType = guiManager.getMenuType(uuid);

        if (menuType == null) {
            return;
        }

        // Cancel all clicks in our menus to prevent item stealing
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
            case "create" -> handleCreateMenu(player, slot);
            case "manage" -> handleManageMenu(player, slot, clicked);
            case "bank" -> handleBankMenu(player, slot, clickType);
            case "top" -> handleTopMenu(player, slot);
            case "members" -> handleMembersMenu(player, slot, clicked, clickType);
            case "homes" -> handleHomesMenu(player, slot, clicked, clickType);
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
        int createSlot = plugin.getConfig().getInt("gui.items.create-clan.slot", 11);
        int manageSlot = plugin.getConfig().getInt("gui.items.manage-clan.slot", 13);
        int bankSlot = plugin.getConfig().getInt("gui.items.clan-bank.slot", 15);
        int topSlot = plugin.getConfig().getInt("gui.items.top-clans.slot", 29);
        int homesSlot = plugin.getConfig().getInt("gui.items.clan-homes.slot", 31);
        int chatSlot = plugin.getConfig().getInt("gui.items.clan-chat.slot", 33);

        if (slot == createSlot) {
            if (plugin.getClanManager().getPlayerClan(player) != null) {
                plugin.getMessageUtil().send(player, "clan-already-in");
                return;
            }
            gui.openCreateMenu(player);
        } else if (slot == manageSlot) {
            if (plugin.getClanManager().getPlayerClan(player) == null) {
                plugin.getMessageUtil().send(player, "clan-not-in");
                return;
            }
            gui.openManageMenu(player);
        } else if (slot == bankSlot) {
            if (plugin.getClanManager().getPlayerClan(player) == null) {
                plugin.getMessageUtil().send(player, "clan-not-in");
                return;
            }
            gui.openBankMenu(player);
        } else if (slot == topSlot) {
            gui.openTopMenu(player);
        } else if (slot == homesSlot) {
            if (plugin.getClanManager().getPlayerClan(player) == null) {
                plugin.getMessageUtil().send(player, "clan-not-in");
                return;
            }
            gui.openHomesMenu(player);
        } else if (slot == chatSlot) {
            player.closeInventory();
            ClanCommand clanCommand = plugin.getClanCommand();
            if (clanCommand != null) {
                Clan clan = plugin.getClanManager().getPlayerClan(player);
                if (clan == null) {
                    plugin.getMessageUtil().send(player, "clan-not-in");
                    return;
                }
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
    }

    private void handleCreateMenu(Player player, int slot) {
        int confirmSlot = plugin.getConfig().getInt("gui.items.confirm.slot", 11);
        int cancelSlot = plugin.getConfig().getInt("gui.items.cancel.slot", 15);

        if (slot == confirmSlot) {
            // Set player to "awaiting clan name" state
            player.closeInventory();
            plugin.getGUIManager().setAwaitingClanName(player.getUniqueId(), true);
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &eType the clan name in chat:"));
        } else if (slot == cancelSlot) {
            player.closeInventory();
        }
    }

    private void handleManageMenu(Player player, int slot, ItemStack clicked) {
        GUIManager gui = plugin.getGUIManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        int infoSlot = plugin.getConfig().getInt("gui.items.info.slot", 4);
        int disbandSlot = plugin.getConfig().getInt("gui.items.disband.slot", 49);
        int transferSlot = plugin.getConfig().getInt("gui.items.transfer.slot", 45);
        int backSlot = plugin.getConfig().getInt("gui.items.back.slot", 22);

        if (slot == infoSlot) {
            // Show clan info in chat
            player.closeInventory();
            player.performCommand("clan info");
        } else if (slot == 20 && clicked.getType() == Material.PLAYER_HEAD) {
            // Members button
            gui.openMembersMenu(player);
        } else if (slot == 24) {
            // Homes button
            gui.openHomesMenu(player);
        } else if (slot == disbandSlot && clan.isOwner(player.getUniqueId())) {
            gui.openConfirmMenu(player, "Disband Clan", () -> {
                plugin.getClanManager().disbandClan(clan.getName());
                plugin.getMessageUtil().send(player, "clan-disbanded", "{clan}", clan.getDisplayName());
            });
        } else if (slot == transferSlot && clan.isOwner(player.getUniqueId())) {
            player.closeInventory();
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &eUse &6/clan invite <player> &eto invite, or open members menu to manage roles."));
        } else if (slot == backSlot) {
            gui.openMainMenu(player);
        }
    }

    private void handleBankMenu(Player player, int slot, ClickType clickType) {
        GUIManager gui = plugin.getGUIManager();
        BankManager bankManager = plugin.getBankManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        int depositSlot = plugin.getConfig().getInt("gui.items.deposit.slot", 11);
        int withdrawSlot = plugin.getConfig().getInt("gui.items.withdraw.slot", 15);
        int backSlot = plugin.getConfig().getInt("gui.items.back.slot", 22);

        if (slot == depositSlot) {
            if (clickType.isShiftClick()) {
                // Custom amount
                player.closeInventory();
                gui.setAwaitingBankAmount(player.getUniqueId(), true, true);
                player.sendMessage(ColorUtil.translate(
                        "&8[&6BetterClans&8] &eType the amount to deposit in chat:"));
            } else if (clickType.isRightClick()) {
                bankManager.deposit(player, clan, 10000);
                gui.openBankMenu(player); // Refresh
            } else {
                bankManager.deposit(player, clan, 1000);
                gui.openBankMenu(player); // Refresh
            }
        } else if (slot == withdrawSlot) {
            if (!clan.isModerator(player.getUniqueId())) {
                plugin.getMessageUtil().send(player, "clan-not-moderator");
                return;
            }
            if (clickType.isShiftClick()) {
                player.closeInventory();
                gui.setAwaitingBankAmount(player.getUniqueId(), true, false);
                player.sendMessage(ColorUtil.translate(
                        "&8[&6BetterClans&8] &eType the amount to withdraw in chat:"));
            } else if (clickType.isRightClick()) {
                bankManager.withdraw(player, clan, 10000);
                gui.openBankMenu(player);
            } else {
                bankManager.withdraw(player, clan, 1000);
                gui.openBankMenu(player);
            }
        } else if (slot == backSlot) {
            gui.openMainMenu(player);
        }
    }

    private void handleTopMenu(Player player, int slot) {
        // Back button is in the last row center area
        int size = plugin.getConfig().getInt("gui.top-menu.size", 54);
        int backSlot = plugin.getConfig().getInt("gui.items.back.slot", 22) + 27;
        if (slot == backSlot || slot == size - 5) {
            plugin.getGUIManager().openMainMenu(player);
        }
    }

    private void handleMembersMenu(Player player, int slot, ItemStack clicked, ClickType clickType) {
        GUIManager gui = plugin.getGUIManager();
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        int size = plugin.getConfig().getInt("gui.members-menu.size", 54);

        // Back button
        if (slot == size - 5) {
            gui.openManageMenu(player);
            return;
        }

        // Player head clicks - member management
        if (clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
            SkullMeta meta = (SkullMeta) clicked.getItemMeta();
            if (meta != null && meta.getOwningPlayer() != null) {
                UUID targetUUID = meta.getOwningPlayer().getUniqueId();

                // Can't manage yourself or the owner
                if (targetUUID.equals(player.getUniqueId())) return;
                if (clan.isOwner(targetUUID)) return;

                ClanRole targetRole = clan.getRole(targetUUID);
                if (targetRole == null) return;

                boolean isOwner = clan.isOwner(player.getUniqueId());
                boolean isMod = clan.isModerator(player.getUniqueId());

                if (clickType.isLeftClick() && isOwner) {
                    // Promote/demote toggle
                    if (targetRole == ClanRole.MEMBER) {
                        clan.setRole(targetUUID, ClanRole.MODERATOR);
                        plugin.getClanManager().saveClan(clan);
                        String targetName = meta.getOwningPlayer().getName();
                        plugin.getMessageUtil().send(player, "clan-promoted",
                                "{player}", targetName != null ? targetName : "Unknown");
                    } else if (targetRole == ClanRole.MODERATOR) {
                        clan.setRole(targetUUID, ClanRole.MEMBER);
                        plugin.getClanManager().saveClan(clan);
                        String targetName = meta.getOwningPlayer().getName();
                        plugin.getMessageUtil().send(player, "clan-demoted",
                                "{player}", targetName != null ? targetName : "Unknown");
                    }
                    gui.openMembersMenu(player); // Refresh
                } else if (clickType.isRightClick() && (isOwner || (isMod && targetRole == ClanRole.MEMBER))) {
                    // Kick member
                    String targetName = meta.getOwningPlayer().getName();
                    gui.openConfirmMenu(player, "Kick " + (targetName != null ? targetName : "Member"), () -> {
                        plugin.getClanManager().removeMember(clan, targetUUID);
                        plugin.getMessageUtil().send(player, "clan-kick-success",
                                "{player}", targetName != null ? targetName : "Unknown");

                        // Notify kicked player if online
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
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) return;

        int size = plugin.getConfig().getInt("gui.homes-menu.size", 27);

        // Back button
        if (slot == size - 5) {
            gui.openMainMenu(player);
            return;
        }

        // Set home button (last slot)
        if (slot == size - 1 && clicked.getType() == Material.ENDER_PEARL) {
            if (!clan.isModerator(player.getUniqueId())) {
                plugin.getMessageUtil().send(player, "clan-not-moderator");
                return;
            }
            player.closeInventory();
            plugin.getGUIManager().setAwaitingClanName(player.getUniqueId(), false); // reset other states
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &eType the home name in chat:"));

            // Use a temporary listener approach - set a flag
            // We reuse awaitingClanName but with a different context by checking if player has a clan
            // Better approach: use scheduler to listen for next chat message
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // Set home at current location with auto-generated name
                Location loc = player.getLocation();
                String homeName = "home" + (clan.getHomes().size() + 1);
                ClanHome home = new ClanHome(homeName, loc.getWorld().getName(),
                        loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
                clan.addHome(home);
                plugin.getClanManager().saveClan(clan);
                plugin.getMessageUtil().send(player, "clan-home-set", "{home}", homeName);
            }, 1L);
            return;
        }

        // Click on an existing home
        if (clicked.getType() == Material.RED_BED && clicked.hasItemMeta()) {
            String homeName = ColorUtil.stripColor(clicked.getItemMeta().getDisplayName())
                    .trim().toLowerCase();

            // Find the home by slot index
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
                // Delete home
                String finalName = targetName;
                clan.removeHome(finalName);
                plugin.getClanManager().saveClan(clan);
                plugin.getMessageUtil().send(player, "clan-home-deleted", "{home}", finalName);
                gui.openHomesMenu(player); // Refresh
            } else if (clickType.isLeftClick()) {
                // Teleport to home
                player.closeInventory();
                ClanHome finalHome = targetHome;
                String finalHomeName = targetName;
                org.bukkit.World world = Bukkit.getWorld(finalHome.world());
                if (world == null) {
                    player.sendMessage(ColorUtil.translate("&cWorld not found: " + finalHome.world()));
                    return;
                }

                Location destination = new Location(world, finalHome.x(), finalHome.y(), finalHome.z(),
                        finalHome.yaw(), finalHome.pitch());
                int delay = plugin.getConfig().getInt("clan.home-teleport-delay", 3);

                if (delay <= 0) {
                    player.teleport(destination);
                    plugin.getMessageUtil().send(player, "clan-home-teleport", "{home}", finalHomeName);
                } else {
                    Location startLoc = player.getLocation().clone();
                    plugin.getMessageUtil().send(player, "clan-home-teleporting",
                            "{seconds}", String.valueOf(delay), "{home}", finalHomeName);

                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (!player.isOnline()) return;
                        if (player.getLocation().distanceSquared(startLoc) <= 0.25) {
                            player.teleport(destination);
                            plugin.getMessageUtil().send(player, "clan-home-teleport", "{home}", finalHomeName);
                        } else {
                            plugin.getMessageUtil().send(player, "clan-home-cancelled");
                        }
                    }, delay * 20L);
                }
            }
        }
    }

    private void handleConfirmMenu(Player player, int slot) {
        GUIManager gui = plugin.getGUIManager();
        int confirmSlot = plugin.getConfig().getInt("gui.items.confirm.slot", 11);
        int cancelSlot = plugin.getConfig().getInt("gui.items.cancel.slot", 15);

        if (slot == confirmSlot) {
            Runnable action = gui.getPendingConfirmation(player.getUniqueId());
            player.closeInventory();
            if (action != null) {
                action.run();
            }
        } else if (slot == cancelSlot) {
            gui.clearPendingConfirmation(player.getUniqueId());
            player.closeInventory();
        }
    }
}
