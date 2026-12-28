package com.coto.premiumuuid.cache;

import com.coto.premiumuuid.mojang.MojangApiClient;
import com.coto.premiumuuid.storage.DataFile;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Thread-safe cache accessed concurrently by async logins and main thread commands.
 */
public final class UUIDCache {

    private static final String SECTION = "cache";

    // Files without a format come from versions up to 1.3.1, where a nick with dots could replace someone else's entry
    private static final int FORMAT = 2;
    private static final long LEGACY_CHECK_NANOS = TimeUnit.SECONDS.toNanos(5);

    private final DataFile file;
    private final Logger logger;
    private final ConcurrentHashMap<String, CacheEntry> entries = new ConcurrentHashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public UUIDCache(File dataFolder, String fileName, Logger logger) {
        this.file = new DataFile(dataFolder, fileName, SECTION, logger);
        this.logger = logger;
        load();
    }

    public record CacheEntry(UUID uuid, boolean premium, long lastChecked) {}

    public CacheEntry get(String usernameLower) {
        return entries.get(usernameLower);
    }

    public void put(String usernameLower, CacheEntry entry) {
        entries.put(usernameLower, entry);
        dirty.set(true);
    }

    public boolean remove(String usernameLower) {
        boolean removed = entries.remove(usernameLower) != null;
        if (removed) dirty.set(true);
        return removed;
    }

    public void clear() {
        if (!entries.isEmpty()) dirty.set(true);
        entries.clear();
    }

    public Set<Map.Entry<String, CacheEntry>> entrySet() {
        return entries.entrySet();
    }

    public boolean isValid(CacheEntry entry, long ttlMinutes) {
        if (ttlMinutes <= 0) return true; // 0 or negative = never expires
        return (System.currentTimeMillis() - entry.lastChecked()) < TimeUnit.MINUTES.toMillis(ttlMinutes);
    }

    public void load() {
        entries.clear();
        dirty.set(false);
        Map<?, ?> root = file.load();
        if (!(root.get(SECTION) instanceof Map<?, ?> section)) return;

        boolean legacy = !root.containsKey("format");
        long deadline = System.nanoTime() + LEGACY_CHECK_NANOS;
        int skipped = 0;
        for (var mapEntry : section.entrySet()) {
            String nick = String.valueOf(mapEntry.getKey());
            CacheEntry entry = parse(mapEntry.getValue());
            if (entry == null || (legacy && !belongsTo(nick, entry, deadline))) {
                skipped++;
            } else {
                entries.put(nick, entry);
            }
        }

        dirty.set(legacy); // rewritten in the current format on the next save
        if (skipped > 0) {
            logger.warning("Damaged entries skipped in " + file.getName() + ": " + skipped
                    + ". Those nicks are looked up again when they join.");
        }
        logger.info("Loaded " + entries.size() + " cached UUID entries from " + file.getName());
    }

    private static CacheEntry parse(Object value) {
        if (!(value instanceof Map<?, ?> entry) || !(entry.get("premium") instanceof Boolean premium)) return null;
        try {
            UUID uuid = UUID.fromString(String.valueOf(entry.get("uuid")));
            return new CacheEntry(uuid, premium, entry.get("last-checked") instanceof Number checked ? checked.longValue() : 0L);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Tells an entry of the nick itself from one left in its place by a nick like ".Notch" or "Notch.". Those are
     * never premium, and carry the offline UUID of their own name. That UUID depends on the letter case, which the
     * file does not keep, so every case is tried until the deadline.
     */
    private static boolean belongsTo(String nickLower, CacheEntry entry, long deadline) {
        if (entry.premium() || entry.uuid().version() != 3) return true;

        char[] nick = nickLower.toCharArray();
        int[] letters = new int[nick.length];
        int count = 0;
        for (int i = 0; i < nick.length; i++) {
            if (Character.toUpperCase(nick[i]) != nick[i]) letters[count++] = i;
        }
        if (count > 16) return false; // longer than any nick

        for (int upper = 0; upper < 1 << count && System.nanoTime() < deadline; upper++) {
            for (int i = 0; i < count; i++) {
                char lower = nickLower.charAt(letters[i]);
                nick[letters[i]] = (upper >> i & 1) == 1 ? Character.toUpperCase(lower) : lower;
            }
            if (entry.uuid().equals(MojangApiClient.computeOfflineUUID(new String(nick)))) return true;
        }
        return false;
    }

    public boolean isDirty() {
        return dirty.get();
    }

    /**
     * Writes the cache to disk only if it changed since the last save.
     * @return true if the file was written
     */
    public synchronized boolean saveIfDirty() {
        // Cleared before the snapshot so concurrent changes made during the write mark it dirty again
        if (!dirty.getAndSet(false)) return false;

        Map<String, Object> section = new LinkedHashMap<>();
        for (var mapEntry : entries.entrySet()) {
            CacheEntry ce = mapEntry.getValue();
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("uuid", ce.uuid().toString());
            values.put("premium", ce.premium());
            values.put("last-checked", ce.lastChecked());
            section.put(mapEntry.getKey(), values);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put(SECTION, section);

        try {
            file.save(root);
            return true;
        } catch (IOException | RuntimeException e) {
            dirty.set(true); // retry on the next save
            logger.log(Level.SEVERE, "Failed to save UUID cache to " + file.getName(), e);
            return false;
        }
    }
}
