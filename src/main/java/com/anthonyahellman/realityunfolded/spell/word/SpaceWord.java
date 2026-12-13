package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.RealityUnfolded;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

/** Read one loaded cell and leave the subject intact for either IF branch. */
public final class SpaceWord implements SpellWord {
    // The parser and graph editor can load word metadata outside a bootstrapped game.
    private static final class TerrainTags {
        private static final TagKey<Block> ROCK = TagKey.create(Registries.BLOCK,
            new ResourceLocation(RealityUnfolded.MOD_ID, "rock"));
    }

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
            case ROCK -> state.is(TerrainTags.ROCK) && !state.is(Tags.Blocks.ORES);
            case ORE -> state.is(Tags.Blocks.ORES);
            default -> throw new IllegalArgumentException("Unknown spatial word " + word);
        };
    }
}
