package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

/** Read one loaded cell and leave the subject intact for either IF branch. */
public final class SpaceWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        Vec3 point = context.spatialPoint();
        boolean matches = point != null && test(node.word(), context, BlockPos.containing(point));
        SpellDebug.condition(context, node.word().name(), matches);
        return WordOutcome.continueWith(context.withCondition(matches));
    }

    static boolean available(SpellExecutionContext context, BlockPos pos) {
        return context.level().isInWorldBounds(pos) && context.level().hasChunkAt(pos);
    }

    private static boolean test(SpellWordId word, SpellExecutionContext context, BlockPos pos) {
        if (!available(context, pos)) return false;
        BlockState state = context.level().getBlockState(pos);
        Direction face = pos.equals(context.blockTarget()) && context.blockFace() != null
            ? context.blockFace() : Direction.UP;
        return switch (word) {
            case AIR -> state.getFluidState().isEmpty() && state.getCollisionShape(context.level(), pos).isEmpty();
            case LAND -> state.isFaceSturdy(context.level(), pos, face);
            case ORE -> state.is(Tags.Blocks.ORES);
            default -> throw new IllegalArgumentException("Unknown spatial word " + word);
        };
    }
}
