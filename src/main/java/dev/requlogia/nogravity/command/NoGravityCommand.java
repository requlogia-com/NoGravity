package dev.requlogia.nogravity.command;

import dev.requlogia.nogravity.NoGravityPlugin;
import dev.requlogia.nogravity.config.ConfigSnapshot.Fluid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class NoGravityCommand implements TabExecutor {
    private static final List<String> ACTIONS = List.of("help", "reload", "status", "version");
    private static final LegacyComponentSerializer COLORS = LegacyComponentSerializer.legacyAmpersand();
    private final NoGravityPlugin plugin;

    public NoGravityCommand(NoGravityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (!ACTIONS.contains(action) || args.length > ("status".equals(action) ? 2 : 1)) {
            send(sender, "usage");
            return true;
        }
        if (!allowed(sender, action)) {
            send(sender, "no-permission");
            return true;
        }
        switch (action) {
            case "help" -> help(sender, label);
            case "reload" -> send(sender, plugin.reloadSettings() ? "reload" : "reload-failed");
            case "status" -> status(sender, args);
            case "version" -> send(sender, "version", Map.of("version", plugin.getPluginMeta().getVersion()));
            default -> throw new IllegalStateException("Unknown action " + action);
        }
        return true;
    }

    private void help(CommandSender sender, String label) {
        send(sender, "help");
        for (String action : ACTIONS) {
            if (allowed(sender, action)) {
                String suffix = "status".equals(action) ? " [world]" : "";
                sender.sendMessage("/" + label + " " + action + suffix);
            }
        }
    }

    private void status(CommandSender sender, String[] args) {
        List<World> loaded = plugin.getServer().getWorlds();
        if (args.length == 2) {
            for (World world : loaded) {
                if (world.getName().equalsIgnoreCase(args[1])) {
                    showStatus(sender, world);
                    return;
                }
            }
            send(sender, "world-not-found", Map.of("world", args[1]));
        } else if (sender instanceof Player player) {
            showStatus(sender, player.getWorld());
        } else if (loaded.isEmpty()) {
            send(sender, "no-worlds");
        } else {
            loaded.stream().sorted(Comparator.comparing(World::getName, String.CASE_INSENSITIVE_ORDER))
                    .forEach(world -> showStatus(sender, world));
        }
    }

    private void showStatus(CommandSender sender, World world) {
        var id = world.getUID();
        var cache = plugin.worlds();
        var config = plugin.config();
        send(sender, "status", Map.of(
                "world", world.getName(),
                "gravity", state(cache.gravity(id)),
                "water", fluidStatus(config.water(), cache.water(id)),
                "lava", fluidStatus(config.lava(), cache.lava(id))));
    }

    private String fluidStatus(Fluid fluid, boolean active) {
        return format("fluid-status", Map.of(
                "state", state(active),
                "horizontal", state(active && fluid.horizontal()),
                "vertical", state(active && fluid.vertical())));
    }

    private String state(boolean flag) {
        return plugin.config().messages().get(flag ? "state-on" : "state-off");
    }

    private void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    private void send(CommandSender sender, String key, Map<String, String> tokens) {
        var prefix = COLORS.deserialize(plugin.config().messages().get("prefix"));
        var message = COLORS.deserialize(format(key, tokens));
        sender.sendMessage(prefix.equals(Component.empty())
                ? message : Component.empty().append(prefix).append(Component.space()).append(message));
    }

    private String format(String key, Map<String, String> tokens) {
        String text = plugin.config().messages().get(key);
        for (var token : tokens.entrySet()) {
            text = text.replace("{" + token.getKey() + "}", token.getValue());
        }
        return text;
    }

    private boolean allowed(CommandSender sender, String action) {
        return "help".equals(action) || sender.hasPermission("nogravity." + action);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> matches = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String action : ACTIONS) {
                if (action.startsWith(prefix) && allowed(sender, action)) {
                    matches.add(action);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("status") && allowed(sender, "status")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (World world : plugin.getServer().getWorlds()) {
                String name = world.getName();
                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    matches.add(name);
                }
            }
            matches.sort(String.CASE_INSENSITIVE_ORDER);
        }
        return matches;
    }
}
