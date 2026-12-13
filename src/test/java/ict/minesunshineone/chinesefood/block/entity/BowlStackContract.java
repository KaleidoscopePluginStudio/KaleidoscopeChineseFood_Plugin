package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.momirealms.craftengine.core.block.BlockStateVariantProvider;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.property.BooleanProperty;
import net.momirealms.craftengine.core.block.property.EnumProperty;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.registry.Holder;
import net.momirealms.craftengine.core.util.Direction;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Offline CE state matrix: every old combination must keep its model and water carrier. */
public final class BowlStackContract {
    private static final List<Direction> FACINGS = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private BowlStackContract() { }

    public static void verify(Path pack) throws Exception {
        Path config = pack.resolve("configuration");
        Map<?, ?> rack = section(yaml(config.resolve("appliance/bowl_stack.yml")), "blocks", ChineseFoodIds.BOWL_STACK);
        Map<?, ?> states = section(rack, "states");
        Map<?, ?> variants = section(states, "variants");
        Map<?, ?> helpers = section(yaml(config.resolve("item/bowl_models.yml")), "items");
        check(states.keySet().equals(Set.of("properties", "appearances", "variants")), "no state-level renderer");
        check(section(states, "properties").equals(Map.of(
                "facing", Map.of("type", "4-direction", "default", "north"),
                "waterlogged", Map.of("type", "boolean", "default", false),
                "is_wooden", Map.of("type", "boolean", "default", false))), "compact properties and defaults");
        check(ChineseFoodIds.BOWL_STACK.equals(section(rack, "behavior").get("type")), "controller binding");
        check(ChineseFoodIds.BOWL_STACK.equals(section(rack, "settings").get("item")), "rack item");
        check(variants.size() == 16 && helpers.size() == 8, "16 states and eight full models");
        check(section(states, "appearances").equals(Map.of("dry", Map.of("state", "minecraft:barrier"),
                "wet", Map.of("state", "minecraft:barrier[waterlogged=true]"))), "no generated constant renderers");
        check(section(rack, "loot").equals(Map.of("pools", List.of(Map.of("rolls", 1, "entries",
                List.of(Map.of("type", "item", "item", ChineseFoodIds.BOWL_STACK)))))), "drop the rack once");
        check(BowlStackView.CAPACITY == 3, "three bowls");
        var compact = provider(false);
        var legacy = provider(true);
        check(compact.states().size() == 16 && legacy.states().size() == 64, "CE state cardinality");
        for (var state : compact.states()) {
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            boolean wooden = state.get(state.<Boolean>getProperty("is_wooden"));
            boolean wet = state.get(state.<Boolean>getProperty("waterlogged"));
            String variant = "facing=" + facing.name().toLowerCase(Locale.ROOT) + ",is_wooden=" + wooden + ",waterlogged=" + wet;
            check(section(variants, variant).equals(wet ? Map.of("appearance", "wet", "settings", Map.of("fluid_state", "water"))
                    : Map.of("appearance", "dry")), variant);
            var base = legacy.getDefaultState();
            var old = base.with(base.<Direction>getProperty("facing"), facing)
                    .with(base.<Boolean>getProperty("is_wooden"), wooden)
                    .with(base.<Boolean>getProperty("waterlogged"), wet);
            for (int count = 0; count <= 3; count++) {
                check(BowlStackView.withInventoryCount(state, count) == state, "inventory does not rewrite a compact block");
                var frame = BowlStackView.from(state, count);
                String name = (wooden ? "wood_" : "ceramic_") + count;
                String model = "kaleidoscope_chinesefood:block/bowl_stack/" + name;
                check(frame.model().equals("show:kaleidoscope_chinesefood/bowl_stack/" + name), "correct helper");
                check(model.equals(section(helpers, frame.model()).get("model")), "helper model path");
                check(Files.isRegularFile(pack.resolve("resourcepack/assets/kaleidoscope_chinesefood/models/block/bowl_stack/" + name + ".json")), name);
                int yaw = (180 + FACINGS.indexOf(facing) * 90) % 360;
                check(Math.abs(frame.rotationY() + Math.toRadians(yaw)) < 1e-6, "old yaw for " + variant);
                check(BowlStackView.signal(count) == count * 5, "comparator " + count);
                check(BowlStackView.from(old, count).equals(frame), "stale legacy count does not feed display");
                old = BowlStackView.withInventoryCount(old, count);
                check(old.get(old.<Integer>getProperty("bowl_count")) == count, "legacy count mirror");
                check(old.get(old.<Boolean>getProperty("waterlogged")) == wet && BowlStackView.from(old, count).equals(frame),
                        "legacy mirror preserves water, material and facing");
            }
            check(BowlStackView.withInventoryCount(old, 0).get(old.<Integer>getProperty("bowl_count")) == 0, "legacy empty");
        }
    }

    private static BlockStateVariantProvider provider(boolean legacy) throws ReflectiveOperationException {
        Map<String, Property<?>> properties = new HashMap<>();
        properties.put("facing", EnumProperty.create("facing", Direction.class, FACINGS, Direction.NORTH));
        properties.put("is_wooden", BooleanProperty.create("is_wooden", false));
        properties.put("waterlogged", BooleanProperty.create("waterlogged", false));
        if (legacy) properties.put("bowl_count", IntegerProperty.create("bowl_count", 0, 3, 0));
        // CE's state constructor is package-private. Use the actual variant provider without booting Bukkit.
        var ctor = ImmutableBlockState.class.getDeclaredConstructor(Holder.Reference.class,
                BlockStateVariantProvider.class, Reference2ObjectArrayMap.class);
        ctor.setAccessible(true);
        return new BlockStateVariantProvider(null, (owner, provider, values) -> {
            try {
                return ctor.newInstance(owner, provider, values);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError(failure);
            }
        }, properties);
    }

    private static Map<?, ?> yaml(Path path) throws IOException {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        return new Yaml(new SafeConstructor(options)).load(Files.readString(path));
    }

    private static Map<?, ?> section(Map<?, ?> root, String... path) {
        for (String key : path) {
            if (!(root.get(key) instanceof Map<?, ?> nested)) throw new AssertionError("Missing section " + key);
            root = nested;
        }
        return root;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("Bowl stack: " + message);
    }
}
