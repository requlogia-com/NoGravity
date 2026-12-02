package dev.requlogia.nogravity.fluid;

import dev.requlogia.nogravity.config.ConfigSnapshot.Fluid;
import dev.requlogia.nogravity.world.WorldCache;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;

public final class FluidListener implements Listener {
    private final WorldCache worlds;
    private final Fluid water;
    private final Fluid lava;

    public FluidListener(WorldCache worlds, Fluid water, Fluid lava) {
        this.worlds = worlds;
        this.water = water;
        this.lava = lava;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        BlockFace face = event.getFace();
        // Explicit-destination events such as dragon egg teleportation use SELF.
        if (face == BlockFace.SELF) {
            return;
        }
        Block source = event.getBlock();
        var world = source.getWorld().getUID();
        Material material = source.getType();
        if (material == Material.LAVA) {
            if (worlds.lava(world) && lava.blocks(face) && lava.materials().includes(material)) {
                event.setCancelled(true);
            }
            return;
        }
        if (worlds.water(world) && water.blocks(face) && water.materials().includes(material)
                && isWaterSource(source, material)) {
            event.setCancelled(true);
        }
    }

    private boolean isWaterSource(Block block, Material material) {
        return switch (material) {
            case WATER, KELP, KELP_PLANT, SEAGRASS, TALL_SEAGRASS, BUBBLE_COLUMN -> true;
            default -> block.getBlockData() instanceof Waterlogged data && data.isWaterlogged();
        };
    }
}
