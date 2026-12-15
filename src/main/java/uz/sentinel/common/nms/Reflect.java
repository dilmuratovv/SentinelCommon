package uz.sentinel.common.nms;

import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reflection helpers for server internals (Mojang names). Lookups are cached per class and name; a record (26.x
 * packets) and a class (1.21.x) are both handled by trying the accessor names of each. Safe on network threads.
 */
public final class Reflect {
    private static final Map<String, Method> methods = new ConcurrentHashMap<>();
    private static final Map<String, Field> fields = new ConcurrentHashMap<>();

    private Reflect() { }

    /** Calls the first existing no-argument method of the given names (getX for classes, x for records). */
    public static Object call(Object o, String... names) {
        Class<?> c = o.getClass();
        for (String n : names) {
            String key = c.getName() + "#" + n;
            Method m = methods.get(key);
            if (m == null) {
                m = find(c, n);
                if (m == null) continue;
                methods.put(key, m);
            }
            try { return m.invoke(o); } catch (ReflectiveOperationException e) { return null; }
        }
        return null;
    }

    private static Method find(Class<?> c, String name) {
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            try { Method m = k.getDeclaredMethod(name); m.setAccessible(true); return m; }
            catch (NoSuchMethodException | RuntimeException ignored) { }
        }
        try { return c.getMethod(name); } catch (NoSuchMethodException e) { return null; }
    }

    /** Reads a (possibly private) field by name, walking up the class hierarchy. */
    public static Object get(Object o, String name) {
        Class<?> c = o.getClass();
        String key = c.getName() + "." + name;
        Field f = fields.get(key);
        if (f == null) {
            for (Class<?> k = c; k != null && f == null; k = k.getSuperclass()) {
                try { f = k.getDeclaredField(name); f.setAccessible(true); } catch (NoSuchFieldException | RuntimeException ignored) { f = null; }
            }
            if (f == null) return null;
            fields.put(key, f);
        }
        try { return f.get(o); } catch (IllegalAccessException e) { return null; }
    }

    public static int i(Object o, String... names) {
        Object v = call(o, names);
        return v instanceof Number n ? n.intValue() : Integer.MIN_VALUE;
    }

    /** BlockPos / Vec3i coordinates. */
    public static long blockKey(Object pos) { return key(i(pos, "getX"), i(pos, "getY"), i(pos, "getZ")); }

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }
    public static int keyX(long k) { return (int) (k >> 38); }
    public static int keyY(long k) { return (int) (k << 52 >> 52); }
    public static int keyZ(long k) { return (int) (k << 26 >> 38); }
    public static long chunkKey(int cx, int cz) { return ((long) cx << 32) | (cz & 0xFFFFFFFFL); }

    /** The Netty channel of a player: ServerPlayer.connection (game listener).connection (Connection).channel. */
    public static Object channel(Player p) {
        Object handle = call(p, "getHandle");
        if (handle == null) return null;
        Object listener = get(handle, "connection");
        if (listener == null) return null;
        Object connection = get(listener, "connection");
        return connection == null ? null : get(connection, "channel");
    }
}
