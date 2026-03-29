package dev.betterclans.util;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class MessageUtil {

    private final JavaPlugin plugin;
    private FileConfiguration messages;

    public MessageUtil(JavaPlugin plugin) {
        this.plugin = plugin;
        loadMessages();
    }

    /**
     * Loads or reloads the messages.yml file.
     * If the file does not exist on disk, it is saved from the plugin's resources.
     */
    public void loadMessages() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        messages = YamlConfiguration.loadConfiguration(file);

        // Merge defaults from the jar so new keys are always present
        InputStream defaultStream = plugin.getResource("messages.yml");
        if (defaultStream != null) {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            messages.setDefaults(defaults);
        }
    }

    /**
     * Gets a translated message string with the configured prefix prepended.
     *
     * @param key the message key in messages.yml
     * @return the formatted message, or the key itself if not found
     */
    public String getString(String key) {
        String prefix = ColorUtil.translate(messages.getString("prefix", ""));
        String message = messages.getString(key);
        if (message == null) {
            return prefix + key;
        }
        return prefix + ColorUtil.translate(message);
    }

    /**
     * Gets a translated message string without the prefix.
     *
     * @param key the message key in messages.yml
     * @return the formatted message, or the key itself if not found
     */
    public String getRawString(String key) {
        String message = messages.getString(key);
        if (message == null) {
            return key;
        }
        return ColorUtil.translate(message);
    }

    /**
     * Gets a list of translated message strings.
     *
     * @param key the message key in messages.yml
     * @return the list of formatted messages, or an empty list if not found
     */
    public List<String> getStringList(String key) {
        List<String> list = messages.getStringList(key);
        if (list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream()
                .map(ColorUtil::translate)
                .collect(Collectors.toList());
    }

    /**
     * Sends a prefixed, formatted message to a player with placeholder replacements.
     * Replacements are provided as alternating key-value pairs.
     * <p>Example: {@code send(player, "clan.created", "{clan}", clanName, "{player}", playerName)}</p>
     *
     * @param player       the player to send the message to
     * @param key          the message key in messages.yml
     * @param replacements alternating placeholder-value pairs
     */
    public void send(Player player, String key, String... replacements) {
        String message = getString(key);
        message = applyReplacements(message, replacements);
        player.sendMessage(message);
    }

    /**
     * Sends a formatted message without the prefix to a player with placeholder replacements.
     *
     * @param player       the player to send the message to
     * @param key          the message key in messages.yml
     * @param replacements alternating placeholder-value pairs
     */
    public void sendRaw(Player player, String key, String... replacements) {
        String message = getRawString(key);
        message = applyReplacements(message, replacements);
        player.sendMessage(message);
    }

    /**
     * Sends a list of messages (without prefix) to a player with placeholder replacements.
     *
     * @param player       the player to send the messages to
     * @param key          the message key in messages.yml
     * @param replacements alternating placeholder-value pairs
     */
    public void sendList(Player player, String key, String... replacements) {
        List<String> list = getStringList(key);
        for (String line : list) {
            player.sendMessage(applyReplacements(line, replacements));
        }
    }

    private String applyReplacements(String message, String... replacements) {
        if (replacements == null || replacements.length < 2) {
            return message;
        }
        for (int i = 0; i < replacements.length - 1; i += 2) {
            String placeholder = replacements[i];
            String value = replacements[i + 1];
            if (placeholder != null && value != null) {
                message = message.replace(placeholder, value);
            }
        }
        return message;
    }

    /**
     * Returns the underlying FileConfiguration for direct access if needed.
     */
    public FileConfiguration getConfig() {
        return messages;
    }
}
