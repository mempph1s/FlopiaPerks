package com.flopia.perks.rank;

import java.util.List;

/** Привилегия (VIP / VIP+ / MVP), загруженная из config.yml. */
public record Rank(
        String id,
        String displayName,
        String permission,
        int priority,
        double scaleMin,
        double scaleMax,
        boolean particlesEnabled,
        List<String> particleTypes,
        boolean glowEnabled,
        List<String> glowColors,
        boolean joinMessage,
        boolean killEffectEnabled,
        List<String> killEffectTypes) {

    private static final double EPSILON = 1.0E-9;

    public boolean allowsScale(double value) {
        return value >= scaleMin - EPSILON && value <= scaleMax + EPSILON;
    }
}
