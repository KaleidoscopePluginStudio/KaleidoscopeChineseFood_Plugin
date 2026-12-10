package ict.minesunshineone.addons.effect;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.plugin.config.ConfigConstants;
import net.momirealms.craftengine.core.plugin.context.*;
import net.momirealms.craftengine.core.plugin.context.function.*;
import net.momirealms.craftengine.core.plugin.context.number.NumberProvider;
import net.momirealms.craftengine.core.plugin.context.parameter.DirectContextParameters;
import net.momirealms.craftengine.core.plugin.context.selector.PlayerSelector;
import net.momirealms.craftengine.core.registry.*;
import net.momirealms.craftengine.core.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** CE function factories also provide a shared ABI between the independent addon JARs. */
public final class CEEffectFunctions {
    private static final Set<String> NON_BENEFICIAL_ADDON_EFFECTS = Set.of(
            "kaleidoscope_grilling:heavy_metal_poisoning",
            "kaleidoscope_grilling:numb",
            "kaleidoscope_tavern:slightly_tipsy",
            "kaleidoscope_world_liquor:explosion"
    );

    private record FactoryAccess(Method binaryOwner, Method binaryEffectCategory, Method ictEffectOwner, Method ictEffectCategory) { }

    private record ProviderAccess(Method binaryApply, Method binaryActive, Method binaryRemove) { }

    private static final ClassValue<FactoryAccess> FACTORY_ACCESS = new ClassValue<>() {
        @Override
        protected FactoryAccess computeValue(Class<?> type) {
            return new FactoryAccess(
                    findPublicMethod(type, "binaryOwner"),
                    findPublicMethod(type, "binaryEffectCategory"),
                    findPublicMethod(type, "ictEffectOwner"),
                    findPublicMethod(type, "ictEffectCategory")
            );
        }
    };

    private static final ClassValue<ProviderAccess> PROVIDER_ACCESS = new ClassValue<>() {
        @Override
        protected ProviderAccess computeValue(Class<?> type) {
            return new ProviderAccess(
                    findPublicMethod(type, "ictBinaryEffectApply"),
                    findPublicMethod(type, "ictBinaryEffectActive"),
                    findPublicMethod(type, "ictBinaryEffectRemove")
            );
        }
    };

    private CEEffectFunctions() { }

