package gg.fotia.crates.animation;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.particle.ParticleCompat;
import gg.fotia.crates.util.MessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** 每场动画固定在宝箱上方。观看者只改变自己的观看方向，共用同一抽奖进度。 */
final class WorldDrawScene {
    private final FotiaCrates plugin;
    private final Player owner;
    private final double rangeSquared;
    private final Location center;
    private final Location block;
    private final String playerLabel;
    private final WorldDrawPlane plane = new WorldDrawPlane();
    private final WorldDrawAudience audience;
    private final WorldDrawHover hover;
    private final Set<TextDisplay> markers = new HashSet<>();
    private final Set<Display> displays = new HashSet<>();

    WorldDrawScene(FotiaCrates plugin, Player owner, Location source, WorldDrawSettings settings, boolean preview) {
        this.plugin = plugin;
        this.owner = owner;
        block = settings.shared() && !preview && source != null ? source.toBlockLocation() : null;
        playerLabel = settings.showName() ? settings.nameFormat().replace("{player}",
                gg.fotia.basictool.bridge.PaperNickBridge.name("FotiaCrates", owner)) : "";
        rangeSquared = Math.pow(settings.range(), 2);
        center = WorldAnimationSupport.resolveOrigin(owner, source).add(0, settings.height(), 0);
        var initial = WorldDrawFacing.towards(center, owner.getEyeLocation());
        if (block != null) initial = plugin.getAnimationManager().layout().join(block, this, initial, settings.spacing());
        plane.settle();
        center.setYaw(initial.yaw());
        center.setPitch(initial.pitch());
        audience = new WorldDrawAudience(plugin, center, initial, settings.followViewer());
        hover = settings.result().hoverLore() ? new WorldDrawHover(plugin, center, audience) : null;
        refresh();
    }

    WorldDrawPlane plane() { return plane; }

    void moveTo(double x, double y) { plane.moveTo(x, y); }

    void advance(int tick) {
        plane.advance();
        // 先发送上刻的朝向，再加入新观众，确保补发发生在客户端收到实体之后。
        audience.update(displays);
        if (tick % 5 == 0) refresh();
    }

    void heading(String subtitle) {
        String title = playerLabel.isBlank() || subtitle.isBlank() ? playerLabel + subtitle : playerLabel + "\n" + subtitle;
        if (!title.isBlank()) text(title, 0, 1.97, 0, 1.13);
    }

    boolean valid() {
        return owner.isOnline() && owner.getWorld().equals(center.getWorld())
                && owner.getLocation().distanceSquared(center) <= rangeSquared
                && center.getWorld().isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4);
    }

    private void refresh() {
        Set<Player> nearby = new HashSet<>();
        if (block != null) {
            for (Player p : center.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(center) <= rangeSquared) nearby.add(p);
            }
        } else nearby.add(owner);
        audience.refresh(nearby, displays);
    }

    private Location at(WorldDrawFacing facing, double x, double y, double depth) {
        return center.clone().add(facing.offset(plane.x() + x, plane.y() + y, depth));
    }

    private <T extends Display> T spawn(Class<T> type, Consumer<T> init) {
        T d = center.getWorld().spawn(center, type, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            entity.setBillboard(Display.Billboard.FIXED);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setShadowRadius(0);
            entity.setTeleportDuration(1);
            entity.setInterpolationDuration(1);
            entity.addScoreboardTag("fotiacrates_draw");
            init.accept(entity);
        });
        displays.add(d);
        audience.show(d);
        return d;
    }

    ItemDisplay item(ItemStack item) {
        return spawn(ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            plane.item(d, 0, 0, 0, .001, 0, true);
        });
    }

    TextDisplay text(String text, double x, double y, double depth, double size) {
        return label(MessageUtil.parse(text), true, new Transformation(
                new Vector3f((float) x, (float) y, (float) -depth), new Quaternionf(),
                new Vector3f((float) size), new Quaternionf()));
    }

    TextDisplay marker(Component text, boolean shadow) {
        TextDisplay display = label(text, shadow, new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(.001f), new Quaternionf()));
        markers.add(display);
        return display;
    }

    private TextDisplay label(Component text, boolean shadow, Transformation pose) {
        return spawn(TextDisplay.class, d -> {
            d.text(text);
            d.setShadowed(shadow);
            d.setBackgroundColor(Color.fromARGB(0));
            d.setLineWidth(400);
            plane.text(d, pose);
        });
    }

    void removeMarkers() {
        for (TextDisplay marker : markers) {
            displays.remove(marker);
            plane.forget(marker);
            audience.remove(marker);
        }
        markers.clear();
    }

    static void glow(ItemDisplay d, Color color) {
        if (color != null && !color.equals(d.getGlowColorOverride())) d.setGlowColorOverride(color);
        if (d.isGlowing() != (color != null)) d.setGlowing(color != null);
    }

    void effect(WorldDrawSettings.Effect effect, double y, Color color) {
        effect(effect, 0, y, color, 1);
    }

    void effect(WorldDrawSettings.Effect effect, double x, double y, Color color, double pitch) {
        Particle particle = effect.particle().isBlank() ? null : ParticleCompat.resolveParticle(effect.particle(), null);
        double spread = effect.spread();
        audience.forEach((p, facing) -> {
            Location point = at(facing, x, y, 0);
            if (!effect.sound().isBlank() && effect.volume() > 0) {
                p.playSound(point, effect.sound(), effect.volume(), (float) Math.min(2, effect.pitch() * pitch));
            }
            if (particle == null || effect.count() == 0) return;
            if (particle.getDataType() == Void.class) {
                p.spawnParticle(particle, point, effect.count(), spread, spread, spread, .025);
            } else if (particle.getDataType() == Particle.DustOptions.class) {
                p.spawnParticle(particle, point, effect.count(), spread, spread, spread, 0,
                        new Particle.DustOptions(color, 1.15f));
            }
        });
    }

    void sparks(double x, double y, double scale, Color color, int age) {
        Particle dust = ParticleCompat.resolveParticle("DUST", null);
        if (dust == null) return;
        var options = new Particle.DustOptions(color, 1.2f);
        double radius = scale * (.34 + .43 * WorldDrawMotion.ease(age / 12.0));
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * i / 6 + age * .055;
            double px = x + Math.cos(a) * radius, py = y + Math.sin(a) * radius;
            audience.forEach((p, facing) -> p.spawnParticle(dust, at(facing, px, py, .04),
                    1, .035, .035, .035, 0, options));
        }
    }

    void trackResult(ItemDisplay item, WorldPrizeLore lore, boolean multiple) {
        if (hover != null) hover.track(item, lore, multiple);
    }

    void updateHover() {
        if (hover != null) hover.update();
    }

    void clearPage() {
        if (hover != null) hover.clear();
        displays.removeIf(display -> {
            if (markers.contains(display)) return false;
            plane.forget(display);
            audience.remove(display);
            return true;
        });
    }

    void dispose() {
        if (block != null) plugin.getAnimationManager().layout().leave(block, this);
        removeMarkers();
        clearPage();
    }
}
