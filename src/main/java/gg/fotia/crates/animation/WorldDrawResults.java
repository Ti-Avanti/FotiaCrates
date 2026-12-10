package gg.fotia.crates.animation;

import org.bukkit.Color;
import org.bukkit.entity.ItemDisplay;

import java.util.ArrayList;
import java.util.List;

final class WorldDrawResults {
    private record Slot(ItemDisplay display, double x, double y, double scale, Color color, int start) {}
    private final WorldDrawScene scene;
    private final WorldDrawSettings settings;
    private final WorldDrawPages plan;
    private final List<Slot> slots = new ArrayList<>();
    private List<WorldDrawPages.Entry> batch;
    private int page = -1;
    private int interval;

    WorldDrawResults(WorldDrawScene scene, WorldDrawSettings settings, List<WorldDrawPrize> prizes, int pageTicks) {
        this.scene = scene;
        this.settings = settings;
        plan = new WorldDrawPages(prizes, settings.batch(), pageTicks);
    }

    int duration() { return plan.duration; }

    void tick(int elapsed) {
        int current = Math.min(plan.pages, elapsed / plan.pageTicks);
        if (page != current) show(current);
        int age = elapsed - page * plan.pageTicks;
        while (slots.size() < batch.size() && age >= slots.size() * interval) reveal(slots.size(), age);
        for (Slot slot : slots) {
            int t = age - slot.start();
            double pop = WorldDrawMotion.ease(t / 5.0);
            double pulse = 1 + .12 * Math.sin(Math.PI * Math.min(1, t / 10.0));
            if (settings.result().sparks() && t <= 12 && t % 4 == 0) {
                scene.sparks(slot.x(), slot.y(), slot.scale(), slot.color(), t);
            }
            scene.plane().item(slot.display(), slot.x(), slot.y() + .045 * Math.sin(t * .15), 0,
                    slot.scale() * (.62 + .38 * pop) * pulse, .42 * Math.sin(t * .095), t == 0);
        }
        if (age % 2 == 0) scene.updateHover();
    }

    private void show(int current) {
        page = current;
        scene.clearPage();
        slots.clear();
        batch = plan.page(page);
        interval = plan.interval(batch.size());
        boolean best = page == plan.pages;
        String subtitle = best ? settings.batch().bestFormat() : plan.pages == 1 ? "" : settings.batch().pageFormat()
                .replace("{page}", String.valueOf(page + 1)).replace("{pages}", String.valueOf(plan.pages));
        scene.heading(subtitle);
        scene.effect(best ? settings.best() : settings.reveal(), 0, batch.get(0).prize().color());
    }

    private void reveal(int i, int age) {
        var entry = batch.get(i);
        var prize = entry.prize();
        boolean best = page == plan.pages;
        double scale = settings.result().scale() * (best ? 1.12 : 1);
        if (batch.size() > 1) scale = Math.min(scale, batch.size() > 3 ? .72 : 1.05);
        int columns = Math.min(3, batch.size() - i / 3 * 3);
        double x = (i % 3 - (columns - 1) * .5) * Math.max(1.3, scale * 1.45);
        double y = batch.size() <= 3 ? 0 : (i < 3 ? .65 : -.65);
        ItemDisplay item = scene.item(prize.icon());
        scene.trackResult(item, prize.lore(), batch.size() > 1);
        WorldDrawScene.glow(item, settings.result().glow() || best ? prize.color() : null);
        slots.add(new Slot(item, x, y, scale, prize.color(), age));
        String count = entry.count() > 1 ? settings.batch().countFormat().replace("{count}", String.valueOf(entry.count())) : "";
        String label = prize.label(count);
        if (!label.isBlank()) scene.text(label, x, y + scale * .57 + .10, 0, batch.size() == 1 ? 1.25 : .8);
        if (interval > 0) scene.effect(settings.pop(), x, y, prize.color(), .85 + i * .1);
    }
}
