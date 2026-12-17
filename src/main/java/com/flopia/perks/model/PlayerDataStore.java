package com.flopia.perks.model;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Хранилище players.yml. Данные держатся в памяти; при каждом изменении снимок
 * сериализуется в основном потоке и записывается на диск в фоновом потоке (атомарно).
 */
public final class PlayerDataStore {

    private final File file;
    private final Logger log;
    private final Map<UUID, PlayerData> data = new ConcurrentHashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "FlopiaPerks-IO");
        thread.setDaemon(true);
        return thread;
    });

    public PlayerDataStore(File file, Logger log) {
        this.file = file;
        this.log = log;
    }

    public void load() {
        data.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException ex) {
                log.warning("players.yml: пропущен неверный UUID '" + key + "'");
                continue;
            }
            ConfigurationSection s = players.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            PlayerData d = new PlayerData();
            d.scale = s.getDouble("scale", 1.0);
            d.adminScale = s.getBoolean("admin-scale", false);
            d.particlesEnabled = s.getBoolean("particles.enabled", false);
            d.particleType = s.getString("particles.type");
            d.glowEnabled = s.getBoolean("glow.enabled", false);
            d.glowColor = s.getString("glow.color");
            d.joinEnabled = s.getBoolean("join.enabled", false);
            d.joinMessage = s.getString("join.message");
            d.killEnabled = s.getBoolean("kill.enabled", false);
            d.killType = s.getString("kill.type");
            d.lastName = s.getString("last-name");
            data.put(id, d);
        }
        log.info("Загружены настройки игроков: " + data.size());
    }

    /** Данные игрока или null, если игрок никогда не менял настройки. */
    public PlayerData find(UUID id) {
        return data.get(id);
    }

    public PlayerData getOrCreate(UUID id, String name) {
        PlayerData d = data.computeIfAbsent(id, key -> new PlayerData());
        if (name != null) {
            d.lastName = name;
        }
        return d;
    }

    public void remove(UUID id) {
        data.remove(id);
    }

    /** Сохраняет текущее состояние. Вызывать из основного потока после изменения данных. */
    public void save() {
        String snapshot = serialize();
        try {
            io.execute(() -> write(snapshot));
        } catch (RuntimeException rejected) {
            write(snapshot);
        }
    }

    /** Финальное сохранение и остановка фонового потока (вызывается в onDisable). */
    public void saveAndClose() {
        save();
        io.shutdown();
        try {
            if (!io.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warning("Запись players.yml не завершилась за 10 секунд.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private String serialize() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("players", null);
        for (Map.Entry<UUID, PlayerData> entry : data.entrySet()) {
            String base = "players." + entry.getKey() + ".";
            PlayerData d = entry.getValue();
            yaml.set(base + "last-name", d.lastName);
            yaml.set(base + "scale", d.scale);
            yaml.set(base + "admin-scale", d.adminScale);
            yaml.set(base + "particles.enabled", d.particlesEnabled);
            yaml.set(base + "particles.type", d.particleType);
            yaml.set(base + "glow.enabled", d.glowEnabled);
            yaml.set(base + "glow.color", d.glowColor);
            yaml.set(base + "join.enabled", d.joinEnabled);
            yaml.set(base + "join.message", d.joinMessage);
            yaml.set(base + "kill.enabled", d.killEnabled);
            yaml.set(base + "kill.type", d.killType);
        }
        if (data.isEmpty()) {
            yaml.createSection("players");
        }
        return yaml.saveToString();
    }

    private void write(String content) {
        try {
            Path target = file.toPath();
            Path parent = target.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tmp = parent == null ? Path.of(file.getName() + ".tmp") : parent.resolve(file.getName() + ".tmp");
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.log(Level.SEVERE, "Не удалось сохранить players.yml", ex);
        }
    }
}
