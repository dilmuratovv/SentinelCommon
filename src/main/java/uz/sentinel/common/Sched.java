package uz.sentinel.common;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.TimeUnit;

/**
 * Scheduling for Paper and Folia through Paper's region schedulers (Paper runs them all on the main thread, Folia on
 * the thread that owns the region or entity). Global tasks must not touch entities or blocks; entity tasks run where
 * the entity is and stop by themselves when it is removed; async tasks run on a pool. Delays are in ticks.
 */
public final class Sched {
    private static final boolean FOLIA = has("io.papermc.paper.threadedregions.RegionizedServer");

    private Sched() { }

    /** A scheduled task; {@link #NONE} when nothing was scheduled (entity already gone). */
    public interface Task { void cancel(); Task NONE = () -> { }; }

    private static boolean has(String cls) {
        try { Class.forName(cls); return true; } catch (ClassNotFoundException e) { return false; }
    }

    private static Task wrap(ScheduledTask t) { return t == null ? Task.NONE : t::cancel; }

    public static boolean folia() { return FOLIA; }

    /** Paper or Folia with the version, for the version line of every Sentinel plugin. */
    public static String serverName() {
        return (FOLIA ? "Folia" : Bukkit.getName()) + " " + Bukkit.getMinecraftVersion();
    }

    // ------------------------------------------------------------------ global region (no entity or block access)

    public static Task global(Plugin p, Runnable r) { return wrap(Bukkit.getGlobalRegionScheduler().run(p, t -> r.run())); }

    public static Task globalLater(Plugin p, Runnable r, long delay) {
        return wrap(Bukkit.getGlobalRegionScheduler().runDelayed(p, t -> r.run(), Math.max(1, delay)));
    }

    public static Task globalTimer(Plugin p, Runnable r, long delay, long period) {
        return wrap(Bukkit.getGlobalRegionScheduler().runAtFixedRate(p, t -> r.run(), Math.max(1, delay), Math.max(1, period)));
    }

    // ------------------------------------------------------------------ entity (follows the entity between regions)

    public static Task entity(Plugin p, Entity e, Runnable r) { return entityLater(p, e, r, 1); }

    public static Task entityLater(Plugin p, Entity e, Runnable r, long delay) {
        return wrap(e.getScheduler().runDelayed(p, t -> r.run(), null, Math.max(1, delay)));
    }

    public static Task entityTimer(Plugin p, Entity e, Runnable r, long delay, long period) {
        return wrap(e.getScheduler().runAtFixedRate(p, t -> r.run(), null, Math.max(1, delay), Math.max(1, period)));
    }

    /** Runs now when the current thread owns the entity, else on its scheduler. */
    public static void onEntity(Plugin p, Entity e, Runnable r) {
        if (Bukkit.isOwnedByCurrentRegion(e)) r.run(); else entity(p, e, r);
    }

    // ------------------------------------------------------------------ region (blocks and chunks)

    public static Task region(Plugin p, Location at, Runnable r) { return wrap(Bukkit.getRegionScheduler().run(p, at, t -> r.run())); }

    public static Task regionLater(Plugin p, World w, int chunkX, int chunkZ, Runnable r, long delay) {
        return wrap(Bukkit.getRegionScheduler().runDelayed(p, w, chunkX, chunkZ, t -> r.run(), Math.max(1, delay)));
    }

    // ------------------------------------------------------------------ async

    public static Task async(Plugin p, Runnable r) { return wrap(Bukkit.getAsyncScheduler().runNow(p, t -> r.run())); }

    public static Task asyncTimer(Plugin p, Runnable r, long delayTicks, long periodTicks) {
        return wrap(Bukkit.getAsyncScheduler().runAtFixedRate(p, t -> r.run(), Math.max(0, delayTicks) * 50L,
                Math.max(1, periodTicks) * 50L, TimeUnit.MILLISECONDS));
    }

    /** Cancels every task of the plugin (onDisable). */
    public static void cancelAll(Plugin p) {
        Bukkit.getGlobalRegionScheduler().cancelTasks(p);
        Bukkit.getAsyncScheduler().cancelTasks(p);
    }
}
