package com.coto.premiumuuid.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PluginConfigTest {

    private static YamlConfiguration yaml(boolean enabled, int timeout, String cacheFile) {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("premium-uuid-enabled", enabled);
        cfg.set("mojang-api.timeout-ms", timeout);
        cfg.set("cache.file", cacheFile);
        return cfg;
    }

    @Test
    void reload_AppliesValues_ButKeepsStartupCacheFile() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getConfig()).thenReturn(yaml(true, 3000, "uuid-cache.yml"), yaml(false, 500, "other.yml"));

        PluginConfig config = new PluginConfig(plugin);
        assertTrue(config.isEnabled());
        assertEquals(3000, config.getTimeoutMs());

        assertTrue(config.reload(), "Changed cache.file is reported");
        assertFalse(config.isEnabled());
        assertEquals(500, config.getTimeoutMs());
        assertEquals("uuid-cache.yml", config.getCacheFile(), "cache.file only applies after restart");
    }

    @Test
    void reload_UnchangedCacheFile_NotReported() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getConfig()).thenReturn(yaml(true, 3000, "uuid-cache.yml"));

        PluginConfig config = new PluginConfig(plugin);

        assertFalse(config.reload());
    }

    /** A plugin with a real config.yml, which Bukkit reads as empty when its syntax is invalid. */
    private static JavaPlugin pluginIn(File dir) {
        AtomicReference<YamlConfiguration> loaded = new AtomicReference<>(readLikeBukkit(dir));
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dir);
        when(plugin.getConfig()).thenAnswer(call -> loaded.get());
        doAnswer(call -> {
            loaded.set(readLikeBukkit(dir));
            return null;
        }).when(plugin).reloadConfig();
        return plugin;
    }

    private static YamlConfiguration readLikeBukkit(File dir) {
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.load(new File(dir, "config.yml"));
        } catch (IOException | InvalidConfigurationException e) {
            return new YamlConfiguration();
        }
        return cfg;
    }

    private static void write(File dir, String content) throws IOException {
        Files.writeString(new File(dir, "config.yml").toPath(), content);
    }

    @Test
    void reload_InvalidSyntax_KeepsCurrentSettings(@TempDir File dir) throws IOException {
        write(dir, "premium-uuid-enabled: false\nmojang-api:\n  timeout-ms: 500\ncache:\n  ttl-minutes: 7\n");
        PluginConfig config = new PluginConfig(pluginIn(dir));

        write(dir, "premium-uuid-enabled: false\nmojang-api: [\n");
        assertFalse(config.reload());

        assertFalse(config.isEnabled(), "A typo must not turn premium resolution back on");
        assertEquals(500, config.getTimeoutMs());
        assertEquals(7, config.getCacheTtlMinutes());

        write(dir, "premium-uuid-enabled: true\n");
        config.reload();
        assertTrue(config.isEnabled(), "Applied again once the file is fixed");
    }

    @Test
    void startup_InvalidSyntax_KeepsTheSwitchAsWritten(@TempDir File dir) throws IOException {
        write(dir, "# comment\npremium-uuid-enabled: false # off\nmojang-api: [\n");
        assertFalse(new PluginConfig(pluginIn(dir)).isEnabled());

        write(dir, "premium-uuid-enabled: true\nmojang-api: [\n");
        PluginConfig config = new PluginConfig(pluginIn(dir));
        assertTrue(config.isEnabled());
        assertEquals(3000, config.getTimeoutMs());
        assertEquals("uuid-cache.yml", config.getCacheFile());
    }

    @Test
    void startup_InvalidSyntaxAndNoReadableSwitch_StaysOff(@TempDir File dir) throws IOException {
        write(dir, "{ not yaml\n# premium-uuid-enabled: true\n");

        assertFalse(new PluginConfig(pluginIn(dir)).isEnabled());
    }

    @Test
    void switchThatIsNotABoolean_NeverTurnsResolutionOn(@TempDir File dir) throws IOException {
        write(dir, "premium-uuid-enabled: flase\n");
        PluginConfig config = new PluginConfig(pluginIn(dir));
        assertFalse(config.isEnabled());

        write(dir, "premium-uuid-enabled: 'true'\n");
        config.reload();
        assertTrue(config.isEnabled(), "Quoted booleans are understood");

        write(dir, "premium-uuid-enabled: ture\n");
        config.reload();
        assertTrue(config.isEnabled(), "Reload keeps the current value when the new one makes no sense");

        write(dir, "premium-uuid-enabled: \"false\"\n");
        config.reload();
        assertFalse(config.isEnabled());
    }

    @Test
    void invalidNumbers_UseTheDefaults(@TempDir File dir) throws IOException {
        for (String timeout : new String[]{"0", "-5", "abc", "2.5", "3000000000", "99999999999999999999", "[1]"}) {
            write(dir, "mojang-api:\n  timeout-ms: " + timeout + "\n");
            assertEquals(3000, new PluginConfig(pluginIn(dir)).getTimeoutMs(), timeout);
        }
        for (String ttl : new String[]{"abc", "0.5", "99999999999999999999"}) {
            write(dir, "cache:\n  ttl-minutes: " + ttl + "\n");
            assertEquals(1440, new PluginConfig(pluginIn(dir)).getCacheTtlMinutes(), ttl);
        }
        for (long ttl : new long[]{0, -1, 60}) { // 0 or less means "never expires"
            write(dir, "cache:\n  ttl-minutes: " + ttl + "\n");
            assertEquals(ttl, new PluginConfig(pluginIn(dir)).getCacheTtlMinutes());
        }
    }

    @Test
    void cacheFile_ThatWouldOverwriteOtherFiles_UsesTheDefault(@TempDir File dir) throws IOException {
        Files.createDirectory(dir.toPath().resolve("folder"));
        for (String name : new String[]{"config.yml", "CONFIG.YML", "overrides.yml", "./overrides.yml", "folder/../config.yml",
                "../../server.properties", "../other.yml", "..", ".", "", "  ", "folder", "a\\0b"}) {
            write(dir, "cache:\n  file: \"" + name + "\"\n");
            assertEquals("uuid-cache.yml", new PluginConfig(pluginIn(dir)).getCacheFile(), name);
        }
        for (String name : new String[]{"uuid-cache.yml", "other.yml", "folder/cache.yml", "new/cache.yml", "..cache.yml"}) {
            write(dir, "cache:\n  file: \"" + name + "\"\n");
            assertEquals(name, new PluginConfig(pluginIn(dir)).getCacheFile());
        }
    }
}
