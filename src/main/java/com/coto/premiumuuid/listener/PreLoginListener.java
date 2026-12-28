package com.coto.premiumuuid.listener;

import com.coto.premiumuuid.cache.UUIDCache;
import com.coto.premiumuuid.cache.UUIDCache.CacheEntry;
import com.coto.premiumuuid.config.PluginConfig;
import com.coto.premiumuuid.mojang.MojangApiClient;
import com.coto.premiumuuid.mojang.MojangApiClient.Failure;
import com.coto.premiumuuid.mojang.MojangApiClient.Success;
import com.coto.premiumuuid.override.OverrideStore;

import com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent;
import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.CommandMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.server.RemoteServerCommandEvent;

import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Core listener handling UUID resolution in these steps:
 * 1. AsyncPreLogin (LOWEST): Fetches Premium UUID via API/Cache asynchronously.
 * 2. Whitelist check (HIGHEST): Admits players whitelisted under an alternate identity.
 * 3. SyncLogin (HIGHEST): Enforces bans on every known identity.
 * 4. SyncLogin (MONITOR): Ends an older session of the same nick under another UUID.
 */
public final class PreLoginListener implements Listener {

    private static final String PARDON_PERMISSION = "minecraft.command.pardon";
    private static final String EXECUTE_PERMISSION = "minecraft.command.execute";
    // e.g. "execute as @a run minecraft:pardon Notch"
    private static final Pattern NESTED_UNBAN =
            Pattern.compile("\\srun\\s+(?:\\S+:)?(?:pardon|unban)\\s", Pattern.CASE_INSENSITIVE);
    private static final UUID NIL_UUID = new UUID(0, 0); // what the server stores for a ban without UUID

    private final PluginConfig config;
    private final UUIDCache cache;
    private final MojangApiClient mojangApi;
    private final OverrideStore overrides;
    private final Logger logger;
    private final org.bukkit.plugin.Plugin plugin;

    public PreLoginListener(PluginConfig config, UUIDCache cache, MojangApiClient mojangApi,
                            OverrideStore overrides, Logger logger, org.bukkit.plugin.Plugin plugin) {
        this.config = config;
        this.cache = cache;
        this.mojangApi = mojangApi;
        this.overrides = overrides;
        this.logger = logger;
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        String username = event.getName();
        if (!MojangApiClient.isValidUsername(username)) { // some of these even lowercase to someone else's nick
            debugLog("Player '" + username + "' cannot be premium (not a valid Mojang name), UUID left unchanged.");
            return;
        }
        String key = lower(username);

        Boolean override = overrides.get(key);
        if (override != null) {
            if (!override) { // if inactive, keep offline UUID
                if (config.isDebugLogging()) {
                    UUID offlineUuid = MojangApiClient.computeOfflineUUID(username);
                    logger.info("[DEBUG] Player '" + username + "' has INACTIVE override → offline UUID " + offlineUuid);
                }
                return;
            }
            if (config.isDebugLogging()) {
                logger.info("[DEBUG] Player '" + username + "' has ACTIVE override → forcing premium check.");
            }
        } else {
            if (!config.isEnabled()) return;
        }

        CacheEntry cached = cache.get(key);
        if (cached != null && cache.isValid(cached, config.getCacheTtlMinutes())) {
            applyFromCache(event, cached, username, key, "valid cache");
            return;
        }

        MojangApiClient.LookupResult result = mojangApi.lookup(username, config.getTimeoutMs(), config.isDebugLogging());

        if (result instanceof Success success) {
            handleSuccess(event, success, key);
        } else if (result instanceof Failure failure) {
            handleFailure(event, failure, cached, username, key);
        }
    }

    private void handleSuccess(AsyncPlayerPreLoginEvent event, Success success, String key) {
        CacheEntry newEntry = new CacheEntry(success.uuid(), success.premium(), System.currentTimeMillis());
        cache.put(key, newEntry);

        if (success.premium()) {
            setEventUUID(event, success.uuid());
            logger.info("Player '" + success.correctName() + "' identified as PREMIUM → UUID " + success.uuid());
        } else {
            UUID offlineUuid = MojangApiClient.computeOfflineUUID(event.getName());
            logger.info("Player '" + event.getName() + "' is NOT premium → offline UUID " + offlineUuid);
        }
    }

