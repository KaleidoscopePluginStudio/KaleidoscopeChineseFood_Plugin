package ict.minesunshineone.chinesefood.entity;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Registry entries live for the JVM; keep their vanilla-client wire translation for the same lifetime. */
public final class ChefMetadata {
    private final VillagerProfession chef;
    private final Holder<VillagerProfession> butcher;
    public final BiPredicate<Object, Object> callback = this::write;
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;

    public ChefMetadata() {
        ChefRegistry.loadExisting();
        this.chef = ChefRegistry.chef.value();
        Registry<VillagerProfession> professions = BuiltInRegistries.VILLAGER_PROFESSION;
        VillagerProfession butcherValue = professions.getValue(Identifier.parse("minecraft:butcher"));
        ResourceKey<VillagerProfession> key = professions.getResourceKey(butcherValue).orElseThrow();
        this.butcher = professions.getOrThrow(key);
        Instrumentation current;
        try { current = ByteBuddyAgent.getInstrumentation(); }
        catch (IllegalStateException missing) { current = ByteBuddyAgent.install(); }
        this.agent = current;
        var failure = new AtomicReference<Throwable>();
        var applied = new AtomicBoolean();
        this.transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded, net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.set(true); }
                })
                .type(named("net.minecraft.network.syncher.SynchedEntityData$DataValue"))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(Wire.class).on(named("write").and(takesArguments(1)))))
                .installOn(agent);
        if (failure.get() != null || !applied.get()) {
            transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Chef client metadata hook failed", failure.get());
        }
    }

    @SuppressWarnings("unchecked")
    private boolean write(Object rawItem, Object rawBuffer) {
        SynchedEntityData.DataValue<?> item = (SynchedEntityData.DataValue<?>) rawItem;
        if (!(item.value() instanceof VillagerData data) || data.profession().value() != chef) {
            return false;
        }
        VillagerData mapped = data.withProfession(butcher);
        EntityDataSerializer<VillagerData> serializer = (EntityDataSerializer<VillagerData>) item.serializer();
        new SynchedEntityData.DataValue<>(item.id(), serializer, mapped).write((RegistryFriendlyByteBuf) rawBuffer);
        return true;
    }

    public static final class Wire {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object item, @Advice.FieldValue("value") Object value, @Advice.Argument(0) Object buffer) {
            if (!(value instanceof VillagerData)) return false;
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if (plugin instanceof Function getter) {
                Object callback = getter.apply("ictChefMetadata");
                if (callback instanceof BiPredicate mapper) return mapper.test(item, buffer);
            }
            return false;
        }
    }
}
