package com.flopia.perks.service;

import com.flopia.perks.FlopiaPerksPlugin;
import com.flopia.perks.model.PlayerData;
import com.flopia.perks.model.PlayerDataStore;
import com.flopia.perks.rank.Rank;
import com.flopia.perks.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Optional;
import java.util.UUID;

/** Основная логика: применение размера, свечения, частиц, сообщений входа и эффектов убийства. */
public final class PerksManager {

    public static final double DEFAULT_SCALE = 1.0;

    private final FlopiaPerksPlugin plugin;
    private final RankService ranks;
    private final PlayerDataStore store;
    private final GlowService glow;
    private final ParticleService particles;
    private BukkitTask particleTask;

    public PerksManager(FlopiaPerksPlugin plugin, RankService ranks, PlayerDataStore store,
                        GlowService glow, ParticleService particles) {
        this.plugin = plugin;
        this.ranks = ranks;
        this.store = store;
        this.glow = glow;
        this.particles = particles;
    }

    // ------------------------------------------------------------------
    //  Эффективные значения: что реально действует с учётом текущей привилегии.
    //  Сохранённые данные при понижении привилегии не стираются.
    // ------------------------------------------------------------------

    public double effectiveScale(PlayerData d, Rank r) {
        if (d.adminScale) {
            return d.scale;
        }
        if (r == null) {
            return DEFAULT_SCALE;
        }
        return Math.max(r.scaleMin(), Math.min(r.scaleMax(), d.scale));
    }

    public String effectiveParticleType(PlayerData d, Rank r) {
        if (r == null || !r.particlesEnabled()) {
            return null;
        }
        return d.particleType != null && r.particleTypes().contains(d.particleType)
                ? d.particleType : r.particleTypes().get(0);
    }

    public String effectiveGlowColor(PlayerData d, Rank r) {
        if (r == null || !r.glowEnabled()) {
            return null;
        }
        return d.glowColor != null && r.glowColors().contains(d.glowColor)
                ? d.glowColor : r.glowColors().get(0);
    }

    public String effectiveKillType(PlayerData d, Rank r) {
        if (r == null || !r.killEffectEnabled()) {
            return null;
        }
        return d.killType != null && r.killEffectTypes().contains(d.killType)
                ? d.killType : r.killEffectTypes().get(0);
    }

    // ------------------------------------------------------------------
    //  Применение настроек
    // ------------------------------------------------------------------

    /** Пересчитывает привилегию и заново применяет размер и свечение. Для игроков без данных ничего не трогает. */
    public void refresh(Player player) {
        ranks.invalidate(player.getUniqueId());
        PlayerData d = store.find(player.getUniqueId());
        if (d == null) {
            return;
        }
        Rank r = ranks.of(player).orElse(null);
        applyScale(player, effectiveScale(d, r));

        String color = d.glowEnabled ? effectiveGlowColor(d, r) : null;
        if (color != null) {
            glow.apply(player, color);
        } else {
            glow.remove(player);
        }
    }

    public void applyScale(Player player, double scale) {
        AttributeInstance attribute = player.getAttribute(Attribute.SCALE);
        if (attribute != null && Math.abs(attribute.getBaseValue() - scale) > 1.0E-6) {
            attribute.setBaseValue(scale);
        }
    }

    /** Полный сброс игрока (для /perksadmin reset). */
    public void reset(UUID id, Player online) {
        store.remove(id);
        if (online != null) {
            applyScale(online, DEFAULT_SCALE);
            glow.remove(online);
        }
        store.save();
    }

    public void adminSetScale(UUID id, String name, double value, Player online) {
        PlayerData d = store.getOrCreate(id, name);
        d.scale = value;
        d.adminScale = true;
        store.save();
        if (online != null) {
            refresh(online);
        }
    }

    // ------------------------------------------------------------------
    //  События
    // ------------------------------------------------------------------

    public void handleJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        refresh(player);

