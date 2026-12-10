package ict.minesunshineone.addons.item;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.plugin.context.*;
import net.momirealms.craftengine.core.plugin.context.function.Function;
import net.momirealms.craftengine.core.plugin.context.parameter.DirectContextParameters;
import net.momirealms.craftengine.core.util.Cancellable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/** Same CE consume context as its player listener, with ENTITY fallback for non-player consumers. */
public final class ConsumptionFunctions {
    private static final ClassValue<Method> NESTED_HANDLER = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("ictNestedFoodHandler");
            } catch (NoSuchMethodException unrelated) {
                return null;
            }
        }
    };

    private ConsumptionFunctions() { }
    public static boolean run(LivingEntity target, ItemStack food) {
        var item = ItemStackUtils.wrap(food.clone());
        var definition = item.getDefinitionOrNull();
        if (definition == null) return true;
        boolean[] cancelled = {false};
        var builder = ContextHolder.builder(DirectContextParameters.ITEM_IN_HAND, item,
                DirectContextParameters.EVENT, Cancellable.of(() -> cancelled[0], value -> cancelled[0] = value),
                DirectContextParameters.HAND, target.getActiveItemHand() == EquipmentSlot.OFF_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        var player = target instanceof Player actor ? BukkitAdaptor.adapt(actor) : null;
        Context context;
        if (player != null) context = PlayerOptionalContext.of(player, builder.withParameter(DirectContextParameters.PLAYER, player).build());
        else context = SimpleContext.of(builder.withParameter(DirectContextParameters.ENTITY, BukkitAdaptor.adapt(target)).build());
        Function.execute(context, definition.eventFunctions(EventTrigger.CONSUME));
        return !cancelled[0];
    }
    @SuppressWarnings("unchecked")
    public static void nestedProfiles(LivingEntity target, ItemStack food) {
        for (org.bukkit.plugin.Plugin plugin : org.bukkit.Bukkit.getPluginManager().getPlugins()) {
            if (!plugin.isEnabled() || !plugin.getName().startsWith("Kaleidoscope")) continue;
            Method method = NESTED_HANDLER.get(plugin.getClass());
            if (method == null) continue;
            try {
                Object handler = method.invoke(plugin);
                if (handler instanceof java.util.function.BiConsumer<?, ?>) ((java.util.function.BiConsumer<LivingEntity, ItemStack>) handler).accept(target, food);
            } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot dispatch nested food to " + plugin.getName(), error); }
        }
    }
}
