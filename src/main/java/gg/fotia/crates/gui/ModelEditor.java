package gg.fotia.crates.gui;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import gg.fotia.crates.modelengine.ModelEffects;
import gg.fotia.crates.modelengine.ModelEffects.Cue;
import gg.fotia.crates.modelengine.ModelPlayback;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.*;

public final class ModelEditor {
    private static final String MAIN = "admin_model_edit", SOUNDS = "admin_model_sounds",
            STAGE = "admin_model_sound", SELECT = "admin_model_select", MODEL = "block.model.";
    private record Page(String gui, boolean close, String field, int page) {
        Page(String id) { this(id, false, "", 0); }
        Page move(int offset) { return new Page(gui, close, field, page + offset); }
        String path() { return MODEL + "sounds." + (close ? "close." : "open."); }
        ModelEffects.Stage stage(Crate c) { return close ? c.modelEffects().close() : c.modelEffects().open(); }
        Page parent() { return new Page(field.equals("sounds.model-id") ? SOUNDS : MAIN); }
    }

    private final FotiaCrates plugin;
    private final GuiConfigManager configs;
    private final GuiRenderSupport render;

    ModelEditor(FotiaCrates plugin, GuiConfigManager configs, GuiRenderSupport render) {
        this.plugin = plugin;
        this.configs = configs;
        this.render = render;
    }

    private ModelPlayback playback() { return plugin.getCratePresentationManager().models(); }
    public void open(Player player, Crate crate) { show(player, crate, new Page(MAIN)); }
    public void sounds(Player player, Crate crate) { show(player, crate, new Page(SOUNDS)); }

    private void show(Player player, Crate crate, Page page) {
        if (crate == null) { plugin.getGuiManager().openAdminGui(player); return; }
        var config = configs.getGuiConfig(page.gui);
        if (config == null) { message(player, "failed"); return; }
        var holder = new CrateGuiHolder(GuiType.ADMIN_CRATE_EDIT, crate);
        var values = values(player, crate, page);
        List<String> rows = rows(crate, page);
        var slots = config.getContentSlots();
        int size = Math.max(1, slots.size());
        int pages = Math.max(1, (rows.size() + size - 1) / size);
        int index = Math.max(0, Math.min(page.page, pages - 1));
        values.put("{page}", (index + 1) + "/" + pages);
        holder.setData("model_page", page.move(index - page.page));
        var inventory = render.createConfiguredInventory(page.gui, holder, page.gui, 54, values);
        render.placeFixedItemsWithPlaceholders(inventory, config, player, crate, values);
        var item = config.getItemByAction("entry");
        if (item != null) {
            holder.setData("model_rows", rows);
            for (int i = 0; i < slots.size(); i++) {
                int row = index * size + i;
                values.put("{entry}", row < rows.size() ? rows.get(row) : "");
                inventory.setItem(slots.get(i), row < rows.size() ? render.buildConfiguredItem(item, values) : null);
            }
        }
        player.openInventory(inventory);
    }

    private List<String> rows(Crate crate, Page page) {
        if (page.gui.equals(STAGE)) return page.stage(crate).effects().stream()
                .map(c -> c.sound() + "  " + c.volume() + " / " + c.pitch() + " / " + c.delay() + "t").toList();
        if (!page.gui.equals(SELECT)) return List.of();
        var library = playback().tracks();
        boolean models = page.field.endsWith("model-id");
        Set<String> entries = new HashSet<>(models ? library.models() : library.animations(crate.getModelEngineId()));
        if (!page.field.equals("sounds.model-id"))
            entries.addAll(plugin.getModelEngineManager().betterModelEntries(models ? null : crate.getModelEngineId()));
        return entries.stream().sorted().toList();
    }

