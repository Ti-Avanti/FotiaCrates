package gg.fotia.crates.gui;

import gg.fotia.crates.modelengine.ModelEffects;
import gg.fotia.crates.modelengine.ModelEffects.Cue;
import java.util.Map;

/** 编辑器只接受有限数值和合法的声音标识，整次输入验证通过后再写配置。 */
final class ModelEditorInput {
    private ModelEditorInput() {}

    static Map<String, Object> parse(String path, String input) {
        String text = input.strip();
        if (text.isEmpty() || text.length() > 256) throw new IllegalArgumentException();
        if (path.equals("spin") || path.equals("win")) {
            Cue cue = cue(text, false);
            String base = "sounds." + path + ".";
            return Map.of(base + "sound", cue.sound(), base + "volume", cue.volume(), base + "pitch", cue.pitch());
        }
        if (path.endsWith("-speed")) return Map.of(path, decimal(text, .1f, 5));
        if (path.endsWith(".range")) return Map.of(path, integer(text, 1, 256));
        if (path.endsWith("-delay") || path.endsWith("-duration")) return Map.of(path, integer(text, -1, 1200));
        if (path.equals("block.open-state")) {
            if (text.equals("-")) return Map.of(path + ".property", "");
            String[] values = text.split("\\s+");
            if (values.length != 4 || !values[0].matches("[a-z0-9_]+")) throw new IllegalArgumentException();
            return Map.of(path + ".property", values[0], path + ".open", values[1],
                    path + ".closed", values[2], path + ".ticks", integer(values[3], 1, 1200));
        }
        if (text.contains("<") || text.contains(">")) throw new IllegalArgumentException();
        if (path.equals("block.model.model-id") && text.equals("-")) throw new IllegalArgumentException();
        return Map.of(path, text.equals("-") ? "" : text);
    }

    static Cue cue(String text, boolean timed) {
        String[] fields = text.strip().split("\\s+");
        if (fields.length > (timed ? 4 : 3)) throw new IllegalArgumentException();
        String id = ModelEffects.soundId(fields[0]);
        if (id.isEmpty()) throw new IllegalArgumentException();
        return new Cue(id, fields.length > 1 ? decimal(fields[1], 0, 16) : 1,
                fields.length > 2 ? decimal(fields[2], .05f, 2) : 1,
                fields.length > 3 ? integer(fields[3], 0, 1200) : 0);
    }

    private static int integer(String text, int min, int max) {
        int number = Integer.parseInt(text);
        if (number < min || number > max) throw new IllegalArgumentException();
        return number;
    }

    private static float decimal(String text, float min, float max) {
        float number = Float.parseFloat(text);
        if (!Float.isFinite(number) || number < min || number > max) throw new IllegalArgumentException();
        return number;
    }
}
