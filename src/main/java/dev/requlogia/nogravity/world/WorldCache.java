package dev.requlogia.nogravity.world;

import dev.requlogia.nogravity.config.ConfigSnapshot;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.World;

public final class WorldCache {
    private final ConfigSnapshot config;
    private final Set<UUID> gravity = new HashSet<>();
    private final Set<UUID> water = new HashSet<>();
    private final Set<UUID> lava = new HashSet<>();

    public WorldCache(ConfigSnapshot config) {
        this.config = config;
    }

    public void add(World world) {
        UUID id = world.getUID();
        String name = world.getName();
        if (config.gravity().enabled() && !config.gravity().materials().matchesNothing()
                && config.gravity().worlds().includes(name)) {
            gravity.add(id);
        }
        if (config.water().active() && config.water().worlds().includes(name)) {
            water.add(id);
        }
        if (config.lava().active() && config.lava().worlds().includes(name)) {
            lava.add(id);
        }
    }

    public void remove(UUID id) {
        gravity.remove(id);
        water.remove(id);
        lava.remove(id);
    }

    public boolean gravity(UUID id) {
        return gravity.contains(id);
    }

    public boolean water(UUID id) {
        return water.contains(id);
    }

    public boolean lava(UUID id) {
        return lava.contains(id);
    }
}
