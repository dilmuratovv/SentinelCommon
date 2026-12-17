package uz.sentinel.common.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMigrationTest {
    private static final String DEFAULTS = """
            config-version: 3
            # shown before every message
            debug: false
            messages:
              prefix: "&8[&bX&8]&r "
              no-permission: "&cno"
            limits:
              max: 5
              overrides: {}
            item-commands:
              give: 1
              kit: 2
            """;

    private static YamlConfiguration load(String text) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('\u0001');
        y.loadFromString(text);
        return y;
    }

    @Test
    void keepsValuesMovesRenamedKeysAndAddsVersion() throws Exception {
        String old = """
                prefix: "&7[Mine] "
                debug: true
                limits:
                  max: 9
                  overrides:
                    1.2.3.4: 2
                """;
        String out = ConfigMigration.migrate(DEFAULTS, old, Map.of("prefix", "messages.prefix"), Set.of());
        YamlConfiguration y = load(out);
        assertEquals(3, y.getInt("config-version"));
        assertEquals("&7[Mine] ", y.getString("messages\u0001prefix"));
        assertEquals("&cno", y.getString("messages\u0001no-permission"));
        assertTrue(y.getBoolean("debug"));
        assertEquals(9, y.getInt("limits\u0001max"));
        assertEquals(2, y.getInt("limits\u0001overrides\u00011.2.3.4"), out);
        assertFalse(y.contains("prefix"));
        assertTrue(out.contains("# shown before every message"), out);
    }

    @Test
    void openMapsKeepOnlyTheAdminsEntries() throws Exception {
        String out = ConfigMigration.migrate(DEFAULTS, "item-commands:\n  mine: 7\n", Map.of(), Set.of("item-commands"));
        YamlConfiguration y = load(out);
        assertEquals(Set.of("mine"), y.getConfigurationSection("item-commands").getKeys(false));
    }

    @Test
    void droppedAndConflictingKeysAreSkipped() throws Exception {
        String out = ConfigMigration.migrate(DEFAULTS, "old-thing: 1\nlimits: 4\n", Map.of("old-thing", ""), Set.of());
        YamlConfiguration y = load(out);
        assertFalse(y.contains("old-thing"));
        assertEquals(5, y.getInt("limits\u0001max"));
    }

    @Test
    void untouchedOldDefaultsTakeTheNewDefault() throws Exception {
        String out = ConfigMigration.migrate(DEFAULTS, "limits:\n  max: 2500\n", Map.of(), Set.of(), Map.of("limits.max", 2500));
        assertEquals(5, load(out).getInt("limits\u0001max"));
        out = ConfigMigration.migrate(DEFAULTS, "limits:\n  max: 900\n", Map.of(), Set.of(), Map.of("limits.max", 2500));
        assertEquals(900, load(out).getInt("limits\u0001max"));
    }

    @Test
    void readsVersion() {
        assertEquals(0, ConfigMigration.version("a: 1\n"));
        assertEquals(3, ConfigMigration.version("x: 1\nconfig-version: 3\n"));
    }
}
