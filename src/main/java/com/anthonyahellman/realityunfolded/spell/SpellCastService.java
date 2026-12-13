package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** The single server-authoritative entry point shared by commands and the Grimoire. */
public final class SpellCastService {
    private SpellCastService() {}

    public static CastResult cast(ServerPlayer player, String source) throws SpellValidationException {
        return cast(player, SpellParser.parse(source));
    }

    public static CastResult cast(ServerPlayer player, SpellProgram program) throws SpellValidationException {
        SpellManaCost.Plan plan = SpellManaCost.plan(program);
        int cost = SpellManaCost.entryPayment(program, plan);
        program = program.withSegmentedPayment(plan.segmented());
        ManaData mana = ManaData.get(player);
        double before = mana.current();
        if (!mana.consume(cost)) {
            throw new SpellValidationException("Insufficient mana: need " + cost + ", have " + mana.current());
        }
        com.anthonyahellman.realityunfolded.network.ModNetwork.syncMana(player);
        UUID castId = UUID.randomUUID();
        HitResult lookedAt = player.pick(64.0D, 1.0F, false);
        BlockHitResult blockHit = lookedAt instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
        Vec3 origin = player.getEyePosition().add(player.getLookAngle().scale(0.6D));
        SpellExecutionContext execution = new SpellExecutionContext((ServerLevel) player.level(),
            player.getUUID(), castId, castId, null, SpellPhase.CAST, origin, null, null,
            blockHit == null ? null : blockHit.getBlockPos(),
            blockHit == null ? null : blockHit.getDirection(), null, null, false, false, 1.0D, SpellExecutionContext.Focus.ORIGIN, false);
        SpellExecutor.begin(program, execution);
        // Include payments dispatched synchronously with the cast, including initial upkeep.
        return new CastResult(castId, program.source(), (int) Math.round(before - mana.current()), mana.current());
    }

    public record CastResult(UUID castId, String source, int manaCost, double manaRemaining) {}
}
