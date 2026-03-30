package dev.betterclans.model;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public class Clan {

    public enum ClanRole {
        OWNER(2),
        MODERATOR(1),
        MEMBER(0);

        private final int weight;

        ClanRole(int weight) {
            this.weight = weight;
        }

        public int getWeight() {
            return weight;
        }

        public boolean isAtLeast(ClanRole other) {
            return this.weight >= other.weight;
        }
    }

    public record ClanHome(String name, String world, double x, double y, double z, float yaw, float pitch) {
    }

    private final String name;
    private String displayName;
    private UUID owner;
    private final Map<UUID, ClanRole> members;
    private double balance;
    private final Map<UUID, Integer> kills;
    private final Map<UUID, Integer> deaths;
    private final Map<String, ClanHome> homes;
    private final long createdAt;
    private String description;
    private String tag;

    public Clan(String name, String displayName, UUID owner) {
        this.name = name;
        this.displayName = displayName;
        this.owner = owner;
        this.members = new LinkedHashMap<>();
        this.balance = 0.0;
        this.kills = new HashMap<>();
        this.deaths = new HashMap<>();
        this.homes = new LinkedHashMap<>();
        this.createdAt = System.currentTimeMillis();

        this.description = "";
        this.tag = "";

        this.members.put(owner, ClanRole.OWNER);
    }

    public Clan(String name, String displayName, UUID owner, Map<UUID, ClanRole> members,
                double balance, Map<UUID, Integer> kills, Map<UUID, Integer> deaths,
                Map<String, ClanHome> homes, long createdAt, String description, String tag) {
        this.name = name;
        this.displayName = displayName;
        this.owner = owner;
        this.members = new LinkedHashMap<>(members);
        this.balance = balance;
        this.kills = new HashMap<>(kills);
        this.deaths = new HashMap<>(deaths);
        this.homes = new LinkedHashMap<>(homes);
        this.createdAt = createdAt;
        this.description = description;
        this.tag = tag;
    }

    // --- Member management ---

    public void addMember(UUID uuid) {
        members.put(uuid, ClanRole.MEMBER);
    }

    public void addMember(UUID uuid, ClanRole role) {
        members.put(uuid, role);
    }

    public boolean removeMember(UUID uuid) {
        if (uuid.equals(owner)) {
            return false;
        }
        return members.remove(uuid) != null;
    }

    public ClanRole getRole(UUID uuid) {
        return members.get(uuid);
    }

    public void setRole(UUID uuid, ClanRole role) {
        if (!members.containsKey(uuid)) {
            return;
        }
        if (role == ClanRole.OWNER) {
            transferOwnership(uuid);
            return;
        }
        if (uuid.equals(owner)) {
            return;
        }
        members.put(uuid, role);
    }

    public boolean isOwner(UUID uuid) {
        return uuid.equals(owner);
    }

    public boolean isModerator(UUID uuid) {
        ClanRole role = members.get(uuid);
        return role != null && role.isAtLeast(ClanRole.MODERATOR);
    }

    public boolean isMember(UUID uuid) {
        return members.containsKey(uuid);
    }

    public Set<UUID> getMemberUUIDs() {
        return Collections.unmodifiableSet(members.keySet());
    }

    public List<Player> getOnlineMembers() {
        List<Player> online = new ArrayList<>();
        for (UUID uuid : members.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                online.add(player);
            }
        }
        return online;
    }

    public int getMemberCount() {
        return members.size();
    }

    public void transferOwnership(UUID newOwner) {
        if (!members.containsKey(newOwner)) {
            return;
        }
        members.put(owner, ClanRole.MODERATOR);
        members.put(newOwner, ClanRole.OWNER);
        this.owner = newOwner;
    }

    // --- Kills / Deaths / KDR ---

    public int getKills(UUID uuid) {
        return kills.getOrDefault(uuid, 0);
    }

    public int getDeaths(UUID uuid) {
        return deaths.getOrDefault(uuid, 0);
    }

    public double getKDR(UUID uuid) {
        int k = getKills(uuid);
        int d = getDeaths(uuid);
        if (d == 0) {
            return k;
        }
        return (double) k / d;
    }

    public void addKill(UUID uuid) {
        kills.merge(uuid, 1, Integer::sum);
    }

    public void addDeath(UUID uuid) {
        deaths.merge(uuid, 1, Integer::sum);
    }

    public void setKills(UUID uuid, int amount) {
        kills.put(uuid, amount);
    }

    public void setDeaths(UUID uuid, int amount) {
        deaths.put(uuid, amount);
    }

    public int getTotalKills() {
        return kills.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int getTotalDeaths() {
        return deaths.values().stream().mapToInt(Integer::intValue).sum();
    }

    public double getTotalKDR() {
        int totalDeaths = getTotalDeaths();
        if (totalDeaths == 0) {
            return getTotalKills();
        }
        return (double) getTotalKills() / totalDeaths;
    }

    /**
     * Returns the average KDR across all members of the clan.
     * Each member's individual KDR is computed first, then averaged.
     */
    public double getClanKDR() {
        if (members.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (UUID uuid : members.keySet()) {
            sum += getKDR(uuid);
        }
        return sum / members.size();
    }

    // --- Level ---

    /**
     * Computes the clan level based on the average KDR against configured thresholds,
     * plus bonus levels from the clan bank balance.
     *
     * @param thresholds     a sorted map of KDR threshold to level (e.g., {0.0=1, 1.0=2, 2.0=3})
     * @param bankPerLevel   the bank balance required per bonus level (0 or negative to disable)
     * @param maxBankBonus   the maximum number of bonus levels from the bank
     * @return the computed clan level
     */
    public int getLevel(SortedMap<Double, Integer> thresholds, double bankPerLevel, int maxBankBonus) {
        double avgKdr = getClanKDR();

        int level = 1;
        for (Map.Entry<Double, Integer> entry : thresholds.entrySet()) {
            if (avgKdr >= entry.getKey()) {
                level = entry.getValue();
            } else {
                break;
            }
        }

        if (bankPerLevel > 0 && maxBankBonus > 0) {
            int bankBonus = (int) Math.min(balance / bankPerLevel, maxBankBonus);
            level += bankBonus;
        }

        return level;
    }

    // --- Economy ---

    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        this.balance += amount;
    }

    public boolean withdraw(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be positive");
        }
        if (this.balance < amount) {
            return false;
        }
        this.balance -= amount;
        return true;
    }

    // --- Homes ---

    public void addHome(ClanHome home) {
        homes.put(home.name().toLowerCase(Locale.ROOT), home);
    }

    public boolean removeHome(String name) {
        return homes.remove(name.toLowerCase(Locale.ROOT)) != null;
    }

    public ClanHome getHome(String name) {
        return homes.get(name.toLowerCase(Locale.ROOT));
    }

    public Map<String, ClanHome> getHomes() {
        return Collections.unmodifiableMap(homes);
    }

    // --- Getters / Setters ---

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public UUID getOwner() {
        return owner;
    }

    public Map<UUID, ClanRole> getMembers() {
        return Collections.unmodifiableMap(members);
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
    }

    public Map<UUID, Integer> getKillsMap() {
        return Collections.unmodifiableMap(kills);
    }

    public Map<UUID, Integer> getDeathsMap() {
        return Collections.unmodifiableMap(deaths);
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Clan clan)) return false;
        return name.equalsIgnoreCase(clan.name);
    }

    @Override
    public int hashCode() {
        return name.toLowerCase(Locale.ROOT).hashCode();
    }

    @Override
    public String toString() {
        return "Clan{name='" + name + "', members=" + members.size() + ", balance=" + balance + "}";
    }
}
