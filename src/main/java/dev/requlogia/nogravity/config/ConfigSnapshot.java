package dev.requlogia.nogravity.config;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

public record ConfigSnapshot(
        boolean debug,
        Gravity gravity,
        Fluid water,
        Fluid lava,
        Map<String, String> messages
) {
    public record Gravity(boolean enabled, Worlds worlds, Materials materials) {}

    public record Fluid(boolean enabled, boolean horizontal, boolean vertical, Worlds worlds, Materials materials) {
        public boolean active() {
            return enabled && (horizontal || vertical) && !materials.matchesNothing();
        }

        public boolean blocks(BlockFace face) {
            return switch (face) {
                case UP, DOWN -> vertical;
                case NORTH, EAST, SOUTH, WEST -> horizontal;
                default -> false;
            };
        }
    }

    public enum WorldMode {
        ALL, WHITELIST, BLACKLIST, INHERIT
    }

    public record Worlds(WorldMode mode, Set<String> names) {
        public boolean includes(String name) {
            return switch (mode) {
                case ALL -> true;
                case WHITELIST -> names.contains(name.toLowerCase(Locale.ROOT));
                case BLACKLIST -> !names.contains(name.toLowerCase(Locale.ROOT));
                case INHERIT -> throw new IllegalStateException("Unresolved world filter");
            };
        }
    }

    public enum MaterialMode {
        AUTO, WHITELIST, BLACKLIST
    }

    public record Materials(MaterialMode mode, Set<Material> entries) {
        public boolean includes(Material material) {
            return switch (mode) {
                case AUTO -> true;
                case WHITELIST -> entries.contains(material);
                case BLACKLIST -> !entries.contains(material);
            };
        }

        public boolean matchesNothing() {
            return mode == MaterialMode.WHITELIST && entries.isEmpty();
        }
    }
}
