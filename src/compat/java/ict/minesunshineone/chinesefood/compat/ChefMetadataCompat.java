package ict.minesunshineone.chinesefood.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.function.BiPredicate;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.SynchedEntityData;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Registry entries live for the JVM; keep their vanilla-client wire translation for the same lifetime. */
final class ChefMetadataCompat implements AutoCloseable {
    static final String KEY_METADATA = "chinesefood:chef_metadata";
    private static final String KEY_METADATA_INSTALLED = "chinesefood:chef_metadata_installed";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface TargetClass { }

    private final Object chef;
    private final Holder<?> butcher;
    private final ClassLoader serverLoader;
    private final int slot;
    private final BiPredicate<Object, Object> callback = this::write;
    private boolean closed;

    ChefMetadataCompat() {
        ChefRegistryCompat.loadExisting();
        this.chef = ChefRegistryCompat.chefValue();
        try {
            Registry<?> professions = (Registry<?>) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
            this.butcher = (Holder<?>) RegistryCompat.getHolder(professions, IdentifierCompat.parse("minecraft:butcher"))
                    .orElseThrow();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot resolve butcher profession holder", error);
        }
        this.serverLoader = SynchedEntityData.DataValue.class.getClassLoader();
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_METADATA);
        NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.callback);
        Class<?> villagerDataClass = VillagerDataCompat.dataClass();

        synchronized (this.serverLoader) {
            if (isTransformerInstalled(this.serverLoader)) {
                return;
            }
            try {
                NativeHookInstaller.retransform(
                        KEY_METADATA,
                        named("net.minecraft.network.syncher.SynchedEntityData$DataValue"),
                        1,
                        (builder, type, loader, module, domain) ->
                                builder.visit(Advice.withCustomMapping()
                                        .bind(HookSlot.class, this.slot)
                                        .bind(TargetClass.class, villagerDataClass)
                                        .to(Wire.class)
                                        .on(named("write").and(takesArguments(1)))));
            } catch (Throwable error) {
                NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.callback);
                throw error;
            }
            NativeHookInstaller.bind(this.serverLoader, KEY_METADATA_INSTALLED, Boolean.TRUE);
        }
    }

    private static boolean isTransformerInstalled(ClassLoader serverLoader) {
        try {
            Class<?> registry = NativeHookInstaller.ensureRegistryInjected(serverLoader);
            return registry.getMethod("get", String.class).invoke(null, KEY_METADATA_INSTALLED) != null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot inspect NativeHookRegistry installation state", error);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private boolean write(Object rawItem, Object rawBuffer) {
        SynchedEntityData.DataValue<?> item = (SynchedEntityData.DataValue<?>) rawItem;
        Object value = item.value();
        if (!VillagerDataCompat.isVillagerData(value) || VillagerDataCompat.professionValue(value) != this.chef) {
            return false;
        }
        Object mapped = VillagerDataCompat.withProfession(value, this.butcher);
        EntityDataSerializer serializer = item.serializer();
        new SynchedEntityData.DataValue(item.id(), serializer, mapped).write((RegistryFriendlyByteBuf) rawBuffer);
        return true;
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.callback);
    }

    public static final class Wire {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object item,
                                    @Advice.FieldValue("value") Object value,
                                    @Advice.Argument(0) Object buffer,
                                    @HookSlot int slot,
                                    @TargetClass Class<?> dataClass) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || value == null
                    || value.getClass() != dataClass) {
                return false;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof BiPredicate mapper && mapper.test(item, buffer);
        }
    }
}
