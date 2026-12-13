package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** Immutable, branch-local runtime state. Persistent player knowledge never lives here. */
public record SpellExecutionContext(
    ServerLevel level,
    UUID casterId,
    UUID castId,
    UUID branchId,
    @Nullable UUID parentBranchId,
    SpellPhase phase,
    Vec3 position,
    @Nullable SpellManifestationEntity manifestation,
    @Nullable Entity entityTarget,
    @Nullable BlockPos blockTarget,
    @Nullable Direction blockFace,
    @Nullable EntityQuery entityQuery,
    @Nullable Boolean condition,
    boolean sensing,
    boolean releaseAvailable,
    double basePower,
    Focus focus,
    boolean excludeCaster
) {
    /** Separate the cast's implicit aim from a deliberate selection or a fixed point. */
    public enum Focus { ORIGIN, TARGET, POINT }

    public SpellExecutionContext excludingCaster() {
        return new SpellExecutionContext(level, casterId, castId, branchId, parentBranchId, phase,
            position, manifestation, entityTarget, blockTarget, blockFace,
            entityQuery == null ? null : entityQuery.other(), condition, sensing, releaseAvailable,
            basePower, focus, true);
    }

    public boolean permits(Entity subject) {
        return !excludeCaster || !subject.getUUID().equals(casterId);
    }

    /** OTHER alone can supply a query to a selector without obscuring a spatial target. */
    @Nullable
    public EntityQuery selectionQuery() {
        return entityQuery != null ? entityQuery : excludeCaster ? EntityQuery.entities().other() : null;
    }

    /** A new recipient starts at its own position without authority over the incoming form. */
    public SpellExecutionContext atRecipient(Entity target, EntityQuery query, Vec3 center) {
        return copy(UUID.randomUUID(), branchId, SpellPhase.RECIPIENT, center, null, target, null, null,
            query, true, sensing, releaseAvailable, Focus.TARGET);
    }

    public SpellExecutionContext atPosition(Vec3 point) {
        return copy(branchId, parentBranchId, phase, point, manifestation, null, null, null,
            null, condition, sensing, releaseAvailable, Focus.POINT);
    }

    /** Failed selections must never silently fall back to a different location. */
    @Nullable
    public Vec3 spatialPoint() {
        if (entityTarget != null) {
            return entityTarget.isAlive() && entityTarget.level() == level
                ? entityTarget.getBoundingBox().getCenter() : null;
        }
        if (focus == Focus.POINT || (focus == Focus.ORIGIN && manifestation != null)) return position;
        if (blockTarget != null) return Vec3.atCenterOf(blockTarget);
        return focus == Focus.TARGET ? null : position;
    }

    @Nullable
    public ServerPlayer caster() {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(casterId);
        return player != null && player.level() == level && player.isAlive() ? player : null;
    }

    public double power(SpellNode node) {
        return basePower * node.powerMultiplier();
    }

    public SpellExecutionContext withManifestation(SpellManifestationEntity value) {
        return new SpellExecutionContext(level, casterId, castId, value.manifestationId(),
            value.parentManifestationId(), SpellPhase.MANIFESTATION, value.position(), value,
            entityTarget, blockTarget, blockFace, entityQuery, condition, sensing, releaseAvailable,
            value.spellPower(), focus == Focus.POINT ? Focus.ORIGIN : focus, excludeCaster);
    }

    public SpellExecutionContext withEntityTarget(@Nullable Entity target) {
        return copy(branchId, parentBranchId, phase, position, manifestation, target,
            null, null, entityQuery, target != null, sensing, releaseAvailable, Focus.TARGET);
    }

    public SpellExecutionContext withBlockTarget(@Nullable BlockPos block, @Nullable Direction face) {
        return copy(branchId, parentBranchId, phase, position, manifestation, null,
            block, face, entityQuery, block != null, sensing, releaseAvailable, Focus.TARGET);
    }

    public SpellExecutionContext withQuery(@Nullable EntityQuery query, @Nullable Boolean result) {
        return copy(branchId, parentBranchId, phase, position, manifestation, entityTarget,
            blockTarget, blockFace, query, result, sensing, releaseAvailable, focus);
    }

    public SpellExecutionContext withCondition(@Nullable Boolean result) {
        return copy(branchId, parentBranchId, phase, position, manifestation, entityTarget,
            blockTarget, blockFace, entityQuery, result, sensing, releaseAvailable, focus);
    }

    public SpellExecutionContext beginSensing() {
        return copy(branchId, parentBranchId, phase, position, manifestation, entityTarget,
            blockTarget, blockFace, entityQuery, null, true, releaseAvailable, focus);
    }

    /** TIMER samples travel at dispatch. Captures stay fixed and implicit cast aim expires. */
    public SpellExecutionContext afterTravel(Vec3 current) {
        if (focus == Focus.POINT) return this;
        boolean keepBlock = focus == Focus.TARGET;
        return copy(branchId, parentBranchId, SpellPhase.MANIFESTATION, current, manifestation,
            entityTarget, keepBlock ? blockTarget : null, keepBlock ? blockFace : null,
            entityQuery, condition, sensing, releaseAvailable, focus);
    }

    public SpellExecutionContext delayed() {
        return copy(branchId, parentBranchId, SpellPhase.DELAYED, position, manifestation, entityTarget,
            blockTarget, blockFace, entityQuery, condition, sensing, true, focus);
    }

    public SpellExecutionContext consumeRelease() {
        return copy(branchId, parentBranchId, phase, position, manifestation, entityTarget,
            blockTarget, blockFace, entityQuery, condition, sensing, false, focus);
    }

    public SpellExecutionContext atImpact(Vec3 impactPosition, @Nullable Entity target,
                                          @Nullable BlockPos block, @Nullable Direction face) {
        return copy(branchId, parentBranchId, SpellPhase.IMPACT, impactPosition, manifestation,
            target, block, face, null, condition, sensing, releaseAvailable, Focus.TARGET);
    }

    private SpellExecutionContext copy(UUID nextBranchId, @Nullable UUID nextParentBranchId,
                                       SpellPhase nextPhase, Vec3 nextPosition,
                                       @Nullable SpellManifestationEntity nextManifestation,
                                       @Nullable Entity nextEntityTarget, @Nullable BlockPos nextBlockTarget,
                                       @Nullable Direction nextBlockFace, @Nullable EntityQuery nextQuery,
                                       @Nullable Boolean nextCondition, boolean nextSensing,
                                       boolean nextReleaseAvailable, Focus nextFocus) {
        return new SpellExecutionContext(level, casterId, castId, nextBranchId, nextParentBranchId,
            nextPhase, nextPosition, nextManifestation, nextEntityTarget, nextBlockTarget, nextBlockFace,
            nextQuery, nextCondition, nextSensing, nextReleaseAvailable, basePower, nextFocus, excludeCaster);
    }
}
