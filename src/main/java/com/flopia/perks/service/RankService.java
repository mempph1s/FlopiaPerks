package com.flopia.perks.service;

import com.flopia.perks.FlopiaPerksPlugin;
import com.flopia.perks.luckperms.LuckPermsHook;
import com.flopia.perks.rank.Rank;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Загрузка привилегий из конфигурации и определение привилегии игрока через LuckPerms. */
public final class RankService {

    private static final double MIN_ATTRIBUTE_SCALE = 0.0625;
    private static final double MAX_ATTRIBUTE_SCALE = 16.0;

    private final FlopiaPerksPlugin plugin;
    private final LuckPermsHook luckPerms;
    private final ParticleService particles;
    private final Map<UUID, Optional<Rank>> cache = new ConcurrentHashMap<>();
    private volatile List<Rank> ranks = List.of();

    public RankService(FlopiaPerksPlugin plugin, LuckPermsHook luckPerms, ParticleService particles) {
        this.plugin = plugin;
        this.luckPerms = luckPerms;
        this.particles = particles;
    }

    public void load(FileConfiguration config) {
        List<Rank> loaded = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection("ranks");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection s = section.getConfigurationSection(id);
                if (s != null) {
                    loaded.add(parse(config, id, s));
                }
            }
        }
        loaded.sort(Comparator.comparingInt(Rank::priority).reversed());
        ranks = List.copyOf(loaded);
        cache.clear();
        plugin.getLogger().info("Загружено привилегий: " + ranks.size());
    }

    private Rank parse(FileConfiguration config, String id, ConfigurationSection s) {
        double min = clamp(s.getDouble("scale.min", 1.0));
        double max = clamp(s.getDouble("scale.max", 1.0));
        if (min > max) {
            double tmp = min;
            min = max;
            max = tmp;
        }

        List<String> particleTypes = new ArrayList<>();
        for (String name : lower(s.getStringList("particles.types"))) {
            if (particles.find(name).isPresent()) {
                particleTypes.add(name);
            } else {
                plugin.getLogger().warning("ranks." + id + ".particles.types: неизвестная или неподдерживаемая частица '" + name + "' — пропущена");
            }
        }

        List<String> glowColors = new ArrayList<>();
        for (String name : lower(s.getStringList("glow.colors"))) {
            if (GlowService.isValidColor(name)) {
                glowColors.add(name);
            } else {
                plugin.getLogger().warning("ranks." + id + ".glow.colors: неизвестный цвет '" + name + "' — пропущен");
            }
        }

        List<String> killTypes = new ArrayList<>();
        for (String name : lower(s.getStringList("kill-effect.types"))) {
            if (config.isConfigurationSection("kill-effects." + name)) {
                killTypes.add(name);
            } else {
                plugin.getLogger().warning("ranks." + id + ".kill-effect.types: эффект '" + name + "' не описан в kill-effects — пропущен");
            }
        }

        return new Rank(
                id.toLowerCase(Locale.ROOT),
                s.getString("display-name", id),
                s.getString("permission", "flopiaperks.rank." + id),
                s.getInt("priority", 0),
                min,
                max,
                s.getBoolean("particles.enabled", false) && !particleTypes.isEmpty(),
                List.copyOf(particleTypes),
                s.getBoolean("glow.enabled", false) && !glowColors.isEmpty(),
                List.copyOf(glowColors),
                s.getBoolean("join-message", false),
                s.getBoolean("kill-effect.enabled", false) && !killTypes.isEmpty(),
                List.copyOf(killTypes));
    }

    private static List<String> lower(List<String> values) {
        return values.stream().map(v -> v.toLowerCase(Locale.ROOT)).distinct().toList();
    }

    private static double clamp(double value) {
        return Math.max(MIN_ATTRIBUTE_SCALE, Math.min(MAX_ATTRIBUTE_SCALE, value));
    }

    /** Привилегия игрока (самая высокая из выданных через LuckPerms) или пусто. */
    public Optional<Rank> of(Player player) {
        return cache.computeIfAbsent(player.getUniqueId(), id -> resolve(player));
    }

    private Optional<Rank> resolve(Player player) {
        for (Rank rank : ranks) {
            if (luckPerms.has(player, rank.permission())) {
                return Optional.of(rank);
            }
        }
        return Optional.empty();
    }

    public void invalidate(UUID id) {
        cache.remove(id);
    }
}
