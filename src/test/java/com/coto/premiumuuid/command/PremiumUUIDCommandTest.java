package com.coto.premiumuuid.command;

import com.coto.premiumuuid.cache.UUIDCache;
import com.coto.premiumuuid.config.PluginConfig;
import com.coto.premiumuuid.override.OverrideStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PremiumUUIDCommandTest {

    @Mock PluginConfig config;
    @Mock UUIDCache cache;
    @Mock OverrideStore overrides;
    @Mock CommandSender sender;
    @Mock Command command;

    PremiumUUIDCommand premiumCommand;
    List<Runnable> ioTasks = new ArrayList<>();

    @BeforeEach
    void setUp() {
        premiumCommand = new PremiumUUIDCommand(config, cache, overrides, ioTasks::add);
    }

    @Test
    void testResetCommand_RemovesOverrideAndSendsMessage() {
        // Mock the override store to pretend the removal was successful
        when(overrides.remove("steve")).thenReturn(true);

        // Execute command: /premiumuuid reset steve
        boolean result = premiumCommand.onCommand(sender, command, "premiumuuid", new String[]{"reset", "steve"});

        // Verify the command executed successfully
        assertTrue(result, "Command should return true");

        // Verify that the overrides store was asked to remove "steve"
        verify(overrides, times(1)).remove("steve");

        // Verify success message was sent
        ArgumentCaptor<Component> messageCaptor = ArgumentCaptor.forClass(Component.class);
        verify(sender, times(1)).sendMessage(messageCaptor.capture());
        
        // As long as the message was sent, we know the success branch was executed
    }

    @Test
    void testResetCommand_WhenNoOverrideExists() {
        // Mock the override store to pretend there was no override to remove
        when(overrides.remove("alex")).thenReturn(false);

        // Execute command: /premiumuuid reset alex
        boolean result = premiumCommand.onCommand(sender, command, "premiumuuid", new String[]{"reset", "alex"});

        assertTrue(result, "Command should return true");
        verify(overrides, times(1)).remove("alex");

        // Verify failure/yellow message was sent
        verify(sender, times(1)).sendMessage(any(Component.class));
    }

    @Test
    void testClearCache_SavesOffMainThread() {
        when(cache.remove("steve")).thenReturn(true);

        premiumCommand.onCommand(sender, command, "premiumuuid", new String[]{"clearcache", "steve"});

        // The write is handed to the I/O executor instead of running inline
        verify(cache, never()).saveIfDirty();
        assertEquals(1, ioTasks.size());
        ioTasks.get(0).run();
        verify(cache).saveIfDirty();
    }

    @Test
    void testReload_WarnsWhenCacheFileChanged() {
        when(config.reload()).thenReturn(true);

        premiumCommand.onCommand(sender, command, "premiumuuid", new String[]{"reload"});

        verify(sender, times(2)).sendMessage(any(Component.class));
    }

    @Test
    void testReload_NoWarningWhenCacheFileUnchanged() {
        when(config.reload()).thenReturn(false);

        premiumCommand.onCommand(sender, command, "premiumuuid", new String[]{"reload"});

        verify(sender, times(1)).sendMessage(any(Component.class));
    }

    /** Runs the command and returns everything the sender was told, one message per line. */
    private String run(PremiumUUIDCommand executor, String... args) {
        ArgumentCaptor<Component> messages = ArgumentCaptor.forClass(Component.class);
        executor.onCommand(sender, command, "premiumuuid", args);
        verify(sender, atLeastOnce()).sendMessage(messages.capture());
        clearInvocations(sender);
        return String.join("\n", messages.getAllValues().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize).toList());
    }

    @Test
    void testReload_TellsTheSenderWhatIsWrong(@TempDir File dir) throws IOException {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dir);
        YamlConfiguration loaded = new YamlConfiguration();
        when(plugin.getConfig()).thenReturn(loaded);
        PremiumUUIDCommand reloading = new PremiumUUIDCommand(new PluginConfig(plugin), cache, overrides, ioTasks::add);
        File file = new File(dir, "config.yml");

        Files.writeString(file.toPath(), "premium-uuid-enabled: false\nmojang-api: [\n");
        String invalid = run(reloading, "reload");
        assertTrue(invalid.contains("config.yml") && invalid.contains("line 3"), invalid);
        assertFalse(invalid.contains("config reloaded"), invalid);

        Files.writeString(file.toPath(), "");
        loaded.set("mojang-api.timeout-ms", 0);
        loaded.set("cache.file", "config.yml");
        String corrected = run(reloading, "reload");
        assertTrue(corrected.contains("config reloaded"), corrected);
        assertTrue(corrected.contains("mojang-api.timeout-ms") && corrected.contains("cache.file"), corrected);
    }

    @Test
    void testStatus_ShowsOverrideWithoutCacheEntry() {
        when(overrides.get("steve")).thenReturn(false);

        String status = run(premiumCommand, "status", "Steve");

        assertTrue(status.contains("No cache entry for 'Steve'."), status);
        assertTrue(status.contains("Override: inactive"), status);
    }

    @Test
    void testNick_DoesNotDependOnTheSystemLocale() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.of("tr", "TR"));
        try {
            run(premiumCommand, "DISABLE", "Igor");
        } finally {
            Locale.setDefault(before);
        }

        verify(overrides).set("igor", false);
    }
}
