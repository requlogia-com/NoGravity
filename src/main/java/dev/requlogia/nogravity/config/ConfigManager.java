package dev.requlogia.nogravity.config;

import dev.requlogia.nogravity.config.ConfigSnapshot.Fluid;
import dev.requlogia.nogravity.config.ConfigSnapshot.Gravity;
import dev.requlogia.nogravity.config.ConfigSnapshot.MaterialMode;
import dev.requlogia.nogravity.config.ConfigSnapshot.Materials;
import dev.requlogia.nogravity.config.ConfigSnapshot.WorldMode;
import dev.requlogia.nogravity.config.ConfigSnapshot.Worlds;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigManager {
    private final File file;
    private final YamlConfiguration defaults = new YamlConfiguration();
    private final EnumSet<Material> gravityMaterials = EnumSet.noneOf(Material.class);

    public ConfigManager(JavaPlugin plugin) throws IOException, InvalidConfigurationException {
        file = new File(plugin.getDataFolder(), "config.yml");
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(plugin.getResource("config.yml")), StandardCharsets.UTF_8)) {
            defaults.load(reader);
        }
        for (Material material : Material.values()) {
            if (!material.name().startsWith("LEGACY_") && material.isBlock() && material.hasGravity()) {
                gravityMaterials.add(material);
            }
        }
        // These blocks also fall via FallingBlockEntity, including the brushable block variants.
        gravityMaterials.addAll(EnumSet.of(Material.DRAGON_EGG, Material.SUSPICIOUS_SAND, Material.SUSPICIOUS_GRAVEL));
    }

    public ConfigSnapshot read() throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        return new Parser(yaml).parse();
    }

    private final class Parser {
        private final YamlConfiguration yaml;

        private Parser(YamlConfiguration yaml) {
            this.yaml = yaml;
        }

        private ConfigSnapshot parse() {
            for (String path : defaults.getKeys(true)) {
                if (defaults.isConfigurationSection(path) && yaml.contains(path) && !yaml.isConfigurationSection(path)) {
                    throw invalid(path, "expected a mapping");
                }
            }
            String gravity = "block-gravity";
            String fluid = "fluid-flow";
            Worlds parent = worlds(fluid + ".worlds", null);
            return new ConfigSnapshot(
                    bool("settings.debug"),
                    new Gravity(bool(gravity + ".enabled"), worlds(gravity + ".worlds", null), materials(gravity, true)),
                    fluid(fluid + ".water", parent, bool(fluid + ".enabled")),
                    fluid(fluid + ".lava", parent, bool(fluid + ".enabled")),
                    messages()
            );
        }

        private Fluid fluid(String path, Worlds parent, boolean enabled) {
            boolean typeEnabled = bool(path + ".enabled");
            return new Fluid(enabled && typeEnabled, bool(path + ".horizontal"), bool(path + ".vertical"),
                    worlds(path + ".worlds", parent), materials(path, false));
        }

        private Worlds worlds(String path, Worlds parent) {
            WorldMode mode = mode(path + ".mode", WorldMode.class);
            Set<String> enabled = names(path + ".enabled-worlds");
            Set<String> disabled = names(path + ".disabled-worlds");
            return switch (mode) {
                case ALL -> new Worlds(mode, Set.of());
                case WHITELIST -> new Worlds(mode, enabled);
                case BLACKLIST -> new Worlds(mode, disabled);
                case INHERIT -> {
                    if (parent == null) {
                        throw invalid(path + ".mode", "INHERIT is only available for water and lava");
                    }
                    yield parent;
                }
            };
        }

        private Set<String> names(String path) {
            Set<String> names = new HashSet<>();
            for (String name : strings(path)) {
                names.add(name.trim().toLowerCase(Locale.ROOT));
            }
            return Set.copyOf(names);
        }

        private Materials materials(String module, boolean gravity) {
            String path = module + ".materials";
            MaterialMode mode = mode(path + ".mode", MaterialMode.class);
            EnumSet<Material> whitelist = blocks(path + ".whitelist");
            EnumSet<Material> blacklist = blocks(path + ".blacklist");
            if (gravity) {
                EnumSet<Material> allowed = switch (mode) {
                    case AUTO, BLACKLIST -> gravityMaterials.clone();
                    case WHITELIST -> whitelist;
                };
                if (mode == MaterialMode.BLACKLIST) {
                    allowed.removeAll(blacklist);
                }
                return new Materials(MaterialMode.WHITELIST, Collections.unmodifiableSet(allowed));
            }
            return switch (mode) {
                case AUTO -> new Materials(mode, Set.of());
                case WHITELIST -> new Materials(mode, Collections.unmodifiableSet(whitelist));
                case BLACKLIST -> new Materials(mode, Collections.unmodifiableSet(blacklist));
            };
        }

        private EnumSet<Material> blocks(String path) {
            EnumSet<Material> materials = EnumSet.noneOf(Material.class);
            for (String name : strings(path)) {
                Material material = Material.matchMaterial(name.trim());
                if (material == null || material.name().startsWith("LEGACY_") || !material.isBlock()) {
                    throw invalid(path, "unknown block material '" + name + "'");
                }
                materials.add(material);
            }
            return materials;
        }

        private Map<String, String> messages() {
            Map<String, String> messages = new HashMap<>();
            for (String key : Objects.requireNonNull(defaults.getConfigurationSection("messages")).getKeys(false)) {
                messages.put(key, string("messages." + key));
            }
            return Map.copyOf(messages);
        }

        private <E extends Enum<E>> E mode(String path, Class<E> type) {
            String value = string(path).trim().toUpperCase(Locale.ROOT);
            try {
                return Enum.valueOf(type, value);
            } catch (IllegalArgumentException ex) {
                throw invalid(path, "unknown mode '" + value + "', expected " + List.of(type.getEnumConstants()));
            }
        }

        private boolean bool(String path) {
            if (value(path) instanceof Boolean flag) {
                return flag;
            }
            throw invalid(path, "expected true or false");
        }

        private String string(String path) {
            if (value(path) instanceof String text) {
                return text;
            }
            throw invalid(path, "expected text");
        }

        private List<String> strings(String path) {
            if (value(path) instanceof List<?> list) {
                for (Object item : list) {
                    if (!(item instanceof String text) || text.isBlank()) {
                        throw invalid(path, "expected a list of non-empty strings");
                    }
                }
                return yaml.contains(path) ? yaml.getStringList(path) : defaults.getStringList(path);
            }
            throw invalid(path, "expected a list");
        }

        private Object value(String path) {
            return yaml.get(path, defaults.get(path));
        }

        private IllegalArgumentException invalid(String path, String reason) {
            return new IllegalArgumentException(path + ": " + reason);
        }
    }
}
