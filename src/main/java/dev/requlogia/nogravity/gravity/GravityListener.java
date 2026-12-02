package dev.requlogia.nogravity.gravity;

import dev.requlogia.nogravity.config.ConfigSnapshot.Materials;
import dev.requlogia.nogravity.world.WorldCache;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;

public final class GravityListener implements Listener {
    private final WorldCache worlds;
    private final Materials materials;

    public GravityListener(WorldCache worlds, Materials materials) {
        this.worlds = worlds;
        this.materials = materials;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFall(EntityChangeBlockEvent event) {
        if (event.getEntityType() != EntityType.FALLING_BLOCK || event.getEntity().isInWorld()) {
            return;
        }
        // At fall initiation the server proposes replacing the source with air or its fluid.
        Material replacement = event.getTo();
        if (!replacement.isAir() && replacement != Material.WATER) {
            return;
        }
        var block = event.getBlock();
        if (worlds.gravity(block.getWorld().getUID()) && materials.includes(block.getType())) {
            event.setCancelled(true);
        }
    }
}
