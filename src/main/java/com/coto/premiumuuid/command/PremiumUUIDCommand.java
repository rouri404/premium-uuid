package com.coto.premiumuuid.command;

import com.coto.premiumuuid.cache.UUIDCache;
import com.coto.premiumuuid.cache.UUIDCache.CacheEntry;
import com.coto.premiumuuid.config.PluginConfig;
import com.coto.premiumuuid.override.OverrideStore;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

public final class PremiumUUIDCommand implements TabExecutor {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(java.time.ZoneOffset.UTC);

    private final PluginConfig config;
    private final UUIDCache cache;
    private final OverrideStore overrides;
    private final Executor ioExecutor;

    public PremiumUUIDCommand(PluginConfig config, UUIDCache cache, OverrideStore overrides, Executor ioExecutor) {
        this.config = config;
        this.cache = cache;
        this.overrides = overrides;
        this.ioExecutor = ioExecutor;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendUsage(sender, label);
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload"     -> handleReload(sender);
            case "status"     -> handleStatus(sender, args, label);
            case "clearcache" -> handleClearCache(sender, args);
            case "enable"     -> handleOverride(sender, args, label, true);
            case "disable"    -> handleOverride(sender, args, label, false);
            case "reset"      -> handleReset(sender, args, label);
            default -> {
                sendUsage(sender, label);
                yield true;
            }
        };
    }

    private boolean handleReload(CommandSender sender) {
        boolean cacheFileChanged = config.reload();
        if (config.getSyntaxError() != null) {
            sender.sendMessage(Component.text("config.yml is not valid, so nothing was changed: " + config.getSyntaxError(),
                    NamedTextColor.RED));
            return true;
        }
        sender.sendMessage(Component.text("PremiumUUID config reloaded.", NamedTextColor.GREEN));
        for (String warning : config.getWarnings()) {
            sender.sendMessage(Component.text(warning, NamedTextColor.YELLOW));
        }
        if (cacheFileChanged) {
            sender.sendMessage(Component.text("'cache.file' changed; it only takes effect after a server restart.",
                    NamedTextColor.YELLOW));
        }
        return true;
    }

    private boolean handleStatus(CommandSender sender, String[] args, String label) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /" + label + " status <player>", NamedTextColor.RED));
            return true;
        }

        String target = args[1].toLowerCase(Locale.ROOT);
        CacheEntry entry = cache.get(target);

        if (entry == null) {
            sender.sendMessage(Component.text("No cache entry for '" + args[1] + "'.", NamedTextColor.YELLOW));
            sendOverride(sender, target);
            return true;
        }

        Instant checkedAt = Instant.ofEpochMilli(entry.lastChecked());
        boolean expired = !cache.isValid(entry, config.getCacheTtlMinutes());
        Duration age = Duration.between(checkedAt, Instant.now());

        sender.sendMessage(Component.text("─── Cache: " + args[1] + " ───", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("  UUID: ", NamedTextColor.GRAY)
                .append(Component.text(entry.uuid().toString(), NamedTextColor.WHITE)));
        sender.sendMessage(Component.text("  Premium: ", NamedTextColor.GRAY)
                .append(Component.text(String.valueOf(entry.premium()),
                        entry.premium() ? NamedTextColor.GREEN : NamedTextColor.RED)));
        sender.sendMessage(Component.text("  Last checked: ", NamedTextColor.GRAY)
                .append(Component.text(FORMATTER.format(checkedAt), NamedTextColor.WHITE)));
        sender.sendMessage(Component.text("  Age: ", NamedTextColor.GRAY)
                .append(Component.text(formatDuration(age), NamedTextColor.WHITE)));
        sender.sendMessage(Component.text("  Expired: ", NamedTextColor.GRAY)
                .append(Component.text(String.valueOf(expired),
                        expired ? NamedTextColor.RED : NamedTextColor.GREEN)));
        sendOverride(sender, target);

        return true;
    }

    private void sendOverride(CommandSender sender, String target) {
        Boolean ov = overrides.get(target);
        String ovValue = ov == null ? "unset" : (ov ? "active" : "inactive");
        NamedTextColor ovColor = ov == null ? NamedTextColor.DARK_GRAY
                : (ov ? NamedTextColor.GREEN : NamedTextColor.RED);
        sender.sendMessage(Component.text("  Override: ", NamedTextColor.GRAY)
                .append(Component.text(ovValue, ovColor)));
    }

    private boolean handleClearCache(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            String target = args[1].toLowerCase(Locale.ROOT);
            if (cache.remove(target)) {
                ioExecutor.execute(cache::saveIfDirty);
                sender.sendMessage(Component.text("Cache cleared for '" + args[1] + "'.", NamedTextColor.GREEN));
            } else {
                sender.sendMessage(Component.text("No cache entry for '" + args[1] + "'.", NamedTextColor.YELLOW));
            }
        } else {
            cache.clear();
            ioExecutor.execute(cache::saveIfDirty);
            sender.sendMessage(Component.text("Entire UUID cache cleared.", NamedTextColor.GREEN));
        }
        return true;
    }

    private boolean handleOverride(CommandSender sender, String[] args, String label, boolean active) {
        if (args.length < 2) {
            String sub = active ? "enable" : "disable";
            sender.sendMessage(Component.text("Usage: /" + label + " " + sub + " <player>", NamedTextColor.RED));
            return true;
        }

        String nick = args[1].toLowerCase(Locale.ROOT);
        overrides.set(nick, active);

        String state = active ? "enabled" : "disabled";
        sender.sendMessage(Component.text("Override for '" + nick + "' set to " + state + ".",
                active ? NamedTextColor.GREEN : NamedTextColor.RED));
        return true;
    }

    private boolean handleReset(CommandSender sender, String[] args, String label) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /" + label + " reset <player>", NamedTextColor.RED));
            return true;
        }

        String nick = args[1].toLowerCase(Locale.ROOT);
        if (overrides.remove(nick)) {
            sender.sendMessage(Component.text("Override for '" + nick + "' has been reset.", NamedTextColor.GREEN));
        } else {
            sender.sendMessage(Component.text("No override found for '" + nick + "'.", NamedTextColor.YELLOW));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return filterStartsWith(List.of("reload", "status", "clearcache", "enable", "disable", "reset"), args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if ("status".equals(sub) || "clearcache".equals(sub)) {
                List<String> cached = new ArrayList<>();
                for (var entry : cache.entrySet()) {
                    cached.add(entry.getKey());
                }
                return filterStartsWith(cached, args[1]);
            }
            if ("enable".equals(sub) || "disable".equals(sub) || "reset".equals(sub)) {
                List<String> nicks = new ArrayList<>();
                for (var entry : overrides.entrySet()) {
                    nicks.add(entry.getKey());
                }
                return filterStartsWith(nicks, args[1]);
            }
        }
        return List.of();
    }

    private void sendUsage(CommandSender sender, String label) {
        sender.sendMessage(Component.text(
                "Usage: /" + label + " <reload | status | clearcache | enable | disable | reset> [player]",
                NamedTextColor.YELLOW));
    }

    private static List<String> filterStartsWith(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }

    private static String formatDuration(Duration d) {
        long hours = d.toHours();
        long minutes = d.toMinutesPart();
        if (hours > 0) {
            return hours + "h " + minutes + "m ago";
        }
        return minutes + "m ago";
    }
}
