package kr.toxicity.model.api.animation;

/**
 * Minimal compile-time stub for BetterModel 3.x. Excluded from the plugin jar.
 */
public final class AnimationModifier {

    public static final AnimationModifier DEFAULT = new AnimationModifier();
    public static final AnimationModifier DEFAULT_WITH_PLAY_ONCE = new AnimationModifier();

    public static Builder builder() { throw new UnsupportedOperationException("compile-time stub"); }
    public static final class Builder {
        public native Builder speed(float speed);
        public native Builder type(AnimationIterator.Type type);
        public native Builder start(int start);
        public native Builder end(int end);
        public native AnimationModifier build();
    }

    private AnimationModifier() {
    }
}
