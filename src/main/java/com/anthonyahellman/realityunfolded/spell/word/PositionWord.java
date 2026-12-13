package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Resolve once. The point carries no live entity, block authority or repeat query. */
public final class PositionWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        Vec3 point = context.spatialPoint();
        if (point == null || !SpaceWord.available(context, BlockPos.containing(point))) {
            return WordOutcome.terminate(context.withCondition(false));
        }
        SpellExecutionContext fixed = context.atPosition(point);
        SpellDebug.context(fixed, "POSITION captured " + point);
        return WordOutcome.continueWith(fixed);
    }
}
