package gg.fotia.crates.gui;

import gg.fotia.crates.animation.AnimationType;

/** 子菜单可以单独试播对应动画，不改动宝箱当前选用的类型。 */
public enum WorldDrawMenu {
    MAIN("admin_world_draw", null),
    POINTER("admin_world_pointer", AnimationType.WORLD_SCROLL),
    RING("admin_world_ring", AnimationType.WORLD_CAROUSEL);

    private final String id;
    private final AnimationType preview;

    WorldDrawMenu(String id, AnimationType preview) {
        this.id = id;
        this.preview = preview;
    }

    public String id() { return id; }
    public AnimationType previewType(AnimationType current) { return preview == null ? current : preview; }
}