    private static Method findPublicMethod(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException missing) {
            return null;
        }
    }

    private static Object invoke(Method method, Object target, String context) {
        try {
            return method.invoke(target);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(context, error);
        }
    }

    public static boolean registered(String id) {
        CommonFunctionType<?> type = BuiltInRegistries.COMMON_FUNCTION_TYPE.getValue(Key.of(id));
        if (type == null) {
            return false;
        }
        Object factory = type.factory();
        FactoryAccess access = FACTORY_ACCESS.get(factory.getClass());
        if (access.binaryOwner != null) {
            String owner = (String) invoke(access.binaryOwner, factory, "Cannot resolve custom effect provider");
            return binaryCallback(owner, true, false, false) instanceof BiFunction<?, ?, ?>;
        }
        if (access.ictEffectOwner != null) {
            String owner = (String) invoke(access.ictEffectOwner, factory, "Cannot resolve kaleidoscope effect provider");
            Plugin plugin = Bukkit.getPluginManager().getPlugin(owner);
            return plugin != null && plugin.isEnabled();
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    public static void register(LivingEffects effects) {
        for (String id : effects.supportedIds()) {
            if (BuiltInRegistries.COMMON_FUNCTION_TYPE.getValue(Key.of(id)) != null) continue;
            String owner = effects.ownerName();
            Key key = Key.of(id);
            CommonFunctionType<Apply> type = new CommonFunctionType<>(key, new Factory(owner, id, effects.category(id)));
            ((WritableRegistry<CommonFunctionType<? extends Function<Context>>>) BuiltInRegistries.COMMON_FUNCTION_TYPE)
                    .register(ResourceKey.create(Registries.COMMON_FUNCTION_TYPE.location(), key), type);
            CommonConditions.register(key, section -> new Condition<Context>() {
                @Override public boolean test(Context context) {
                    return DirectContextParameters.getOptionalLivingEntity(context)
                            .map(target -> activeOwner(owner, (LivingEntity) target.platformEntity(), id)).orElse(false);
                }
            });
        }
    }

    public static boolean active(LivingEntity player, String id) {
        CommonConditionType<?> type = BuiltInRegistries.COMMON_CONDITION_TYPE.getValue(Key.of(id));
        return type != null && type.factory().create(ConfigSection.ofRoot(Map.of()))
                .test(context(player));
    }

    public static Set<String> beneficialIds() {
        Set<String> ids = new TreeSet<>();
        for (CommonFunctionType<?> type : BuiltInRegistries.COMMON_FUNCTION_TYPE) {
            Object factory = type.factory();
            FactoryAccess access = FACTORY_ACCESS.get(factory.getClass());
            Key key = BuiltInRegistries.COMMON_FUNCTION_TYPE.getKey(type);
            if (key == null) {
                continue;
            }
            String id = key.asString();
            if (access.binaryEffectCategory != null) {
                if ("beneficial".equals(invoke(access.binaryEffectCategory, factory, "Cannot read custom effect category"))
                        && registered(id)) {
                    ids.add(id);
                }
            } else if (access.ictEffectOwner != null) {
                boolean beneficial = access.ictEffectCategory != null
                        ? "beneficial".equals(invoke(access.ictEffectCategory, factory, "Cannot read kaleidoscope effect category"))
                        : !NON_BENEFICIAL_ADDON_EFFECTS.contains(id);
                if (beneficial && registered(id)) {
                    ids.add(id);
                }
            }
        }
        return Set.copyOf(ids);
    }

    public static boolean apply(LivingEntity player, String id, int ticks, int amplifier) {
        if (!registered(id)) return false;
        CommonFunctionType<?> type = BuiltInRegistries.COMMON_FUNCTION_TYPE.getValue(Key.of(id));
        if (type == null) return false;
        Function<Context> function = type.factory().create(ConfigSection.ofRoot(Map.of("duration", ticks, "amplifier", amplifier)));
        function.run(context(player));
        return true;
    }

    @SuppressWarnings("unchecked")
    public static void removeHarmful(LivingEntity actor, String id) {
        CommonFunctionType<?> type = BuiltInRegistries.COMMON_FUNCTION_TYPE.getValue(Key.of(id));
        if (type == null) return;
        Object factory = type.factory();
        FactoryAccess access = FACTORY_ACCESS.get(factory.getClass());
        if (access.binaryEffectCategory == null || access.binaryOwner == null) return;
        if (!"harmful".equals(invoke(access.binaryEffectCategory, factory, "Cannot remove declared harmful food effect " + id))) return;
        String owner = (String) invoke(access.binaryOwner, factory, "Cannot remove declared harmful food effect " + id);
        Object handler = binaryCallback(owner, false, false, true);
        if (handler instanceof BiConsumer<?, ?>) {
            ((BiConsumer<LivingEntity, String>) handler).accept(actor, id);
        }
    }

    private static Object binaryCallback(String owner, boolean apply, boolean active, boolean remove) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(owner);
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        ProviderAccess access = PROVIDER_ACCESS.get(plugin.getClass());
        Method method = apply ? access.binaryApply : (active ? access.binaryActive : access.binaryRemove);
        if (method == null) {
            throw new IllegalStateException("Missing effect provider method on " + owner);
        }
        return invoke(method, plugin, "Cannot call effect provider " + owner);
    }

    @SuppressWarnings("unchecked")
    public static boolean activeOwner(String owner, LivingEntity target, String id) {
        Object handler = binaryCallback(owner, false, true, false);
        return handler instanceof BiFunction<?, ?, ?> && ((BiFunction<LivingEntity, String, Boolean>) handler).apply(target, id);
    }

    @SuppressWarnings("unchecked")
    private static void applyOwner(String owner, LivingEntity target, String id, int ticks, int amplifier) {
        Object handler = binaryCallback(owner, true, false, false);
        if (handler instanceof BiFunction<?, ?, ?>) ((BiFunction<LivingEntity, Map<String, Object>, Boolean>) handler).apply(target, Map.of("id", id, "duration", ticks, "amplifier", amplifier));
    }

    private static Context context(LivingEntity entity) {
        return entity instanceof Player player ? PlayerOptionalContext.of(BukkitAdaptor.adapt(player))
                : SimpleContext.of(ContextHolder.builder(DirectContextParameters.ENTITY, BukkitAdaptor.adapt(entity)).build());
    }

    private static final class Apply extends AbstractConditionalFunction<Context> {
        private final String owner;
        private final String id;
        private final NumberProvider duration;
        private final NumberProvider amplifier;
        private final PlayerSelector<Context> selector;
        Apply(List<Condition<Context>> conditions, String owner, String id, NumberProvider duration, NumberProvider amplifier, PlayerSelector<Context> selector) {
            super(conditions);
            this.owner = owner; this.id = id; this.duration = duration; this.amplifier = amplifier; this.selector = selector;
        }
        @Override protected void runInternal(Context context) {
            int ticks = duration.getInt(context), level = amplifier.getInt(context);
            if (selector == null) DirectContextParameters.getOptionalLivingEntity(context).ifPresent(target ->
                    applyOwner(owner, (LivingEntity) target.platformEntity(), id, ticks, level));
            else for (net.momirealms.craftengine.core.entity.player.Player target : selector.get(context)) {
                applyOwner(owner, (Player) target.platformPlayer(), id, ticks, level);
            }
        }
    }

    public static final class Factory extends AbstractConditionalFunction.AbstractFactory<Context, Apply> {
        private final String owner;
        private final String id;
        private final String category;
        Factory(String owner, String id, String category) { super(CommonConditions::fromConfig); this.owner = owner; this.id = id; this.category = category; }
        public String binaryOwner() { return owner; }
        public String binaryEffectCategory() { return category; }
        public Apply create(ConfigSection section) {
            return new Apply(getPredicates(section), owner, id, section.getNumber("duration", ConfigConstants.CONSTANT_TWENTY),
                    section.getNumber("amplifier", ConfigConstants.CONSTANT_ZERO), getPlayerSelector(section));
        }
    }
}
