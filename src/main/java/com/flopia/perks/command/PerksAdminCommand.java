package com.flopia.perks.command;

import com.flopia.perks.FlopiaPerksPlugin;
import com.flopia.perks.model.PlayerData;
import com.flopia.perks.model.PlayerDataStore;
import com.flopia.perks.rank.Rank;
import com.flopia.perks.service.PerksManager;
import com.flopia.perks.service.RankService;
import com.flopia.perks.util.Messages;
import com.flopia.perks.util.Permissions;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

import static com.flopia.perks.util.Messages.fmt;
import static com.flopia.perks.util.Messages.ph;

/** Команда /perksadmin — администрирование. Требует право flopiaperks.admin. */
public final class PerksAdminCommand implements TabExecutor {

    private final FlopiaPerksPlugin plugin;
    private final PerksManager manager;
    private final Messages msg;
    private final PlayerDataStore store;
    private final RankService ranks;

    public PerksAdminCommand(FlopiaPerksPlugin plugin, PerksManager manager, Messages msg,
                             PlayerDataStore store, RankService ranks) {
        this.plugin = plugin;
        this.manager = manager;
        this.msg = msg;
        this.store = store;
        this.ranks = ranks;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            msg.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            msg.send(sender, "admin-usage");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                manager.reload();
                msg.send(sender, "admin-reload");
            }
            case "reset" -> reset(sender, args);
            case "setscale" -> setScale(sender, args);
            case "info" -> info(sender, args);
            default -> msg.send(sender, "admin-usage");
        }
        return true;
    }

    private void reset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            msg.send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = find(args[1]);
        if (target == null) {
            msg.send(sender, "player-not-found", ph("player", args[1]));
            return;
        }
        manager.reset(target.getUniqueId(), target.getPlayer());
        msg.send(sender, "admin-reset", ph("player", nameOf(target, args[1])));
    }

    private void setScale(CommandSender sender, String[] args) {
        if (args.length < 3) {
            msg.send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = find(args[1]);
        if (target == null) {
            msg.send(sender, "player-not-found", ph("player", args[1]));
            return;
        }
        OptionalDouble parsed = PerksCommand.parseNumber(args[2]);
        if (parsed.isEmpty()) {
            msg.send(sender, "invalid-number", ph("input", args[2]));
            return;
        }
        double value = Math.round(parsed.getAsDouble() * 100.0) / 100.0;
        double min = plugin.getConfig().getDouble("settings.admin-scale-min", 0.1);
        double max = plugin.getConfig().getDouble("settings.admin-scale-max", 5.0);
        if (value < min || value > max) {
            msg.send(sender, "admin-setscale-range", ph("min", fmt(min)), ph("max", fmt(max)));
            return;
        }
        String name = nameOf(target, args[1]);
        manager.adminSetScale(target.getUniqueId(), name, value, target.getPlayer());
        msg.send(sender, "admin-setscale", ph("player", name), ph("value", fmt(value)));
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            msg.send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = find(args[1]);
        if (target == null) {
            msg.send(sender, "player-not-found", ph("player", args[1]));
            return;
        }
        String name = nameOf(target, args[1]);
        Player online = target.getPlayer();
        PlayerData d = store.find(target.getUniqueId());

        msg.sendRaw(sender, "admin-info-header", ph("player", name));
        msg.sendLine(sender, "label-name", Component.text(name));
        msg.sendLine(sender, "label-uuid", Component.text(target.getUniqueId().toString()));
        msg.sendLine(sender, "label-online", msg.raw(online != null ? "state-yes" : "state-no"));
        Rank rank = online != null ? ranks.of(online).orElse(null) : null;
        if (online != null) {
            msg.sendLine(sender, "label-rank", rank == null ? msg.raw("state-none") : Messages.parse(rank.displayName()));
        }
        if (d == null) {
            msg.send(sender, "admin-info-nodata");
            return;
        }
        msg.sendLine(sender, "label-scale", Component.text(fmt(d.scale)));
        msg.sendLine(sender, "label-admin-scale", msg.raw(d.adminScale ? "state-yes" : "state-no"));
        msg.sendLine(sender, "label-particles", flag(d.particlesEnabled, d.particleType));
        msg.sendLine(sender, "label-glow", flag(d.glowEnabled, d.glowColor));
        msg.sendLine(sender, "label-join", flag(d.joinEnabled, null));
        if (d.joinMessage != null) {
            msg.sendLine(sender, "label-join-text", Component.text(d.joinMessage));
        }
        msg.sendLine(sender, "label-kill", flag(d.killEnabled, d.killType));
    }

    private Component flag(boolean enabled, String detail) {
        Component base = msg.raw(enabled ? "state-on" : "state-off");
        if (detail == null) {
            return base;
        }
        return Component.text().append(base).append(Component.text(" (" + detail + ")")).build();
    }

    /** Онлайн-игрок по точному нику либо офлайн-игрок, уже известный серверу. */
    private OfflinePlayer find(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        return Bukkit.getOfflinePlayerIfCached(name);
    }

    private static String nameOf(OfflinePlayer player, String fallback) {
        String name = player.getName();
        return name != null ? name : fallback;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("reload", "reset", "setscale", "info"), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && (sub.equals("reset") || sub.equals("setscale") || sub.equals("info"))) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        if (args.length == 3 && sub.equals("setscale")) {
            return filter(List.of("1.0"), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
