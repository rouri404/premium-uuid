package com.coto.premiumuuid.storage;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.representer.Representer;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.logging.Logger;

/**
 * YAML file with a section keyed by nick. It uses SnakeYAML directly because Bukkit's YamlConfiguration gives
 * '.' and "==" in a key a special meaning, and an offline-mode nick may contain both.
 */
public final class DataFile {

    private final File file;
    private final String section;
    private final Logger logger;
    private boolean unreadable; // the content on disk was not understood: copy it before replacing it

    public DataFile(File dataFolder, String fileName, String section, Logger logger) {
        this.file = new File(dataFolder, fileName);
        this.section = section;
        this.logger = logger;
    }

    public String getName() {
        return file.getName();
    }

    /**
     * @return the top-level entries of the file, or an empty map if it is missing, empty or unreadable
     */
    public synchronized Map<?, ?> load() {
        unreadable = false;
        if (!file.exists()) return Map.of();

        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            Object root = yaml().load(reader);
            if (root == null) return Map.of();
            if (root instanceof Map<?, ?> map && map.containsKey(section)
                    && (map.get(section) == null || map.get(section) instanceof Map)) {
                return map;
            }
            throw new IOException("it has no '" + section + "' section");
        } catch (IOException | RuntimeException e) {
            unreadable = true;
            logger.severe("Could not read " + getName() + ", so its entries are being ignored: " + describe(e)
                    + ". Fix the file and restart the server; it is not changed until there is something new to save,"
                    + " and a copy is kept then.");
            return Map.of();
        }
    }

    /**
     * Replaces the file in a single step, so a crash halfway cannot leave it truncated.
     */
    public synchronized void save(Map<String, ?> root) throws IOException {
        file.getParentFile().mkdirs();
        Path target = file.exists() ? file.toPath().toRealPath() : file.toPath(); // keeps a symlink in place
        if (unreadable && Files.isRegularFile(target)) {
            Path copy = target.resolveSibling(getName() + ".broken-" + System.currentTimeMillis());
            Files.copy(target, copy);
            logger.warning("Kept the unreadable " + getName() + " as " + copy.getFileName() + ".");
        }

        String content = yaml().dump(root);
        Path temp = target.resolveSibling(getName() + ".tmp");
        try {
            Files.writeString(temp, content);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) { // e.g. a single file mounted into a container cannot be renamed over
                Files.writeString(target, content);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        unreadable = false;
    }

    /**
     * @return the reason in one line; SnakeYAML's own message spans several
     */
    public static String describe(Throwable error) {
        if (error instanceof MarkedYAMLException yaml && yaml.getProblemMark() != null) {
            return "line " + (yaml.getProblemMark().getLine() + 1) + ": " + yaml.getProblem();
        }
        return String.valueOf(error.getMessage()).replaceAll("\\s+", " ");
    }

    private static Yaml yaml() {
        LoaderOptions loading = new LoaderOptions();
        loading.setCodePointLimit(Integer.MAX_VALUE); // the default refuses files over 3 MB
        DumperOptions dumping = new DumperOptions();
        dumping.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        dumping.setNonPrintableStyle(DumperOptions.NonPrintableStyle.ESCAPE);
        return new Yaml(new SafeConstructor(loading), new Representer(dumping), dumping, loading);
    }
}
