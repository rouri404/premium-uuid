package com.coto.premiumuuid.cache;

import com.coto.premiumuuid.cache.UUIDCache.CacheEntry;
import com.coto.premiumuuid.mojang.MojangApiClient;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class UUIDCacheTest {

    private final Logger logger = Logger.getLogger("UUIDCacheTest");

    @Test
    void saveIfDirty_OnlyWritesAfterChanges(@TempDir File dir) {
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        File file = new File(dir, "cache.yml");

        assertFalse(cache.saveIfDirty(), "Nothing changed yet");
        assertFalse(file.exists());

        cache.put("notch", new CacheEntry(UUID.randomUUID(), true, System.currentTimeMillis()));
        assertTrue(cache.saveIfDirty());
        assertTrue(file.exists());

        assertFalse(cache.saveIfDirty(), "Second save without changes is skipped");

        assertFalse(cache.remove("missing"));
        assertFalse(cache.isDirty(), "Removing a missing key is not a change");

        assertTrue(cache.remove("notch"));
        assertTrue(cache.saveIfDirty());
    }

    @Test
    void savedEntries_ReloadIntoNewInstance(@TempDir File dir) {
        UUID uuid = UUID.randomUUID();
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        cache.put("notch", new CacheEntry(uuid, true, 123L));
        cache.saveIfDirty();

        UUIDCache reloaded = new UUIDCache(dir, "cache.yml", logger);

        assertEquals(new CacheEntry(uuid, true, 123L), reloaded.get("notch"));
        assertFalse(reloaded.isDirty());
    }

    private static CacheEntry premium(long lastChecked) {
        return new CacheEntry(UUID.fromString("22222222-2222-4333-8444-555555555555"), true, lastChecked);
    }

    private static CacheEntry offline(String nick, long lastChecked) {
        return new CacheEntry(MojangApiClient.computeOfflineUUID(nick), false, lastChecked);
    }

    /** Writes an entry the way versions up to 1.3.1 did, with the nick as part of a dotted path. */
    private static void legacyPut(YamlConfiguration yaml, String nick, CacheEntry entry) {
        String path = "cache." + nick.toLowerCase(Locale.ROOT);
        yaml.set(path + ".uuid", entry.uuid().toString());
        yaml.set(path + ".premium", entry.premium());
        yaml.set(path + ".last-checked", entry.lastChecked());
    }

    @Test
    void nicksWithDots_DoNotReplaceOtherPlayers(@TempDir File dir) {
        String[] dotted = {".premtwo", "premtwo.", "..premtwo", "premtwo.premium", "premtwo.uuid",
                "premtwo.last-checked", "premtwo.alt", "."};
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        cache.put("premtwo", premium(1L));
        for (String nick : dotted) cache.put(nick, offline(nick, 2L));
        cache.saveIfDirty();

        UUIDCache reloaded = new UUIDCache(dir, "cache.yml", logger);

        assertEquals(premium(1L), reloaded.get("premtwo"));
        for (String nick : dotted) assertEquals(offline(nick, 2L), reloaded.get(nick), nick);
        assertEquals(dotted.length + 1, reloaded.entrySet().size());
    }

    @Test
    void nicksThatAreYamlSyntax_SurviveARestart(@TempDir File dir) {
        // An offline-mode server accepts any 16 characters, and "==" even kept the plugin from enabling
        String[] hostile = {"==", "", " ", "a: b", "- a", "#a", "a\nb", "a\tb", "'", "\"", "{", "[a", "*a", "&a", "!a", "? a",
                "<<", "~", "null", "true", "123", "1_0", "%a", "@a", "a\u0000b", "a\uffffb", "\ud83d\ude00", "\ud800\udc00"};
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        cache.put("premtwo", premium(1L));
        for (String nick : hostile) cache.put(nick, offline(nick, 2L));
        assertTrue(cache.saveIfDirty());

        UUIDCache reloaded = new UUIDCache(dir, "cache.yml", logger);

        assertEquals(premium(1L), reloaded.get("premtwo"));
        for (String nick : hostile) assertEquals(offline(nick, 2L), reloaded.get(nick), nick);
    }

    @Test
    void healthyFileFromOlderVersion_KeepsLoading(@TempDir File dir) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        legacyPut(yaml, "PremTwo", premium(1L));
        for (String nick : new String[]{"steve", "Carlos", "ALEX", "xX_DarkLord_Xx", "Player_123", "456"}) {
            legacyPut(yaml, nick, offline(nick, 2L));
        }
        yaml.save(new File(dir, "cache.yml"));

        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);

        assertEquals(premium(1L), cache.get("premtwo"));
        for (String nick : new String[]{"steve", "Carlos", "ALEX", "xX_DarkLord_Xx", "Player_123", "456"}) {
            assertEquals(offline(nick, 2L), cache.get(nick.toLowerCase(Locale.ROOT)), nick);
        }
    }

    @Test
    void nicksThatOnlyLookAlike_DoNotReplaceEachOther(@TempDir File dir) {
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        cache.put("bill", premium(1L));
        cache.put("b\u0131ll", offline("B\u0131ll", 2L));
        cache.saveIfDirty();

        UUIDCache reloaded = new UUIDCache(dir, "cache.yml", logger);

        assertEquals(premium(1L), reloaded.get("bill"));
        assertEquals(offline("B\u0131ll", 2L), reloaded.get("b\u0131ll"));
    }

    @Test
    void damagedEntriesFromOlderVersion_AreNotTrusted(@TempDir File dir) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        legacyPut(yaml, "PremUser", premium(1L));
        for (String nick : new String[]{"premtwo", "notch", "dinnerbone", "jeb_"}) legacyPut(yaml, nick, premium(1L));
        legacyPut(yaml, ".PremTwo", offline(".PremTwo", 2L)); // replaces "premtwo"
        legacyPut(yaml, "Notch.", offline("Notch.", 2L)); // replaces "notch"
        legacyPut(yaml, "dinnerbone.premium", offline("dinnerbone.premium", 2L)); // turns its flag into a section
        legacyPut(yaml, "jeb_.uuid", offline("jeb_.uuid", 2L));
        yaml.save(new File(dir, "cache.yml"));

        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);

        for (String nick : new String[]{"premtwo", "notch", "dinnerbone", "jeb_"}) assertNull(cache.get(nick), nick);
        assertEquals(premium(1L), cache.get("premuser"), "Untouched entries are kept");
    }

    @Test
    void fileFromOlderVersionWithSerializedTypeKey_StillLoads(@TempDir File dir) throws IOException {
        Files.writeString(new File(dir, "cache.yml").toPath(), """
                cache:
                  ==:
                    uuid: 1d3767df-eae8-3c29-9c39-daf044c88836
                    premium: false
                    last-checked: 2
                  premtwo:
                    uuid: 22222222-2222-4333-8444-555555555555
                    premium: true
                    last-checked: 1
                """);

        assertEquals(premium(1L), new UUIDCache(dir, "cache.yml", logger).get("premtwo"));
    }

    @Test
    void unreadableFile_IsCopiedBeforeBeingReplaced(@TempDir File dir) throws IOException {
        File file = new File(dir, "cache.yml");
        String broken = "cache:\n  premtwo: [\n";
        Files.writeString(file.toPath(), broken);

        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        assertFalse(cache.saveIfDirty());
        assertEquals(broken, Files.readString(file.toPath()), "Nothing changed, so the file is left alone");

        cache.put("premtwo", premium(1L));
        cache.saveIfDirty();

        assertEquals(premium(1L), new UUIDCache(dir, "cache.yml", logger).get("premtwo"));
        assertEquals(1, copiesOf(dir, broken), "The unreadable content is kept in a copy");
    }

    private static long copiesOf(File dir, String content) throws IOException {
        long copies = 0;
        for (File other : dir.listFiles()) {
            if (Files.readString(other.toPath()).equals(content)) copies++;
        }
        return copies;
    }

    @Test
    void failedWrite_IsNotReportedAsSaved(@TempDir File dir) throws IOException {
        Files.createDirectories(dir.toPath().resolve("cache.yml/not-empty")); // a folder where the file should go
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        cache.put("premtwo", premium(1L));

        assertFalse(cache.saveIfDirty());
        assertTrue(cache.isDirty(), "Kept for the next attempt");
    }

    @Test
    void isValid_HugeTtl_DoesNotOverflow(@TempDir File dir) {
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);

        assertTrue(cache.isValid(premium(System.currentTimeMillis()), Long.MAX_VALUE));
        assertTrue(cache.isValid(premium(System.currentTimeMillis()), 200_000_000_000_000L));
        assertFalse(cache.isValid(premium(0L), 1440));
    }

    @Test
    void cacheLargerThanSnakeYamlDefaultLimit_StillLoads(@TempDir File dir) {
        UUIDCache cache = new UUIDCache(dir, "cache.yml", logger);
        for (int i = 0; i < 30_000; i++) cache.put("player_" + i, premium(i)); // over 3 MB
        cache.saveIfDirty();

        assertEquals(30_000, new UUIDCache(dir, "cache.yml", logger).entrySet().size());
    }
}
