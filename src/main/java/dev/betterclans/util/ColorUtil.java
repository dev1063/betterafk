package dev.betterclans.util;

import net.md_5.bungee.api.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorUtil {

    private static final char SECTION = '\u00A7';
    private static final char AMPERSAND = '&';
    private static final Pattern HEX_PATTERN = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern STRIP_PATTERN = Pattern.compile(SECTION + "[0-9a-fk-orx]|" + SECTION + "x(" + SECTION + "[0-9a-fA-F]){6}", Pattern.CASE_INSENSITIVE);

    private ColorUtil() {
    }

    /**
     * Translates color codes in the given text.
     * Supports standard {@code &<code>} formatting as well as hex colors
     * in the {@code &#RRGGBB} format.
     *
     * @param text the text to translate
     * @return the translated text with section-sign color codes
     */
    public static String translate(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        // Process hex colors first (&#RRGGBB -> §x§R§R§G§G§B§B)
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder(SECTION + "x");
            for (char c : hex.toCharArray()) {
                replacement.append(SECTION).append(c);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(sb);

        // Process standard color codes (&0-9, &a-f, &k-o, &r)
        return translateStandardCodes(sb.toString());
    }

    /**
     * Strips all color codes (both standard and hex) from the given text.
     *
     * @param text the text to strip colors from
     * @return the text without any color codes
     */
    public static String stripColor(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        // First translate any remaining ampersand codes so we can strip them uniformly
        String translated = translate(text);
        return STRIP_PATTERN.matcher(translated).replaceAll("");
    }

    private static String translateStandardCodes(String text) {
        char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length - 1; i++) {
            if (chars[i] == AMPERSAND && isColorCode(chars[i + 1])) {
                chars[i] = SECTION;
                chars[i + 1] = Character.toLowerCase(chars[i + 1]);
            }
        }
        return new String(chars);
    }

    private static boolean isColorCode(char c) {
        return "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(c) != -1;
    }
}
