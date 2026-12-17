package uz.sentinel.common.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brings config.yml to the 3.0.0 layout (config-version, messages, debug) once: the jar's default file is taken and
 * every value the admin set in the old file is copied into it (under its new name when it moved), so nothing the
 * admin chose is lost and every new key arrives with its comment. The old file is kept as config.old.yml. A file
 * that already has the current config-version only gets missing keys added ({@link ConfigUpdate}).
 */
public final class ConfigMigration {
    public static final int VERSION = 3;
    /** Path separator while copying: keys may contain dots (IP addresses). */
    private static final char SEP = '\u0001';

    private ConfigMigration() { }

    private static YamlConfiguration yaml() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator(SEP);
        return y;
    }

    private static String rename(String path, Map<String, String> renames) {
        for (var e : renames.entrySet()) {
            String from = e.getKey().replace('.', SEP);
            if (path.equals(from) || path.startsWith(from + SEP)) {
                if (e.getValue() == null || e.getValue().isEmpty()) return null;
                return e.getValue().replace('.', SEP) + path.substring(from.length());
            }
        }
        return path;
    }

    /**
     * Returns the migrated file text.
     *
     * @param renames  old path (dots) to new path; an empty new path drops the old value. A section rename moves
     *                 every key under it.
     * @param openMaps sections that hold the admin's own entries: the old entries replace the default ones
     */
    public static String migrate(String defaults, String old, Map<String, String> renames, Set<String> openMaps)
            throws InvalidConfigurationException {
        return migrate(defaults, old, renames, openMaps, Map.of());
    }

    /**
     * Like {@link #migrate(String, String, Map, Set)}; a key (new path) listed in {@code oldDefaults} whose old value
     * is still the old default gets the new default instead (a tuned default reaches servers that never changed it).
     */
    public static String migrate(String defaults, String old, Map<String, String> renames, Set<String> openMaps,
                                 Map<String, Object> oldDefaults) throws InvalidConfigurationException {
        YamlConfiguration out = yaml();
        out.loadFromString(defaults);
        YamlConfiguration in = yaml();
        in.loadFromString(old);
        for (String section : openMaps) { // given by their new path
            String target = section.replace('.', SEP), source = target;
            for (var e : renames.entrySet()) {
                if (e.getValue() != null && e.getValue().replace('.', SEP).equals(target)) source = e.getKey().replace('.', SEP);
            }
            if (in.isConfigurationSection(source)) {
                out.set(target, null);
                out.createSection(target);
            }
        }
        for (String path : in.getKeys(true)) {
            if (in.isConfigurationSection(path)) continue;
            String to = rename(path, renames);
            if (to == null || to.equals("config-version")) continue;
            if (out.isConfigurationSection(to) || blockedByValue(out, to)) continue;
            Object was = oldDefaults.get(to.replace(SEP, '.'));
            if (was != null && String.valueOf(was).equals(String.valueOf(in.get(path))) && out.contains(to)) continue;
            out.set(to, in.get(path));
        }
        out.set("config-version", VERSION);
        return out.saveToString();
    }

    /** True when a parent of {@code path} is a plain value in the defaults (the layout changed there). */
    private static boolean blockedByValue(YamlConfiguration y, String path) {
        int i = path.indexOf(SEP);
        while (i > 0) {
            String parent = path.substring(0, i);
            if (y.contains(parent) && !y.isConfigurationSection(parent)) return true;
            i = path.indexOf(SEP, i + 1);
        }
        return false;
    }

    /** The config-version of a file, 0 when it has none (written before 3.0.0). */
    public static int version(String text) {
        for (String line : text.split("\r?\n")) {
            if (line.startsWith("config-version:")) {
                try { return Integer.parseInt(line.substring(15).trim().replace("'", "").replace("\"", "")); }
                catch (NumberFormatException e) { return 0; }
            }
        }
        return 0;
    }

    /**
     * Called first in onEnable, before the config is read: migrates an old config.yml or adds missing keys to a
     * current one, then reloads the plugin's config. Returns what was done, for the log (null: nothing).
     */
    public static String run(JavaPlugin plugin, Map<String, String> renames, Set<String> openMaps) {
        return run(plugin, renames, openMaps, Map.of());
    }

    /** See {@link #migrate(String, String, Map, Set, Map)} for {@code oldDefaults}. */
    public static String run(JavaPlugin plugin, Map<String, String> renames, Set<String> openMaps, Map<String, Object> oldDefaults) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        if (!file.isFile()) { plugin.saveDefaultConfig(); return null; }
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) return null;
            String defaults = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String live = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            if (version(live) >= VERSION) {
                ConfigUpdate.run(plugin, openMaps);
                return null;
            }
            String migrated = migrate(defaults, live, renames, openMaps, oldDefaults);
            File old = new File(plugin.getDataFolder(), "config.old.yml");
            if (!old.exists()) Files.copy(file.toPath(), old.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
            File tmp = new File(plugin.getDataFolder(), "config.yml.tmp");
            Files.writeString(tmp.toPath(), migrated, StandardCharsets.UTF_8);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.reloadConfig();
            String done = "config.yml moved to the " + plugin.getPluginMeta().getVersion() + " layout (config-version "
                    + VERSION + "); your values are kept, the old file is config.old.yml";
            plugin.getLogger().info(done);
            return done;
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            plugin.getLogger().warning("Config migration skipped, the old file is used as it is: " + e.getMessage());
            return null;
        }
    }

    /** Keys of {@code text} at the top level, for tests. */
    static List<String> topKeys(String text) throws InvalidConfigurationException {
        YamlConfiguration y = yaml();
        y.loadFromString(text);
        return new ArrayList<>(y.getKeys(false));
    }
}