    private void handleFailure(AsyncPlayerPreLoginEvent event, Failure failure, CacheEntry cached, String username, String key) {
        if (cached != null) {
            applyFromCache(event, cached, username, key, "expired cache (API failure: " + failure.reason() + ")");
        } else {
            UUID offlineUuid = MojangApiClient.computeOfflineUUID(username);
            if (config.isFallbackLogWarning()) {
                logger.warning("Mojang API check failed for '" + username + "': " + failure.reason()
                        + ". No cache available, using offline UUID " + offlineUuid);
            }
        }
    }

    private void applyFromCache(AsyncPlayerPreLoginEvent event, CacheEntry cached, String username, String key, String source) {
        if (cached.premium()) {
            setEventUUID(event, cached.uuid());
            logger.info("Player '" + username + "' identified as PREMIUM from " + source + " → UUID " + cached.uuid());
        } else {
            UUID offlineUuid = MojangApiClient.computeOfflineUUID(username);
            if (config.isDebugLogging()) {
                logger.info("[DEBUG] Player '" + username + "' is NOT premium from " + source + " → offline UUID " + offlineUuid);
            }
        }
    }

    private void setEventUUID(AsyncPlayerPreLoginEvent event, UUID uuid) {
        PlayerProfile profile = Bukkit.createProfile(uuid, event.getName());
        event.setPlayerProfile(profile);
    }

    /**
     * Fired from inside vanilla's whitelist check, which comes before the ones for IP bans and the player limit.
     * Answering here lets vanilla go on to those, including its own rules about who may join a full server.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWhitelistCheck(ProfileWhitelistVerifyEvent event) {
        String name = event.getPlayerProfile().getName();
        UUID currentUuid = event.getPlayerProfile().getId();
        if (event.isWhitelisted() || name == null || currentUuid == null) return;

        if (isAnyIdentityWhitelisted(name, currentUuid)) {
            event.setWhitelisted(true);
            debugLog("Allowed whitelisted player '" + name + "' (matched by alternate identity).");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerLogin(org.bukkit.event.player.PlayerLoginEvent event) {
        String name = event.getPlayer().getName();
        UUID currentUuid = event.getPlayer().getUniqueId();

        String banMsg = getAnyIdentityBanMessage(name, currentUuid);
        if (banMsg != null) {
            if (event.getResult() != org.bukkit.event.player.PlayerLoginEvent.Result.KICK_BANNED) {
                event.disallow(org.bukkit.event.player.PlayerLoginEvent.Result.KICK_BANNED, banMsg);
            }
            return;
        }

        // An existing KICK_BANNED is never lifted: it may come from an IP ban or another plugin.
        // onWhitelistCheck already admitted alternate identities, so a whitelist kick only gets here if another
        // plugin asked for it. It is reconsidered when an alternate identity is whitelisted (or op), so vanilla's
        // op bypass and other kick reasons (e.g. KICK_FULL) are left untouched.
        if (event.getResult() == org.bukkit.event.player.PlayerLoginEvent.Result.KICK_WHITELIST
                && isAnyIdentityWhitelisted(name, currentUuid) && !isKickHidingAnother(event)) {
            event.allow();
            debugLog("Allowed whitelisted player '" + name + "' (matched by alternate identity).");
        }
    }

    /** The event carries a single reason, and vanilla checks the whitelist before IP bans and the player limit. */
    private static boolean isKickHidingAnother(org.bukkit.event.player.PlayerLoginEvent event) {
        InetAddress address = event.getAddress();
        if (address != null && Bukkit.getBanList(io.papermc.paper.ban.BanListType.IP).isBanned(address)) return true;

        int online = Bukkit.getOnlinePlayers().size();
        return online > 0 && online >= Bukkit.getMaxPlayers();
    }

