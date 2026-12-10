package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

final class ChefWorkplaceHooks implements AutoCloseable {
    static final String KEY_TYPE = "chinesefood:chef_poi_type";
    static final String KEY_HAS = "chinesefood:chef_poi_has";
    static final String KEY_MATCHES = "chinesefood:chef_poi_matches";
    static final String KEY_STATES = "chinesefood:chef_poi_states";

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private final Function<Object, Object> typeCallback;
    private final Function<Object, Boolean> hasCallback;
    private final BiFunction<Object, Object, Boolean> matchCallback;
    private final Function<Object, Object> statesCallback;

    ChefWorkplaceHooks(
            Function<Object, Object> typeCallback,
            Function<Object, Boolean> hasCallback,
            BiFunction<Object, Object, Boolean> matchCallback,
            Function<Object, Object> statesCallback) {
        this.typeCallback = typeCallback;
        this.hasCallback = hasCallback;
        this.matchCallback = matchCallback;
        this.statesCallback = statesCallback;
        Set<String> targets = Set.of(
                "net.minecraft.world.entity.ai.village.poi.PoiTypes",
                "net.minecraft.world.entity.ai.village.poi.PoiType");
        Class<?> typesClass;
        try {
            Class<?> state = Class.forName("net.minecraft.world.level.block.state.BlockState");
            typesClass = Class.forName("net.minecraft.world.entity.ai.village.poi.PoiTypes");
            typesClass.getDeclaredMethod("forState", state);
            typesClass.getDeclaredMethod("hasPoi", state);
            Class<?> poi = Class.forName("net.minecraft.world.entity.ai.village.poi.PoiType");
            poi.getDeclaredMethod("is", state);
            poi.getDeclaredMethod("matchingStates");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native Chef POI signatures changed", error);
        }
        this.serverLoader = typesClass.getClassLoader();
        NativeHookInstaller.bind(this.serverLoader, KEY_TYPE, typeCallback);
        NativeHookInstaller.bind(this.serverLoader, KEY_HAS, hasCallback);
        NativeHookInstaller.bind(this.serverLoader, KEY_MATCHES, matchCallback);
        NativeHookInstaller.bind(this.serverLoader, KEY_STATES, statesCallback);
        this.agent = NativeHookInstaller.instrumentation();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        this.transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module,
                                                 boolean loaded, DynamicType dynamic) {
                        applied.add(type.getName());
                    }
                })
                .type(namedOneOf(targets.toArray(String[]::new)))
                .transform((builder, type, loader, module, domain) -> type.getName().endsWith(".PoiTypes")
                        ? builder.visit(Advice.to(ForState.class).on(named("forState").and(takesArguments(1))))
                                .visit(Advice.to(Has.class).on(named("hasPoi").and(takesArguments(1))))
                        : builder.visit(Advice.to(Matches.class).on(named("is").and(takesArguments(1))))
                                .visit(Advice.to(States.class).on(named("matchingStates").and(takesArguments(0)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            unbind();
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Chef native POI hooks failed", failure.get());
        }
    }

    private void unbind() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_TYPE, this.typeCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_HAS, this.hasCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_MATCHES, this.matchCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_STATES, this.statesCallback);
    }

    @Override
    public void close() {
        unbind();
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Chef POI hook reset rejected");
        }
    }

    public static final class ForState {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object enter(@Advice.Argument(0) Object state) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_poi_type");
            return callback instanceof Function function ? function.apply(state) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Object mapped,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (mapped != null) {
                result = mapped;
            }
        }
    }

    public static final class Has {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.Argument(0) Object state) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_poi_has");
            return callback instanceof Function function ? (Boolean) function.apply(state) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean mapped, @Advice.Return(readOnly = false) boolean result) {
            if (mapped != null) {
                result = mapped;
            }
        }
    }

    public static final class Matches {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object type, @Advice.Argument(0) Object state) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_poi_matches");
            return callback instanceof BiFunction function ? (Boolean) function.apply(type, state) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean mapped, @Advice.Return(readOnly = false) boolean result) {
            if (mapped != null) {
                result = mapped;
            }
        }
    }

    public static final class States {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object enter(@Advice.This Object type) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_poi_states");
            return callback instanceof Function function ? function.apply(type) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Object mapped,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (mapped != null) {
                result = mapped;
            }
        }
    }
}
