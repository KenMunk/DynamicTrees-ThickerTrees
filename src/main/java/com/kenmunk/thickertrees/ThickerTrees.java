package com.kenmunk.thickertrees;

import com.kenmunk.thickertrees.registration.TTBlocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(ThickerTrees.MOD_ID)
public class ThickerTrees {

    public static final String MOD_ID = "thickertrees";

    public ThickerTrees(IEventBus modBus) {
        TTBlocks.BLOCKS.register(modBus);

        modBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(TTBlocks::setupRingShellReferences);
    }
}