    /**
     * The UUID of a nick changes with its override, the global switch and the answer of the lookup (cache cleared or
     * expired, Mojang unavailable). Vanilla only replaces a session with the same UUID, so without this the older
     * session would stay online next to the new one.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoginAccepted(org.bukkit.event.player.PlayerLoginEvent event) {
        if (event.getResult() != org.bukkit.event.player.PlayerLoginEvent.Result.ALLOWED) return;

        Player joining = event.getPlayer();
        for (Player online : List.copyOf(Bukkit.getOnlinePlayers())) {
            if (!isSamePlayerUnderAnotherUuid(online, joining)) continue;
            logger.info("'" + joining.getName() + "' joined as " + joining.getUniqueId()
                    + ", so the session of '" + online.getName() + "' as " + online.getUniqueId() + " was ended.");
            online.kick(Component.translatable("multiplayer.disconnect.duplicate_login"), PlayerKickEvent.Cause.DUPLICATE_LOGIN);
        }
    }

    private static boolean isSamePlayerUnderAnotherUuid(Player online, Player joining) {
        UUID onlineUuid = online.getUniqueId();
        UUID joiningUuid = joining.getUniqueId();
        if (onlineUuid.equals(joiningUuid) || !lower(online.getName()).equals(lower(joining.getName()))) return false;
        if (!isOfflineOrMojang(onlineUuid) || !isOfflineOrMojang(joiningUuid)) return false;

        // "Alex" and "alex" are two different offline players, as in vanilla
        return !(onlineUuid.equals(MojangApiClient.computeOfflineUUID(online.getName()))
                && joiningUuid.equals(MojangApiClient.computeOfflineUUID(joining.getName())));
    }

    /** The two kinds of UUID a nick can have here; others, like Floodgate's, belong to different players. */
    private static boolean isOfflineOrMojang(UUID uuid) {
        return uuid.version() == 3 || uuid.version() == 4;
    }

    private String getAnyIdentityBanMessage(String name, UUID currentUuid) {
        org.bukkit.ban.ProfileBanList banList = Bukkit.getBanList(io.papermc.paper.ban.BanListType.PROFILE);
        String msg;

        if ((msg = checkBan(banList, currentUuid, name)) != null) {
            debugLog("Player '" + name + "' is banned by current UUID " + currentUuid);
            return msg;
        }

        UUID offlineUuid = MojangApiClient.computeOfflineUUID(name);
        if (!offlineUuid.equals(currentUuid) && (msg = checkBan(banList, offlineUuid, name)) != null) {
            debugLog("Player '" + name + "' is banned by offline UUID " + offlineUuid);
            return msg;
        }

        CacheEntry cached = cache.get(lower(name));
        if (cached != null && cached.premium()) {
            UUID premiumUuid = cached.uuid();
            if (!premiumUuid.equals(currentUuid) && (msg = checkBan(banList, premiumUuid, name)) != null) {
                debugLog("Player '" + name + "' is banned by cached premium UUID " + premiumUuid);
                return msg;
            }
        }

        List<Ban> sameNick = bansOnNick(banList, name);
        if (!sameNick.isEmpty()) {
            debugLog("Player '" + name + "' is banned by name.");
            return banMessage(sameNick.get(0).reason(), sameNick.get(0).expiration());
        }

        return null;
    }

    /** A ban in force. The server stores it by UUID, along with the nick it was issued for. */
    private record Ban(String nick, PlayerProfile target, String reason, Date expiration) {

        /** A ban that ran out in the meantime was not lifted by anyone. */
        boolean wasLifted(org.bukkit.ban.ProfileBanList banList) {
            return !banList.isBanned(target) && (expiration == null || expiration.after(new Date()));
        }
    }

    /**
     * Bans in force on the nick, whatever the letter case: the offline UUID changes with it, so a ban on "Carlos"
     * would not be found by UUID when "CARLOS" joins.
     */
    private List<Ban> bansOnNick(org.bukkit.ban.ProfileBanList banList, String name) {
        CacheEntry cached = cache.get(lower(name));
        UUID premiumUuid = cached != null && cached.premium() ? cached.uuid() : null;
        List<Ban> bans = bansInForce(banList, name);
        bans.removeIf(ban -> !isIdentityOfNick(ban.target() == null ? null : ban.target().getUniqueId(), premiumUuid));
        return bans;
    }

    /**
     * A ban may name the nick and still be about someone else: another Mojang account that was called that before,
     * or a player whose UUID comes from another system.
     */
    private static boolean isIdentityOfNick(UUID banned, UUID premiumUuid) {
        if (banned == null || banned.equals(NIL_UUID)) return true;
        if (!isOfflineOrMojang(banned)) return false;
        return banned.version() == 3 || premiumUuid == null || banned.equals(premiumUuid);
    }

