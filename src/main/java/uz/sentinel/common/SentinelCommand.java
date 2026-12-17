package uz.sentinel.common;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The main command of a Sentinel plugin ({@code /sac}, {@code /sad}, {@code /sae}, {@code /sax}, {@code /sg}). Every
 * one has {@code help}, {@code version} and {@code reload}; each subcommand needs {@code sentinel.<id>.<action>}
 * (old permission names are parents of the new ones in plugin.yml, so they keep working). No arguments shows help.
 */
public final class SentinelCommand implements CommandExecutor, TabCompleter {
    @FunctionalInterface public interface Handler { void run(CommandSender sender, String label, String[] args); }
    @FunctionalInterface public interface Completer { List<String> complete(CommandSender sender, String[] args); }

    /** {@code args} of the handler and completer are the words after the subcommand. */
    public record Sub(String name, String action, String usage, String description, Handler handler, Completer completer) { }

    private final JavaPlugin plugin;
    private final String id;
    private final Msg msg;
    private final Runnable reload;
    private final Supplier<Map<String, Object>> stats;
    private final Map<String, Sub> subs = new LinkedHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();

    /**
     * @param id     short plugin id used in permissions: ac, ad, ae, ax, guard
     * @param reload re-reads config.yml; may throw to report a failure
     * @param stats  two or three plugin-specific figures for {@code version}, label to value
     */
    public SentinelCommand(JavaPlugin plugin, String id, Msg msg, Runnable reload, Supplier<Map<String, Object>> stats) {
        this.plugin = plugin;
        this.id = id;
        this.msg = msg;
        this.reload = reload;
        this.stats = stats;
        sub("help", "help", "help", "buyruqlar ro'yxati", (s, l, a) -> help(s, l));
        sub("version", "version", "version", "versiya va holat", (s, l, a) -> version(s));
        sub("reload", "reload", "reload", "config.yml ni qayta o'qish", (s, l, a) -> reload(s));
    }

    public String permission(String action) { return "sentinel." + id + "." + action; }

    public SentinelCommand sub(String name, String action, String usage, String description, Handler handler) {
        return sub(name, action, usage, description, handler, null);
    }

    public SentinelCommand sub(String name, String action, String usage, String description, Handler handler, Completer completer) {
        subs.put(name, new Sub(name, action, usage, description, handler, completer));
        return this;
    }

    /** Another name for a subcommand (not listed in help). */
    public SentinelCommand alias(String alias, String name) { aliases.put(alias, name); return this; }

    /** Binds this handler to the plugin.yml command {@code name}. */
    public void register(String name) {
        PluginCommand command = plugin.getCommand(name);
        if (command == null) { plugin.getLogger().warning("Command /" + name + " is missing from plugin.yml."); return; }
        command.setExecutor(this);
        command.setTabCompleter(this);
    }

    private Sub find(String word) {
        String w = word.toLowerCase(Locale.ROOT);
        Sub s = subs.get(w);
        return s != null ? s : subs.get(aliases.get(w));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Sub sub = args.length == 0 ? subs.get("help") : find(args[0]);
        if (sub == null) { msg.key(sender, "unknown-command", "label", label); return true; }
        if (!sender.hasPermission(permission(sub.action()))) { msg.key(sender, "no-permission"); return true; }
        String[] rest = args.length == 0 ? args : Arrays.copyOfRange(args, 1, args.length);
        try {
            sub.handler().run(sender, label, rest);
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "/" + label + " " + sub.name() + " failed", e);
            msg.send(sender, "&c" + e.getClass().getSimpleName() + ": &f" + e.getMessage());
        }
        return true;
    }

    /** Sends the usage line of a subcommand. */
    public void usage(CommandSender sender, String label, String name) {
        Sub s = subs.get(name);
        msg.key(sender, "usage", "label", label, "usage", s == null ? name : s.usage());
    }

    private void help(CommandSender sender, String label) {
        msg.send(sender, "&f" + plugin.getName() + " &7buyruqlari:");
        for (Sub s : subs.values()) {
            if (sender.hasPermission(permission(s.action()))) msg.raw(sender, "&7/" + label + " &f" + s.usage() + " &8- &7" + s.description());
        }
    }

    /** The shared version block: name, version, author, server, then the plugin's figures. */
    public List<String> versionLines() {
        List<String> out = new ArrayList<>();
        var meta = plugin.getPluginMeta();
        out.add("&8&m        &r &b" + plugin.getName() + " &f" + meta.getVersion() + " &8&m        ");
        out.add("&7Muallif: &f" + String.join(", ", meta.getAuthors()));
        out.add("&7Server: &f" + Sched.serverName());
        try {
            stats.get().forEach((k, v) -> out.add("&7" + k + ": &f" + v));
        } catch (RuntimeException e) {
            out.add("&7Statistika: &cmavjud emas");
        }
        return out;
    }

    private void version(CommandSender sender) { versionLines().forEach(line -> msg.raw(sender, line)); }

    private void reload(CommandSender sender) {
        long start = System.nanoTime();
        try {
            reload.run();
            msg.key(sender, "reloaded", "ms", (System.nanoTime() - start) / 1_000_000);
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Reload failed", e);
            msg.key(sender, "reload-failed", "error", String.valueOf(e.getMessage()));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length <= 1) {
            String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (Sub s : subs.values()) if (s.name().startsWith(typed) && sender.hasPermission(permission(s.action()))) out.add(s.name());
            return out;
        }
        Sub sub = find(args[0]);
        if (sub == null || sub.completer() == null || !sender.hasPermission(permission(sub.action()))) return List.of();
        List<String> out = sub.completer().complete(sender, Arrays.copyOfRange(args, 1, args.length));
        return out == null ? List.of() : out;
    }

    /** Online player names starting with {@code typed} that the sender can see. */
    public static List<String> players(CommandSender sender, String typed) {
        String t = typed.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (sender instanceof Player viewer && !viewer.canSee(p)) continue;
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(t)) out.add(p.getName());
        }
        return out;
    }

    /** Completer for subcommands whose first word is an online player. */
    public static Completer firstPlayer() { return (s, a) -> a.length == 1 ? players(s, a[0]) : List.of(); }
}