        PlayerData d = store.find(player.getUniqueId());
        if (d == null || !d.joinEnabled) {
            return;
        }
        Rank r = ranks.of(player).orElse(null);
        if (r == null || !r.joinMessage()) {
            return;
        }
        String text = d.joinMessage != null
                ? d.joinMessage
                : plugin.getConfig().getString("settings.join-message.default-format", "<yellow><player> зашёл на сервер");
        event.joinMessage(renderJoin(player, text));
    }

    public void handleQuit(Player player) {
        if (store.find(player.getUniqueId()) != null) {
            glow.remove(player);
        }
        ranks.invalidate(player.getUniqueId());
    }

    public Component renderJoin(Player player, String text) {
        return Messages.USER_MM.deserialize(text, Placeholder.unparsed("player", player.getName()));
    }

    public void playKillEffect(Player killer, Location at) {
        PlayerData d = store.find(killer.getUniqueId());
        if (d == null || !d.killEnabled) {
            return;
        }
        Rank r = ranks.of(killer).orElse(null);
        String type = effectiveKillType(d, r);
        if (type == null) {
            return;
        }
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("kill-effects." + type);
        World world = at.getWorld();
        if (s == null || world == null) {
            return;
        }
        Location loc = at.clone().add(0, 1.0, 0);

        Optional<Particle> particle = particles.find(s.getString("particle", ""));
        if (particle.isPresent()) {
            double spread = s.getDouble("spread", 0.5);
            world.spawnParticle(particle.get(), loc, s.getInt("count", 30), spread, spread, spread, s.getDouble("speed", 0.05));
        }

        String sound = s.getString("sound", "");
        if (sound != null && !sound.isBlank()) {
            try {
                world.playSound(loc, sound, SoundCategory.PLAYERS,
                        (float) s.getDouble("volume", 1.0), (float) s.getDouble("pitch", 1.0));
            } catch (IllegalArgumentException invalidKey) {
                plugin.getLogger().warning("kill-effects." + type + ".sound: неверный ключ звука '" + sound + "'");
            }
        }
        if (s.getBoolean("lightning-visual", false)) {
            world.strikeLightningEffect(loc);
        }
    }

    // ------------------------------------------------------------------
    //  Частицы вокруг игроков
    // ------------------------------------------------------------------

    public void startParticleTask() {
        stopParticleTask();
        long interval = Math.max(1, plugin.getConfig().getInt("settings.particle.interval-ticks", 5));
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickParticles, interval, interval);
    }

    public void stopParticleTask() {
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
    }

    private void tickParticles() {
        FileConfiguration cfg = plugin.getConfig();
        int count = Math.max(1, cfg.getInt("settings.particle.count", 3));
        double offset = cfg.getDouble("settings.particle.offset", 0.35);
        double speed = cfg.getDouble("settings.particle.speed", 0.01);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == GameMode.SPECTATOR || player.isInvisible()) {
                continue;
            }
            PlayerData d = store.find(player.getUniqueId());
            if (d == null || !d.particlesEnabled) {
                continue;
            }
            Rank r = ranks.of(player).orElse(null);
            String type = effectiveParticleType(d, r);
            if (type == null) {
                continue;
            }
            Optional<Particle> particle = particles.find(type);
            if (particle.isEmpty()) {
                continue;
            }
            double factor = Math.max(0.3, player.getHeight() / 1.8);
            Location loc = player.getLocation().add(0, player.getHeight() / 2.0, 0);
            player.getWorld().spawnParticle(particle.get(), loc, count,
                    offset * factor, offset * factor * 1.5, offset * factor, speed);
        }
    }

    // ------------------------------------------------------------------
    //  Перезагрузка и выключение
    // ------------------------------------------------------------------

    public void reload() {
        plugin.reloadConfig();
        particles.clear();
        ranks.load(plugin.getConfig());
        startParticleTask();
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    public void shutdown() {
        stopParticleTask();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (store.find(player.getUniqueId()) != null) {
                glow.remove(player);
            }
        }
        glow.cleanupTeams();
    }
}
