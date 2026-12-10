package gg.fotia.crates.animation;

/** 时间以服务器刻计。滚动距离以奖品间距计，终点固定为第 0 项。 */
record WorldDrawMotion(int start, int stop, int reveal, int pageTicks, int steps) {
    // 原版世界动画的基准时长包含两秒揭晓。保留原来的滚动节奏，单独计算每页展示时间。
    private static final int ORIGINAL_REVEAL_TICKS = 40;

    static WorldDrawMotion plan(int seconds, double resultSeconds, double speed, boolean carousel) {
        int baseTicks = Math.max(3, Math.min(120, seconds)) * 20;
        int reveal = baseTicks - Math.min(baseTicks / 2, ORIGINAL_REVEAL_TICKS);
        int pageTicks = Math.max(1, (int) Math.round(resultSeconds * 20));
        int start = Math.min(reveal / 5, carousel ? 20 : 10);
        int stop = reveal - Math.min(reveal / 5, carousel ? 12 : 16);
        int steps = Math.max(5, (int) Math.round((stop - start) * (carousel ? .28 : .34) * speed));
        return new WorldDrawMotion(start, stop, reveal, pageTicks, steps);
    }

    double remaining(int tick) {
        double t = clamp((tick - start) / (double) (stop - start));
        // 前段匀速，后段以连续速度减速至零。
        double brake = .37;
        double distance = t < brake ? brake - t + (1 - brake) / 3
                : Math.pow(1 - t, 3) / (3 * (1 - brake) * (1 - brake));
        return steps * distance / (brake + (1 - brake) / 3);
    }

    // 取最接近奖品穿过中心的那一刻。减速时，最近奖品切换和真正到达中心可能相差很多刻。
    boolean crossesCenter(int tick) {
        if (tick <= start || tick >= stop) return false;
        double position = remaining(tick);
        double before = (remaining(tick - 1) + position) * .5;
        double after = (position + remaining(tick + 1)) * .5;
        return Math.floor(before) > Math.floor(after);
    }

    static double clamp(double t) { return Math.max(0, Math.min(1, t)); }
    static double ease(double t) { return 1 - Math.pow(1 - clamp(t), 3); }
    static int nearest(double remaining) { return (int) Math.round(remaining); }
    static int pageCount(int size, int perPage) { return (size + perPage - 1) / perPage; }
    int page(int tick, int count) {
        return Math.min(count - 1, Math.max(0, tick - reveal) / pageTicks);
    }
    int end(int pages) { return reveal + pages * pageTicks; }
}
