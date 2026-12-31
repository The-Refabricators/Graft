package dev.xhyrom.graft;

import dev.xhyrom.graft.core.ServerLifecycleHooks;
import dev.xhyrom.graft.registry.NeoForgeMod;
import dev.xhyrom.graft.registry.NeoForgeRegistries;
import dev.xhyrom.graft.util.LogicalSidedProvider;
import net.fabricmc.api.ModInitializer;
import dev.xhyrom.graft.event.FabricEvents;

public class Graft implements ModInitializer {
    @Override
    public void onInitialize() {
        LogicalSidedProvider.setServer(ServerLifecycleHooks::getCurrentServer);
        NeoForgeRegistries.init();
        NeoForgeMod.init();
        FabricEvents.init();
    }
}
