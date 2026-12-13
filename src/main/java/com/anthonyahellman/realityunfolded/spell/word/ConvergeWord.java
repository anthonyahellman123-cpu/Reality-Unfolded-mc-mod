package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.ConvergenceRuntime;
import net.minecraft.world.phys.Vec3;

public final class ConvergeWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        var form = context.manifestation();
        if (form == null) return WordOutcome.terminate(context);
        if (context.phase() == SpellPhase.IMPACT) {
            return ConvergenceRuntime.onImpact(context);
        }
        Vec3 goal = null;
        if (context.focus() != SpellExecutionContext.Focus.ORIGIN) {
            if (context.entityTarget() != null && !context.permits(context.entityTarget())) {
                return WordOutcome.terminate(context);
            }
            goal = context.spatialPoint();
            if (goal == null) return WordOutcome.terminate(context);
        }
        return ConvergenceRuntime.join(context.level(), form, node.id(), goal)
            ? WordOutcome.continueWith(context) : WordOutcome.terminate(context);
    }
}
