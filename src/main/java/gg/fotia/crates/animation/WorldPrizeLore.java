package gg.fotia.crates.animation;

import gg.fotia.crates.reward.Reward;
import gg.fotia.crates.util.MessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 直接保留物品的富文本、空行和自定义字体，不改写发奖物品。 */
record WorldPrizeLore(Component body, String title) {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    static WorldPrizeLore read(Reward reward, ItemStack icon, String title) {
        Component body = lines(reward.getItem());
        if (body == null) body = lines(icon);
        return body == null ? null : new WorldPrizeLore(body, title);
    }

    private static Component lines(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        List<Component> lore = item.lore();
        if (lore == null || lore.isEmpty()) return null;
        Component text = Component.join(JoinConfiguration.newlines(), lore);
        return PLAIN.serialize(text).isBlank() ? null : text;
    }

    record Panel(Component text, int lineWidth, float scale, float halfWidth, float halfHeight) {}

    Panel panel(boolean multiple, int lineWidth) {
        Component text = Component.empty().decoration(TextDecoration.ITALIC, false);
        if (multiple && !title.isBlank()) text = text.append(MessageUtil.parse(title)).appendNewline();
        text = text.append(body);
        // TextDisplay 以底部中心为锚点。按原版字宽估算留白，长行由客户端换行。
        int width = 0, rows = 0;
        for (String line : PLAIN.serialize(text).split("\\R", -1)) {
            int pixels = line.codePoints().map(WorldPrizeLore::width).sum();
            width = Math.max(width, Math.min(lineWidth, pixels));
            rows += Math.max(1, (pixels + lineWidth - 1) / lineWidth);
        }
        float scale = Math.min(multiple ? .78f : .95f, 112f / Math.max(1, width));
        return new Panel(text, lineWidth, scale, width * scale / 80f, rows * 10 * scale / 80f);
    }

    private static int width(int c) {
        if (c > 255) return 9;
        return switch (c) {
            case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
            case 'l' -> 3;
            case ' ', 't', '[', ']' -> 4;
            default -> 6;
        };
    }
}
