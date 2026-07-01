package com.kenmunk.thickertrees.block;

import com.dtteam.dynamictrees.block.branch.BasicBranchBlock;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.block.branch.ThickBranchBlock;
import com.dtteam.dynamictrees.registry.DTRegistries;
import com.dtteam.dynamictrees.tree.ChunkTreeHelper;
import com.dtteam.dynamictrees.tree.family.Family;
import com.dtteam.dynamictrees.utility.CoordUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Branch block for giant and colossal trees.  Two instances are registered:
 *   GIANT_BRANCH    — instanceMaxRadius = MAX_RADIUS_GIANT  (48 DT units → 7×7  trunk at max)
 *   COLOSSAL_BRANCH — instanceMaxRadius = MAX_RADIUS_MEGA   (88 DT units → 11×11 trunk at max)
 *
 * Both instances share the same RADIUS_MEGA blockstate property (range 1–88) and the same
 * ring-shell logic.  GIANT_BRANCH simply caps growth at 48 via getMaxRadius(); blockstate
 * slots 49–88 are registered but never written for that instance.
 *
 * Ring activation thresholds (DT radius units, 1 unit = 1/16 block):
 *   Ring 1 (3×3,  TrunkShellBlock): radius  > 8
 *   Ring 2 (5×5,  RingShellBlock r=2): radius > 24
 *   Ring 3 (7×7,  RingShellBlock r=3): radius > 40
 *   Ring 4 (9×9,  RingShellBlock r=4): radius > 56
 *   Ring 5 (11×11, RingShellBlock r=5): radius > 72
 */
public class MegaBranchBlock extends BasicBranchBlock implements ThickBranchBlock.Musable {

    /** Maximum radius for giant trees (7×7 trunk footprint at max). */
    public static final int MAX_RADIUS_GIANT = 48;
    /** Maximum radius for colossal trees (11×11 trunk footprint at max). */
    public static final int MAX_RADIUS_MEGA  = 88;

    // Thresholds above which each outer ring becomes active.
    public static final int RING_1_THRESHOLD = BranchBlock.MAX_RADIUS;            // 8
    public static final int RING_2_THRESHOLD = ThickBranchBlock.MAX_RADIUS_THICK; // 24
    public static final int RING_3_THRESHOLD = 40;
    public static final int RING_4_THRESHOLD = 56;
    public static final int RING_5_THRESHOLD = 72;

    // Shared blockstate property for both instances — range covers the colossal max.
    public static final IntegerProperty RADIUS_MEGA =
            IntegerProperty.create("radius", 1, MAX_RADIUS_MEGA);

    // Precomputed trunk core VoxelShapes for each radius 1–88. Index: radius - 1.
    private static final VoxelShape[] TRUNK_SHAPES = new VoxelShape[MAX_RADIUS_MEGA];

    private static final int[][] RING_2_OFFSETS = buildRingOffsets(2);
    private static final int[][] RING_3_OFFSETS = buildRingOffsets(3);
    private static final int[][] RING_4_OFFSETS = buildRingOffsets(4);
    private static final int[][] RING_5_OFFSETS = buildRingOffsets(5);

    static {
        for (int i = 0; i < MAX_RADIUS_MEGA; i++) {
            double r = (i + 1) / 16.0;
            TRUNK_SHAPES[i] = Shapes.create(
                    new AABB(0.5 - r, 0.0, 0.5 - r, 0.5 + r, 1.0, 0.5 + r));
        }
    }

    // Set by TTBlocks.setupRingShellReferences() during FMLCommonSetupEvent.
    public static Block ring2Shell;
    public static Block ring3Shell;
    public static Block ring4Shell;
    public static Block ring5Shell;

    /** Per-instance growth ceiling — either MAX_RADIUS_GIANT (48) or MAX_RADIUS_MEGA (88). */
    private final int instanceMaxRadius;

    public MegaBranchBlock(ResourceLocation name, BlockBehaviour.Properties properties, int maxRadius) {
        super(name, properties, RADIUS_MEGA, maxRadius);
        this.instanceMaxRadius = maxRadius;
    }

