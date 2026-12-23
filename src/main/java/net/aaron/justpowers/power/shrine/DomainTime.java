package net.aaron.justpowers.power.shrine;

/** A monotonic, sample-derived timeline shared by server simulation, sound and rendering. */
public final class DomainTime {
    public static final int SAMPLE_RATE = 44100;
    public static final int FRAMES = 6072192;
    public static final long SECOND = 1_000_000_000L;
    public static final long FIRST = 10*SECOND;
    public static final long FULL = FRAMES*SECOND/SAMPLE_RATE;

    public enum Stage { INITIATION, ATMOSPHERE, MANIFESTATION, REVEAL, STILLNESS, ACTIVE, SURGE, FINISH, ENDED }

    /** Setup is inside the measured round trip. The device queue can still be draining after the reply. */
    public static long startDelay(long roundTrip, int setupMillis, int outputMillis) {
        if (roundTrip<0 || roundTrip>SECOND) return 0;
        long setup=Math.min(roundTrip,Math.max(0,Math.min(150,setupMillis))*1_000_000L);
        long output=Math.max(0,Math.min(250,outputMillis))*1_000_000L;
        return Math.min(300_000_000L,(roundTrip-setup)/2+setup+output);
    }

    public static long duration(int level, int secondLevelMillis) {
        return switch (level) {
            case 1 -> 60*SECOND;
            case 2 -> secondLevelMillis==0 ? 0 : Math.min(FULL,Math.max(15000,secondLevelMillis)*1_000_000L);
            case 3 -> FULL;
            default -> throw new IllegalArgumentException("Unknown domain level");
        };
    }

    public static Stage stage(long elapsed, long duration) {
        if (duration==0 || elapsed>=duration) return Stage.ENDED;
        if (elapsed<2*SECOND) return Stage.INITIATION;
        if (elapsed<5*SECOND) return Stage.ATMOSPHERE;
        if (elapsed<8*SECOND) return Stage.MANIFESTATION;
        if (elapsed<9500_000_000L) return Stage.REVEAL;
        if (elapsed<FIRST) return Stage.STILLNESS;
        if (elapsed>=duration-2*SECOND) return Stage.FINISH;
        if (elapsed>=duration-5*SECOND) return Stage.SURGE;
        return Stage.ACTIVE;
    }

    public static boolean destructive(long elapsed, long duration) {
        return elapsed>=FIRST && elapsed<duration;
    }

    /** Time slots stay anchored to the first slash. A late tick processes only the current slot. */
    public static int damagePulse(long elapsed, long duration, int intervalMillis) {
        return destructive(elapsed,duration) ? (int)((elapsed-FIRST)/(intervalMillis*1_000_000L)) : -1;
    }

    public static boolean heavy(long age, long duration) {
        return age>=duration-5*SECOND || (age-FIRST)%(4*SECOND)<1250_000_000L;
    }

    public static float ramp(double n, double start, double end) {
        float t=(float)Math.min(1, Math.max(0,(n-start)/(end-start)));
        return t*t*(3-2*t);
    }
}
