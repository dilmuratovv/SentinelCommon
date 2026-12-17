package uz.sentinel.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

/**
 * Messages of every Sentinel plugin: one prefix style ({@code &8[&b<Name>&8]&r}), one palette (&7 text, &f values,
 * &a done, &c refused, &e warning, &b names) and the shared texts below, all overridable in config.yml under
 * {@code messages}. {@code %key%} placeholders are filled from key/value pairs.
 */
public final class Msg {
    public static final Map<String, String> DEFAULTS = Map.of(
            "no-permission", "&cBuning uchun ruxsatingiz yo'q.",
            "reloaded", "&aSozlamalar qayta yuklandi &7(%ms% ms).",
            "reload-failed", "&cQayta yuklab bo'lmadi: &f%error%",
            "unknown-command", "&cNoma'lum buyruq. &7/%label% help",
            "player-only", "&cBu buyruqni faqat o'yinchi ishlata oladi.",
            "player-not-found", "&cO'yinchi topilmadi.",
            "usage", "&7Foydalanish: &f/%label% %usage%");

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final String defaultPrefix;
    private volatile String prefix;
    private volatile Map<String, String> texts = DEFAULTS;

    /** @param name the plugin name shown in the prefix, e.g. SentinelAD */
    public Msg(String name) {
        this.defaultPrefix = "&8[&b" + name + "&8]&r ";
        this.prefix = defaultPrefix;
    }

    /** Reads {@code messages.prefix} and the texts; missing ones keep their defaults. */
    public void load(ConfigurationSection messages) {
        Map<String, String> map = new HashMap<>(DEFAULTS);
        String p = defaultPrefix;
        if (messages != null) {
            p = messages.getString("prefix", defaultPrefix);
            for (String key : messages.getKeys(false)) if (messages.isString(key)) map.put(key, messages.getString(key));
        }
        prefix = p;
        texts = Map.copyOf(map);
    }

    public String prefix() { return prefix; }

    /** The text of {@code key} (or the key itself) with placeholders filled. */
    public String text(String key, Object... kv) { return fill(texts.getOrDefault(key, key), kv); }

    public static String fill(String text, Object... kv) {
        for (int i = 0; i + 1 < kv.length; i += 2) text = text.replace("%" + kv[i] + "%", String.valueOf(kv[i + 1]));
        return text;
    }

    public static Component color(String legacy) { return LEGACY.deserialize(legacy); }

    /** With the prefix. */
    public void send(CommandSender to, String legacy) { to.sendMessage(color(prefix + legacy)); }

    /** Without the prefix (list lines). */
    public void raw(CommandSender to, String legacy) { to.sendMessage(color(legacy)); }

    public void key(CommandSender to, String key, Object... kv) { send(to, text(key, kv)); }
}
