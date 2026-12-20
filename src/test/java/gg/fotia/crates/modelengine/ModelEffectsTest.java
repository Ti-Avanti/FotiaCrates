package gg.fotia.crates.modelengine;

import gg.fotia.crates.modelengine.ModelEffects.Cue;
import gg.fotia.crates.modelengine.ModelEffects.Mode;
import gg.fotia.crates.modelengine.ModelEffects.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class ModelEffectsTest {
    @Test
    void sourcesAndTimingAreIndependent() {
        Cue original = new Cue("a:latch", 1, 1, 12);
        Cue extra = new Cue("a:bell", 1, 1, 5);
        var track = List.of(original);
        var fallback = List.of(extra);
        var auto = new Stage(Mode.AUTO, 16, fallback);
        assertEquals(track, auto.select(track));
        assertEquals(fallback, auto.select(List.of()));
        assertEquals(List.of(original, extra), new Stage(Mode.BOTH, 16, fallback).select(track));
        assertEquals(fallback, new Stage(Mode.CUSTOM, 16, fallback).select(track));
        assertTrue(new Stage(Mode.MODEL, 16, fallback).select(List.of()).isEmpty());
        assertTrue(new Stage(Mode.NONE, 16, fallback).select(track).isEmpty());
        assertEquals(6, ModelTrackLibrary.scale(original.delay(), 2));
        assertEquals(24, ModelTrackLibrary.scale(original.delay(), .5f));
        assertEquals(0, ModelTrackLibrary.scale(0, 1));
    }

    @Test
    void indexesOnlySafeFilesAndExportsOnlySoundAssets(@TempDir Path dir) throws IOException {
        Path folder = Files.createDirectory(dir.resolve("models"));
        Files.writeString(dir.resolve("outside.ogg"), "OggS test");
        Files.writeString(folder.resolve("inside.ogg"), "OggS test");
        Files.writeString(folder.resolve("box.bbmodel"), """
                {"animations":[{"name":"close","length":0.8,"animators":{"effects":{"keyframes":[
                  {"channel":"sound","time":0.4,"data_points":[{"effect":"test:end","file":"inside.ogg"}]},
                  {"channel":"sound","time":0.1,"data_points":[{"effect":"test:existing"}]},
                  {"channel":"sound","time":0,"data_points":[{"effect":"test:skip","file":"../outside.ogg"}]}
                ]}}}]}
                """);
        List<String> warnings = new ArrayList<>();
        var loader = new BlockbenchAudio(warnings::add);
        var clip = loader.load(List.of(folder)).get("box").get("close");
        assertEquals(16, clip.ticks());
        assertEquals(List.of(new Cue("test:existing", 1, 1, 2), new Cue("test:end", 1, 1, 8)), clip.sounds());
        assertEquals(1, warnings.size());
        Path zip = dir.resolve("audio.zip");
        loader.export(zip);
        try (var pack = new ZipFile(zip.toFile())) {
            assertNotNull(pack.getEntry("assets/test/sounds/fotiacrates/end.ogg"));
            assertNotNull(pack.getEntry("assets/test/sounds.json"));
            assertEquals(3, pack.size());
        }
    }
}
