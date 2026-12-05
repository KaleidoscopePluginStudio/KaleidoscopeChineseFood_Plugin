package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerBucketFishEvent;
import org.bukkit.persistence.PersistentDataType;

/** Native cod owns schooling, movement, persistence and bucket/dispenser transactions. */
public final class YellowCroakers implements Listener {
    public static final String ID="kaleidoscope_chinesefood:yellow_croaker";
    public static final NamespacedKey MARK=NamespacedKey.fromString(ID);
    public static boolean isYellow(Entity entity){return entity instanceof Cod&&entity.getPersistentDataContainer().getOrDefault(MARK,PersistentDataType.INTEGER,0)==1;}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void capture(PlayerBucketFishEvent event){
        if(!isYellow(event.getEntity()))return;
        if(!Bukkit.isOwnedByCurrentRegion(event.getPlayer())||!Bukkit.isOwnedByCurrentRegion(event.getEntity())){event.setCancelled(true);return;}
        var result=Item.byId(Key.of(ID+"_bucket"));if(result==null||result.isEmpty()){event.setCancelled(true);return;}
        var nativeBucket=ItemStackUtils.wrap(event.getEntityBucket());
        for(String component:new String[]{"minecraft:bucket_entity_data","minecraft:custom_name"})if(nativeBucket.hasComponent(component))result.setExactComponent(component,nativeBucket.getExactComponent(component));
        var replacement=ItemStackUtils.getBukkitStack(result);var output=event.getEntityBucket();
        output.setType(replacement.getType());output.setItemMeta(replacement.getItemMeta());output.setAmount(1);
    }
    @EventHandler(priority=EventPriority.LOWEST) public void death(EntityDeathEvent event){
        if(!isYellow(event.getEntity()))return;
        var result=Item.byId(Key.of(ID));if(result==null||result.isEmpty())return;
        // Native cod already rolls the same independent 5% bone-meal pool; retain it and other plugins' drops.
        var drops=event.getDrops();for(int i=0;i<drops.size();i++){
            var drop=drops.get(i);
            if((drop.getType()==Material.COD||drop.getType()==Material.COOKED_COD)&&!drop.hasItemMeta())drops.set(i,ItemStackUtils.getBukkitStack(result.copyWithCount(drop.getAmount())));
        }
    }
}
