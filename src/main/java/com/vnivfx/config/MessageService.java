package com.vnivfx.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Clean bilingual (en/vi) message service supporting &#RRGGBB hex and legacy & formatting codes
 * compiled into Adventure Components with italic reset for GUI items. Zero emojis anywhere.
 */
public final class MessageService {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final LegacyComponentSerializer SECTION_SERIALIZER = LegacyComponentSerializer.legacySection();

    private YamlConfiguration messages = new YamlConfiguration();
    private YamlConfiguration fallback = new YamlConfiguration();

    public void reload(JavaPlugin plugin, String language) {
        String lang = "vi".equalsIgnoreCase(language) ? "vi" : "en";
        ensureBundledFile(plugin, "messages_en.yml");
        ensureBundledFile(plugin, "messages_vi.yml");

        this.fallback = loadMerged(plugin, "messages_en.yml");
        this.messages = "vi".equals(lang) ? loadMerged(plugin, "messages_vi.yml") : this.fallback;
    }

    public void loadFromConfigurations(YamlConfiguration active, YamlConfiguration englishFallback) {
        this.messages = active != null ? active : new YamlConfiguration();
        this.fallback = englishFallback != null ? englishFallback : this.messages;
    }

    private static void ensureBundledFile(JavaPlugin plugin, String name) {
        File out = new File(plugin.getDataFolder(), name);
        if (!out.exists()) {
            plugin.saveResource(name, false);
        }
    }

    private static YamlConfiguration loadMerged(JavaPlugin plugin, String fileName) {
        File disk = new File(plugin.getDataFolder(), fileName);
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(disk);
        try (InputStream in = plugin.getResource(fileName)) {
            if (in != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8)
                );
                cfg.setDefaults(defaults);
                cfg.options().copyDefaults(true);
            }
        } catch (Exception ignored) {
        }
        return cfg;
    }

    public String raw(String key) {
        String val = messages.getString(key);
        if (val == null) {
            val = fallback.getString(key, key);
        }
        return val;
    }

    public String formatRaw(String key, Map<String, String> placeholders) {
        String text = raw(key);
        if (placeholders != null && !placeholders.isEmpty()) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                text = text.replace("{" + entry.getKey() + "}", entry.getValue() != null ? entry.getValue() : "");
            }
        }
        return text;
    }

    public Component component(String key) {
        return parse(raw(key));
    }

    public Component component(String key, Map<String, String> placeholders) {
        return parse(formatRaw(key, placeholders));
    }

    public Component guiComponent(String key) {
        return parseNoItalic(raw(key));
    }

    public Component guiComponent(String key, Map<String, String> placeholders) {
        return parseNoItalic(formatRaw(key, placeholders));
    }

    public void send(CommandSender sender, String key) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(parse(raw("prefix") + raw(key)));
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(parse(raw("prefix") + formatRaw(key, placeholders)));
    }

    public void sendRaw(CommandSender sender, String coloredText) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(parse(coloredText));
    }

    /**
     * Converts &#RRGGBB hex codes and legacy & codes into an Adventure Component.
     */
    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        return SECTION_SERIALIZER.deserialize(translateColorCodes(input));
    }

    /**
     * Converts text to an Adventure Component with explicit italic=false for clean GUI titles and lore.
     */
    public static Component parseNoItalic(String input) {
        return parse(input).decoration(TextDecoration.ITALIC, false);
    }

    public static String translateColorCodes(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        Matcher matcher = HEX_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder(input.length() + 24);
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder(14);
            replacement.append('\u00A7').append('x');
            for (int i = 0; i < 6; i++) {
                replacement.append('\u00A7').append(hex.charAt(i));
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(sb);

        // Translate standard & color/format codes into section signs
        for (int i = 0; i < sb.length() - 1; i++) {
            if (sb.charAt(i) == '&') {
                char code = sb.charAt(i + 1);
                if ((code >= '0' && code <= '9')
                        || (code >= 'a' && code <= 'f')
                        || (code >= 'A' && code <= 'F')
                        || (code >= 'k' && code <= 'o')
                        || (code >= 'K' && code <= 'O')
                        || code == 'r' || code == 'R') {
                    sb.setCharAt(i, '\u00A7');
                    sb.setCharAt(i + 1, Character.toLowerCase(code));
                }
            }
        }
        return sb.toString();
    }
}
