package ict.minesunshineone.chinesefood.recipe;

import java.lang.reflect.*;

/** Source 1.21.1 master trade: one level roll sets both the native enchantment budget and price. */
final class ChefEquipmentTrade {
    private final Method random,level,access,lookup,tag,enchant,nextInt,copy;
    private final Constructor<?> cost,offer;
    private final Object emerald,enchantmentRegistry,equipmentTag;
    ChefEquipmentTrade(){try{
        var context=Class.forName("net.minecraft.world.level.storage.loot.LootContext");var source=Class.forName("net.minecraft.util.RandomSource");var stack=Class.forName("net.minecraft.world.item.ItemStack");var registry=Class.forName("net.minecraft.core.RegistryAccess");var key=Class.forName("net.minecraft.resources.ResourceKey");var nativeCost=Class.forName("net.minecraft.world.item.trading.ItemCost");
        random=context.getMethod("getRandom");level=context.getMethod("getLevel");access=Class.forName("net.minecraft.server.level.ServerLevel").getMethod("registryAccess");lookup=registry.getMethod("lookupOrThrow",key);tag=Class.forName("net.minecraft.core.HolderGetter").getMethod("get",Class.forName("net.minecraft.tags.TagKey"));nextInt=source.getMethod("nextInt",int.class);copy=stack.getMethod("copy");
        enchant=Class.forName("net.minecraft.world.item.enchantment.EnchantmentHelper").getMethod("enchantItem",source,stack,int.class,registry,java.util.Optional.class);
        cost=nativeCost.getConstructor(Class.forName("net.minecraft.world.level.ItemLike"),int.class);offer=Class.forName("net.minecraft.world.item.trading.MerchantOffer").getConstructor(nativeCost,stack,int.class,int.class,float.class);
        emerald=Class.forName("net.minecraft.world.item.Items").getField("EMERALD").get(null);enchantmentRegistry=Class.forName("net.minecraft.core.registries.Registries").getField("ENCHANTMENT").get(null);equipmentTag=Class.forName("net.minecraft.tags.EnchantmentTags").getField("ON_TRADED_EQUIPMENT").get(null);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Native Chef equipment bindings changed",error);}}
    Object create(Object context,Object result,int basePrice,int uses,int xp,float multiplier){try{
        Object rng=random.invoke(context),registry=access.invoke(level.invoke(context));int budget=5+(int)nextInt.invoke(rng,15);
        Object allowed=tag.invoke(lookup.invoke(registry,enchantmentRegistry),equipmentTag);
        Object enchanted=enchant.invoke(null,rng,copy.invoke(result),budget,registry,allowed);
        return offer.newInstance(cost.newInstance(emerald,Math.min(basePrice+budget,64)),enchanted,uses,xp,multiplier);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot generate source master Chef offer",error);}}
}