    /** @param name only the bans issued for this nick, or null for all of them */
    private static List<Ban> bansInForce(org.bukkit.ban.ProfileBanList banList, String name) {
        List<Ban> bans = new ArrayList<>();
        Date now = new Date();
        for (org.bukkit.BanEntry<?> entry : banList.getEntries()) {
            String nick = entry.getTarget();
            if (nick == null || nick.isBlank() || (name != null && !lower(nick).equals(lower(name)))) continue;
            Date expiration = entry.getExpiration(); // the list only drops expired bans when it is queried by UUID
            if (expiration == null || expiration.after(now)) {
                bans.add(new Ban(nick, targetOf(entry), entry.getReason(), expiration));
            }
        }
        return bans;
    }

    private static PlayerProfile targetOf(org.bukkit.BanEntry<?> entry) {
        try {
            return entry.getBanTarget() instanceof PlayerProfile target ? target : null;
        } catch (IllegalArgumentException e) { // the server rejects some of the names it has stored
            return null;
        }
    }

    private static String banMessage(String reason, Date expiration) { // same wording as vanilla
        return "You are banned from this server." + (reason != null ? "\nReason: " + reason : "")
                + (expiration != null ? "\nYour ban will be removed on "
                + new SimpleDateFormat("yyyy-MM-dd 'at' HH:mm:ss z", Locale.ROOT).format(expiration) : "");
    }

    private String checkBan(org.bukkit.ban.ProfileBanList banList, UUID uuid, String name) {
        PlayerProfile profile = Bukkit.createProfile(uuid, name);
        if (!banList.isBanned(profile)) {
            return null;
        }

        try {
            org.bukkit.BanEntry<?> directEntry = banList.getBanEntry(profile);
            if (directEntry != null && directEntry.getReason() != null) {
                return banMessage(directEntry.getReason(), directEntry.getExpiration());
            }
        } catch (Exception ignored) {}

        for (org.bukkit.BanEntry<?> entry : banList.getEntries()) {
            String targetStr = entry.getTarget();
            boolean match = false;

            if (name != null && name.equalsIgnoreCase(targetStr)) {
                match = true;
            } else if (uuid != null && uuid.toString().equalsIgnoreCase(targetStr)) {
                match = true;
            } else {
                try {
                    Object obj = entry.getBanTarget();
                    if (obj instanceof org.bukkit.profile.PlayerProfile p) {
                        if (uuid != null && uuid.equals(p.getUniqueId())) match = true;
                        if (!match && name != null && name.equalsIgnoreCase(p.getName())) match = true;
                    } else if (obj instanceof com.destroystokyo.paper.profile.PlayerProfile p2) {
                        if (uuid != null && uuid.equals(p2.getId())) match = true;
                        if (!match && name != null && name.equalsIgnoreCase(p2.getName())) match = true;
                    }
                } catch (Exception ignored) {}
            }

            if (match) {
                return banMessage(entry.getReason(), entry.getExpiration());
            }
        }

        return "You are banned from this server.";
    }

    private boolean isAnyIdentityWhitelisted(String name, UUID currentUuid) {
        if (isWhitelistedOrOp(Bukkit.getOfflinePlayer(currentUuid))) return true;

        UUID offlineUuid = MojangApiClient.computeOfflineUUID(name);
        if (!offlineUuid.equals(currentUuid) && isWhitelistedOrOp(Bukkit.getOfflinePlayer(offlineUuid))) return true;

        CacheEntry cached = cache.get(lower(name));
        if (cached != null && cached.premium()) {
            UUID premiumUuid = cached.uuid();
            if (!premiumUuid.equals(currentUuid) && isWhitelistedOrOp(Bukkit.getOfflinePlayer(premiumUuid))) return true;
        }

        return Bukkit.getWhitelistedPlayers().stream().anyMatch(wp -> name.equalsIgnoreCase(wp.getName()));
    }

    private static boolean isWhitelistedOrOp(org.bukkit.OfflinePlayer player) {
        return player.isWhitelisted() || player.isOp(); // ops bypass the whitelist, as in vanilla
    }

    private static String lower(String nick) {
        return nick.toLowerCase(Locale.ROOT);
    }

