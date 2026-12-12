package gg.fotia.crates.key;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 只在本次主线程扣款中使用。一次读取背包，按钥匙 ID 保留原始槽位顺序。 */
final class PhysicalKeyInventory {
    private final PlayerInventory inventory;
    private final ItemStack[] contents;
    private final Map<String, List<Integer>> slots = new HashMap<>();

    PhysicalKeyInventory(PlayerInventory inventory, Function<ItemStack, String> identify) {
        this.inventory = inventory;
        contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (contents[slot] == null) continue;
            String id = identify.apply(contents[slot]);
            if (id != null) slots.computeIfAbsent(id, ignored -> new ArrayList<>()).add(slot);
        }
    }

    int count(String id) {
        int count = 0;
        for (int slot : slots.getOrDefault(id, List.of())) count += contents[slot].getAmount();
        return count;
    }

    boolean remove(String id, int amount) {
        if (amount < 0 || count(id) < amount) return false;
        for (int slot : slots.getOrDefault(id, List.of())) {
            if (amount == 0) break;
            ItemStack item = contents[slot];
            int used = Math.min(amount, item.getAmount());
            int left = item.getAmount() - used;
            ItemStack updated = left == 0 ? null : item.clone();
            if (updated != null) updated.setAmount(left);
            inventory.setItem(slot, updated);
            amount -= used;
        }
        return true;
    }
}
