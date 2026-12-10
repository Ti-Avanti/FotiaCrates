package gg.fotia.crates.animation;

import java.util.LinkedHashMap;
import java.util.List;

/** 只整理展示副本。发奖始终使用原始抽奖顺序和次数。 */
final class WorldDrawPages {
    record Entry(WorldDrawPrize prize, int count) {}

    final List<Entry> entries;
    final Entry best;
    final int pages;
    final int pageTicks;
    final int duration;
    private final WorldDrawSettings.Batch batch;

    WorldDrawPages(List<WorldDrawPrize> prizes, WorldDrawSettings.Batch batch, int pageTicks) {
        this.batch = batch;
        this.pageTicks = pageTicks;
        if (batch.merge()) {
            var merged = new LinkedHashMap<String, Entry>();
            for (var prize : prizes) merged.merge(prize.id(), new Entry(prize, 1),
                    (old, next) -> new Entry(old.prize(), old.count() + 1));
            entries = List.copyOf(merged.values());
        } else entries = prizes.stream().map(p -> new Entry(p, 1)).toList();
        pages = WorldDrawMotion.pageCount(entries.size(), batch.size());
        Entry highest = null;
        if (prizes.size() > 1 && batch.highlight()) {
            for (Entry entry : entries) {
                if (highest == null || entry.prize().rank() > highest.prize().rank()) highest = entry;
            }
        }
        best = highest;
        duration = pages * pageTicks + (best == null ? 0 : (int) Math.round(batch.seconds() * 20));
    }

    List<Entry> page(int index) {
        if (index == pages) return List.of(best);
        int start = index * batch.size();
        return entries.subList(start, Math.min(entries.size(), start + batch.size()));
    }

    int interval(int count) {
        if (count < 2) return 0;
        // 即使展示时间很短，也让最后一件至少保留半页时间。
        return Math.min((int) Math.round(batch.interval() * 20), pageTicks / (2 * (count - 1)));
    }
}