    private Map<String, String> values(Player player, Crate crate, Page page) {
        var fx = crate.modelEffects();
        var ce = crate.getCraftEngine();
        var tracks = playback().tracks();
        var v = new HashMap<String, String>();
        v.put("{model}", crate.getModelEngineId());
        v.put("{enabled}", label(player, crate.isBetterModelEnabled() ? "yes" : "no"));
        v.put("{attached}", label(player, fx.attachToCraftEngine() ? "yes" : "no"));
        v.put("{hold}", label(player, fx.hold() ? "yes" : "no"));
        v.put("{ce}", ce.id());
        v.put("{property}", ce.property().isEmpty() ? "—" : ce.property() + " " + ce.open() + " " + ce.closed() + " " + ce.ticks());
        v.put("{idle}", crate.getModelEngineIdleAnimation());
        v.put("{open}", tracks.name(crate, false));
        v.put("{close}", tracks.name(crate, true));
        v.put("{close_mode}", fx.closeMode().name());
        v.put("{open_speed}", String.valueOf(fx.openSpeed()));
        v.put("{close_speed}", String.valueOf(fx.closeSpeed()));
        v.put("{open_time}", timing(crate.getModelEngineOpenDelay(), tracks.duration(crate, false)));
        v.put("{close_time}", timing(fx.closeDuration(), tracks.duration(crate, true)));
        v.put("{source}", fx.soundModel().isBlank() ? "AUTO" : fx.soundModel());
        v.put("{spin}", fx.spin() + " " + crate.getSpinVolume() + " " + crate.getSpinPitch());
        v.put("{win}", fx.win() + " " + crate.getWinVolume() + " " + crate.getWinPitch());
        v.put("{open_mode}", fx.open().mode().name());
        v.put("{close_sound_mode}", fx.close().mode().name());
        v.put("{stage}", label(player, page.close ? "close" : "open"));
        v.put("{mode}", page.stage(crate).mode().name());
        v.put("{range}", String.valueOf(page.stage(crate).range()));
        v.put("{open_count}", String.valueOf(tracks.track(crate, false).size()));
        v.put("{close_count}", String.valueOf(tracks.track(crate, true).size()));
        var cues = tracks.track(crate, page.close);
        for (int i = 0; i < 4; i++) {
            v.put("{track" + i + "}", i < cues.size() ? cues.get(i).delay() + "t " + cues.get(i).sound() : "—");
        }
        v.put("{field}", page.field);
        return v;
    }

    private static String timing(int configured, int actual) {
        return (configured == -1 ? "AUTO" : configured + "t") + " → " + actual + "t";
    }

    private String label(Player player, String key) {
        return plugin.getLanguageManager().getRawMessage(player, "model-editor-" + key);
    }
    private void message(Player player, String key) { plugin.getLanguageManager().send(player, "model-editor-" + key); }

