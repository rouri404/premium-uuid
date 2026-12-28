package com.coto.premiumuuid.config;

import com.coto.premiumuuid.storage.DataFile;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Config values are read by async login threads while reloads happen on the main thread,
 * so they are published as one immutable snapshot through a volatile field.
 */
public final class PluginConfig {

    private static final String SWITCH = "premium-uuid-enabled";
    private static final String DEFAULT_CACHE_FILE = "uuid-cache.yml";

    // Finds the switch in a file that is not valid YAML because of some other line
    private static final Pattern SWITCH_LINE = Pattern.compile(
            "^[ \\t]*" + SWITCH + "[ \\t]*:[ \\t]*[\"']?(?:(true|yes|on)|false|no|off)\\b",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

    private record Values(boolean enabled, int timeoutMs, String cacheFile, long cacheTtlMinutes,
                          boolean fallbackLogWarning, boolean debugLogging) {}

    private final JavaPlugin plugin;
    private final String cacheFile; // only read at startup; changing it requires a restart

    private volatile Values values;
    private String syntaxError;
    private List<String> warnings = List.of();

    public PluginConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        syntaxError = findSyntaxError();
        if (syntaxError == null) {
            this.values = read(plugin.getConfig(), false);
        } else {
            // The defaults would switch premium UUIDs on for a server that keeps them off
            YamlConfiguration fallback = new YamlConfiguration();
            fallback.set(SWITCH, readSwitchLine());
            this.values = read(fallback, false);
        }
        this.cacheFile = values.cacheFile();
    }

    /**
     * Keeps the current settings if config.yml is not valid; see {@link #getSyntaxError()}.
     * @return true if {@code cache.file} changed, which only takes effect after a restart
     */
    public boolean reload() {
        warnings = List.of();
        syntaxError = findSyntaxError();
        if (syntaxError != null) return false;

        plugin.reloadConfig();
        Values fresh = read(plugin.getConfig(), values.enabled());
        values = fresh;
        return !fresh.cacheFile().equals(cacheFile);
    }

    /**
     * @return why config.yml could not be read the last time, or null if it was
     */
    public String getSyntaxError() {
        return syntaxError;
    }

    /**
     * @return the values that were not usable the last time config.yml was read, and what replaced them
     */
    public List<String> getWarnings() {
        return warnings;
    }

    /** Bukkit only logs a syntax error and goes on with an empty config, so the file is checked beforehand. */
    private String findSyntaxError() {
        File file = configFile();
        if (!file.exists()) return null;
        try {
            new YamlConfiguration().load(file);
            return null;
        } catch (Exception e) {
            return DataFile.describe(e.getCause() != null ? e.getCause() : e);
        }
    }

    /** @return the switch as written in an invalid config.yml, or false if it cannot be told */
    private boolean readSwitchLine() {
        try {
            Matcher line = SWITCH_LINE.matcher(new String(Files.readAllBytes(configFile().toPath()), StandardCharsets.UTF_8));
            return line.find() && line.group(1) != null;
        } catch (IOException e) {
            return false;
        }
    }

    private File configFile() {
        return new File(plugin.getDataFolder(), "config.yml");
    }

    private Values read(FileConfiguration cfg, boolean enabledIfUnclear) {
        List<String> problems = new ArrayList<>();
        Values fresh = new Values(
                readSwitch(cfg, enabledIfUnclear, problems),
                (int) readNumber(cfg, "mojang-api.timeout-ms", 3000, 1, Integer.MAX_VALUE, problems),
                readCacheFile(cfg, problems),
                readNumber(cfg, "cache.ttl-minutes", 1440, Long.MIN_VALUE, Long.MAX_VALUE, problems),
                cfg.getBoolean("fallback.log-warning", true),
                "DEBUG".equalsIgnoreCase(cfg.getString("logging.level", "INFO")));
        warnings = List.copyOf(problems);
        return fresh;
    }

    private static boolean readSwitch(FileConfiguration cfg, boolean ifUnclear, List<String> problems) {
        String value = String.valueOf(cfg.get(SWITCH, true)); // also understands a quoted boolean
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) return Boolean.parseBoolean(value);

        problems.add("'" + SWITCH + "' must be true or false, not '" + value + "'; using " + ifUnclear + ".");
        return ifUnclear;
    }

    private static long readNumber(FileConfiguration cfg, String path, long def, long min, long max, List<String> problems) {
        Object value = cfg.get(path, def);
        if (value instanceof Integer || value instanceof Long) {
            long number = ((Number) value).longValue();
            if (number >= min && number <= max) return number;
        }
        problems.add("'" + path + "' must be a whole number" + (min > 0 ? " greater than 0" : "") + ", not '" + value
                + "'; using " + def + ".");
        return def;
    }

    private String readCacheFile(FileConfiguration cfg, List<String> problems) {
        String name = cfg.getString("cache.file", DEFAULT_CACHE_FILE);
        if (isUsableCacheFile(name)) return name;

        problems.add("'cache.file' must be a file of its own inside the plugin folder, not '" + name + "'; using '"
                + DEFAULT_CACHE_FILE + "'.");
        return DEFAULT_CACHE_FILE;
    }

    private boolean isUsableCacheFile(String name) {
        try {
            Path folder = new File(plugin.getDataFolder(), ".").toPath().toAbsolutePath().normalize();
            Path file = new File(plugin.getDataFolder(), name).toPath().toAbsolutePath().normalize();
            if (name.isBlank() || !file.startsWith(folder) || Files.isDirectory(file)) return false;

            String relative = folder.relativize(file).toString();
            return !relative.equalsIgnoreCase("config.yml") && !relative.equalsIgnoreCase("overrides.yml");
        } catch (InvalidPathException e) {
            return false;
        }
    }

    public boolean isEnabled() {
        return values.enabled();
    }

    public int getTimeoutMs() {
        return values.timeoutMs();
    }

    public String getCacheFile() {
        return cacheFile;
    }

    public long getCacheTtlMinutes() {
        return values.cacheTtlMinutes();
    }

    public boolean isFallbackLogWarning() {
        return values.fallbackLogWarning();
    }

    public boolean isDebugLogging() {
        return values.debugLogging();
    }
}
