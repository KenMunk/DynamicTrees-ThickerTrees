package com.kenmunk.thickertrees.event;

import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.branch.ThickBranchBlock;
import com.dtteam.dynamictrees.block.rooty.RootyBlock;
import com.kenmunk.thickertrees.ThickerTrees;
import com.kenmunk.thickertrees.block.MegaBranchBlock;
import com.kenmunk.thickertrees.registration.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Handles tier promotion for DT trees via bonemeal.
 *
 * A tree can be promoted to the next tier only when its trunk is at the current tier's
 * maximum radius — meaning natural DT growth has taken it as far as it can go.  At that
 * point each bonemeal application re-rolls the promotion chance:
 *
 *   ThickBranchBlock trunk at radius 24 → 0.2% chance → GIANT_BRANCH   (max 48, 7×7  shell)
 *                                       → 0.005% chance → COLOSSAL_BRANCH (max 88, 11×11 shell)
 *   GIANT_BRANCH trunk at radius 48     → 0.005% chance → COLOSSAL_BRANCH
 *   COLOSSAL_BRANCH trunk at radius 88  → no further promotion
 *
 * On a successful roll every branch block of the current tier is replaced in-place with the
 * next-tier block at the same radius value.  The existing ring-1 TrunkShellBlock neighbours
 * stay intact.  As DT subsequently grows the trunk radius past each ring threshold, the ring
 * shell system places progressively larger shells automatically.
 *
 * The bonemeal item is consumed only on a successful promotion (Result.ALLOW).  On a failed
 * roll the event falls through to DT's default handling (or fails silently if DT does not
 * accept bonemeal on grown trees), so no item is consumed.
 */
@EventBusSubscriber(modid = ThickerTrees.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class TreePromotionHandler {

    private static final double CHANCE_COLOSSAL = 0.00005; // 0.005%
    private static final double CHANCE_GIANT    = 0.00200; // 0.200%

    @SubscribeEvent
    public static void onBonemeal(BonemealEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) return;

        BlockPos pos = event.getPos();
        BlockState state = event.getBlock();

        // Only act on DT rooty blocks — the base of a grown DT tree.
        if (!(state.getBlock() instanceof RootyBlock)) return;

        // The trunk is directly above the rooty block.
        BlockPos trunkPos = pos.above();
        BlockState trunkState = level.getBlockState(trunkPos);
        Block trunkBlock = trunkState.getBlock();

        // Must be a branch block, and must be at that block type's maximum radius.
        if (!(trunkBlock instanceof BranchBlock trunkBranch)) return;
        if (trunkBranch.getRadius(trunkState) < trunkBranch.getMaxRadius()) return;

        // Determine the next tier and the roll required to reach it.
        double roll = level.getRandom().nextDouble();
        Block nextTierBlock;

        if (trunkBlock instanceof ThickBranchBlock) {
            // Normal DT tree at max (radius 24) — same two-tier roll as sapling transition.
            if (roll < CHANCE_COLOSSAL) {
                nextTierBlock = TTBlocks.COLOSSAL_BRANCH.get();
            } else if (roll < CHANCE_GIANT) {
                nextTierBlock = TTBlocks.GIANT_BRANCH.get();
            } else {
                return;
            }
        } else if (trunkBlock == TTBlocks.GIANT_BRANCH.get()) {
            // Giant tree at max (radius 48) — can only roll for colossal.
            if (roll >= CHANCE_COLOSSAL) return;
            nextTierBlock = TTBlocks.COLOSSAL_BRANCH.get();
        } else {
            // Colossal or unrecognised — no further promotion.
            return;
        }

        replaceTreeBlocks(level, trunkPos, trunkBlock, (MegaBranchBlock) nextTierBlock);
        event.setResult(Event.Result.ALLOW);
    }

    /**
     * BFS walk from {@code start} through all connected blocks of type {@code fromBlock},
     * replacing each with {@code toBlock} at the same radius and waterlogged state.
     *
     * Only cardinal neighbours that are the same block type are enqueued, so the walk
     * stays within the single tree's branch graph and terminates naturally.
     */
    private static void replaceTreeBlocks(Level level, BlockPos start,
                                          Block fromBlock, MegaBranchBlock toBlock) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() != fromBlock) continue;

            int radius = ((BranchBlock) fromBlock).getRadius(state);
            boolean waterlogged = state.hasProperty(BlockStateProperties.WATERLOGGED)
                    && state.getValue(BlockStateProperties.WATERLOGGED);

            BlockState newState = toBlock.defaultBlockState()
                    .setValue(MegaBranchBlock.RADIUS_MEGA, radius)
                    .setValue(BlockStateProperties.WATERLOGGED, waterlogged);
            level.setBlock(pos, newState, 3);

            for (Direction dir : Direction.values()) {
                BlockPos neighbour = pos.relative(dir);
                if (!visited.contains(neighbour)
                        && level.getBlockState(neighbour).getBlock() == fromBlock) {
                    visited.add(neighbour);
                    queue.add(neighbour);
                }
            }
        }
    }
}
