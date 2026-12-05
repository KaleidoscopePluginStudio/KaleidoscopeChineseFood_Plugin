package ict.minesunshineone.chinesefood.recipe;

import java.util.*;
import net.momirealms.craftengine.core.item.recipe.CustomShapelessRecipe;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.plugin.config.ConfigConstants;
import net.momirealms.craftengine.core.util.Key;

/** Resolve explicitly optional cross-addon choices once, then use CE's normal shapeless recipe. */
public final class OptionalShapelessSerializer extends CustomShapelessRecipe.Serializer {
    public static final Key ID = Key.of("kaleidoscope_chinesefood:optional_shapeless");
    @Override public CustomShapelessRecipe readConfig(Key id, ConfigSection section) {
        Set<String> optional = new HashSet<>(section.getList("optional-ingredients", value -> value.getAsIdentifier().asString()));
        List<Object> ingredients = section.getNonNullValue("ingredients", ConfigConstants.ARGUMENT_LIST).getAsList(value -> {
            List<String> choices = value.getAsList(entry -> entry.getAsString());
            List<String> present = choices.stream().filter(item -> item.startsWith("#") || !optional.contains(Key.of(item).asString())
                    || CraftEngine.instance().itemManager().getBuildableItem(Key.of(item)).isPresent()).toList();
            if (present.isEmpty()) throw new IllegalArgumentException("No installed ingredient remains at " + value.path());
            return (Object) present;
        });
        if (ingredients.isEmpty()) throw new IllegalArgumentException("Optional shapeless recipes need at least one ingredient");
        Map<String, Object> copy = new LinkedHashMap<>(section.values()); copy.put("ingredients", ingredients);
        return super.readConfig(id, section.withSamePath(copy));
    }
}
