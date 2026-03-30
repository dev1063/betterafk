package dev.betterclans.storage;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.model.Clan.ClanRole;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

public class DataManager {

    private final BetterClans plugin;
    private final File dataFolder;

    public DataManager(BetterClans plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "data");
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
    }

    /**
     * Saves a single clan to its YAML file.
     */
    public void saveClan(Clan clan) {
        File file = getClanFile(clan.getName());
        YamlConfiguration config = new YamlConfiguration();

        config.set("name", clan.getName());
        config.set("display-name", clan.getDisplayName());
        config.set("owner", clan.getOwner().toString());

        // Members
        ConfigurationSection membersSection = config.createSection("members");
        for (Map.Entry<UUID, ClanRole> entry : clan.getMembers().entrySet()) {
            membersSection.set(entry.getKey().toString(), entry.getValue().name());
        }

        // Kills
        ConfigurationSection killsSection = config.createSection("kills");
        for (Map.Entry<UUID, Integer> entry : clan.getKillsMap().entrySet()) {
            killsSection.set(entry.getKey().toString(), entry.getValue());
        }

        // Deaths
        ConfigurationSection deathsSection = config.createSection("deaths");
        for (Map.Entry<UUID, Integer> entry : clan.getDeathsMap().entrySet()) {
            deathsSection.set(entry.getKey().toString(), entry.getValue());
        }

        config.set("balance", clan.getBalance());

        // Homes
        ConfigurationSection homesSection = config.createSection("homes");
        for (Map.Entry<String, ClanHome> entry : clan.getHomes().entrySet()) {
            ClanHome home = entry.getValue();
            ConfigurationSection homeSection = homesSection.createSection(entry.getKey());
            homeSection.set("world", home.world());
            homeSection.set("x", home.x());
            homeSection.set("y", home.y());
            homeSection.set("z", home.z());
            homeSection.set("yaw", (double) home.yaw());
            homeSection.set("pitch", (double) home.pitch());
        }

        config.set("created-at", clan.getCreatedAt());

        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save clan: " + clan.getName(), e);
        }
    }

    /**
     * Loads all clans from the data directory.
     *
     * @return a map of clan name (lowercase) to Clan object
     */
    public Map<String, Clan> loadAllClans() {
        Map<String, Clan> clans = new HashMap<>();

        File[] files = dataFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return clans;
        }

        for (File file : files) {
            Clan clan = loadClan(file);
            if (clan != null) {
                clans.put(clan.getName().toLowerCase(Locale.ROOT), clan);
            }
        }

        plugin.getLogger().info("Loaded " + clans.size() + " clan(s) from data files.");
        return clans;
    }

    /**
     * Deletes the YAML file for the given clan name.
     */
    public void deleteClan(String name) {
        File file = getClanFile(name);
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Failed to delete clan file: " + file.getName());
        }
    }

    /**
     * Saves all clans to their respective YAML files.
     */
    public void saveAll(Collection<Clan> clans) {
        for (Clan clan : clans) {
            saveClan(clan);
        }
    }

    // ---- Private helpers ----

    private File getClanFile(String clanName) {
        return new File(dataFolder, clanName.toLowerCase(Locale.ROOT) + ".yml");
    }

    private Clan loadClan(File file) {
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

            String name = config.getString("name");
            String displayName = config.getString("display-name", name);
            String ownerStr = config.getString("owner");

            if (name == null || ownerStr == null) {
                plugin.getLogger().warning("Skipping invalid clan file: " + file.getName());
                return null;
            }

            UUID owner = UUID.fromString(ownerStr);

            // Members
            Map<UUID, ClanRole> members = new LinkedHashMap<>();
            ConfigurationSection membersSection = config.getConfigurationSection("members");
            if (membersSection != null) {
                for (String key : membersSection.getKeys(false)) {
                    UUID uuid = UUID.fromString(key);
                    ClanRole role = ClanRole.valueOf(membersSection.getString(key));
                    members.put(uuid, role);
                }
            }

            // Kills
            Map<UUID, Integer> kills = new HashMap<>();
            ConfigurationSection killsSection = config.getConfigurationSection("kills");
            if (killsSection != null) {
                for (String key : killsSection.getKeys(false)) {
                    kills.put(UUID.fromString(key), killsSection.getInt(key));
                }
            }

            // Deaths
            Map<UUID, Integer> deaths = new HashMap<>();
            ConfigurationSection deathsSection = config.getConfigurationSection("deaths");
            if (deathsSection != null) {
                for (String key : deathsSection.getKeys(false)) {
                    deaths.put(UUID.fromString(key), deathsSection.getInt(key));
                }
            }

            double balance = config.getDouble("balance", 0.0);

            // Homes
            Map<String, ClanHome> homes = new LinkedHashMap<>();
            ConfigurationSection homesSection = config.getConfigurationSection("homes");
            if (homesSection != null) {
                for (String homeName : homesSection.getKeys(false)) {
                    ConfigurationSection homeSection = homesSection.getConfigurationSection(homeName);
                    if (homeSection != null) {
                        homes.put(homeName, new ClanHome(
                                homeName,
                                homeSection.getString("world", "world"),
                                homeSection.getDouble("x"),
                                homeSection.getDouble("y"),
                                homeSection.getDouble("z"),
                                (float) homeSection.getDouble("yaw"),
                                (float) homeSection.getDouble("pitch")
                        ));
                    }
                }
            }

            long createdAt = config.getLong("created-at", System.currentTimeMillis());

            return new Clan(name, displayName, owner, members, balance, kills, deaths, homes, createdAt);

        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load clan file: " + file.getName(), e);
            return null;
        }
    }
}
