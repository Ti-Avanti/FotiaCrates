package gg.fotia.crates.hook;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

/** 不依赖第三方 API 的可选自定义方块边界。 */
public interface CustomBlockSupport {
    CustomBlockSupport NONE = new CustomBlockSupport() {};

    static CustomBlockSupport combine(CustomBlockSupport first, CustomBlockSupport second) {
        if (first == NONE) return second;
        return new CustomBlockSupport() {
            public boolean isReady() { return first.isReady() && second.isReady(); }
            public boolean isCustomBlockItem(ItemStack item) {
                return first.isCustomBlockItem(item) || second.isCustomBlockItem(item);
            }
            public boolean isCustomBlock(Block block) {
                return first.isCustomBlock(block) || second.isCustomBlock(block);
            }
        };
    }

    default boolean isReady() { return true; }
    default boolean isCustomBlockItem(ItemStack item) { return false; }
    default boolean isCustomBlock(Block block) { return false; }
}
