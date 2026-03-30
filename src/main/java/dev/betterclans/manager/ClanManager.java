package dev.betterclans.manager;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import dev.betterclans.model.Clan.ClanHome;
import dev.betterclans.model.Clan.ClanRole;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;
import java.util.regex.Pattern;

public class ClanManager {

    private final BetterClans plugin;
    private final Map<String, Clan> clans;
    private final Map<UUID, String> playerClanMap;

    public ClanManager(BetterClans plugin) {
        this.plugin = plugin;
        this.clans = new LinkedHashMap<>();
        this.playerClanMap = new HashMap<>();
    }

    /**
     * Creates a new clan. Does not charge the player (economy handled externally).
     *
     * @param name        the internal clan name
     * @param displayName the display name for the clan
     * @param owner       the player creating the clan
     * @return true if successfully created, false if the name is taken or player already in a clan
     */
    public boolean createClan(String name, String displayName, Player owner) {
        if (clanExists(name)) {
            return false;
        }
        if (playerClanMap.containsKey(owner.getUniqueId())) {
            return false;
        }

        Clan clan = new Clan(name, displayName, owner.getUniqueId());
        clans.put(name.toLowerCase(Locale.ROOT), clan);
        playerClanMap.put(owner.getUniqueId(), name.toLowerCase(Locale.ROOT));
        saveClan(clan);
        return true;
    }

    /**
     * Disbands a clan, removing all members from the player-clan map and deleting the data file.
     *
     * @param name the clan name
     */
    public void disbandClan(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        Clan clan = clans.remove(key);
        if (clan == null) {
            return;
        }

        for (UUID uuid : clan.getMemberUUIDs()) {
            playerClanMap.remove(uuid);
        }

        File file = new File(getClanDataFolder(), key + ".yml");
        if (file.exists()) {
            if (!file.delete()) {
                plugin.getLogger().warning("Failed to delete clan data file: " + file.getName());
            }
        }
    }

