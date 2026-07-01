package com.kenmunk.thickertrees.block;

import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.utility.CoordUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marker subclass of TrunkShellBlock representing one annular ring of the mega-trunk shell system.
 *
 * Rings 2–5 each cover the border of a (2N+1)×(2N+1) square at Chebyshev distance N from the
 * MegaBranchBlock core:
 *
 *   Ring 2: 16 positions at distance 2  (5×5  border)
 *   Ring 3: 24 positions at distance 3  (7×7  border)
 *   Ring 4: 32 positions at distance 4  (9×9  border)
 *   Ring 5: 40 positions at distance 5  (11×11 border)
 *
 * Every block in a ring stores a standard TrunkShellBlock.CORE_DIR pointing one step inward
 * (toward the next smaller ring), using the existing 8-direction Surround enum.  TrunkShellBlock's
 * getMuseUnchecked() already chains through multiple shell layers recursively — no new traversal
 * logic is needed here.
 *
 * The {@code ring} field is informational only; all functional behaviour is inherited.
 */
public class RingShellBlock extends TrunkShellBlock {

    public final int ring;

    public RingShellBlock(int ring) {
        super();
        this.ring = ring;
    }

    /**
     * Simple cascade cleanup: if the block one step inward (following CORE_DIR) is no longer a
     * shell or mega-trunk core, this shell has been orphaned and clears itself to air (or water if
     * submerged).  The removal then fires neighborChanged on the next ring out, cascading outward
     * until all orphaned shells are cleared.
     */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos,
                                Block block, BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide && state.hasProperty(CORE_DIR)) {
            CoordUtils.Surround coreDir = state.getValue(CORE_DIR);
            BlockPos inwardPos = pos.offset(coreDir.getOffset());
            Block inwardBlock = level.getBlockState(inwardPos).getBlock();
            if (!(inwardBlock instanceof TrunkShellBlock) && !(inwardBlock instanceof MegaBranchBlock)) {
                level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), 3);
                return;
            }
        }
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
    }
}