    public boolean click(Player player, CrateGuiHolder holder, InventoryClickEvent event) {
        Page page = holder.getData("model_page");
        if (page == null) return false;
        Crate c = plugin.getCrateManager().getCrate(holder.getCrate().getId());
        if (c != holder.getCrate()) { show(player, c, page); return true; }
        int slot = event.getRawSlot();
        var slots = configs.getGuiConfig(page.gui).getContentSlots();
        List<String> entries = holder.getData("model_rows");
        if (entries != null && slots.contains(slot)) {
            int row = slots.indexOf(slot) + page.page * slots.size();
            if (row < entries.size()) {
                if (page.gui.equals(SELECT)) save(player, c, page.parent(), Map.of(MODEL + page.field, entries.get(row)));
                else if (event.isShiftClick() && event.isRightClick()) editCue(player, c, page, row, null);
                else if (event.isRightClick()) {
                    Cue cue = page.stage(c).effects().get(row);
                    player.playSound(player.getLocation(), cue.sound(), cue.volume(), cue.pitch());
                } else input(player, c, page, "cue", "", row);
            }
            return true;
        }
        String key = render.getConfiguredAction(page.gui, slot);
        if (key == null) return true;
        var fx = c.modelEffects();
        switch (key) {
            case "back" -> {
                switch (page.gui) {
                    case MAIN -> plugin.getGuiManager().openCrateEditGui(player, c);
                    case STAGE -> sounds(player, c);
                    default -> show(player, c, page.parent());
                }
            }
            case "next", "prev" -> show(player, c, page.move(key.equals("prev") ? -1 : 1));
            case "sounds" -> sounds(player, c);
            case "enabled" -> save(player, c, page, Map.of(MODEL + "enabled", !c.isBetterModelEnabled(), MODEL + "provider", "bettermodel"));
            case "attach-to-craftengine" -> save(player, c, page, Map.of(MODEL + key, !fx.attachToCraftEngine()));
            case "hold-open" -> save(player, c, page, Map.of(MODEL + key, !fx.hold()));
            case "close-mode" -> save(player, c, page, Map.of(MODEL + key, cycle(fx.closeMode(), event.isRightClick())));
            case "model-id", "idle-animation", "open-animation", "close-animation", "sounds.model-id" -> {
                if (event.isRightClick()) input(player, c, page, "name", MODEL + key, -1);
                else show(player, c, new Page(SELECT, false, key, 0));
            }
            case "open-speed", "close-speed" -> input(player, c, page, "speed", MODEL + key, -1);
            case "open-delay", "close-duration" -> input(player, c, page, "ticks", MODEL + key, -1);
            case "ce-state" -> input(player, c, page, "ce", "block.open-state", -1);
            case "manual" -> input(player, c, page.parent(), "name", MODEL + page.field, -1);
            case "spin", "win" -> input(player, c, page, "reward", key, -1);
            case "open", "close" -> show(player, c, new Page(STAGE, key.equals("close"), "", 0));
            case "mode" -> save(player, c, page, Map.of(page.path() + key, cycle(page.stage(c).mode(), event.isRightClick())));
            case "range" -> input(player, c, page, "range", page.path() + key, -1);
            case "add" -> input(player, c, page, "cue", "", -1);
            case "copy" -> {
                String target = MODEL + "sounds." + (page.close ? "open" : "close") + ".";
                var stage = page.stage(c);
                if (event.isShiftClick() && event.isLeftClick()) save(player, c, page, Map.of(target + "mode", stage.mode().name(),
                        target + "range", stage.range(), target + "effects", stage.effects().stream().map(Cue::serialize).toList()));
            }
            case "preview", "listen" -> {
                if (playback().preview(player, c, key.equals("preview"), page.close)) player.closeInventory();
                else message(player, key.equals("preview") ? "no-model" : "silent");
            }
        }
        return true;
    }

    private static String cycle(Enum<?> current, boolean backwards) {
        var values = current.getDeclaringClass().getEnumConstants();
        return values[Math.floorMod(current.ordinal() + (backwards ? -1 : 1), values.length)].name();
    }

    private void input(Player player, Crate crate, Page page, String kind, String path, int row) {
        message(player, "input-" + kind);
        plugin.getGuiManager().startInputSession(player, "model_editor", crate.getId(), (p, text, data) -> {
            Crate current = plugin.getCrateManager().getCrate(crate.getId());
            if (current != crate || "cancel".equalsIgnoreCase(text)) { show(p, current, page); return; }
            try {
                if (kind.equals("cue")) editCue(p, crate, page, row, ModelEditorInput.cue(text, true));
                else save(p, crate, page, ModelEditorInput.parse(path, text));
            } catch (IllegalArgumentException invalid) {
                message(p, "invalid");
                show(p, crate, page);
            }
        });
    }

    private void editCue(Player player, Crate crate, Page page, int row, Cue cue) {
        var list = new ArrayList<>(page.stage(crate).effects());
        if (cue == null) list.remove(row);
        else if (row >= 0) list.set(row, cue);
        else if (list.size() < 64) list.add(cue);
        else { message(player, "limit"); show(player, crate, page); return; }
        save(player, crate, page, Map.of(page.path() + "effects", list.stream().map(Cue::serialize).toList()));
    }

    private void save(Player player, Crate crate, Page page, Map<String, Object> values) {
        if (!plugin.getCrateManager().updateModelOptions(crate.getId(), values)) message(player, "failed");
        show(player, plugin.getCrateManager().getCrate(crate.getId()), page);
    }
}
