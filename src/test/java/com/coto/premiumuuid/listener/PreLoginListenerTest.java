package com.coto.premiumuuid.listener;

import com.coto.premiumuuid.cache.UUIDCache;
import com.coto.premiumuuid.cache.UUIDCache.CacheEntry;
import com.coto.premiumuuid.config.PluginConfig;
import com.coto.premiumuuid.mojang.MojangApiClient;
import com.coto.premiumuuid.override.OverrideStore;
import com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent;
import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.ban.BanListType;
import net.kyori.adventure.text.Component;
import org.bukkit.BanEntry;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.ban.IpBanList;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.CommandMinecart;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.server.RemoteServerCommandEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PreLoginListenerTest {

    @Mock PluginConfig config;
    @Mock UUIDCache cache;
    @Mock MojangApiClient mojangApi;
    @Mock OverrideStore overrides;
    @Mock Logger logger;
    
    @Mock PlayerLoginEvent event;
    @Mock Player player;
    @Mock ProfileBanList banList;
    @Mock PlayerProfile playerProfile;
    @Mock OfflinePlayer offlinePlayer;

    MockedStatic<Bukkit> bukkitMock;
    PreLoginListener listener;
    
    UUID currentUuid = UUID.randomUUID();
    String playerName = "Notch";

    @Mock org.bukkit.plugin.Plugin plugin;

    @BeforeEach
    void setUp() {
        listener = new PreLoginListener(config, cache, mojangApi, overrides, logger, plugin);
        bukkitMock = mockStatic(Bukkit.class);

        // Setup base event & player mocks
        lenient().when(event.getPlayer()).thenReturn(player);
        lenient().when(player.getName()).thenReturn(playerName);
        lenient().when(player.getUniqueId()).thenReturn(currentUuid);

        // Setup Bukkit mocks
        lenient().when(Bukkit.getBanList(io.papermc.paper.ban.BanListType.PROFILE)).thenReturn(banList);
        lenient().when(Bukkit.createProfile(any(UUID.class), any())).thenReturn(playerProfile);
        lenient().when(Bukkit.createProfile(null, playerName)).thenReturn(playerProfile);
        lenient().when(Bukkit.getOfflinePlayer(any(UUID.class))).thenReturn(offlinePlayer);
    }

    @AfterEach
    void tearDown() {
        bukkitMock.close();
    }

    @Test
    void testBan_CurrentUuidBanned_KeepsBan() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_BANNED);
        
        // Simulate that any checked profile is banned
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);

        listener.onPlayerLogin(event);

        // Should not allow login
        verify(event, never()).allow();
    }

    @Test
    void testBan_NoProfileBanFound_KeepsForeignBan() {
        // e.g. an IP ban or a ban from another plugin: not in the profile ban list
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_BANNED);
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(false);

        listener.onPlayerLogin(event);

        verify(event, never()).allow();
        verify(event, never()).disallow(any(), anyString());
    }

    @Test
    void testWhitelist_NameWhitelisted_AllowsLogin() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_WHITELIST);
        lenient().when(Bukkit.hasWhitelist()).thenReturn(true);
        
        // The whitelisted OfflinePlayer mocks the same name
        when(offlinePlayer.getName()).thenReturn(playerName);
        when(Bukkit.getWhitelistedPlayers()).thenReturn(Collections.singleton(offlinePlayer));

        listener.onPlayerLogin(event);

        verify(event, times(1)).allow();
    }
    
    @Test
    void testWhitelist_NotWhitelisted_KeepsKick() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_WHITELIST);
        lenient().when(Bukkit.hasWhitelist()).thenReturn(true);
        
        // Nobody is whitelisted
        when(Bukkit.getWhitelistedPlayers()).thenReturn(Collections.emptySet());
        lenient().when(offlinePlayer.isWhitelisted()).thenReturn(false);

        listener.onPlayerLogin(event);

        // Keeps the whitelist kick (implemented via disallow)
        verify(event, never()).allow();
    }

    @Test
    void testWhitelist_AllowedByVanilla_NotOverridden() {
        // e.g. an op who is not in whitelist.json: vanilla already let them through
        lenient().when(event.getResult()).thenReturn(PlayerLoginEvent.Result.ALLOWED);
        lenient().when(Bukkit.hasWhitelist()).thenReturn(true);
        lenient().when(Bukkit.getWhitelistedPlayers()).thenReturn(Collections.emptySet());

        listener.onPlayerLogin(event);

        verify(event, never()).disallow(any(), anyString());
    }

    @Test
    void testWhitelist_OtherKickReason_NotOverridden() {
        lenient().when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_FULL);
        lenient().when(Bukkit.hasWhitelist()).thenReturn(true);
        lenient().when(Bukkit.getWhitelistedPlayers()).thenReturn(Collections.emptySet());

        listener.onPlayerLogin(event);

        verify(event, never()).disallow(any(), anyString());
        verify(event, never()).allow();
    }

    @Test
    void testWhitelist_AlternateIdentityIsOp_AllowsLogin() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_WHITELIST);
        when(offlinePlayer.isOp()).thenReturn(true);

        listener.onPlayerLogin(event);

        verify(event, times(1)).allow();
    }

    @Test
    void testBan_BypassIntercepted_BlocksLogin() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.ALLOWED);

        // Player is not banned by current UUID, but IS banned by offline UUID
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);
        
        // Mock getEntries
        org.bukkit.BanEntry<?> banEntry = mock(org.bukkit.BanEntry.class);
        lenient().when(banEntry.getTarget()).thenReturn("Notch");
        lenient().when(banEntry.getReason()).thenReturn("Bypassing is bad");
        
        java.util.Set<org.bukkit.BanEntry<?>> entries = new java.util.HashSet<>();
        entries.add(banEntry);
        
        @SuppressWarnings({"unchecked", "rawtypes"})
        java.util.Set rawEntries = entries;
        lenient().when(banList.getEntries()).thenReturn(rawEntries);

        listener.onPlayerLogin(event);

        verify(event, times(1)).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), org.mockito.ArgumentMatchers.contains("Bypassing is bad"));
    }

    private org.mockito.ArgumentCaptor<Runnable> runPlayerCommand(String message, boolean hasPardonPermission) {
        org.bukkit.event.player.PlayerCommandPreprocessEvent cmdEvent = mock(org.bukkit.event.player.PlayerCommandPreprocessEvent.class);
        when(cmdEvent.getMessage()).thenReturn(message);
        lenient().when(cmdEvent.getPlayer()).thenReturn(player);
        lenient().when(player.hasPermission("minecraft.command.pardon")).thenReturn(hasPardonPermission);

        org.bukkit.scheduler.BukkitScheduler scheduler = mock(org.bukkit.scheduler.BukkitScheduler.class);
        lenient().when(Bukkit.getScheduler()).thenReturn(scheduler);

        org.mockito.ArgumentCaptor<Runnable> runnableCaptor = org.mockito.ArgumentCaptor.forClass(Runnable.class);
        listener.onPlayerCommand(cmdEvent);
        verify(scheduler).runTask(eq(plugin), runnableCaptor.capture());
        return runnableCaptor;
    }

    @Test
    void testPardon_Intercepted() {
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);

        runPlayerCommand("/pardon Notch", true).getValue().run();

        verify(banList, atLeastOnce()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testPardon_NamespacedLabel_Intercepted() {
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);

        runPlayerCommand("/minecraft:pardon Notch", true).getValue().run();

        verify(banList, atLeastOnce()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testPardon_WithoutPermission_DoesNotPardon() {
        // Command fails for lack of permission, so every ban is still there afterwards
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);

        runPlayerCommand("/pardon Notch", false).getValue().run();

        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testUnban_OtherPluginLiftedBan_PardonsRemainingIdentities() {
        // Before the command every identity is banned; afterwards one of them was lifted by the command
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true, true, true, false);

        runPlayerCommand("/unban Notch", false).getValue().run();

        verify(banList, atLeastOnce()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testPardon_NotBanned_DoesNothing() {
        org.bukkit.event.player.PlayerCommandPreprocessEvent cmdEvent = mock(org.bukkit.event.player.PlayerCommandPreprocessEvent.class);
        when(cmdEvent.getMessage()).thenReturn("/pardon Notch");
        lenient().when(cmdEvent.getPlayer()).thenReturn(player);
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(false);

        listener.onPlayerCommand(cmdEvent);

        bukkitMock.verify(Bukkit::getScheduler, never());
        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testBan_CorruptedEntry_CatchesException() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.ALLOWED);
        when(banList.isBanned(any(PlayerProfile.class))).thenReturn(true);

        org.bukkit.BanEntry<?> banEntry = mock(org.bukkit.BanEntry.class);
        lenient().when(banEntry.getBanTarget()).thenThrow(new IllegalArgumentException("Name cannot be longer than 16 characters"));
        lenient().when(banEntry.getTarget()).thenReturn(currentUuid.toString());
        lenient().when(banEntry.getReason()).thenReturn("Corrupted profile ban");
        
        java.util.Set<org.bukkit.BanEntry<?>> entries = new java.util.HashSet<>();
        entries.add(banEntry);
        
        @SuppressWarnings({"unchecked", "rawtypes"})
        java.util.Set rawEntries = entries;
        lenient().when(banList.getEntries()).thenReturn(rawEntries);

        listener.onPlayerLogin(event);

        verify(event, times(1)).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), org.mockito.ArgumentMatchers.contains("Corrupted profile ban"));
    }

    // ─── Helpers ───

    /** Calls the listener the way Bukkit does: only handlers registered in the event's own list, by priority. */
    private void fire(Event fired) {
        Arrays.stream(PreLoginListener.class.getMethods())
                .filter(m -> m.isAnnotationPresent(EventHandler.class))
                .filter(m -> handlerListOwner(m.getParameterTypes()[0]) == handlerListOwner(fired.getClass()))
                .sorted(Comparator.comparing(m -> m.getAnnotation(EventHandler.class).priority()))
                .forEach(m -> {
                    try {
                        m.invoke(listener, fired);
                    } catch (ReflectiveOperationException e) {
                        throw new AssertionError(m.getName(), e);
                    }
                });
    }

    private static Class<?> handlerListOwner(Class<?> type) {
        while (true) {
            try {
                type.getDeclaredMethod("getHandlerList");
                return type;
            } catch (NoSuchMethodException e) {
                type = type.getSuperclass();
            }
        }
    }

    /** Fires a command and returns what it scheduled for the next tick, or a no-op if nothing was. */
    private Runnable fireCommand(Event command) {
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        bukkitMock.when(Bukkit::getScheduler).thenReturn(scheduler);
        ArgumentCaptor<Runnable> nextTick = ArgumentCaptor.forClass(Runnable.class);
        fire(command);
        verify(scheduler, atLeast(0)).runTask(eq(plugin), nextTick.capture());
        return () -> nextTick.getAllValues().forEach(Runnable::run);
    }

    private static PlayerProfile profile(String name, UUID uuid) {
        PlayerProfile profile = mock(PlayerProfile.class);
        lenient().when(profile.getName()).thenReturn(name);
        lenient().when(profile.getId()).thenReturn(uuid);
        lenient().when(profile.getUniqueId()).thenReturn(uuid);
        return profile;
    }

    /** A ban as the server stores it: by UUID, with the name it was issued for. */
    private BanEntry<PlayerProfile> ban(String name, UUID uuid, String reason, Date expiration) {
        PlayerProfile target = profile(name, uuid);
        @SuppressWarnings("unchecked")
        BanEntry<PlayerProfile> entry = mock(BanEntry.class);
        lenient().when(entry.getTarget()).thenReturn(name);
        lenient().when(entry.getBanTarget()).thenReturn(target);
        lenient().when(entry.getReason()).thenReturn(reason);
        lenient().when(entry.getExpiration()).thenReturn(expiration);
        return entry;
    }

    /** Makes the ban list hold exactly these bans; profiles created for their UUIDs are banned, others are not. */
    @SafeVarargs
    private void banned(BanEntry<PlayerProfile>... bans) {
        lenient().when(Bukkit.createProfile(any(UUID.class), any())).thenAnswer(call ->
                profile(call.getArgument(1), call.getArgument(0)));
        lenient().when(banList.isBanned(any(PlayerProfile.class))).thenAnswer(call ->
                find(call.getArgument(0), bans) != null);
        lenient().when(banList.getBanEntry(any(PlayerProfile.class))).thenAnswer(call ->
                find(call.getArgument(0), bans));
        @SuppressWarnings({"unchecked", "rawtypes"})
        Set<BanEntry<? super PlayerProfile>> entries = (Set) new LinkedHashSet<>(List.of(bans));
        lenient().when(banList.getEntries()).thenReturn(entries);
    }

    /** Like the real list, looks up by UUID only. */
    private static BanEntry<PlayerProfile> find(PlayerProfile target, BanEntry<PlayerProfile>[] bans) {
        for (BanEntry<PlayerProfile> ban : bans) {
            if (target.getUniqueId() != null && target.getUniqueId().equals(ban.getBanTarget().getUniqueId())) return ban;
        }
        return null;
    }

    private void assertPardoned(UUID uuid) {
        verify(banList, atLeastOnce()).pardon((PlayerProfile) argThat(p ->
                p instanceof PlayerProfile target && uuid.equals(target.getUniqueId())));
    }

    private static final UUID PREMIUM = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
    private static final UUID OTHER_ACCOUNT = UUID.fromString("22222222-2222-4333-8444-555555555555");

    private static UUID offline(String name) {
        return MojangApiClient.computeOfflineUUID(name);
    }

    private void loginAs(String name, UUID uuid) {
        lenient().when(player.getName()).thenReturn(name);
        lenient().when(player.getUniqueId()).thenReturn(uuid);
        lenient().when(event.getResult()).thenReturn(PlayerLoginEvent.Result.ALLOWED);
    }

    private void cachedAsPremium(String nickLower, UUID uuid) {
        lenient().when(cache.get(nickLower)).thenReturn(new CacheEntry(uuid, true, System.currentTimeMillis()));
    }

    private void onlinePlayers(Player... players) {
        bukkitMock.when(Bukkit::getOnlinePlayers).thenAnswer(call -> List.of(players));
    }

    private static Date inMinutes(int minutes) {
        return new Date(System.currentTimeMillis() + minutes * 60_000L);
    }

    // ─── Whitelist: an IP ban or a full server is hidden behind the whitelist kick ───

    private void kickedByWhitelistButKnownByAnotherIdentity() {
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_WHITELIST);
        lenient().when(offlinePlayer.isWhitelisted()).thenReturn(true);
        lenient().when(Bukkit.getMaxPlayers()).thenReturn(20);
        lenient().when(event.getAddress()).thenReturn(InetAddress.getLoopbackAddress());
    }

    private IpBanList ipBans(boolean banned) {
        IpBanList ipBans = mock(IpBanList.class);
        lenient().when(ipBans.isBanned(InetAddress.getLoopbackAddress())).thenReturn(banned);
        lenient().when(Bukkit.getBanList(BanListType.IP)).thenReturn(ipBans);
        return ipBans;
    }

    @Test
    void testWhitelist_IpBanned_KeepsKick() {
        kickedByWhitelistButKnownByAnotherIdentity();
        ipBans(true);

        listener.onPlayerLogin(event);

        verify(event, never()).allow();
    }

    @Test
    void testWhitelist_ServerFull_KeepsKick() {
        kickedByWhitelistButKnownByAnotherIdentity();
        ipBans(false);
        when(Bukkit.getMaxPlayers()).thenReturn(1);
        onlinePlayers(mock(Player.class));

        listener.onPlayerLogin(event);

        verify(event, never()).allow();
    }

    @Test
    void testWhitelist_NoOtherReasonToRefuse_AllowsLogin() {
        kickedByWhitelistButKnownByAnotherIdentity();
        ipBans(false);

        listener.onPlayerLogin(event);

        verify(event).allow();
    }

    @Test
    void testWhitelist_AnsweredInsideVanillaCheck_SoTheRemainingChecksStillRun() {
        PlayerProfile joining = profile("Notch", PREMIUM);
        ProfileWhitelistVerifyEvent stranger = new ProfileWhitelistVerifyEvent(joining, true, false, false, Component.empty());
        fire(stranger);
        assertFalse(stranger.isWhitelisted());

        OfflinePlayer offlineIdentity = mock(OfflinePlayer.class);
        when(offlineIdentity.isWhitelisted()).thenReturn(true);
        when(Bukkit.getOfflinePlayer(offline("Notch"))).thenReturn(offlineIdentity);
        ProfileWhitelistVerifyEvent known = new ProfileWhitelistVerifyEvent(joining, true, false, false, Component.empty());
        fire(known);
        assertTrue(known.isWhitelisted());
    }

    // ─── Bans follow the nick, not its letter case ───

    @Test
    void testBan_SameNickInAnotherCase_BlocksLogin() {
        loginAs("CARLOS", offline("CARLOS"));
        banned(ban("Carlos", offline("Carlos"), "griefing", null));

        listener.onPlayerLogin(event);

        verify(event).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), contains("griefing"));
    }

    @Test
    void testBan_OfflineBanInAnotherCase_BlocksPremiumLogin() {
        loginAs("NOTCH", PREMIUM);
        cachedAsPremium("notch", PREMIUM);
        banned(ban("Notch", offline("Notch"), "griefing", null));

        listener.onPlayerLogin(event);

        verify(event).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), contains("griefing"));
    }

    @Test
    void testBan_PremiumBanAfterCacheIsCleared_StillBlocksTheOfflineNick() {
        loginAs("Notch", offline("Notch"));
        banned(ban("Notch", PREMIUM, "griefing", null));

        listener.onPlayerLogin(event);

        verify(event).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), contains("griefing"));
    }

    @Test
    void testBan_ExpiredInAnotherCase_DoesNotBlock() {
        loginAs("CARLOS", offline("CARLOS"));
        banned(ban("Carlos", offline("Carlos"), "griefing", inMinutes(-1)));

        listener.onPlayerLogin(event);

        verify(event, never()).disallow(any(), anyString());
    }

    @Test
    void testBan_WithoutName_DoesNotBlockOthers() {
        loginAs("CARLOS", offline("CARLOS"));
        banned(ban(null, OTHER_ACCOUNT, "a", null), ban("", offline("x"), "b", null), ban(" ", offline("y"), "c", null),
                ban("Carla", offline("Carla"), "d", null));

        listener.onPlayerLogin(event);

        verify(event, never()).disallow(any(), anyString());
    }

    /**
     * The server keeps a ban without UUID under the nil UUID, which every profile created without one also has.
     * Asked about any of those profiles it answers with that ban, under the name that was asked for.
     */
    private void bannedWithoutUuid(String name) {
        banned(ban(name, new UUID(0, 0), "griefing", null));
        lenient().when(Bukkit.createProfile(isNull(), anyString())).thenAnswer(call -> {
            BanEntry<PlayerProfile> answer = ban(call.getArgument(1), null, "griefing", null);
            PlayerProfile withoutUuid = answer.getBanTarget();
            lenient().when(banList.isBanned(withoutUuid)).thenReturn(true);
            lenient().doReturn(answer).when(banList).getBanEntry(withoutUuid);
            return withoutUuid;
        });
    }

    @Test
    void testBan_StoredWithoutUuid_OnlyBlocksItsOwnName() {
        bannedWithoutUuid("Carlos");

        loginAs("Notch", offline("Notch"));
        listener.onPlayerLogin(event);
        verify(event, never()).disallow(any(), anyString());

        loginAs("carlos", offline("carlos"));
        listener.onPlayerLogin(event);
        verify(event).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), contains("griefing"));
    }

    @Test
    void testPardon_BanStoredWithoutUuid_IsOnlyLiftedForItsOwnName() {
        bannedWithoutUuid("Carlos");

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon Notch")).run();
        verify(banList, never()).pardon(any(PlayerProfile.class));

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon CARLOS")).run();
        assertPardoned(new UUID(0, 0));
    }

    @Test
    void testBan_FormerOwnerOfTheName_DoesNotBlockTheNewOne() {
        loginAs("Notch", PREMIUM);
        cachedAsPremium("notch", PREMIUM);
        banned(ban("Notch", OTHER_ACCOUNT, "another Mojang account that was called Notch", null),
                ban("Notch", new UUID(0, 42), "a Bedrock player", null));

        listener.onPlayerLogin(event);

        verify(event, never()).disallow(any(), anyString());
    }

    @Test
    void testBan_ByAnotherIdentity_ShowsWhenItEnds() {
        loginAs("Notch", PREMIUM);
        banned(ban("Notch", offline("Notch"), "griefing", inMinutes(60)));

        listener.onPlayerLogin(event);

        verify(event).disallow(eq(PlayerLoginEvent.Result.KICK_BANNED), contains("Your ban will be removed on "));
    }

    // ─── Pardon ───

    private static <T extends CommandSender> T sender(Class<T> type) {
        T sender = mock(type);
        lenient().when(sender.hasPermission(anyString())).thenReturn(true);
        return sender;
    }

    @Test
    void testPardon_FromRcon_PardonsEveryIdentity() {
        cachedAsPremium("notch", PREMIUM);
        banned(ban("Notch", offline("Notch"), "a", null), ban("Notch", PREMIUM, "b", null));

        fireCommand(new RemoteServerCommandEvent(sender(RemoteConsoleCommandSender.class), "pardon Notch")).run();

        assertPardoned(offline("Notch"));
        assertPardoned(PREMIUM);
    }

    @Test
    void testPardon_CoversTheSameBansThatBlockTheNick() {
        banned(ban("Carlos", offline("Carlos"), "a", null), ban("Notch", PREMIUM, "b", null));

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon CARLOS")).run();
        assertPardoned(offline("Carlos"));
        verify(banList, never()).pardon((PlayerProfile) argThat(p -> p instanceof PlayerProfile t && PREMIUM.equals(t.getUniqueId())));

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon notch")).run();
        assertPardoned(PREMIUM);
    }

    @Test
    void testPardon_BanStoredWithoutNick_IsFoundByTheLowercaseUuid() {
        banned(ban(null, offline("carlos"), "a", null)); // e.g. issued by another plugin

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon Carlos")).run();

        assertPardoned(offline("carlos"));
    }

    @Test
    void testPardon_InsideExecute_FollowsTheBanThatWasLifted() {
        BanEntry<PlayerProfile> byOfflineUuid = ban("Notch", offline("Notch"), "a", null);
        BanEntry<PlayerProfile> byPremiumUuid = ban("Notch", PREMIUM, "b", null);
        BanEntry<PlayerProfile> someoneElse = ban("Carlos", offline("Carlos"), "c", null);
        banned(byOfflineUuid, byPremiumUuid, someoneElse);

        Runnable nextTick = fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class),
                "execute as @a at @s run minecraft:pardon Notch"));
        banned(byPremiumUuid, someoneElse); // vanilla resolved the nick to the offline UUID
        nextTick.run();

        assertPardoned(PREMIUM);
        verify(banList, never()).pardon((PlayerProfile) argThat(p ->
                p instanceof PlayerProfile t && offline("Carlos").equals(t.getUniqueId())));
    }

    @Test
    void testPardon_InsideExecuteWhoseConditionFailed_DoesNothing() {
        cachedAsPremium("notch", PREMIUM);
        banned(ban("Notch", offline("Notch"), "a", null), ban("Notch", PREMIUM, "b", null));

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class),
                "execute if entity @e[type=pig] run pardon Notch")).run();

        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testPardon_FromCommandBlock_OnlyFollowsWhatVanillaAccepted() {
        // Bukkit reports every permission for command blocks, even where the server refuses them /pardon
        for (CommandSender block : List.of(sender(BlockCommandSender.class), sender(CommandMinecart.class))) {
            banned(ban("Notch", offline("Notch"), "a", null));

            fireCommand(new ServerCommandEvent(block, "pardon Notch")).run();

            verify(banList, never()).pardon(any(PlayerProfile.class));
        }
    }

    @Test
    void testPardon_InsideExecute_FromPlayerWhoCannotUseIt_IsIgnored() {
        BanEntry<PlayerProfile> stillBanned = ban("Notch", PREMIUM, "b", null);
        banned(ban("Notch", offline("Notch"), "a", null), stillBanned);

        Runnable nextTick = fireCommand(new PlayerCommandPreprocessEvent(player, "/execute run pardon Notch", Set.of()));
        banned(stillBanned); // lifted by someone else in the same tick
        nextTick.run();

        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testUnban_BanThatExpiresDuringTheCommand_IsNotAPardon() throws InterruptedException {
        BanEntry<PlayerProfile> permanent = ban("Notch", PREMIUM, "b", null);
        cachedAsPremium("notch", PREMIUM);
        for (Event command : List.of(new PlayerCommandPreprocessEvent(player, "/unban Notch", Set.of()),
                new ServerCommandEvent(sender(ConsoleCommandSender.class), "execute run pardon Notch"))) {
            banned(ban("Notch", offline("Notch"), "a", new Date(System.currentTimeMillis() + 500)), permanent);
            Runnable nextTick = fireCommand(command);
            Thread.sleep(550);
            banned(permanent);
            nextTick.run();
        }

        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    @Test
    void testPardon_NameTheServerCannotRepresent_IsHandled() {
        lenient().when(Bukkit.createProfile(isNull(), anyString())).thenThrow(new IllegalArgumentException("name too long"));
        banned(ban("Notch", PREMIUM, "a", null));

        fireCommand(new ServerCommandEvent(sender(ConsoleCommandSender.class), "pardon a_name_longer_than_16_chars")).run();

        verify(banList, never()).pardon(any(PlayerProfile.class));
    }

    // ─── One session per nick ───

    private Player online(String name, UUID uuid) {
        Player session = mock(Player.class);
        lenient().when(session.getName()).thenReturn(name);
        lenient().when(session.getUniqueId()).thenReturn(uuid);
        onlinePlayers(session);
        return session;
    }

    @Test
    void testDuplicateNick_WithAnotherUuid_KicksTheOlderSession() {
        banned();
        for (UUID[] change : new UUID[][]{{PREMIUM, offline("Notch")}, {offline("Notch"), PREMIUM}, {PREMIUM, OTHER_ACCOUNT}}) {
            Player older = online("notch", change[0]);
            loginAs("Notch", change[1]);

            fire(event);

            verify(older).kick(any(Component.class), eq(PlayerKickEvent.Cause.DUPLICATE_LOGIN));
        }
    }

    @Test
    void testDuplicateNick_RefusedLogin_DoesNotKickAnyone() {
        banned();
        Player older = online("Notch", PREMIUM);
        loginAs("Notch", offline("Notch"));
        when(event.getResult()).thenReturn(PlayerLoginEvent.Result.KICK_OTHER);

        fire(event);

        verify(older, never()).kick(any(), any());
    }

    @Test
    void testDuplicateNick_UnrelatedSessions_AreLeftAlone() {
        banned();
        loginAs("Notch", offline("Notch"));
        for (Player other : List.of(
                online("Carlos", offline("Carlos")),
                online("NOTCH", offline("NOTCH")), // two offline players that vanilla also tells apart
                online("Notch", offline("Notch")), // same UUID: vanilla already handles it
                online("Notch", new UUID(0, 42)))) { // Bedrock player, not an identity this plugin assigns
            onlinePlayers(other);

            fire(event);

            verify(other, never()).kick(any(), any());
        }
    }

    // ─── Nick handling ───

    /** The server only refuses the last three after this event, and "\u212Aing" (Kelvin sign) lowercases to "king". */
    @Test
    void testPreLogin_NickThatCannotBePremium_DoesNotUseTheCache() {
        lenient().when(config.isEnabled()).thenReturn(true);
        lenient().when(overrides.get(anyString())).thenReturn(null);
        lenient().when(mojangApi.lookup(anyString(), anyInt(), anyBoolean())).thenAnswer(call -> new MojangApiClient.Success(
                MojangApiClient.computeOfflineUUID(call.getArgument(0)), call.getArgument(0), false));

        for (String nick : new String[] {".Notch", "a b", "", "\u212Aing"}) {
            AsyncPlayerPreLoginEvent preLogin = mock(AsyncPlayerPreLoginEvent.class);
            when(preLogin.getName()).thenReturn(nick);
            listener.onPreLogin(preLogin);
            verify(preLogin, never()).setPlayerProfile(any());
        }

        verify(cache, never()).get(anyString());
        verify(cache, never()).put(anyString(), any());
    }

    @Test
    void testPreLogin_NickDoesNotDependOnTheSystemLocale() {
        AsyncPlayerPreLoginEvent preLogin = mock(AsyncPlayerPreLoginEvent.class);
        when(preLogin.getName()).thenReturn("Igor");
        lenient().when(overrides.get("igor")).thenReturn(false);
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.of("tr", "TR"));
        try {
            listener.onPreLogin(preLogin);
        } finally {
            Locale.setDefault(before);
        }

        verify(overrides).get("igor");
    }
}
