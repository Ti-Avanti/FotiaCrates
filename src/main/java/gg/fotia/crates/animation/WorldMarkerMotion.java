package gg.fotia.crates.animation;

import static gg.fotia.crates.animation.WorldDrawMotion.clamp;
import static gg.fotia.crates.animation.WorldDrawMotion.ease;

/** 与奖品共用时间轴。揭晓后的淡出占用结果页开头的十刻，不延长发奖时间。 */
final class WorldMarkerMotion {
    static final int FADE_TICKS = 10;
    record Pointer(double distance, double size) {}
    record Ring(double radius, double angle, double lightAngle) {}

    private final WorldDrawMotion time;
    private final int pulses;
    private int lastBeat = -100;

    WorldMarkerMotion(WorldDrawMotion time, int pulses) {
        this.time = time;
        this.pulses = pulses;
    }

    void beat(int tick) {
        // 快速滚动时合并过近的回弹，减速后逐件响应。
        if (tick - lastBeat >= 4) lastBeat = tick;
    }

    private double lock(int tick) {
        return clamp((tick - time.stop()) / (double) (time.reveal() - time.stop()));
    }

    private double pulse(double lock) {
        return Math.pow(Math.sin(Math.PI * lock * pulses), 2);
    }

    private double entry(int tick) {
        double t = clamp(tick / (double) Math.min(10, time.start())) - 1;
        return 1 + 2.6 * t * t * t + 1.6 * t * t;
    }

    static double fade(int age) {
        return clamp(age / (double) FADE_TICKS);
    }

    Pointer pointer(int tick, WorldMarkerSettings.Pointer config) {
        if (!config.enabled()) return new Pointer(.79, 1);
        double enter = entry(tick);
        double lock = lock(tick);
        double grab = ease(lock * 2.6);
        double burst = ease(fade(tick - time.reveal()));
        double beat = Math.cos(.5 * Math.PI * clamp((tick - lastBeat) / 3.0)) * (1 - grab);
        double distance = .79 + .68 * (1 - enter) - config.pulseDistance() * beat
                - config.lockDistance() * grab + 1.16 * burst;
        double size = (.48 + .52 * enter) * (1 + .13 * beat + (config.lockScale() - 1) * grab
                + .15 * pulse(lock)) * (1 - .45 * burst);
        return new Pointer(distance, size);
    }

    Ring ring(int tick, WorldMarkerSettings.Ring config) {
        if (!config.enabled()) return new Ring(1, 0, 0);
        double lock = lock(tick);
        double grab = ease(lock * 2.5);
        double burst = ease(fade(tick - time.reveal()));
        double radius = (.12 + .88 * entry(tick)) * (1 + config.pulseScale() * Math.sin(tick * .21) * (1 - grab));
        radius += (config.lockScale() - radius) * grab + .09 * pulse(lock);
        radius += (config.burstScale() - radius) * burst;
        // 使用实际滚动距离驱动转角，减速时流光与轮盘同步停下。
        double travel = (time.steps() - time.remaining(tick)) * config.speed();
        double angle = config.rotate() ? -(.22 * travel + .28 * entry(tick) + .16 * burst) : 0;
        return new Ring(radius, angle, -.33 * travel);
    }
}
