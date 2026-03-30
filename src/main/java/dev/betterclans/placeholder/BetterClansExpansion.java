package dev.betterclans.placeholder;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class BetterClansExpansion extends PlaceholderExpansion {

    private final BetterClans plugin;

    public BetterClansExpansion(BetterClans plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "betterclans";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        Clan clan = plugin.getClanManager().getPlayerClan(player.getUniqueId());
        String lower = params.toLowerCase(Locale.ROOT);

        switch (lower) {
            case "name" -> {
                if (clan == null) {
                    return ColorUtil.translate(plugin.getConfig().getString("placeholders.no-clan", "&7No Clan"));
                }
                String color = plugin.getConfig().getString("placeholders.clan-color", "&a");
                return ColorUtil.translate(color + clan.getName());
            }

            case "name_plain" -> {
                return clan == null ? "" : clan.getName();
            }

            case "full_name" -> {
                if (clan == null) {
                    return ColorUtil.translate(plugin.getConfig().getString("placeholders.no-clan", "&7No Clan"));
                }
                return ColorUtil.translate(clan.getDisplayName());
            }

            case "level" -> {
                if (clan == null) return "0";
                return String.valueOf(plugin.getGUIManager().getClanLevelPublic(clan));
            }

            case "balance" -> {
                if (clan == null) return "0.00";
                return String.format("%.2f", clan.getBalance());
            }

            case "kills" -> {
                if (clan == null) return "0";
                return String.valueOf(clan.getKills(player.getUniqueId()));
            }

            case "deaths" -> {
                if (clan == null) return "0";
                return String.valueOf(clan.getDeaths(player.getUniqueId()));
            }

            case "kdr" -> {
                if (clan == null) return "0.00";
                return String.format("%.2f", clan.getKDR(player.getUniqueId()));
            }

            case "members" -> {
                if (clan == null) return "0";
                return String.valueOf(clan.getMemberCount());
            }

            case "role" -> {
                if (clan == null) return "";
                Clan.ClanRole role = clan.getRole(player.getUniqueId());
                return role == null ? "" : role.name();
            }

            default -> {
                // Handle top_medal_<N>
                if (lower.startsWith("top_medal_")) {
                    return handleTopMedal(player, lower);
                }
                return null;
            }
        }
    }

    private String handleTopMedal(OfflinePlayer player, String params) {
        String posStr = params.substring("top_medal_".length());
        int position;
        try {
            position = Integer.parseInt(posStr);
        } catch (NumberFormatException e) {
            return "";
        }

        if (position < 1 || position > 3) {
            return "";
        }

        Clan playerClan = plugin.getClanManager().getPlayerClan(player.getUniqueId());
        if (playerClan == null) {
            return "";
        }

        List<Clan> topClans = plugin.getTopClanManager().getTopClans();
        if (position > topClans.size()) {
            return "";
        }

        Clan clanAtPosition = topClans.get(position - 1);
        if (!clanAtPosition.getName().equalsIgnoreCase(playerClan.getName())) {
            return "";
        }

        String medal = plugin.getConfig().getString("placeholders.medals." + position, "");
        return ColorUtil.translate(medal);
    }
}
