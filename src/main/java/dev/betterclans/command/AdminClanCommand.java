package dev.betterclans.command;

import dev.betterclans.BetterClans;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class AdminClanCommand implements CommandExecutor, TabCompleter {

    private final BetterClans plugin;

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "reload", "version", "help", "delete", "inherit", "member"
    );
    private static final List<String> MEMBER_SUBCOMMANDS = Arrays.asList("add", "remove");

    public AdminClanCommand(BetterClans plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("betterclans.admin")) {
            if (sender instanceof Player player) {
                plugin.getMessageUtil().send(player, "no-permission");
            } else {
                sender.sendMessage(ColorUtil.translate("&cYou do not have permission to use this command."));
            }
            return true;
        }

        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "reload" -> handleReload(sender);
            case "version" -> handleVersion(sender);
            case "help" -> showHelp(sender);
            case "delete" -> handleDelete(sender, args);
            case "inherit" -> handleInherit(sender, args);
            case "member" -> handleMember(sender, args);
            default -> showHelp(sender);
        }

        return true;
    }

    // ==================== Subcommand Handlers ====================

    private void handleReload(CommandSender sender) {
        plugin.reloadConfig();
        plugin.getMessageUtil().loadMessages();

        if (sender instanceof Player player) {
            plugin.getMessageUtil().send(player, "admin-reloaded");
        } else {
            sender.sendMessage(ColorUtil.translate("&aConfiguration and messages reloaded."));
        }
    }

    private void handleVersion(CommandSender sender) {
        String version = plugin.getDescription().getVersion();
        String message = ColorUtil.translate("&eBetterClans &fv" + version);
        sender.sendMessage(message);
    }

    private void handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "&cUsage: /clanadmin delete <clan>");
            return;
        }

        String clanName = args[1];
        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getClan(clanName);

        if (clan == null) {
            sendMessage(sender, "clan-not-found", "{clan}", clanName);
            return;
        }

        clanManager.disbandClan(clan.getName());
        sendMessage(sender, "admin-clan-deleted", "{clan}", clan.getDisplayName());
    }

    private void handleInherit(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "&cUsage: /clanadmin inherit <clan> <player>");
            return;
        }

        String clanName = args[1];
        String playerName = args[2];

        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getClan(clanName);

        if (clan == null) {
            sendMessage(sender, "clan-not-found", "{clan}", clanName);
            return;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);

        if (target.getUniqueId() == null) {
            sendMessage(sender, "player-not-found", "{player}", playerName);
            return;
        }

        if (!clan.isMember(target.getUniqueId())) {
            sendMessage(sender, "admin-player-not-in-clan",
                    "{player}", playerName,
                    "{clan}", clan.getDisplayName());
            return;
        }

        clan.transferOwnership(target.getUniqueId());
        clanManager.saveClan(clan);

        sendMessage(sender, "admin-ownership-transferred",
                "{player}", playerName,
                "{clan}", clan.getDisplayName());
    }

    private void handleMember(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sendMessage(sender, "&cUsage: /clanadmin member <add|remove> <clan> <player>");
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        String clanName = args[2];
        String playerName = args[3];

        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getClan(clanName);

        if (clan == null) {
            sendMessage(sender, "clan-not-found", "{clan}", clanName);
            return;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);

        switch (action) {
            case "add" -> {
                if (clanManager.getPlayerClan(target.getUniqueId()) != null) {
                    sendMessage(sender, "admin-player-already-in-clan",
                            "{player}", playerName);
                    return;
                }

                if (clanManager.addMember(clan, target.getUniqueId())) {
                    sendMessage(sender, "admin-member-added",
                            "{player}", playerName,
                            "{clan}", clan.getDisplayName());
                } else {
                    sendMessage(sender, "admin-member-add-failed",
                            "{player}", playerName,
                            "{clan}", clan.getDisplayName());
                }
            }
            case "remove" -> {
                if (!clan.isMember(target.getUniqueId())) {
                    sendMessage(sender, "admin-player-not-in-clan",
                            "{player}", playerName,
                            "{clan}", clan.getDisplayName());
                    return;
                }

                if (clan.isOwner(target.getUniqueId())) {
                    sendMessage(sender, "admin-cannot-remove-owner",
                            "{player}", playerName,
                            "{clan}", clan.getDisplayName());
                    return;
                }

                clanManager.removeMember(clan, target.getUniqueId());
                sendMessage(sender, "admin-member-removed",
                        "{player}", playerName,
                        "{clan}", clan.getDisplayName());
            }
            default -> sendMessage(sender, "&cUsage: /clanadmin member <add|remove> <clan> <player>");
        }
    }

    private void showHelp(CommandSender sender) {
        if (sender instanceof Player player) {
            plugin.getMessageUtil().sendList(player, "admin-help");
        } else {
            sender.sendMessage(ColorUtil.translate("&e--- BetterClans Admin Help ---"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin reload &7- Reload config and messages"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin version &7- Show plugin version"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin delete <clan> &7- Delete a clan"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin inherit <clan> <player> &7- Transfer ownership"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin member add <clan> <player> &7- Add member"));
            sender.sendMessage(ColorUtil.translate("&6/clanadmin member remove <clan> <player> &7- Remove member"));
        }
    }

    // ==================== Utility ====================

    /**
     * Sends a message to the sender. If the message key exists in messages.yml and the sender
     * is a player, it uses the MessageUtil. Otherwise, it sends as a raw colored string.
     */
    private void sendMessage(CommandSender sender, String keyOrMessage, String... replacements) {
        if (sender instanceof Player player) {
            plugin.getMessageUtil().send(player, keyOrMessage, replacements);
        } else {
            // For console, try to format manually
            String message = keyOrMessage;
            if (replacements != null && replacements.length >= 2) {
                for (int i = 0; i < replacements.length - 1; i += 2) {
                    if (replacements[i] != null && replacements[i + 1] != null) {
                        message = message.replace(replacements[i], replacements[i + 1]);
                    }
                }
            }
            sender.sendMessage(ColorUtil.translate(message));
        }
    }

    // ==================== Tab Completion ====================

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("betterclans.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filterStartsWith(SUBCOMMANDS, args[0]);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "delete" -> {
                if (args.length == 2) {
                    return filterStartsWith(getClanNames(), args[1]);
                }
            }
            case "inherit" -> {
                if (args.length == 2) {
                    return filterStartsWith(getClanNames(), args[1]);
                }
                if (args.length == 3) {
                    return filterStartsWith(getOnlinePlayerNames(), args[2]);
                }
            }
            case "member" -> {
                if (args.length == 2) {
                    return filterStartsWith(MEMBER_SUBCOMMANDS, args[1]);
                }
                if (args.length == 3) {
                    return filterStartsWith(getClanNames(), args[2]);
                }
                if (args.length == 4) {
                    return filterStartsWith(getOnlinePlayerNames(), args[3]);
                }
            }
        }

        return Collections.emptyList();
    }

    private List<String> getClanNames() {
        return plugin.getClanManager().getAllClans().stream()
                .map(Clan::getName)
                .collect(Collectors.toList());
    }

    private List<String> getOnlinePlayerNames() {
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .collect(Collectors.toList());
    }

    private List<String> filterStartsWith(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }
}
