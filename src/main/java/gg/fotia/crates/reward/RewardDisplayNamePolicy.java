package gg.fotia.crates.reward;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextDecoration;

public final class RewardDisplayNamePolicy {

    private RewardDisplayNamePolicy() {
    }

    /** 原版翻译名写入 custom_name 后会继承客户端的默认斜体，显式样式仍由物品作者决定。 */
    public static Component forIcon(Component name) {
        if (name instanceof TranslatableComponent translated
                && (translated.key().startsWith("item.minecraft.") || translated.key().startsWith("block.minecraft."))
                && name.decoration(TextDecoration.ITALIC) == TextDecoration.State.NOT_SET) {
            return name.decoration(TextDecoration.ITALIC, false);
        }
        return name;
    }

    public static String manualOverride(String displayName, boolean autoDisplayName) {
        return autoDisplayName ? null : displayName;
    }
}
