package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Registry entries live for the JVM; keep their vanilla-client wire translation for the same lifetime. */
final class ChefMetadataCompat implements AutoCloseable {
    static final String KEY_METADATA = "chinesefood:chef_metadata";

    private final Object chef;
    private final Holder<?> butcher;
    private final BiPredicate<Object, Object> callback = this::write;
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;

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
        ClassLoader serverLoader = SynchedEntityData.DataValue.class.getClassLoader();
        NativeHookInstaller.bind(serverLoader, KEY_METADATA, this.callback);
        this.agent = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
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
                        applied.set(true);
                    }
                })
                .type(named("net.minecraft.network.syncher.SynchedEntityData$DataValue"))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(Wire.class).on(named("write").and(takesArguments(1)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.get()) {
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Chef client metadata hook failed", failure.get());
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
    public void close() {
        // Registry entries live for the JVM; keep wire mapping active across plugin reloads/disables.
    }

    public static final class Wire {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object item, @Advice.FieldValue("value") Object value, @Advice.Argument(0) Object buffer) {
            if (value == null || !value.getClass().getName().endsWith(".VillagerData")) {
                return false;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_metadata");
            return callback instanceof BiPredicate mapper && mapper.test(item, buffer);
        }
    }
}
