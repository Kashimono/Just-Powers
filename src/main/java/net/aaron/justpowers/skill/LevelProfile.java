package net.aaron.justpowers.skill;

/** Immutable balance snapshot. A zero duration means that a future tier is unconfigured. */
public record LevelProfile(int level, double damage, int energy, int cooldownTicks, int radius,
                           long durationNanos, double penetration, int intervalMillis, int mobHitIntervalMillis,
                           float intensity) {
    public LevelProfile {
        if (level<1 || damage<0 || energy<0 || cooldownTicks<0 || radius<1 || durationNanos<0
                || penetration<0 || intervalMillis<1 || mobHitIntervalMillis<1 || intensity<0)
            throw new IllegalArgumentException("Invalid skill level settings");
    }
}
