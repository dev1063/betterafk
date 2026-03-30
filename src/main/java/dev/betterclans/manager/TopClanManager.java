package dev.betterclans.manager;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.stream.Collectors;

public class TopClanManager {

    private final BetterClans plugin;
    private List<Clan> topClans;
    private BukkitTask updateTask;

    public TopClanManager(BetterClans plugin) {
        this.plugin = plugin;
        this.topClans = new ArrayList<>();
    }

    /**
     * Sorts all clans by the configured criteria (level or balance) and keeps the top N entries.
     */
    public void updateTopClans() {
        FileConfiguration config = plugin.getConfig();
        int maxEntries = config.getInt("top.max-entries", 10);
        String sortBy = config.getString("top.sort-by", "level");

        Collection<Clan> allClans = plugin.getClanManager().getAllClans();

        Comparator<Clan> comparator;
        if ("balance".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparingDouble(Clan::getBalance).reversed();
        } else {
            // Sort by level (default)
            SortedMap<Double, Integer> thresholds = buildThresholds(config);
            double bankPerLevel = config.getDouble("levels.bank-bonus.amount-per-level", 10000.0);
            int maxBankBonus = config.getBoolean("levels.bank-bonus.enabled", true)
                    ? config.getInt("levels.bank-bonus.max-bonus", 5)
                    : 0;

            comparator = Comparator.<Clan>comparingInt(
                    clan -> clan.getLevel(thresholds, bankPerLevel, maxBankBonus)
            ).reversed();
        }

        topClans = allClans.stream()
                .sorted(comparator)
                .limit(maxEntries)
                .collect(Collectors.toList());
    }

    /**
     * Returns the current top clans list (sorted).
     *
     * @return an unmodifiable view of the top clans
     */
    public List<Clan> getTopClans() {
        return Collections.unmodifiableList(topClans);
    }

    /**
     * Gets the 1-indexed position of a clan in the top list.
     *
     * @param clan the clan to find
     * @return the position (1-indexed), or -1 if not in the top list
     */
    public int getPosition(Clan clan) {
        for (int i = 0; i < topClans.size(); i++) {
            if (topClans.get(i).equals(clan)) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * Gets the medal string for a given position from the config.
     *
     * @param position the 1-indexed position
     * @return the translated medal string, or an empty string if no medal is configured
     */
    public String getMedal(int position) {
        String medal = plugin.getConfig().getString("placeholders.medals." + position);
        if (medal == null) {
            return "";
        }
        return ColorUtil.translate(medal);
    }

    /**
     * Starts a repeating task that updates the top clans list at the configured interval.
     */
    public void startUpdateTask() {
        if (updateTask != null) {
            updateTask.cancel();
        }

        // Run an initial update
        updateTopClans();

        int intervalSeconds = plugin.getConfig().getInt("top.update-interval", 300);
        long intervalTicks = intervalSeconds * 20L;

        updateTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin,
                this::updateTopClans,
                intervalTicks,
                intervalTicks
        );
    }

    /**
     * Builds the KDR threshold map from config.
     * The config stores level -> kdr, but Clan.getLevel expects kdr -> level as a SortedMap.
     */
    private SortedMap<Double, Integer> buildThresholds(FileConfiguration config) {
        SortedMap<Double, Integer> thresholds = new TreeMap<>();
        ConfigurationSection section = config.getConfigurationSection("levels.thresholds");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    int level = Integer.parseInt(key);
                    double kdr = section.getDouble(key);
                    thresholds.put(kdr, level);
                } catch (NumberFormatException ignored) {
                    // Skip malformed entries
                }
            }
        }
        // Ensure at least a base level
        if (thresholds.isEmpty()) {
            thresholds.put(0.0, 1);
        }
        return thresholds;
    }
}
