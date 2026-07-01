package com.kenmunk.thickertrees.registration;

import com.kenmunk.thickertrees.ThickerTrees;
import com.kenmunk.thickertrees.block.MegaBranchBlock;
import com.kenmunk.thickertrees.block.RingShellBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class TTBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ThickerTrees.MOD_ID);

    // -------------------------------------------------------------------------
    // BRANCH BLOCKS — two tiers, same class, different max radii
    // -------------------------------------------------------------------------

    /** Giant trunk block — max radius 48, activates rings 1–3, footprint up to 7×7. */
    public static final DeferredBlock<MegaBranchBlock> GIANT_BRANCH = BLOCKS.register("giant_branch",
            () -> new MegaBranchBlock(
                    ResourceLocation.fromNamespaceAndPath(ThickerTrees.MOD_ID, "giant_branch"),
                    branchProps(),
                    MegaBranchBlock.MAX_RADIUS_GIANT));

    /** Colossal trunk block — max radius 88, activates rings 1–5, footprint up to 11×11. */
    public static final DeferredBlock<MegaBranchBlock> COLOSSAL_BRANCH = BLOCKS.register("colossal_branch",
            () -> new MegaBranchBlock(
                    ResourceLocation.fromNamespaceAndPath(ThickerTrees.MOD_ID, "colossal_branch"),
                    branchProps(),
                    MegaBranchBlock.MAX_RADIUS_MEGA));

    // -------------------------------------------------------------------------
    // RING SHELL BLOCKS — shared by both branch block tiers
    // -------------------------------------------------------------------------

    public static final DeferredBlock<RingShellBlock> RING_2_SHELL = BLOCKS.register("ring_2_shell",
            () -> new RingShellBlock(2));
    public static final DeferredBlock<RingShellBlock> RING_3_SHELL = BLOCKS.register("ring_3_shell",
            () -> new RingShellBlock(3));
    public static final DeferredBlock<RingShellBlock> RING_4_SHELL = BLOCKS.register("ring_4_shell",
            () -> new RingShellBlock(4));
    public static final DeferredBlock<RingShellBlock> RING_5_SHELL = BLOCKS.register("ring_5_shell",
            () -> new RingShellBlock(5));

    /**
     * Wires the ring shell block references into MegaBranchBlock so setRadius() can place them.
     * Called during FMLCommonSetupEvent after all blocks are registered.
     */
    public static void setupRingShellReferences() {
        MegaBranchBlock.ring2Shell = RING_2_SHELL.get();
        MegaBranchBlock.ring3Shell = RING_3_SHELL.get();
        MegaBranchBlock.ring4Shell = RING_4_SHELL.get();
        MegaBranchBlock.ring5Shell = RING_5_SHELL.get();
    }

    // -------------------------------------------------------------------------
    // PROPERTIES
    // -------------------------------------------------------------------------

    private static BlockBehaviour.Properties branchProps() {
        return BlockBehaviour.Properties.of()
                .ignitedByLava()
                .sound(SoundType.WOOD)
                .strength(2.0F)
                .noOcclusion();
    }

    private static BlockBehaviour.Properties shellProps() {
        return BlockBehaviour.Properties.of()
                .ignitedByLava()
                .pushReaction(PushReaction.BLOCK)
                .sound(SoundType.WOOD)
                .explosionResistance(3.0F)
                .noOcclusion();
    }
}
