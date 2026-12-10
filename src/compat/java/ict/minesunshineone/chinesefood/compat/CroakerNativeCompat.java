package ict.minesunshineone.chinesefood.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundSetEntityDataPacketProxy;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Direct native reads and NativeHookRegistry activeMask-gated projection hooks for Yellow Croakers. */
final class CroakerNativeCompat implements CompatBridge.CroakerNativeService {
    static final String KEY_PROJECTION = "chinesefood:croaker_projection";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface TargetClass { }

    private static final EntityDataAccessor<Byte> FLAGS;
    private static final MethodHandle PACK;

    static {
        try {
            Field field = Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Byte> flags = (EntityDataAccessor<Byte>) field.get(null);
            FLAGS = flags;
            PACK = MethodHandles.privateLookupIn(ClientboundSetEntityDataPacket.class, MethodHandles.lookup())
                    .findStatic(ClientboundSetEntityDataPacket.class, "pack",
                            MethodType.methodType(void.class, List.class, RegistryFriendlyByteBuf.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private final Object lock = new Object();
    private ClassLoader serverLoader;
    private int projectionSlot = -1;
    private Object[] boundBundle;
    private boolean projectionActive;

    @Override
    public byte flags(Object raw) {
        return ((Entity) raw).getEntityData().get(FLAGS);
    }

    @Override
    public float yaw(Object raw) {
        return ((LivingEntity) raw).yBodyRot;
    }

    @Override
    public int death(Object raw) {
        return ((LivingEntity) raw).deathTime;
    }

    @Override
    public boolean removed(Object raw) {
        return ((Entity) raw).isRemoved();
    }

    @Override
    public Object flagsPacket(int id, byte flags) {
        List<Object> data = new ArrayList<>();
        DisplayData.ItemDisplayData.SharedFlags.addEntityData(flags, data);
        return ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(id, data);
    }

    @Override
    public int packetId(Object packet) {
        return ((ClientboundSetEntityDataPacket) packet).id();
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public List<Object> values(Object packet) {
        return (List) ((ClientboundSetEntityDataPacket) packet).packedItems();
    }

    @Override
    public void write(Object buffer, int id, List<Object> values) {
        try {
            RegistryFriendlyByteBuf buf = (RegistryFriendlyByteBuf) buffer;
            buf.writeVarInt(id);
            PACK.invokeExact(values, buf);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot encode projected metadata", error);
        }
    }

    @Override
    public List<Object> hidden(List<Object> original, byte fallback) {
        byte flags = fallback;
        int index = -1;
        for (int i = 0; i < original.size(); i++) {
            SynchedEntityData.DataValue<?> value = (SynchedEntityData.DataValue<?>) original.get(i);
            if (value.id() == 0) {
                index = i;
                flags = (Byte) value.value();
                break;
            }
        }
        if ((flags & 0x20) != 0) {
            return original;
        }
        List<Object> result = new ArrayList<>(original);
        List<Object> flag = new ArrayList<>();
        DisplayData.ItemDisplayData.SharedFlags.addEntityData((byte) (flags | 0x20), flag);
        if (index < 0) {
            result.add(flag.getFirst());
        } else {
            result.set(index, flag.getFirst());
        }
        return result;
    }

    @Override
    public void setProjectionActive(boolean active) {
        synchronized (this.lock) {
            if (this.boundBundle == null || this.serverLoader == null || this.projectionSlot < 0) {
                return;
            }
            if (this.projectionActive == active) {
                return;
            }
            this.projectionActive = active;
            NativeHookInstaller.setSlotActive(this.serverLoader, this.projectionSlot, active);
        }
    }

    @Override
    public AutoCloseable installHooks(
            BooleanSupplier available,
            BooleanSupplier hasStates,
            Consumer<Object> tick,
            BiPredicate<Object, Object> metadata) {
        Class<?> codClass = EntityClassResolver.cod();
        try {
            LivingEntity.class.getDeclaredMethod("tick");
            LivingEntity.class.getDeclaredMethod("inactiveTick");
            ClientboundSetEntityDataPacket.class.getDeclaredMethod("write", RegistryFriendlyByteBuf.class);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native croaker display signatures changed", error);
        }
        ClassLoader loader = LivingEntity.class.getClassLoader();
        int slot = NativeHookInstaller.allocateSlot(loader, KEY_PROJECTION);
        Consumer<Object> boundTick = actor -> {
            if (available.getAsBoolean()) {
                tick.accept(actor);
            }
        };
        BiPredicate<Object, Object> boundMetadata = (packet, buf) ->
                hasStates.getAsBoolean() && metadata.test(packet, buf);
        Object[] bundle = new Object[] {boundTick, boundMetadata};
        synchronized (this.lock) {
            this.serverLoader = loader;
            this.projectionSlot = slot;
            this.boundBundle = bundle;
            this.projectionActive = false;
            NativeHookInstaller.bindSlot(loader, slot, bundle);
            NativeHookInstaller.setSlotActive(loader, slot, false);
        }

        Instrumentation agent = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        Set<String> targets = Set.of(
                "net.minecraft.world.entity.LivingEntity",
                "net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket");
        ResettableClassFileTransformer transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader loaderArg, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader loaderArg, JavaModule module,
                                                 boolean loaded, DynamicType dynamic) {
                        applied.add(type.getName());
                    }
                })
                .type(namedOneOf(targets.toArray(String[]::new)))
                .transform((builder, type, loaderArg, module, domain) -> type.getName().endsWith("Packet")
                        ? builder.visit(Advice.withCustomMapping()
                                .bind(HookSlot.class, slot)
                                .to(Metadata.class)
                                .on(named("write").and(takesArguments(1))))
                        : builder.visit(Advice.withCustomMapping()
                                .bind(HookSlot.class, slot)
                                .bind(TargetClass.class, codClass)
                                .to(Tick.class)
                                .on(namedOneOf("tick", "inactiveTick").and(takesArguments(0)))))
                .installOn(agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            deactivate(loader, slot, bundle);
            transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native croaker display hooks not installed", failure.get());
        }
        return () -> {
            deactivate(loader, slot, bundle);
            if (!transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
                throw new IllegalStateException("Croaker hook reset rejected");
            }
        };
    }

    private void deactivate(ClassLoader loader, int slot, Object[] bundle) {
        synchronized (this.lock) {
            if (this.boundBundle == bundle) {
                this.projectionActive = false;
                this.boundBundle = null;
            }
            NativeHookInstaller.unbindSlot(loader, slot, bundle);
        }
    }

    public static final class Tick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor,
                                @HookSlot int slot,
                                @TargetClass Class<?> codClass) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || actor == null
                    || actor.getClass() != codClass) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[0] instanceof Consumer tick) {
                tick.accept(actor);
            }
        }
    }

    public static final class Metadata {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object packet,
                                    @Advice.Argument(0) Object buffer,
                                    @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks
                    && hooks[1] instanceof BiPredicate transform
                    && transform.test(packet, buffer);
        }
    }
}
