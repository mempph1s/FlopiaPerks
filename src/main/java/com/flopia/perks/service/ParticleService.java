package com.flopia.perks.service;

import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Поиск частиц по имени через реестр Paper. Поддерживаются только частицы без доп. данных. */
public final class ParticleService {

    private final Map<String, Optional<Particle>> cache = new ConcurrentHashMap<>();

    public Optional<Particle> find(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return cache.computeIfAbsent(name.toLowerCase(Locale.ROOT), ParticleService::lookup);
    }

    public void clear() {
        cache.clear();
    }

    private static Optional<Particle> lookup(String name) {
        NamespacedKey key = NamespacedKey.fromString("minecraft:" + name);
        if (key == null) {
            return Optional.empty();
        }
        Particle particle = Registry.PARTICLE_TYPE.get(key);
        if (particle == null || particle.getDataType() != Void.class) {
            return Optional.empty();
        }
        return Optional.of(particle);
    }
}