    // -------------------------------------------------------------------------
    // BLOCKSTATE
    // -------------------------------------------------------------------------

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RADIUS_MEGA).add(WATERLOGGED);
    }

    // -------------------------------------------------------------------------
    // RADIUS ACCESSORS
    // -------------------------------------------------------------------------

    @Override
    public int getRadius(BlockState state) {
        if (!(state.getBlock() instanceof MegaBranchBlock)) return super.getRadius(state);
        return isSameTree(state) ? Mth.clamp(state.getValue(RADIUS_MEGA), 1, instanceMaxRadius) : 0;
    }

    @Override
    public int getMaxRadius() {
        return instanceMaxRadius;
    }

    // -------------------------------------------------------------------------
    // SHELL PLACEMENT
    // -------------------------------------------------------------------------

    @Override
    public int setRadius(LevelAccessor level, BlockPos pos, int radius,
                         @Nullable Direction originDir, int flags) {
        if (!updateRing1Shells(level, pos, radius, flags)) {
            return super.setRadius(level, pos, RING_1_THRESHOLD, originDir, flags);
        }

        if (radius > RING_2_THRESHOLD) updateOuterRingShells(level, pos, radius, RING_2_OFFSETS, ring2Shell, flags);
        if (radius > RING_3_THRESHOLD) updateOuterRingShells(level, pos, radius, RING_3_OFFSETS, ring3Shell, flags);
        if (radius > RING_4_THRESHOLD) updateOuterRingShells(level, pos, radius, RING_4_OFFSETS, ring4Shell, flags);
        if (radius > RING_5_THRESHOLD) updateOuterRingShells(level, pos, radius, RING_5_OFFSETS, ring5Shell, flags);

        return super.setRadius(level, pos, radius, originDir, flags);
    }

    private boolean updateRing1Shells(LevelAccessor level, BlockPos pos, int radius, int flags) {
        if (radius <= RING_1_THRESHOLD) return true;

        boolean canPlace = true;
        final ReplaceableState[] repStates = new ReplaceableState[8];

        for (CoordUtils.Surround dir : CoordUtils.Surround.values()) {
            BlockPos dPos = pos.offset(dir.getOffset());
            ReplaceableState rep = getReplaceability(level, dPos, pos);
            repStates[dir.ordinal()] = rep;
            if (rep == ReplaceableState.BLOCKING) { canPlace = false; break; }
        }

        if (!canPlace) return false;

        BlockState trunkState = level.getBlockState(pos);
        boolean waterlogged = trunkState.hasProperty(WATERLOGGED) && trunkState.getValue(WATERLOGGED);
        TrunkShellBlock shellBlock = DTRegistries.TRUNK_SHELL.get();

        for (CoordUtils.Surround dir : CoordUtils.Surround.values()) {
            BlockPos dPos = pos.offset(dir.getOffset());
            if (repStates[dir.ordinal()] == ReplaceableState.REPLACEABLE) {
                boolean fillWater = waterlogged ||
                        level.getBlockState(dPos).getFluidState() == Fluids.WATER.getSource(false);
                level.setBlock(dPos,
                        shellBlock.defaultBlockState()
                                .setValue(TrunkShellBlock.CORE_DIR, dir.getOpposite())
                                .setValue(TrunkShellBlock.WATERLOGGED, fillWater),
                        flags);
            }
        }
        return true;
    }

    private void updateOuterRingShells(LevelAccessor level, BlockPos pos, int radius,
                                       int[][] ringOffsets, Block shellBlockType, int flags) {
        if (shellBlockType == null) return;
        BlockState trunkState = level.getBlockState(pos);
        boolean waterlogged = trunkState.hasProperty(WATERLOGGED) && trunkState.getValue(WATERLOGGED);

        for (int[] offset : ringOffsets) {
            int dx = offset[0], dz = offset[1];
            BlockPos shellPos = pos.offset(dx, 0, dz);
            ReplaceableState rep = getReplaceability(level, shellPos, pos);

            if (rep == ReplaceableState.REPLACEABLE) {
                CoordUtils.Surround coreDir = coreDirFor(dx, dz);
                boolean fillWater = waterlogged ||
                        level.getBlockState(shellPos).getFluidState() == Fluids.WATER.getSource(false);
                level.setBlock(shellPos,
                        shellBlockType.defaultBlockState()
                                .setValue(TrunkShellBlock.CORE_DIR, coreDir)
                                .setValue(TrunkShellBlock.WATERLOGGED, fillWater),
                        flags);
            }
        }
    }

    private static CoordUtils.Surround coreDirFor(int dx, int dz) {
        int tx = -Integer.signum(dx);
        int tz = -Integer.signum(dz);
        for (CoordUtils.Surround s : CoordUtils.Surround.values()) {
            if (s.getOffset().getX() == tx && s.getOffset().getZ() == tz) return s;
        }
        return CoordUtils.Surround.N;
    }

    // -------------------------------------------------------------------------
    // NEIGHBOUR UPDATES
    // -------------------------------------------------------------------------

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos,
                                Block blockIn, BlockPos fromPos, boolean isMoving) {
        updateRing1Shells(level, pos, getRadius(state), 6);
        super.neighborChanged(state, level, pos, blockIn, fromPos, isMoving);
    }

    // -------------------------------------------------------------------------
    // SHAPE
    // -------------------------------------------------------------------------

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        int radius = getRadius(state);
        if (radius <= 0) return Shapes.empty();
        if (radius <= BranchBlock.MAX_RADIUS) return super.getShape(state, level, pos, context);
        return TRUNK_SHAPES[radius - 1];
    }

    // -------------------------------------------------------------------------
    // CONNECTION RADIUS
    // -------------------------------------------------------------------------

    @Override
    public int getRadiusForConnection(BlockState state, BlockGetter level, BlockPos pos,
                                      BranchBlock from, Direction side, int fromRadius) {
        if (from instanceof MegaBranchBlock) return getRadius(state);
        return Math.min(getRadius(state), BranchBlock.MAX_RADIUS);
    }

    @Override
    protected int getSideConnectionRadius(BlockGetter level, BlockPos pos, int radius, Direction side) {
        BlockPos deltaPos = pos.relative(side);
        BlockState blockState = ChunkTreeHelper.getStateSafe(level, deltaPos);
        if (blockState == null) return 0;
        int connectionRadius = com.dtteam.dynamictrees.tree.TreeHelper
                .getTreePart(blockState)
                .getRadiusForConnection(blockState, level, deltaPos, this, side, radius);
        return Math.min(BranchBlock.MAX_RADIUS, connectionRadius);
    }

    // -------------------------------------------------------------------------
    // MUSABLE
    // -------------------------------------------------------------------------

    @Override
    public boolean isMusable(BlockGetter level, BlockState state, BlockPos pos) {
        return getRadius(state) > BranchBlock.MAX_RADIUS;
    }

    // -------------------------------------------------------------------------
    // REPLACEABILITY
    // -------------------------------------------------------------------------

    private ReplaceableState getReplaceability(LevelAccessor level, BlockPos pos, BlockPos corePos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        if (block instanceof TrunkShellBlock) {
            CoordUtils.Surround surr = state.getValue(TrunkShellBlock.CORE_DIR);
            return pos.offset(surr.getOffset()).equals(corePos)
                    ? ReplaceableState.SHELL : ReplaceableState.BLOCKING;
        }
        if (state.canBeReplaced()) return ReplaceableState.REPLACEABLE;
        if (state.is(com.dtteam.dynamictrees.data.tags.DTBlockTags.FOLIAGE)) return ReplaceableState.REPLACEABLE;
        if (com.dtteam.dynamictrees.tree.TreeHelper.isTreePart(block)) return ReplaceableState.TREEPART;
        if (block instanceof com.dtteam.dynamictrees.block.branch.SurfaceRootBlock) return ReplaceableState.TREEPART;
        if (com.dtteam.dynamictrees.systems.BranchConnectables.isBlockConnectable(block)) return ReplaceableState.TREEPART;

        // Without a registered family, skip the soil check rather than throwing.
        Family family = getFamily();
        if (family != null && family.getCommonSpecies() != null) {
            if (family.getCommonSpecies().isAcceptableSoilForWorldgen(level, pos, state))
                return ReplaceableState.REPLACEABLE;
        }

        return ReplaceableState.BLOCKING;
    }

    private enum ReplaceableState { SHELL, REPLACEABLE, BLOCKING, TREEPART }

    // -------------------------------------------------------------------------
    // UTILITIES
    // -------------------------------------------------------------------------

    private static int[][] buildRingOffsets(int ring) {
        int count = ring * 8;
        int[][] result = new int[count][2];
        int idx = 0;
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
                    result[idx++] = new int[]{dx, dz};
                }
            }
        }
        return result;
    }
}
