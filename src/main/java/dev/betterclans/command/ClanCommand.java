package dev.betterclans.command;

import dev.betterclans.BetterClans;
import dev.betterclans.manager.BankManager;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.util.ColorUtil;
import dev.betterclans.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.stream.Collectors;

public class ClanCommand implements CommandExecutor, TabCompleter {

    private final BetterClans plugin;
    private final Set<UUID> chatToggle = new HashSet<>();
    private final Map<UUID, String> pendingInvites = new HashMap<>();
    private final Map<UUID, BukkitTask> pendingInviteExpiry = new HashMap<>();

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "create", "manage", "bank", "home", "top", "chat",
            "leave", "info", "invite", "accept", "help"
    );

    public ClanCommand(BetterClans plugin) {
        this.plugin = plugin;
    }

    /**
     * Returns the set of player UUIDs who have clan chat toggled on.
     */
    public Set<UUID> getChatToggle() {
        return chatToggle;
    }

    /**
     * Returns the map of pending invites (player UUID -> clan name).
     */
    public Map<UUID, String> getPendingInvites() {
        return pendingInvites;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ColorUtil.translate("&cThis command can only be used by players."));
            return true;
        }

        if (args.length == 0) {
            showHelp(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "create" -> handleCreate(player, args);
            case "manage" -> handleManage(player);
            case "bank" -> handleBank(player);
            case "home" -> handleHome(player, args);
            case "top" -> handleTop(player);
            case "chat" -> handleChat(player);
            case "leave" -> handleLeave(player);
            case "info" -> handleInfo(player, args);
            case "invite" -> handleInvite(player, args);
            case "accept" -> handleAccept(player);
            case "help" -> showHelp(player);
            default -> showHelp(player);
        }

        return true;
    }

    // ==================== Subcommand Handlers ====================

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("betterclans.create")) {
            plugin.getMessageUtil().send(player, "no-permission");
            return;
        }

        ClanManager clanManager = plugin.getClanManager();

        if (clanManager.getPlayerClan(player) != null) {
            plugin.getMessageUtil().send(player, "clan-already-in-clan");
            return;
        }

        if (args.length < 2) {
            // No name provided, open GUI create menu
            plugin.getGUIManager().openCreateMenu(player);
            return;
        }

        // Direct creation: /clan create <name>
        String name = args[1];

        String validationError = clanManager.validateName(name);
        if (validationError != null) {
            plugin.getMessageUtil().send(player, validationError);
            return;
        }

        if (clanManager.clanExists(name)) {
            plugin.getMessageUtil().send(player, "clan-already-exists");
            return;
        }

        // Check and deduct creation cost
        BankManager bankManager = plugin.getBankManager();
        Economy economy = bankManager.getEconomy();
        double cost = plugin.getConfig().getDouble("clan.creation-cost", 0.0);

        if (cost > 0 && economy != null) {
            if (!economy.has(player, cost)) {
                plugin.getMessageUtil().send(player, "clan-not-enough-money",
                        "{amount}", String.format("%.2f", cost));
                return;
            }
            economy.withdrawPlayer(player, cost);
        }

        if (clanManager.createClan(name, name, player)) {
            plugin.getMessageUtil().send(player, "clan-created",
                    "{clan}", name);
        } else {
            // Refund if creation failed
            if (cost > 0 && economy != null) {
                economy.depositPlayer(player, cost);
            }
            plugin.getMessageUtil().send(player, "clan-create-failed");
        }
    }

    private void handleManage(Player player) {
        if (plugin.getClanManager().getPlayerClan(player) == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }
        plugin.getGUIManager().openManageMenu(player);
    }

    private void handleBank(Player player) {
        if (plugin.getClanManager().getPlayerClan(player) == null) {
            plugin.getMessageUtil().send(player, "clan-not-in");
            return;
        }
        plugin.getGUIManager().openBankMenu(player);
    }

    private void handleHome(Player player, String[] args) {
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in-clan");
            return;
        }

        String homeName = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "home";
        ClanHome home = clan.getHome(homeName);

        if (home == null) {
            plugin.getMessageUtil().send(player, "clan-home-not-found",
                    "{home}", homeName);
            return;
        }

        org.bukkit.World world = Bukkit.getWorld(home.world());
        if (world == null) {
            plugin.getMessageUtil().send(player, "clan-home-world-not-found",
                    "{world}", home.world());
            return;
        }

        Location destination = new Location(world, home.x(), home.y(), home.z(), home.yaw(), home.pitch());
        int delay = plugin.getConfig().getInt("clan.home-teleport-delay", 3);

        if (delay <= 0) {
            player.teleport(destination);
            plugin.getMessageUtil().send(player, "clan-home-teleported",
                    "{home}", homeName);
            return;
        }

        Location startLocation = player.getLocation().clone();
        plugin.getMessageUtil().send(player, "clan-home-teleporting",
                "{seconds}", String.valueOf(delay),
                "{home}", homeName);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            Location current = player.getLocation();
            if (current.getWorld() != null && startLocation.getWorld() != null
                    && current.getWorld().equals(startLocation.getWorld())
                    && current.distanceSquared(startLocation) <= 0.25) { // 0.5^2
                player.teleport(destination);
                plugin.getMessageUtil().send(player, "clan-home-teleported",
                        "{home}", homeName);
            } else {
                plugin.getMessageUtil().send(player, "clan-home-teleport-cancelled");
            }
        }, delay * 20L);
    }

    private void handleTop(Player player) {
        plugin.getGUIManager().openTopMenu(player);
    }

    private void handleChat(Player player) {
        Clan clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in-clan");
            return;
        }

        UUID uuid = player.getUniqueId();
        if (chatToggle.contains(uuid)) {
            chatToggle.remove(uuid);
            plugin.getMessageUtil().send(player, "clan-chat-disabled");
        } else {
            chatToggle.add(uuid);
            plugin.getMessageUtil().send(player, "clan-chat-enabled");
        }
    }

    private void handleLeave(Player player) {
        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getPlayerClan(player);

        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in-clan");
            return;
        }

        if (clan.isOwner(player.getUniqueId())) {
            plugin.getMessageUtil().send(player, "clan-owner-cannot-leave");
            return;
        }

        clanManager.removeMember(clan, player.getUniqueId());
        chatToggle.remove(player.getUniqueId());
        plugin.getMessageUtil().send(player, "clan-left",
                "{clan}", clan.getDisplayName());

        // Notify online clan members
        for (Player member : clan.getOnlineMembers()) {
            plugin.getMessageUtil().send(member, "clan-member-left",
                    "{player}", player.getName(),
                    "{clan}", clan.getDisplayName());
        }
    }

    private void handleInfo(Player player, String[] args) {
        ClanManager clanManager = plugin.getClanManager();
        Clan clan;

        if (args.length >= 2) {
            clan = clanManager.getClan(args[1]);
            if (clan == null) {
                plugin.getMessageUtil().send(player, "clan-not-found",
                        "{clan}", args[1]);
                return;
            }
        } else {
            clan = clanManager.getPlayerClan(player);
            if (clan == null) {
                plugin.getMessageUtil().send(player, "clan-not-in-clan");
                return;
            }
        }

        MessageUtil msg = plugin.getMessageUtil();
        msg.sendList(player, "clan-info",
                "{name}", clan.getDisplayName(),
                "{members}", String.valueOf(clan.getMemberCount()),
                "{balance}", String.format("%.2f", clan.getBalance()),
                "{kdr}", String.format("%.2f", clan.getClanKDR()),
                "{kills}", String.valueOf(clan.getTotalKills()),
                "{deaths}", String.valueOf(clan.getTotalDeaths()),
                "{owner}", Bukkit.getOfflinePlayer(clan.getOwner()).getName() != null
                        ? Bukkit.getOfflinePlayer(clan.getOwner()).getName() : clan.getOwner().toString());
    }

    private void handleInvite(Player player, String[] args) {
        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getPlayerClan(player);

        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-in-clan");
            return;
        }

        if (!clan.isModerator(player.getUniqueId())) {
            plugin.getMessageUtil().send(player, "clan-no-permission");
            return;
        }

        if (args.length < 2) {
            plugin.getMessageUtil().send(player, "clan-invite-usage");
            return;
        }

        String targetName = args[1];
        Player target = Bukkit.getPlayerExact(targetName);

        if (target == null) {
            plugin.getMessageUtil().send(player, "player-not-found",
                    "{player}", targetName);
            return;
        }

        if (target.getUniqueId().equals(player.getUniqueId())) {
            plugin.getMessageUtil().send(player, "clan-invite-self");
            return;
        }

        if (clanManager.getPlayerClan(target) != null) {
            plugin.getMessageUtil().send(player, "clan-invite-already-in-clan",
                    "{player}", target.getName());
            return;
        }

        if (pendingInvites.containsKey(target.getUniqueId())) {
            plugin.getMessageUtil().send(player, "clan-invite-already-pending",
                    "{player}", target.getName());
            return;
        }

        // Store invite
        pendingInvites.put(target.getUniqueId(), clan.getName());

        // Schedule expiry (60 seconds)
        BukkitTask expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingInvites.remove(target.getUniqueId());
            pendingInviteExpiry.remove(target.getUniqueId());
            if (target.isOnline()) {
                plugin.getMessageUtil().send(target, "clan-invite-expired",
                        "{clan}", clan.getDisplayName());
            }
        }, 60 * 20L);

        // Cancel any previous expiry task for this player
        BukkitTask previousTask = pendingInviteExpiry.put(target.getUniqueId(), expiryTask);
        if (previousTask != null) {
            previousTask.cancel();
        }

        plugin.getMessageUtil().send(player, "clan-invite-sent",
                "{player}", target.getName(),
                "{clan}", clan.getDisplayName());
        plugin.getMessageUtil().send(target, "clan-invite-received",
                "{player}", player.getName(),
                "{clan}", clan.getDisplayName());
    }

    private void handleAccept(Player player) {
        UUID uuid = player.getUniqueId();

        if (!pendingInvites.containsKey(uuid)) {
            plugin.getMessageUtil().send(player, "clan-no-pending-invite");
            return;
        }

        String clanName = pendingInvites.remove(uuid);
        BukkitTask expiryTask = pendingInviteExpiry.remove(uuid);
        if (expiryTask != null) {
            expiryTask.cancel();
        }

        ClanManager clanManager = plugin.getClanManager();
        Clan clan = clanManager.getClan(clanName);

        if (clan == null) {
            plugin.getMessageUtil().send(player, "clan-not-found",
                    "{clan}", clanName);
            return;
        }

        if (clanManager.getPlayerClan(player) != null) {
            plugin.getMessageUtil().send(player, "clan-already-in-clan");
            return;
        }

        if (clanManager.addMember(clan, uuid)) {
            plugin.getMessageUtil().send(player, "clan-joined",
                    "{clan}", clan.getDisplayName());

            // Notify online clan members
            for (Player member : clan.getOnlineMembers()) {
                if (!member.getUniqueId().equals(uuid)) {
                    plugin.getMessageUtil().send(member, "clan-member-joined",
                            "{player}", player.getName(),
                            "{clan}", clan.getDisplayName());
                }
            }
        } else {
            plugin.getMessageUtil().send(player, "clan-join-failed",
                    "{clan}", clan.getDisplayName());
        }
    }

    private void showHelp(Player player) {
        plugin.getMessageUtil().sendList(player, "help");
    }

    // ==================== Tab Completion ====================

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filterStartsWith(SUBCOMMANDS, args[0]);
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
                case "home" -> {
                    Clan clan = plugin.getClanManager().getPlayerClan(player);
                    if (clan != null) {
                        return filterStartsWith(new ArrayList<>(clan.getHomes().keySet()), args[1]);
                    }
                }
                case "invite" -> {
                    return filterStartsWith(
                            Bukkit.getOnlinePlayers().stream()
                                    .map(Player::getName)
                                    .collect(Collectors.toList()),
                            args[1]
                    );
                }
                case "info" -> {
                    return filterStartsWith(
                            plugin.getClanManager().getAllClans().stream()
                                    .map(Clan::getName)
                                    .collect(Collectors.toList()),
                            args[1]
                    );
                }
            }
        }

        return Collections.emptyList();
    }

    private List<String> filterStartsWith(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }
}
