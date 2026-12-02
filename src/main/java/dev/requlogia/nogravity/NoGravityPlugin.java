package dev.requlogia.nogravity;

import dev.requlogia.nogravity.command.NoGravityCommand;
import dev.requlogia.nogravity.config.ConfigManager;
import dev.requlogia.nogravity.config.ConfigSnapshot;
import dev.requlogia.nogravity.fluid.FluidListener;
import dev.requlogia.nogravity.gravity.GravityListener;
import dev.requlogia.nogravity.world.WorldCache;
import java.io.IOException;
import java.util.Objects;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class NoGravityPlugin extends JavaPlugin implements Listener {
    private ConfigManager manager;
    private ConfigSnapshot config;
    private WorldCache worlds;
    private GravityListener gravityListener;
    private FluidListener fluidListener;

    @Override
    public void onEnable() {
        try {
            saveDefaultConfig();
            manager = new ConfigManager(this);
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException ex) {
            getLogger().severe("Could not initialize config.yml: " + ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!reloadSettings()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        var command = Objects.requireNonNull(getCommand("nogravity"));
        var handler = new NoGravityCommand(this);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        getServer().getPluginManager().registerEvents(this, this);
    }

    public boolean reloadSettings() {
        ConfigSnapshot next;
        try {
            next = manager.read();
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException ex) {
            getLogger().warning("Rejected config.yml: " + ex.getMessage());
            return false;
        }
        var cache = new WorldCache(next);
        var loaded = getServer().getWorlds();
        for (var world : loaded) {
            cache.add(world);
        }

        if (gravityListener != null) {
            HandlerList.unregisterAll(gravityListener);
            gravityListener = null;
        }
        if (fluidListener != null) {
            HandlerList.unregisterAll(fluidListener);
            fluidListener = null;
        }

        config = next;
        worlds = cache;
        var plugins = getServer().getPluginManager();
        if (next.gravity().enabled() && !next.gravity().materials().matchesNothing()) {
            gravityListener = new GravityListener(cache, next.gravity().materials());
            plugins.registerEvents(gravityListener, this);
        }
        if (next.water().active() || next.lava().active()) {
            fluidListener = new FluidListener(cache, next.water(), next.lava());
            plugins.registerEvents(fluidListener, this);
        }
        if (next.debug()) {
            getLogger().info("Loaded config.yml for " + loaded.size() + " worlds. Gravity listener: "
                    + (gravityListener != null) + ", fluid listener: " + (fluidListener != null));
        }
        return true;
    }

    public ConfigSnapshot config() {
        return config;
    }

    public WorldCache worlds() {
        return worlds;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoad(WorldLoadEvent event) {
        worlds.add(event.getWorld());
        if (config.debug()) {
            getLogger().info("Cached world " + event.getWorld().getName());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent event) {
        worlds.remove(event.getWorld().getUID());
        if (config.debug()) {
            getLogger().info("Removed cached world " + event.getWorld().getName());
        }
    }
}