    /**
     * Retrieves a clan by name (case insensitive).
     *
     * @param name the clan name
     * @return the Clan, or null if not found
     */
    public Clan getClan(String name) {
        if (name == null) {
            return null;
        }
        return clans.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Gets the clan a player belongs to by UUID.
     *
     * @param uuid the player's UUID
     * @return the Clan, or null if the player is not in any clan
     */
    public Clan getPlayerClan(UUID uuid) {
        String clanKey = playerClanMap.get(uuid);
        if (clanKey == null) {
            return null;
        }
        return clans.get(clanKey);
    }

    /**
     * Gets the clan a player belongs to.
     *
     * @param player the player
     * @return the Clan, or null if the player is not in any clan
     */
    public Clan getPlayerClan(Player player) {
        return getPlayerClan(player.getUniqueId());
    }

    /**
     * Adds a member to a clan. Respects the max-members config limit.
     *
     * @param clan   the clan
     * @param player the player UUID to add
     * @return true if added, false if already in a clan or clan is full
     */
    public boolean addMember(Clan clan, UUID player) {
        if (playerClanMap.containsKey(player)) {
            return false;
        }

        int maxMembers = plugin.getConfig().getInt("clan.max-members", 20);
        if (maxMembers > 0 && clan.getMemberCount() >= maxMembers) {
            return false;
        }

        clan.addMember(player);
        playerClanMap.put(player, clan.getName().toLowerCase(Locale.ROOT));
        saveClan(clan);
        return true;
    }

    /**
     * Removes a member from a clan. Cannot remove the owner.
     *
     * @param clan   the clan
     * @param player the player UUID to remove
     */
    public void removeMember(Clan clan, UUID player) {
        if (clan.removeMember(player)) {
            playerClanMap.remove(player);
            saveClan(clan);
        }
    }

    /**
     * Returns all currently loaded clans.
     *
     * @return unmodifiable collection of clans
     */
    public Collection<Clan> getAllClans() {
        return Collections.unmodifiableCollection(clans.values());
    }

    /**
     * Checks if a clan with the given name exists (case insensitive).
     *
     * @param name the clan name
     * @return true if the clan exists
     */
    public boolean clanExists(String name) {
        return name != null && clans.containsKey(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Validates a clan name against the configured constraints.
     *
     * @param name the clan name to validate
     * @return null if valid, or the message key describing the validation error
     */
    public String validateName(String name) {
        FileConfiguration config = plugin.getConfig();
        int minLength = config.getInt("clan.name-min-length", 3);
        int maxLength = config.getInt("clan.name-max-length", 16);
        String regex = config.getString("clan.name-regex", "^[a-zA-Z0-9_]+$");

        if (name.length() < minLength) {
            return "clan-name-too-short";
        }
        if (name.length() > maxLength) {
            return "clan-name-too-long";
        }
        if (!Pattern.matches(regex, name)) {
            return "clan-name-invalid";
        }
        if (clanExists(name)) {
            return "clan-already-exists";
        }
        return null;
    }

    // ========== Persistence ==========

    /**
     * Saves a single clan to its YAML data file.
     *
     * @param clan the clan to save
     */
    public void saveClan(Clan clan) {
        File folder = getClanDataFolder();
        File file = new File(folder, clan.getName().toLowerCase(Locale.ROOT) + ".yml");
        YamlConfiguration data = new YamlConfiguration();

        data.set("name", clan.getName());
        data.set("display-name", clan.getDisplayName());
        data.set("owner", clan.getOwner().toString());
        data.set("balance", clan.getBalance());
        data.set("created-at", clan.getCreatedAt());
        data.set("description", clan.getDescription());
        data.set("tag", clan.getTag());

        // Members
        ConfigurationSection membersSection = data.createSection("members");
        for (Map.Entry<UUID, ClanRole> entry : clan.getMembers().entrySet()) {
            membersSection.set(entry.getKey().toString(), entry.getValue().name());
        }

        // Kills
        ConfigurationSection killsSection = data.createSection("kills");
        for (Map.Entry<UUID, Integer> entry : clan.getKillsMap().entrySet()) {
            killsSection.set(entry.getKey().toString(), entry.getValue());
        }

        // Deaths
        ConfigurationSection deathsSection = data.createSection("deaths");
        for (Map.Entry<UUID, Integer> entry : clan.getDeathsMap().entrySet()) {
            deathsSection.set(entry.getKey().toString(), entry.getValue());
        }

        // Homes
        ConfigurationSection homesSection = data.createSection("homes");
        for (Map.Entry<String, ClanHome> entry : clan.getHomes().entrySet()) {
            ClanHome home = entry.getValue();
            ConfigurationSection homeSection = homesSection.createSection(entry.getKey());
            homeSection.set("name", home.name());
            homeSection.set("world", home.world());
            homeSection.set("x", home.x());
            homeSection.set("y", home.y());
            homeSection.set("z", home.z());
            homeSection.set("yaw", (double) home.yaw());
            homeSection.set("pitch", (double) home.pitch());
        }

        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save clan " + clan.getName(), e);
        }
    }

    /**
     * Loads all clans from the data folder.
     */
    public void loadClans() {
        clans.clear();
        playerClanMap.clear();

        File folder = getClanDataFolder();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            try {
                YamlConfiguration data = YamlConfiguration.loadConfiguration(file);

                String name = data.getString("name");
                String displayName = data.getString("display-name", name);
                UUID owner = UUID.fromString(data.getString("owner"));
                double balance = data.getDouble("balance", 0.0);
                long createdAt = data.getLong("created-at", System.currentTimeMillis());

                // Members
                Map<UUID, ClanRole> members = new LinkedHashMap<>();
                ConfigurationSection membersSection = data.getConfigurationSection("members");
                if (membersSection != null) {
                    for (String key : membersSection.getKeys(false)) {
                        UUID uuid = UUID.fromString(key);
                        ClanRole role = ClanRole.valueOf(membersSection.getString(key, "MEMBER"));
                        members.put(uuid, role);
                    }
                }

                // Kills
                Map<UUID, Integer> kills = new HashMap<>();
                ConfigurationSection killsSection = data.getConfigurationSection("kills");
                if (killsSection != null) {
                    for (String key : killsSection.getKeys(false)) {
                        kills.put(UUID.fromString(key), killsSection.getInt(key));
                    }
                }

                // Deaths
                Map<UUID, Integer> deaths = new HashMap<>();
                ConfigurationSection deathsSection = data.getConfigurationSection("deaths");
                if (deathsSection != null) {
                    for (String key : deathsSection.getKeys(false)) {
                        deaths.put(UUID.fromString(key), deathsSection.getInt(key));
                    }
                }

                // Homes
                Map<String, ClanHome> homes = new LinkedHashMap<>();
                ConfigurationSection homesSection = data.getConfigurationSection("homes");
                if (homesSection != null) {
                    for (String key : homesSection.getKeys(false)) {
                        ConfigurationSection homeSection = homesSection.getConfigurationSection(key);
                        if (homeSection != null) {
                            homes.put(key, new ClanHome(
                                    homeSection.getString("name", key),
                                    homeSection.getString("world"),
                                    homeSection.getDouble("x"),
                                    homeSection.getDouble("y"),
                                    homeSection.getDouble("z"),
                                    (float) homeSection.getDouble("yaw"),
                                    (float) homeSection.getDouble("pitch")
                            ));
                        }
                    }
                }

                String description = data.getString("description", "");
                String tag = data.getString("tag", "");

                Clan clan = new Clan(name, displayName, owner, members, balance, kills, deaths, homes, createdAt, description, tag);
                clans.put(name.toLowerCase(Locale.ROOT), clan);

                for (UUID uuid : clan.getMemberUUIDs()) {
                    playerClanMap.put(uuid, name.toLowerCase(Locale.ROOT));
                }

            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load clan from file: " + file.getName(), e);
            }
        }

        plugin.getLogger().info("Loaded " + clans.size() + " clans.");
    }

    /**
     * Saves all loaded clans to disk.
     */
    public void saveAll() {
        for (Clan clan : clans.values()) {
            saveClan(clan);
        }
        plugin.getLogger().info("Saved " + clans.size() + " clans.");
    }

    private File getClanDataFolder() {
        File folder = new File(plugin.getDataFolder(), "clans");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        return folder;
    }
}
