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
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

import static com.flopia.perks.util.Messages.fmt;
import static com.flopia.perks.util.Messages.ph;

/** Команда /perks — все настройки игрока. Без GUI. */
public final class PerksCommand implements TabExecutor {

    private final FlopiaPerksPlugin plugin;
    private final PerksManager manager;
    private final Messages msg;
    private final PlayerDataStore store;
    private final RankService ranks;

    public PerksCommand(FlopiaPerksPlugin plugin, PerksManager manager, Messages msg,
                        PlayerDataStore store, RankService ranks) {
        this.plugin = plugin;
        this.manager = manager;
        this.msg = msg;
        this.store = store;
        this.ranks = ranks;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            msg.send(sender, "players-only");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "scale" -> scale(player, args);
            case "particles" -> particles(player, args);
            case "glow" -> glow(player, args);
            case "join" -> join(player, args);
            case "kill" -> kill(player, args);
            case "status" -> status(player);
            default -> msg.send(player, "unknown-subcommand");
        }
        return true;
    }

    // ------------------------------------------------------------------
    //  /perks, /perks status
    // ------------------------------------------------------------------

    private void help(Player player) {
        Rank r = ranks.of(player).orElse(null);
        msg.sendRaw(player, "help-header");
        if (r == null) {
            msg.sendRaw(player, "help-norank");
        } else {
            msg.sendRaw(player, "help-scale", ph("min", fmt(r.scaleMin())), ph("max", fmt(r.scaleMax())));
            if (r.particlesEnabled()) {
                msg.sendRaw(player, "help-particles");
            }
            if (r.glowEnabled()) {
                msg.sendRaw(player, "help-glow");
            }
            if (r.joinMessage()) {
                msg.sendRaw(player, "help-join");
            }
            if (r.killEffectEnabled()) {
                msg.sendRaw(player, "help-kill");
            }
        }
        msg.sendRaw(player, "help-status");
        if (player.hasPermission(Permissions.ADMIN)) {
            msg.sendRaw(player, "help-admin");
        }
    }

    private void status(Player player) {
        Rank r = ranks.of(player).orElse(null);
        PlayerData stored = store.find(player.getUniqueId());
        PlayerData d = stored != null ? stored : new PlayerData();

        msg.sendRaw(player, "status-header");
        msg.sendLine(player, "label-rank", r == null ? msg.raw("state-none") : Messages.parse(r.displayName()));
        msg.sendLine(player, "label-scale", Component.text(fmt(manager.effectiveScale(d, r))));

        msg.sendLine(player, "label-particles", state(r != null && r.particlesEnabled(), d.particlesEnabled,
                manager.effectiveParticleType(d, r)));
        msg.sendLine(player, "label-glow", state(r != null && r.glowEnabled(), d.glowEnabled,
                manager.effectiveGlowColor(d, r)));
        msg.sendLine(player, "label-join", state(r != null && r.joinMessage(), d.joinEnabled, null));
        msg.sendLine(player, "label-kill", state(r != null && r.killEffectEnabled(), d.killEnabled,
                manager.effectiveKillType(d, r)));
    }

    private Component state(boolean allowed, boolean enabled, String detail) {
        if (!allowed) {
            return msg.raw("state-locked");
        }
        Component base = msg.raw(enabled ? "state-on" : "state-off");
        if (detail == null) {
            return base;
        }
        return Component.text()
                .append(base)
                .append(Component.text(" (" + detail + ")", NamedTextColor.GRAY))
                .build();
    }

    // ------------------------------------------------------------------
    //  /perks scale
    // ------------------------------------------------------------------

    private void scale(Player player, String[] args) {
        Rank r = requireRank(player);
        if (r == null) {
            return;
        }
        if (args.length < 2) {
            msg.send(player, "usage-scale", ph("min", fmt(r.scaleMin())), ph("max", fmt(r.scaleMax())));
            return;
        }
        PlayerData d = store.getOrCreate(player.getUniqueId(), player.getName());

        if (args[1].equalsIgnoreCase("reset")) {
            d.scale = PerksManager.DEFAULT_SCALE;
            d.adminScale = false;
            manager.refresh(player);
            store.save();
            msg.send(player, "scale-reset");
            return;
        }

        OptionalDouble parsed = parseNumber(args[1]);
        if (parsed.isEmpty()) {
            msg.send(player, "invalid-number", ph("input", args[1]));
            return;
        }
        double value = Math.round(parsed.getAsDouble() * 100.0) / 100.0;
        if (!r.allowsScale(value)) {
            msg.send(player, "scale-out-of-range", ph("min", fmt(r.scaleMin())), ph("max", fmt(r.scaleMax())));
            return;
        }
        d.scale = value;
        d.adminScale = false;
        manager.refresh(player);
        store.save();
        msg.send(player, "scale-set", ph("value", fmt(value)));
    }

    // ------------------------------------------------------------------
    //  /perks particles
    // ------------------------------------------------------------------

    private void particles(Player player, String[] args) {
        Rank r = requireRank(player);
        if (r == null) {
            return;
        }
        if (!r.particlesEnabled()) {
            msg.send(player, "feature-locked");
            return;
        }
        if (args.length < 2) {
            msg.send(player, "usage-particles");
            return;
        }
        PlayerData d = store.getOrCreate(player.getUniqueId(), player.getName());
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                d.particlesEnabled = true;
                store.save();
                msg.send(player, "particles-on", ph("type", manager.effectiveParticleType(d, r)));
            }
            case "off" -> {
                d.particlesEnabled = false;
                store.save();
                msg.send(player, "particles-off");
            }
            case "list" -> msg.send(player, "particle-list", ph("list", String.join(", ", r.particleTypes())));
            case "type" -> {
                String type = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "";
                if (!r.particleTypes().contains(type)) {
                    msg.send(player, "particle-type-invalid", ph("list", String.join(", ", r.particleTypes())));
                    return;
                }
                d.particleType = type;
                store.save();
                msg.send(player, "particle-type-set", ph("type", type));
            }
            default -> msg.send(player, "usage-particles");
        }
    }

    // ------------------------------------------------------------------
    //  /perks glow
    // ------------------------------------------------------------------

    private void glow(Player player, String[] args) {
        Rank r = requireRank(player);
        if (r == null) {
            return;
        }
        if (!r.glowEnabled()) {
            msg.send(player, "feature-locked");
            return;
        }
        if (args.length < 2) {
            msg.send(player, "usage-glow");
            return;
        }
        PlayerData d = store.getOrCreate(player.getUniqueId(), player.getName());
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                d.glowEnabled = true;
                manager.refresh(player);
                store.save();
                msg.send(player, "glow-on", ph("color", manager.effectiveGlowColor(d, r)));
            }
            case "off" -> {
                d.glowEnabled = false;
                manager.refresh(player);
                store.save();
                msg.send(player, "glow-off");
            }
            case "list" -> msg.send(player, "glow-list", ph("list", String.join(", ", r.glowColors())));
            case "color" -> {
                String color = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "";
                if (!r.glowColors().contains(color)) {
                    msg.send(player, "glow-color-invalid", ph("list", String.join(", ", r.glowColors())));
                    return;
                }
                d.glowColor = color;
                manager.refresh(player);
                store.save();
                msg.send(player, "glow-color-set", ph("color", color));
            }
            default -> msg.send(player, "usage-glow");
        }
    }

    // ------------------------------------------------------------------
    //  /perks join
    // ------------------------------------------------------------------

    private void join(Player player, String[] args) {
        Rank r = requireRank(player);
        if (r == null) {
            return;
        }
        if (!r.joinMessage()) {
            msg.send(player, "feature-locked");
            return;
        }
        if (args.length < 2) {
            msg.send(player, "usage-join");
            return;
        }
        PlayerData d = store.getOrCreate(player.getUniqueId(), player.getName());
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                d.joinEnabled = true;
                store.save();
                msg.send(player, "join-on");
            }
            case "off" -> {
                d.joinEnabled = false;
                store.save();
                msg.send(player, "join-off");
            }
            case "message" -> {
                if (args.length < 3) {
                    msg.send(player, "usage-join");
                    return;
                }
                String text = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim();
                if (text.equalsIgnoreCase("reset")) {
                    d.joinMessage = null;
                    store.save();
                    msg.send(player, "join-message-reset");
                    return;
                }
                int max = plugin.getConfig().getInt("settings.join-message.max-length", 80);
                if (text.length() > max) {
                    msg.send(player, "join-message-too-long", ph("max", String.valueOf(max)));
                    return;
                }
                d.joinMessage = text;
                store.save();
                msg.send(player, "join-message-set", ph("preview", manager.renderJoin(player, text)));
            }
            default -> msg.send(player, "usage-join");
        }
    }

    // ------------------------------------------------------------------
    //  /perks kill
    // ------------------------------------------------------------------

    private void kill(Player player, String[] args) {
        Rank r = requireRank(player);
        if (r == null) {
            return;
        }
        if (!r.killEffectEnabled()) {
            msg.send(player, "feature-locked");
            return;
        }
        if (args.length < 2) {
            msg.send(player, "usage-kill");
            return;
        }
        PlayerData d = store.getOrCreate(player.getUniqueId(), player.getName());
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                d.killEnabled = true;
                store.save();
                msg.send(player, "kill-on", ph("type", manager.effectiveKillType(d, r)));
            }
            case "off" -> {
                d.killEnabled = false;
                store.save();
                msg.send(player, "kill-off");
            }
            case "list" -> msg.send(player, "kill-list", ph("list", String.join(", ", r.killEffectTypes())));
            case "type" -> {
                String type = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "";
                if (!r.killEffectTypes().contains(type)) {
                    msg.send(player, "kill-type-invalid", ph("list", String.join(", ", r.killEffectTypes())));
                    return;
                }
                d.killType = type;
                store.save();
                msg.send(player, "kill-type-set", ph("type", type));
            }
            default -> msg.send(player, "usage-kill");
        }
    }

    // ------------------------------------------------------------------
    //  Вспомогательное
    // ------------------------------------------------------------------

    private Rank requireRank(Player player) {
        Rank r = ranks.of(player).orElse(null);
        if (r == null) {
            msg.send(player, "no-rank");
        }
        return r;
    }

    static OptionalDouble parseNumber(String input) {
        try {
            double value = Double.parseDouble(input.trim().replace(',', '.'));
            return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }

    // ------------------------------------------------------------------
    //  Автодополнение
    // ------------------------------------------------------------------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        Rank r = ranks.of(player).orElse(null);
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("status", "help"));
            if (r != null) {
                subs.add("scale");
                if (r.particlesEnabled()) {
                    subs.add("particles");
                }
                if (r.glowEnabled()) {
                    subs.add("glow");
                }
                if (r.joinMessage()) {
                    subs.add("join");
                }
                if (r.killEffectEnabled()) {
                    subs.add("kill");
                }
            }
            return filter(subs, args[0]);
        }
        if (r == null) {
            return List.of();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "scale" -> filter(List.of("reset", fmt(1.0)), args[1]);
                case "particles" -> r.particlesEnabled() ? filter(List.of("on", "off", "type", "list"), args[1]) : List.of();
                case "glow" -> r.glowEnabled() ? filter(List.of("on", "off", "color", "list"), args[1]) : List.of();
                case "join" -> r.joinMessage() ? filter(List.of("on", "off", "message"), args[1]) : List.of();
                case "kill" -> r.killEffectEnabled() ? filter(List.of("on", "off", "type", "list"), args[1]) : List.of();
                default -> List.of();
            };
        }
        if (args.length == 3) {
            String second = args[1].toLowerCase(Locale.ROOT);
            if (sub.equals("particles") && second.equals("type")) {
                return filter(r.particleTypes(), args[2]);
            }
            if (sub.equals("glow") && second.equals("color")) {
                return filter(r.glowColors(), args[2]);
            }
            if (sub.equals("kill") && second.equals("type")) {
                return filter(r.killEffectTypes(), args[2]);
            }
            if (sub.equals("join") && second.equals("message")) {
                return filter(List.of("reset"), args[2]);
            }
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
