package ict.minesunshineone.chinesefood.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

final class ChefWorkplaceHooks implements AutoCloseable {
    static final String KEY_WORKPLACE = "chinesefood:chef_workplace";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    private final NativeHookInstaller.InstalledHook hook;
    private final ClassLoader serverLoader;
    private final int slot;
    private final Object[] bundle;
    private boolean active;
    private boolean closed;

    ChefWorkplaceHooks(
            Function<Object, Object> typeCallback,
            Function<Object, Boolean> hasCallback,
            BiFunction<Object, Object, Boolean> matchCallback,
            Function<Object, Object> statesCallback) {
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
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_WORKPLACE);
        this.bundle = new Object[] {typeCallback, hasCallback, matchCallback, statesCallback};
        NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.bundle);
        NativeHookInstaller.setSlotActive(this.serverLoader, this.slot, false);
        int boundSlot = this.slot;

        try {
            this.hook = NativeHookInstaller.retransform(
                    KEY_WORKPLACE,
                    namedOneOf(targets.toArray(String[]::new)),
                    targets.size(),
                    (builder, type, loader, module, domain) -> type.getName().endsWith(".PoiTypes")
                            ? builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(ForState.class)
                                            .on(named("forState").and(takesArguments(1))))
                                    .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Has.class)
                                            .on(named("hasPoi").and(takesArguments(1))))
                            : builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Matches.class)
                                            .on(named("is").and(takesArguments(1))))
                                    .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(States.class)
                                            .on(named("matchingStates").and(takesArguments(0)))));
        } catch (Throwable error) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
            throw error;
        }
    }

    synchronized void setActive(boolean active) {
        if (this.closed || this.active == active) {
            return;
        }
        this.active = active;
        NativeHookInstaller.setSlotActive(this.serverLoader, this.slot, active);
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.active = false;
        NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
        this.hook.close();
    }

    public static final class ForState {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object enter(@Advice.Argument(0) Object state, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[0] instanceof Function function ? function.apply(state) : null;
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
        public static Boolean enter(@Advice.Argument(0) Object state, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[1] instanceof Function function ? (Boolean) function.apply(state) : null;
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
        public static Boolean enter(@Advice.This Object type, @Advice.Argument(0) Object state, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[2] instanceof BiFunction function
                    ? (Boolean) function.apply(type, state)
                    : null;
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
        public static Object enter(@Advice.This Object type, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[3] instanceof Function function ? function.apply(type) : null;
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
