package ict.minesunshineone.chinesefood.bootstrap;

import io.papermc.paper.plugin.bootstrap.*;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import ict.minesunshineone.addons.bootstrap.SourceDataBootstrap;

public final class ChineseFoodBootstrap implements PluginBootstrap {
    @Override public void bootstrap(BootstrapContext context){
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY,event->ChefRegistry.install());
        new SourceDataBootstrap().bootstrap(context);
    }
}
