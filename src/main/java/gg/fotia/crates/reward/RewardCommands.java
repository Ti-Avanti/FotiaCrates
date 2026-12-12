package gg.fotia.crates.reward;

import gg.fotia.crates.FotiaCrates;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 选中奖励后先检查所有命令。发放时再次检查，处理动画期间命令失效的情况。 */
public final class RewardCommands {
    private RewardCommands() {}

    public static boolean available(Player player, Reward reward) {
        var commands = reward.getCommands();
        if (commands.isEmpty()) return true;
        try {
            prepare(player, commands);
            return true;
        } catch (IllegalArgumentException e) {
            FotiaCrates.getInstance().getLogger().warning("Invalid reward command for " + reward.getId() + ": " + e.getMessage());
            return false;
        }
    }

    private static List<String> prepare(Player player, List<String> commands) {
        var result = new ArrayList<String>(commands.size());
        for (String line : commands) {
            if (line == null || line.isBlank()) continue;
            String text = line.strip().replace("%player%", player.getName()).replace("{player}", player.getName());
            if (text.startsWith("/")) text = text.substring(1).stripLeading();
            String label = text.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
            if (label.isEmpty() || Bukkit.getCommandMap().getCommand(label) == null) {
                throw new IllegalArgumentException("Unknown command: " + label);
            }
            result.add(text);
        }
        return result;
    }

    static void deliver(Player player, List<String> commands, List<ItemStack> items, boolean commandsFirst) {
        var delivery = FotiaCrates.getInstance().getRewardItemDeliveryService();
        if (commands.isEmpty()) {
            delivery.deliver(player, items);
            return;
        }
        List<String> parsed = prepare(player, commands);
        if (!commandsFirst) delivery.deliver(player, items);
        try {
            for (String command : parsed) {
                if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)) {
                    throw new IllegalStateException("Command rejected: " + command.split(" ", 2)[0]);
                }
            }
            if (commandsFirst) delivery.deliver(player, items);
        } catch (RuntimeException ex) {
            // 外部命令可能已经修改了余额或权限，整份重放可能导致重复到账。
            throw new UncertainDelivery(ex);
        }
    }

    public static final class UncertainDelivery extends RuntimeException {
        private UncertainDelivery(RuntimeException cause) { super(cause); }
    }
}
