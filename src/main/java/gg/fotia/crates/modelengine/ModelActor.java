package gg.fotia.crates.modelengine;

/** 真实模型和仅编辑者可见的预览共享同一套动作。 */
public interface ModelActor extends AutoCloseable {
    boolean play(String clip, float speed, boolean hold);
    void idle();
    @Override default void close() { idle(); }
}
