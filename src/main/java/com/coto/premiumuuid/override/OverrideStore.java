package com.coto.premiumuuid.override;

import com.coto.premiumuuid.storage.DataFile;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Thread-safe persistence for per-player UUID overrides.
 */
public final class OverrideStore {

    private static final String SECTION = "overrides";

    private final DataFile file;
    private final Logger logger;
    private final ConcurrentHashMap<String, Boolean> overrides = new ConcurrentHashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private final Executor ioExecutor;

    public OverrideStore(File dataFolder, Logger logger) {
        this(dataFolder, logger, Runnable::run);
    }

    /**
     * @param ioExecutor runs the disk writes triggered by {@link #set} and {@link #remove}, so callers
     *                   on the main thread do not block on I/O
     */
    public OverrideStore(File dataFolder, Logger logger, Executor ioExecutor) {
        this.file = new DataFile(dataFolder, "overrides.yml", SECTION, logger);
        this.logger = logger;
        this.ioExecutor = ioExecutor;
        load();
    }

    public Boolean get(String nickLower) {
        return overrides.get(nickLower);
    }

    public void set(String nickLower, boolean active) {
        overrides.put(nickLower, active);
        dirty.set(true);
        ioExecutor.execute(this::save);
    }

    public boolean remove(String nickLower) {
        Boolean removed = overrides.remove(nickLower);
        if (removed != null) {
            dirty.set(true);
            ioExecutor.execute(this::save);
            return true;
        }
        return false;
    }

    public Set<Map.Entry<String, Boolean>> entrySet() {
        return overrides.entrySet();
    }

    public void load() {
        overrides.clear();
        dirty.set(false);
        if (!(file.load().get(SECTION) instanceof Map<?, ?> section)) return;

        section.forEach((nick, value) -> read(String.valueOf(nick), value));

        // Versions up to 1.3.1 lowercased with the system locale, which on a Turkish system turns "I" into "\u0131"
        for (String nick : List.copyOf(overrides.keySet())) {
            if (nick.indexOf('\u0131') >= 0) overrides.putIfAbsent(nick.replace('\u0131', 'i'), overrides.remove(nick));
        }

        logger.info("Loaded " + overrides.size() + " override entries from " + file.getName());
    }

    private void read(String nick, Object value) {
        if (value instanceof Map<?, ?> nested) { // how versions up to 1.3.1 wrote a nick with dots
            nested.forEach((rest, inner) -> read(nick + "." + rest, inner));
        } else if (value instanceof Boolean active) {
            overrides.put(nick, active);
        } else if (value != null) {
            boolean active = Boolean.parseBoolean(value.toString());
            overrides.put(nick, active);
            logger.warning("Override for '" + nick + "' in " + file.getName() + " should be true or false, not '"
                    + value + "'; using " + active + ".");
        }
    }

    /**
     * Writes the overrides only if they changed since they were read or last saved, so a file that could not be read,
     * or that was edited while the server was running, is not replaced on shutdown.
     * Snapshots the map under the lock, so whichever write runs last always persists the latest state.
     */
    public synchronized void save() {
        if (!dirty.getAndSet(false)) return;
        try {
            file.save(Map.of(SECTION, new TreeMap<>(overrides)));
        } catch (IOException | RuntimeException e) {
            dirty.set(true); // retry on the next save
            logger.log(Level.SEVERE, "Failed to save overrides to " + file.getName(), e);
        }
    }
}
