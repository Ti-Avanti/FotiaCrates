package gg.fotia.crates.animation;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static gg.fotia.crates.animation.WorldDrawSettings.number;

public record WorldMarkerSettings(Pointer pointer, Ring ring, Map<String, Integer> pulses) {
    public record Pointer(boolean enabled, double pulseDistance, double lockDistance, double lockScale,
                          boolean rarityColor, boolean burst) {}
    public record Ring(boolean enabled, boolean rotate, double speed, boolean light, String lightColor,
                       double pulseScale, double lockScale, double burstScale, boolean rarityColor) {}

    static WorldMarkerSettings read(ConfigurationSection world) {
        String p = "scroll.pointer-animation.";
        String r = "carousel.ring-animation.";
        var counts = new HashMap<>(Map.of("epic", 2, "legendary", 2, "mythic", 3));
        var overrides = world.getConfigurationSection("rarity-pulses");
        if (overrides != null) {
            for (String key : overrides.getKeys(false)) {
                counts.put(key.toLowerCase(Locale.ROOT), Math.max(1, Math.min(3, overrides.getInt(key, 1))));
            }
        }
        return new WorldMarkerSettings(
                new Pointer(world.getBoolean(p + "enabled", true), number(world, p + "pulse-distance", .12, 0, .3),
                        number(world, p + "lock-distance", .22, 0, .32), number(world, p + "lock-scale", 1.4, 1, 2),
                        world.getBoolean(p + "rarity-color", true), world.getBoolean(p + "burst", true)),
                new Ring(world.getBoolean(r + "enabled", true), world.getBoolean(r + "rotate", true),
                        number(world, r + "rotation-speed", 1, .1, 3), world.getBoolean(r + "flowing-light", true),
                        world.getString(r + "light-color", "#FFD45A"), number(world, r + "pulse-scale", .08, 0, .25),
                        number(world, r + "lock-scale", .85, .65, 1), number(world, r + "burst-scale", 1.7, 1, 2.5),
                        world.getBoolean(r + "rarity-color", true)), Map.copyOf(counts));
    }

    int pulsesFor(String rarity) {
        return rarity == null ? 1 : pulses.getOrDefault(rarity.toLowerCase(Locale.ROOT), 1);
    }
}
