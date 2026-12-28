package com.coto.premiumuuid.override;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class OverrideStoreTest {

    private OverrideStore store;

    @BeforeEach
    void setUp(@TempDir File tempDir) {
        // Use a mock logger for the test
        Logger logger = Logger.getLogger("TestLogger");
        store = new OverrideStore(tempDir, logger);
    }

    @Test
    void testSetAndGet() {
        assertNull(store.get("steve"));

        store.set("steve", true);
        assertEquals(true, store.get("steve"));

        store.set("alex", false);
        assertEquals(false, store.get("alex"));
    }

    @Test
    void testResetWorksAndRemovesOverride() {
        // 1. Initial state
        assertNull(store.get("notch"), "Initial state should be unset (null)");

        // 2. Set an override
        store.set("notch", true);
        assertEquals(true, store.get("notch"), "Override should be active (true)");

        // 3. Reset the override
        boolean removed = store.remove("notch");
        
        // 4. Verification
        assertTrue(removed, "remove() should return true when an item was actually removed");
        assertNull(store.get("notch"), "After reset, the override should be unset (null) again");
        
        // 5. Try removing again to verify it handles non-existent elements correctly
        boolean removedAgain = store.remove("notch");
        assertFalse(removedAgain, "remove() should return false when the item does not exist");
    }

    private static OverrideStore open(File dir) {
        return new OverrideStore(dir, Logger.getLogger("TestLogger"));
    }

    private static File write(File dir, String content) throws IOException {
        File file = new File(dir, "overrides.yml");
        Files.writeString(file.toPath(), content);
        return file;
    }

    @Test
    void nicksWithDots_DoNotChangeOtherPlayers(@TempDir File dir) {
        OverrideStore store = open(dir);
        store.set("premtwo.alt", true);
        store.set(".notch", false);

        OverrideStore reloaded = open(dir);

        assertNull(reloaded.get("premtwo"), "Only 'premtwo.alt' was changed");
        assertNull(reloaded.get("notch"), "Only '.notch' was changed");
        assertEquals(true, reloaded.get("premtwo.alt"));
        assertEquals(false, reloaded.get(".notch"));
    }

    @Test
    void nickThatIsYamlSyntax_DoesNotBlockTheOthers(@TempDir File dir) {
        OverrideStore store = open(dir);
        store.set("premuser", false);
        for (String nick : new String[]{"x.", ".", "==", "a: b", "123", "true"}) store.set(nick, true);
        store.set("premtwo", false);

        OverrideStore reloaded = open(dir);

        assertEquals(false, reloaded.get("premuser"));
        assertEquals(false, reloaded.get("premtwo"));
        for (String nick : new String[]{"x.", ".", "==", "a: b", "123", "true"}) assertEquals(true, reloaded.get(nick), nick);
    }

    @Test
    void fileFromOlderVersion_KeepsLoading(@TempDir File dir) throws IOException {
        // "enable premtwo.alt" used to be written as a section, which was then read as "premtwo: false"
        write(dir, """
                overrides:
                  premuser: false
                  notch: true
                  '456': true
                  premtwo:
                    alt: true
                    b:
                      c: false
                """);

        OverrideStore store = open(dir);

        assertEquals(false, store.get("premuser"));
        assertEquals(true, store.get("notch"));
        assertEquals(true, store.get("456"));
        assertNull(store.get("premtwo"));
        assertEquals(true, store.get("premtwo.alt"));
        assertEquals(false, store.get("premtwo.b.c"));
    }

    @Test
    void valueThatIsNotABoolean_IsReadAsWritten(@TempDir File dir) throws IOException {
        write(dir, "overrides:\n  a: 'true'\n  b: 'false'\n  c: maybe\n  d:\n");

        OverrideStore store = open(dir);

        assertEquals(true, store.get("a"));
        assertEquals(false, store.get("b"));
        assertEquals(false, store.get("c"), "Same as in older versions");
        assertNull(store.get("d"));
    }

    @Test
    void unreadableFile_IsNotErasedOnShutdown(@TempDir File dir) throws IOException {
        String broken = "overrides:\n  premtwo: false\n bad: [\n";
        File file = write(dir, broken);

        open(dir).save(); // what onDisable does

        assertEquals(broken, Files.readString(file.toPath()));
    }

    @Test
    void unreadableFile_IsCopiedBeforeBeingReplaced(@TempDir File dir) throws IOException {
        String broken = "overrides:\n  premtwo: false\n bad: [\n";
        write(dir, broken);

        open(dir).set("notch", true);

        assertEquals(true, open(dir).get("notch"));
        long copies = 0;
        for (File other : dir.listFiles()) {
            if (Files.readString(other.toPath()).equals(broken)) copies++;
        }
        assertEquals(1, copies, "The admin's content is kept in a copy");
    }

    @Test
    void unchangedStore_KeepsManualEditsOnShutdown(@TempDir File dir) throws IOException {
        write(dir, "overrides:\n  premtwo: false\n");
        OverrideStore store = open(dir);
        String edited = "# edited while the server was running\noverrides:\n  premtwo: true\n";
        File file = write(dir, edited);

        store.save();

        assertEquals(edited, Files.readString(file.toPath()));
    }

    @Test
    void nickSavedUnderTurkishLocale_IsStillFound(@TempDir File dir) throws IOException {
        // Older versions lowercased with the system locale: "Igor" became "\u0131gor" on a Turkish system
        write(dir, "overrides:\n  \u0131gor: false\n");

        assertEquals(false, open(dir).get("Igor".toLowerCase(Locale.ROOT)));
    }

    @Test
    void nickSavedUnderTurkishLocale_DoesNotReplaceTheExactOne(@TempDir File dir) throws IOException {
        for (String entries : new String[] {"  igor: false\n  \u0131gor: true\n", "  \u0131gor: true\n  igor: false\n"}) {
            write(dir, "overrides:\n" + entries);
            OverrideStore store = open(dir);
            assertEquals(false, store.get("igor"));

            assertTrue(store.remove("igor"));
            assertNull(open(dir).get("igor"), "A reset must not come back with the other spelling");
        }
    }
}
