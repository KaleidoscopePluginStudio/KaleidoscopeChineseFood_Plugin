package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.entity.LanternMotion;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Location;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Direct native lantern movement & dispenser hooks via NativeHookRegistry. */
final class LanternCompat implements CompatBridge.LanternService {
    static final String KEY_DISPENSE = "chinesefood:lantern_dispense";

    private static final EntityDimensions SIZE = EntityDimensions.fixed(0.5f, 1.0f);
    private static final MethodHandle DIMENSIONS;
    private static final MethodHandle BOX;

    static {
        try {
            MethodHandles.Lookup privateEntity = MethodHandles.privateLookupIn(Entity.class, MethodHandles.lookup());
            DIMENSIONS = privateEntity.findSetter(Entity.class, "dimensions", EntityDimensions.class);
            BOX = privateEntity.findVirtual(Entity.class, "makeBoundingBox", MethodType.methodType(AABB.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @Override
    public void geometry(Object raw) {
        try {
            Entity entity = (Entity) raw;
            DIMENSIONS.invokeExact(entity, SIZE);
            entity.noPhysics = false;
            entity.blocksBuilding = true;
            entity.setBoundingBox((AABB) BOX.invokeExact(entity));
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot apply lantern dimensions", error);
        }
    }

    @Override
    public void velocity(Object raw, double x, double y, double z) {
        ((Entity) raw).setDeltaMovement(x, y, z);
    }

    @Override
    public void move(Object raw, double riseSpeed) {
        Entity entity = (Entity) raw;
        Vec3 velocity = entity.getDeltaMovement();
        double x = velocity.x;
        double y = LanternMotion.accelerate(velocity.y, riseSpeed);
        double z = velocity.z;
        entity.setDeltaMovement(x, y, z);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        velocity = entity.getDeltaMovement();
        x = velocity.x;
        y = velocity.y;
        z = velocity.z;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextFloat() < 0.05f) {
            x += (random.nextFloat() - 0.5f) * 0.02;
            z += (random.nextFloat() - 0.5f) * 0.02;
        }
        entity.setDeltaMovement(x * 0.95, y * 0.98, z * 0.95);
    }

    @Override
    public boolean removeBlock(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        return level.removeBlock(new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), false);
    }

    @Override
    public void launchSound(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        level.levelEvent(1009, new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), 0);
    }

    @Override
    public Location source(Object rawSource) {
        BlockSource source = (BlockSource) rawSource;
        BlockPos pos = source.pos();
        return new Location(source.level().getWorld(), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public Object blockEntity(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        return level.getBlockEntity(new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()));
    }

    @Override
    public Object sourceItem(Object rawSource, int slot) {
        return ((BlockSource) rawSource).blockEntity().getItem(slot);
    }

    @Override
    public boolean sourceOwns(Object rawSource, Object stack, int slot) {
        BlockSource source = (BlockSource) rawSource;
        return source.blockEntity() == source.level().getBlockEntity(source.pos())
                && source.blockEntity().getItem(slot) == stack;
    }

    @Override
    public int sourceSlot(Object source, Object stack) {
        for (int slot = 0; slot < 9; slot++) {
            if (sourceOwns(source, stack, slot)) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public void consume(Object raw) {
        ((ItemStack) raw).shrink(1);
    }

    @Override
    public AutoCloseable installDispenserHooks(BooleanSupplier enabled, BiFunction<Object, Object, Object> dispense) {
        Class<?> behaviorClass;
        try {
            behaviorClass = Class.forName("net.minecraft.core.dispenser.DefaultDispenseItemBehavior");
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Native dispenser API changed", error);
        }
        ClassLoader serverLoader = behaviorClass.getClassLoader();
        BiFunction<Object, Object, Object> bound = (source, stack) ->
                enabled.getAsBoolean() ? dispense.apply(source, stack) : null;
        NativeHookInstaller.bind(serverLoader, KEY_DISPENSE, bound);

        Instrumentation instrumentation = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
        ResettableClassFileTransformer transformer = new AgentBuilder.Default()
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
                        applied.set(true);
                    }
                })
                .type(named("net.minecraft.core.dispenser.DefaultDispenseItemBehavior"))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(Dispense.class).on(named("dispense").and(takesArguments(2)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.get()) {
            NativeHookInstaller.unbind(serverLoader, KEY_DISPENSE, bound);
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native lantern dispenser hook not installed", failure.get());
        }
        return () -> {
            NativeHookInstaller.unbind(serverLoader, KEY_DISPENSE, bound);
            if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
                throw new IllegalStateException("Native lantern dispenser reset rejected");
            }
        };
    }

    public static final class Dispense {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object enter(@Advice.Argument(0) Object source, @Advice.Argument(1) Object stack) {
            Object callback = NativeHookRegistry.get("chinesefood:lantern_dispense");
            return callback instanceof BiFunction dispense ? dispense.apply(source, stack) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Object replacement,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (replacement != null) {
                result = replacement;
            }
        }
    }
}
