package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Route block edits through the server player's game mode for Forge break hooks and real loot. */
public final class BreakWord implements SpellWord {
    @Override
    public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        BlockPos pos = context.blockTarget();
        ServerPlayer player = context.caster();
        var level = context.level();
        if (pos == null || player == null || player.isSpectator() || !SpaceWord.available(context, pos)
            || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) {
            return refused(context, "No accessible block");
        }
        var state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0) {
            return refused(context, "Empty or unbreakable block");
        }
        if (node.word() == SpellWordId.MINE && !player.isCreative()
            && !state.canHarvestBlock(level, pos, player)) {
            return refused(context, "MINE needs an appropriate main-hand tool");
        }
        if (!player.gameMode.destroyBlock(pos)) return refused(context, "Block operation denied");
        SpellTrace.note(context, node.word() + " succeeded at " + pos.toShortString());
        return WordOutcome.continueWith(context);
    }

    private static WordOutcome refused(SpellExecutionContext context, String reason) {
        SpellTrace.note(context, reason);
        return WordOutcome.terminate(context.withCondition(false));
    }
}