    private void debugLog(String message) {
        if (config.isDebugLogging()) {
            logger.info("[DEBUG] " + message);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(org.bukkit.event.player.PlayerCommandPreprocessEvent event) {
        handleUnbanCommand(event.getPlayer(), event.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onServerCommand(org.bukkit.event.server.ServerCommandEvent event) {
        handleUnbanCommand(event.getSender(), event.getCommand());
    }

    /** RCON fires a subclass with a handler list of its own, so onServerCommand is not called for it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemoteCommand(RemoteServerCommandEvent event) {
        handleUnbanCommand(event.getSender(), event.getCommand());
    }

    /**
     * Runs before the command is dispatched, so it cannot rely on the command having succeeded.
     * The other identities are only pardoned if the sender may use vanilla's /pardon, or if the
     * command itself (vanilla or another plugin's /unban) lifted at least one of the bans.
     */
    private void handleUnbanCommand(org.bukkit.command.CommandSender sender, String commandLine) {
        String cmd = commandLine.trim();
        if (cmd.startsWith("/")) {
            cmd = cmd.substring(1);
        }
        String[] parts = cmd.split("\\s+");
        if (parts.length < 2) return;

        String label = lower(parts[0]);
        int colon = label.indexOf(':'); // e.g. minecraft:pardon, essentials:unban
        if (colon >= 0) {
            label = label.substring(colon + 1);
        }
        if (!label.equals("pardon") && !label.equals("unban")) {
            if (NESTED_UNBAN.matcher(cmd).find() && sender.hasPermission(EXECUTE_PERMISSION)) handleNestedUnban();
            return;
        }

        String targetName = parts[1];
        org.bukkit.ban.ProfileBanList banList = Bukkit.getBanList(io.papermc.paper.ban.BanListType.PROFILE);
        List<Ban> bannedBefore = new ArrayList<>();
        for (PlayerProfile identity : knownIdentities(banList, targetName)) {
            if (!banList.isBanned(identity)) continue;
            org.bukkit.BanEntry<?> entry = banList.getBanEntry(identity);
            bannedBefore.add(new Ban(targetName, identity, null, entry != null ? entry.getExpiration() : null));
        }
        if (bannedBefore.isEmpty()) return;

        // Bukkit reports every permission for command blocks even where the server refuses them /pardon (Paper's
        // command-blocks settings), so for them only the outcome counts
        boolean permitted = label.equals("pardon") && sender.hasPermission(PARDON_PERMISSION)
                && !(sender instanceof BlockCommandSender) && !(sender instanceof CommandMinecart);

        Bukkit.getScheduler().runTask(plugin, () -> {
            boolean liftedByCommand = bannedBefore.stream().anyMatch(ban -> ban.wasLifted(banList));
            if (permitted || liftedByCommand) {
                pardonAllIdentities(banList, targetName);
            } else {
                debugLog("Ignored '/" + parts[0] + " " + targetName + "' from " + sender.getName()
                        + ": no permission and the command did not lift any ban.");
            }
        });
    }

    /**
     * A /pardon inside /execute may not run at all, or run for a sender with other permissions, so the only thing
     * to go by is which bans are gone afterwards.
     */
    private void handleNestedUnban() {
        org.bukkit.ban.ProfileBanList banList = Bukkit.getBanList(io.papermc.paper.ban.BanListType.PROFILE);
        List<Ban> bannedBefore = bansInForce(banList, null);
        bannedBefore.removeIf(ban -> ban.target() == null);
        if (bannedBefore.isEmpty()) return;

        Bukkit.getScheduler().runTask(plugin, () -> bannedBefore.stream()
                .filter(ban -> ban.wasLifted(banList))
                .map(ban -> lower(ban.nick())).distinct()
                .forEach(nick -> pardonAllIdentities(banList, nick)));
    }

    /** Every identity whose ban would keep the nick out, so that a pardon undoes all of them. */
    private List<PlayerProfile> knownIdentities(org.bukkit.ban.ProfileBanList banList, String name) {
        List<PlayerProfile> identities = new ArrayList<>();
        identities.add(Bukkit.createProfile(MojangApiClient.computeOfflineUUID(name), null));
        // A ban stored without the nick can only be found by UUID; lowercase is the most common spelling
        identities.add(Bukkit.createProfile(MojangApiClient.computeOfflineUUID(lower(name)), null));
        CacheEntry cached = cache.get(lower(name));
        if (cached != null && cached.premium()) {
            identities.add(Bukkit.createProfile(cached.uuid(), null));
        }
        for (Ban ban : bansOnNick(banList, name)) {
            if (ban.target() != null) identities.add(ban.target());
        }
        return identities;
    }

    private void pardonAllIdentities(org.bukkit.ban.ProfileBanList banList, String name) {
        for (PlayerProfile identity : knownIdentities(banList, name)) {
            banList.pardon(identity);
        }
        debugLog("Automatically pardoned all known identities for '" + name + "' after command interception.");
    }
}
