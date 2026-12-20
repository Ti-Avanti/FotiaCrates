package kr.toxicity.model.api.data.renderer;

import kr.toxicity.model.api.platform.PlatformEntity;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.TrackerModifier;

/**
 * Minimal compile-time stub for BetterModel 3.x. Excluded from the plugin jar.
 */
public final class ModelRenderer {

    public native kr.toxicity.model.api.tracker.DummyTracker create(kr.toxicity.model.api.platform.PlatformLocation location);
    public native java.util.Map<String, kr.toxicity.model.api.data.blueprint.BlueprintAnimation> animations();
    public native String name();

    public EntityTracker create(PlatformEntity entity, TrackerModifier modifier) {
        throw new UnsupportedOperationException("compile-time stub");
    }
}
