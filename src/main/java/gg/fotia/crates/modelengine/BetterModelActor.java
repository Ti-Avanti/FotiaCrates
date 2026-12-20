package gg.fotia.crates.modelengine;

import gg.fotia.crates.crate.Crate;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.tracker.Tracker;

/** 分离常驻待机和临时动作，未提供关箱动作时利用图层淡出。 */
final class BetterModelActor implements ModelActor {
    private final Tracker tracker;
    private final Crate crate;
    private final boolean preview;
    private final int fade;
    private String active = "";

    BetterModelActor(Tracker tracker, Crate crate, boolean preview, int fade) {
        this.tracker = tracker;
        this.crate = crate;
        this.preview = preview;
        this.fade = fade;
    }

    @Override public boolean play(String clip, float speed, boolean hold) {
        if (clip.isBlank()) return false;
        stop();
        String idle = crate.getModelEngineIdleAnimation();
        if (!idle.isBlank()) tracker.stopAnimation(idle);
        var type = hold ? AnimationIterator.Type.HOLD_ON_LAST : AnimationIterator.Type.PLAY_ONCE;
        var modifier = AnimationModifier.builder().type(type).speed(speed).start(0)
                .end(hold && clip.equals(crate.getModelEngineOpenAnimation()) ? fade : 0).build();
        boolean started = tracker.animate(clip, modifier);
        if (started) active = clip;
        else idle();
        return started;
    }

    private void stop() {
        if (!active.isBlank()) tracker.stopAnimation(active);
        active = "";
    }

    @Override public void idle() {
        stop();
        String idle = crate.getModelEngineIdleAnimation();
        if (!idle.isBlank()) tracker.animate(idle, AnimationModifier.DEFAULT);
    }

    @Override public void close() {
        if (preview) tracker.close();
        else idle();
    }
}
