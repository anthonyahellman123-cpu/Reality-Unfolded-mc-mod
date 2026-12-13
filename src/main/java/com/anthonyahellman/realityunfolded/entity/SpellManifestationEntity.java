package com.anthonyahellman.realityunfolded.entity;

import com.anthonyahellman.realityunfolded.spell.SpellDebug;
import com.anthonyahellman.realityunfolded.spell.SpellExecutionContext;
import com.anthonyahellman.realityunfolded.spell.SpellExecutor;
import com.anthonyahellman.realityunfolded.spell.SpellPhase;
import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import com.anthonyahellman.realityunfolded.spell.runtime.LinkRuntime;
import com.anthonyahellman.realityunfolded.spell.runtime.DelayedSpellRuntime;
import com.anthonyahellman.realityunfolded.spell.runtime.ManifestationLifetime;
import com.anthonyahellman.realityunfolded.spell.runtime.SustainClock;
import com.anthonyahellman.realityunfolded.spell.runtime.MotionBehavior;
import com.anthonyahellman.realityunfolded.spell.runtime.TravelPath;
import com.anthonyahellman.realityunfolded.spell.runtime.Convergence;
import com.anthonyahellman.realityunfolded.spell.runtime.ImpactGuidance;
import com.anthonyahellman.realityunfolded.spell.runtime.ImpactVolley;
import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import com.anthonyahellman.realityunfolded.spell.runtime.WallDetour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Shared server-owned behavior for distinct manifestation forms. */
public abstract class SpellManifestationEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Byte> APPEARANCE =
        SynchedEntityData.defineId(SpellManifestationEntity.class, EntityDataSerializers.BYTE);
    private static final double LEGACY_HOME_RANGE = 16.0D;
    private static final double HOME_STEERING = 0.18D;
    private static final double MAX_SPEED = MotionBehavior.MAX_SPEED;
    private static final double GRAVITY_ACCELERATION = 0.035D;

    protected SpellProgram program;
    protected UUID casterId;
    protected UUID castId;
    protected UUID manifestationId = UUID.randomUUID();
    @Nullable protected UUID parentManifestationId;
    protected double basePower = 1.0D;
    private boolean excludeCaster;
    private boolean homing;
    private boolean redirected;
    private boolean flight;
    @Nullable private TravelPath path;
    @Nullable private Convergence route;
    @Nullable private ImpactGuidance impactGuidance;
    private long impactGuidanceStart;
    @Nullable private ImpactVolley volley;
    private boolean bouncing;
    private boolean avoiding;
    @Nullable private WallDetour detour;
    @Nullable private Vec3 postContactMotion;
    private boolean legacyHomeFallback;
    @Nullable private UUID homingTargetId;
    private int gravityDirection;
    private int speedTrend;
    private int verticalTravel;
    private int[] impactContinuations = new int[0];
    private boolean delayed;
    private boolean timerPending;
    private boolean orphanedDelay;
    private boolean impactSpent;
    private ManifestationLifetime lifetime = new ManifestationLifetime(0);
    private SustainClock sustain = new SustainClock(false, 0);
    private Vec3 storedDelayMotion = Vec3.ZERO;

    protected SpellManifestationEntity(EntityType<? extends SpellManifestationEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    protected final void initialize(SpellProgram spellProgram, UUID caster, UUID cast,
                                    @Nullable UUID parent, Vec3 position, Vec3 direction,
                                    double power, double speed) {
        program = spellProgram;
        if (program.needsHistory()) path = new TravelPath();
        casterId = caster;
        castId = cast;
        parentManifestationId = parent;
        basePower = Math.max(Double.MIN_NORMAL, power);
        setPos(position);
        Vec3 safeDirection = direction.lengthSqr() < 0.0001D ? new Vec3(0, 0, 1) : direction.normalize();
        setDeltaMovement(safeDirection.scale(speed));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(APPEARANCE, (byte) 0);
    }

    public final byte appearance() {
        return entityData.get(APPEARANCE);
    }

    private void syncAppearance() {
        int flags = ManifestationAppearance.flags(delayed, timerPending, sustain.active(), flight);
        if (path != null && path.returning()) flags |= ManifestationAppearance.RETRACING;
        if (detour != null) flags |= ManifestationAppearance.DETOUR;
        if (route != null || impactGuidance != null) flags |= ManifestationAppearance.CONVERGING;
        entityData.set(APPEARANCE, (byte) flags);
    }

    @Override
    protected float getGravity() {
        return 0.0F;
    }

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            // The scheduler is deliberately ephemeral. Never resurrect a stranded
            // suspension from saved entity NBT after a restart/unload.
            if (orphanedDelay || (impactSpent && !delayed) || program == null || casterId == null || castId == null) {
                discard();
                return;
            }
        }
        if (!level().isClientSide() && sustain.active()) {
            ServerPlayer payer = context(SpellPhase.MANIFESTATION).caster();
            if (payer == null || !sustain.tick(() -> paySustain(payer))) {
                SpellDebug.termination(context(SpellPhase.MANIFESTATION), "sustain payment failed");
                if (payer != null) payer.displayClientMessage(Component.literal("[RU] Sustained manifestation exhausted"), true);
                discard();
                return;
            }
        }
        Vec3 start = position();
        boolean reverse = !delayed && path != null && path.returning();
        boolean guided = !delayed && !reverse && route != null;
        boolean pursuing = !delayed && !reverse && !guided && impactGuidance != null
            && level().getGameTime() >= impactGuidanceStart;
        if (reverse) {
            Vec3 step = path.step(start);
            setDeltaMovement(step != null ? step : Vec3.ZERO);
            hasImpulse = true;
        } else if (pursuing) {
            Vec3 step = impactGuidance.step(start, impactTargetCenter(impactGuidance.target()));
            if (step == null) {
                impactGuidance = null;
                syncAppearance();
            } else {
                setDeltaMovement(step);
                hasImpulse = true;
            }
        } else if (guided) {
            Vec3 step = route.step(start);
            if (step == null) {
                route = null;
                syncAppearance();
            } else {
                setDeltaMovement(step);
                hasImpulse = true;
            }
        } else if (!level().isClientSide() && !delayed && detour == null) {
            if (homing) steerTowardTarget();
            if (verticalTravel != 0 && level().getBlockState(blockPosition())
                .getCollisionShape(level(), blockPosition()).isEmpty()) {
                setDeltaMovement(MotionBehavior.verticalTravelStep(getDeltaMovement(), verticalTravel));
                hasImpulse = true;
            }
            applyContinuousGravity();
            if (speedTrend != 0) {
                setDeltaMovement(MotionBehavior.speedStep(getDeltaMovement(), speedTrend));
                hasImpulse = true;
            }
        }
        if (!delayed && !reverse && !guided && impactGuidance == null && avoiding && !level().isClientSide()) {
            if (detour == null) {
                detour = WallDetour.find(start, getDeltaMovement(), this::clearSegment);
                if (detour != null) syncAppearance();
            }
            if (detour != null) {
                setDeltaMovement(detour.step(start));
                hasImpulse = true;
            }
        }
        boolean navigating = detour != null && !delayed;
        boolean maintain = (appearance() & ManifestationAppearance.FLIGHT) != 0 && !delayed && !isInWater() && !isInLava();
        Vec3 beforeDrag = getDeltaMovement();
        super.tick();
        if (isRemoved()) return;
        if (navigating && detour != null) {
            Vec3 incoming = detour.incoming();
            detour = detour.afterMove(position());
            if (detour == null) {
                setDeltaMovement(incoming);
                hasImpulse = true;
                syncAppearance();
            }
        }
        if (pursuing && impactGuidance != null && impactGuidance.target() == null
            && position().distanceToSqr(impactGuidance.point()) < 1.e-10) {
            impactGuidance = null;
            setDeltaMovement(Vec3.ZERO);
            hasImpulse = true;
            syncAppearance();
        }
        if (guided && route != null) {
            route = route.next();
            if (route == null) {
                setDeltaMovement(Vec3.ZERO);
                hasImpulse = true;
                syncAppearance();
            }
        }
        if (path != null && !delayed) {
            if (!reverse) path.record(start, position());
            else if (!path.returning()) {
                if (postContactMotion == null) setDeltaMovement(Vec3.ZERO);
                syncAppearance();
                hasImpulse = true;
            }
        }
        if (postContactMotion != null) {
            // Vanilla advances a throwable after onHit. Start the reflected segment next tick
            // so the remainder can never jump straight through an adjacent wall.
            setDeltaMovement(postContactMotion);
            postContactMotion = null;
            hasImpulse = true;
        } else if (maintain && !navigating && !reverse && !guided && !pursuing && !delayed && !impactSpent) {
            setDeltaMovement(MotionBehavior.maintainFlight(beforeDrag, getDeltaMovement()));
        }
        if (level().isClientSide()) {
            clientParticles();
        } else if (level() instanceof ServerLevel serverLevel) {
            if (lifetime.tick(delayed || timerPending || sustain.active(), maximumLifetimeTicks())) {
                SpellDebug.termination(context(SpellPhase.MANIFESTATION), "manifestation lifetime expired");
                discard();
            }
        }
    }

    protected abstract int maximumLifetimeTicks();
    protected abstract void clientParticles();
    protected abstract SpellManifestationEntity createChild(ServerLevel level, @Nullable UUID parent,
                                                             Vec3 position, Vec3 direction, double power);

    protected boolean supportsImpact() {
        return true;
    }

    public final void excludeCaster() {
        excludeCaster = true;
        if (casterId != null && casterId.equals(homingTargetId)) homingTargetId = null;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(excludeCaster && entity.getUUID().equals(casterId)) && super.canHitEntity(entity);
    }

    public final void enableHoming(@Nullable Entity target, boolean allowLegacyFallback) {
        homing = true;
        homingTargetId = target == null ? null : target.getUUID();
        legacyHomeFallback = allowLegacyFallback;
    }

    public final boolean beginRetrace() {
        if (path == null || isRemoved() || impactSpent || !path.begin()) return false;
        route = null;
        impactGuidance = null;
        detour = null;
        syncAppearance();
        return true;
    }

    public final boolean enableAvoidance() {
        if (!supportsImpact()) return false;
        avoiding = true;
        return true;
    }

    private boolean clearSegment(Vec3 from, Vec3 to) {
        BlockPos a = BlockPos.containing(from);
        BlockPos b = BlockPos.containing(to);
        // These rays span at most seven blocks. Check both crossed chunks on diagonals too.
        if (!level().isInWorldBounds(a) || !level().isInWorldBounds(b)
            || !level().hasChunkAt(a) || !level().hasChunkAt(b)
            || !level().hasChunkAt(new BlockPos(a.getX(), a.getY(), b.getZ()))
            || !level().hasChunkAt(new BlockPos(b.getX(), b.getY(), a.getZ()))) return false;
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
            .getType() == HitResult.Type.MISS;
    }

    public final void beginConvergence(Convergence action) {
        if (path != null && path.returning()) path.cancel();
        detour = null;
        impactGuidance = null;
        route = action;
        syncAppearance();
    }

    /** Direct siblings share a volley. An explicit LINK can regroup several sets of siblings. */
    public final void joinVolley(ImpactVolley group) {
        if (volley != null && volley != group) volley.leave(getUUID());
        volley = group;
    }

    public final List<UUID> claimImpactPeers() {
        return volley == null ? List.of() : volley.claim(getUUID());
    }

    @Nullable private Vec3 impactTargetCenter(@Nullable UUID id) {
        if (id == null || !(level() instanceof ServerLevel level) || (excludeCaster && id.equals(casterId))) return null;
        Entity entity = level.getEntity(id);
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator()
            ? living.getBoundingBox().getCenter() : null;
    }

    public final boolean beginImpactGuidance(@Nullable UUID target, Vec3 point) {
        if (!supportsImpact() || isRemoved() || impactSpent || (target != null && impactTargetCenter(target) == null)) {
            return false;
        }
        var next = ImpactGuidance.create(target, point, effectiveMotion().length());
        if (next == null) return false;
        clearGuidance();
        homing = false;
        homingTargetId = null;
        legacyHomeFallback = false;
        // Some peers have already moved this tick. Lock now, steer everyone from the next tick.
        impactGuidanceStart = level().getGameTime() + 1;
        impactGuidance = next;
        syncAppearance();
        return true;
    }

    public final void enableFlight() {
        flight = true;
        gravityDirection = 0;
        syncAppearance();
    }

    public final boolean enableBounce() {
        if (!supportsImpact() || impactSpent) return false;
        bouncing = true;
        return true;
    }

    public final void enableRedirect() {
        redirected = true;
    }

    public final Vec3 effectiveMotion() {
        return delayed ? storedDelayMotion : getDeltaMovement();
    }

    private void clearGuidance() {
        if (impactGuidance == null && route == null && detour == null && (path == null || !path.returning())) return;
        if (path != null && path.returning()) path.cancel();
        route = null;
        impactGuidance = null;
        detour = null;
        syncAppearance();
    }

    public final void acceptImpulse(Vec3 velocity) {
        clearGuidance();
        if (delayed) storedDelayMotion = velocity;
        else {
            setDeltaMovement(velocity);
            hasImpulse = true;
        }
    }

    public final void accelerate() {
        speedTrend = MotionBehavior.adjustTrend(speedTrend, 1);
    }

    public final void decelerate() {
        speedTrend = MotionBehavior.adjustTrend(speedTrend, -1);
    }

    public final void setVerticalTravel(int direction) {
        verticalTravel = Integer.signum(direction);
    }

    public final void floatInPlace() {
        verticalTravel = 0;
        gravityDirection = 0;
        if (delayed) {
            storedDelayMotion = MotionBehavior.floatMotion(storedDelayMotion);
        } else {
            setDeltaMovement(MotionBehavior.floatMotion(getDeltaMovement()));
            hasImpulse = true;
        }
    }

    public final void setGravityDirection(int direction) {
        gravityDirection = Integer.compare(direction, 0);
    }

    public final boolean activateSustain() {
        if (!(level() instanceof ServerLevel) || impactSpent || isRemoved()) return false;
        ServerPlayer payer = context(SpellPhase.MANIFESTATION).caster();
        if (payer == null) return false;
        boolean active = sustain.activate(() -> paySustain(payer));
        syncAppearance();
        return active;
    }

    private boolean paySustain(ServerPlayer payer) {
        // Provisional base of 2 mana per second, scaling with manifestation power.
        double cost = Math.ceil(2.0D * Math.pow(Math.max(1.0D, basePower), 2));
        if (!ManaData.get(payer).consume(cost)) return false;
        ModNetwork.syncMana(payer);
        return true;
    }

    public final boolean impactSpent() { return impactSpent; }

    public final void setTimerPending(boolean pending) {
        timerPending = pending;
        syncAppearance();
    }

    public final void suspendForDelay() {
        if (delayed) return;
        storedDelayMotion = getDeltaMovement();
        setDeltaMovement(Vec3.ZERO);
        delayed = true;
        syncAppearance();
        hasImpulse = true;
    }

    public final void resumeFromDelay() {
        if (!delayed) return;
        setDeltaMovement(storedDelayMotion);
        delayed = false;
        syncAppearance();
        hasImpulse = true;
    }

    public final boolean armImpact(int gate, List<Integer> continuations) {
        if (impactSpent || !supportsImpact()) return false;
        if (volley != null) volley.arm(getUUID(), gate);
        impactContinuations = continuations.stream().mapToInt(Integer::intValue).toArray();
        return true;
    }

    public final void split(int childCount, List<Integer> continuations,
                            SpellExecutionContext parentContext) {
        if (!(level() instanceof ServerLevel serverLevel) || program == null) return;
        int safeChildren = Math.max(2, Math.min(16, childCount));
        Vec3 motion = delayed ? storedDelayMotion : getDeltaMovement();
        Vec3 currentDirection = motion.lengthSqr() < 0.0001D ? new Vec3(0, 0, 1) : motion.normalize();
        double spreadDegrees = Math.min(42.0D, 12.0D * (safeChildren - 1));
        ImpactVolley siblings = new ImpactVolley();
        for (int index = 0; index < safeChildren; index++) {
            if (!continuations.isEmpty() && !SpellExecutor.canResumeSynchronously()) {
                SpellDebug.termination(parentContext, "split continuation budget exceeded");
                break;
            }
            double fraction = safeChildren == 1 ? 0.5D : (double) index / (safeChildren - 1);
            double yaw = Math.toRadians(-spreadDegrees / 2.0D + spreadDegrees * fraction);
            Vec3 direction = currentDirection.yRot((float) yaw);
            SpellManifestationEntity child = createChild(serverLevel, manifestationId,
                position().add(direction.scale(0.2D)), direction, basePower);
            child.joinVolley(siblings);
            child.excludeCaster = excludeCaster;
            child.homing = homing;
            child.redirected = redirected;
            child.flight = flight;
            child.bouncing = bouncing;
            child.avoiding = avoiding;
            child.syncAppearance();
            child.homingTargetId = homingTargetId;
            child.legacyHomeFallback = legacyHomeFallback;
            child.gravityDirection = gravityDirection;
            child.speedTrend = speedTrend;
            child.verticalTravel = verticalTravel;
            // SPLIT inherits the current speed instead of silently restarting motion.
            child.setDeltaMovement(direction.scale(Math.min(MAX_SPEED, motion.length())));
            // Each surviving child is a separate persistent effect and must fund itself.
            if (sustain.active() && !child.activateSustain()) continue;
            if (!serverLevel.addFreshEntity(child)) continue;
            SpellDebug.child(context(SpellPhase.MANIFESTATION), child.manifestationId());
            SpellExecutionContext childContext = parentContext.withManifestation(child);
            SpellExecutor.execute(program, continuations, childContext);
        }
        discard();
    }

    private void steerTowardTarget() {
        LivingEntity target = resolvedHomeTarget();
        if (target == null) return;
        Vec3 desired = target.getEyePosition().subtract(position());
        Vec3 current = getDeltaMovement();
        if (desired.lengthSqr() < 0.0001D || current.lengthSqr() < 0.0001D) return;
        double speed = current.length();
        double steering = redirected ? 0.65D : HOME_STEERING;
        setDeltaMovement(current.normalize().scale(1.0D - steering)
            .add(desired.normalize().scale(steering)).normalize().scale(speed));
        hasImpulse = true;
    }

    @Nullable
    private LivingEntity resolvedHomeTarget() {
        if (homingTargetId != null && level() instanceof ServerLevel serverLevel) {
            Entity resolved = serverLevel.getEntity(homingTargetId);
            if (resolved instanceof LivingEntity living && living.isAlive()) return living;
        }
        if (!legacyHomeFallback) return null;
        List<LivingEntity> candidates = new ArrayList<>(level().getEntitiesOfClass(LivingEntity.class,
            getBoundingBox().inflate(LEGACY_HOME_RANGE), this::isValidLegacyHomeTarget));
        candidates.sort(Comparator.comparingDouble(this::distanceToSqr));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private boolean isValidLegacyHomeTarget(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.getUUID().equals(casterId);
    }

    private void applyContinuousGravity() {
        if (gravityDirection == 0) return;
        Vec3 motion = getDeltaMovement().add(0.0D, -gravityDirection * GRAVITY_ACCELERATION, 0.0D);
        if (motion.length() > MAX_SPEED) motion = motion.normalize().scale(MAX_SPEED);
        setDeltaMovement(motion);
        hasImpulse = true;
    }

    @Override
    protected void onHit(HitResult result) {
        if (delayed || impactSpent || isRemoved() || !supportsImpact() || level().isClientSide() || !(level() instanceof ServerLevel) || program == null) return;
        Entity target = result instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        BlockPos block = result instanceof BlockHitResult blockHit ? blockHit.getBlockPos() : null;
        Direction face = result instanceof BlockHitResult blockHit ? blockHit.getDirection() : null;
        SpellExecutionContext impact = context(SpellPhase.IMPACT).atImpact(result.getLocation(), target, block, face);
        SpellDebug.impact(impact);
        Vec3 hit = result.getLocation();
        clearGuidance();
        boolean reflect = bouncing && face != null;
        if (reflect) {
            Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
            setPos(hit.add(normal.scale(.01)));
            setDeltaMovement(MotionBehavior.rebound(getDeltaMovement(), normal));
        } else {
            setPos(hit);
            impactSpent = true;
        }
        ((ServerLevel) level()).sendParticles(reflect ? VoidTrail.INDIGO : VoidTrail.SILVER,
            hit.x, hit.y, hit.z, 6, 0.13, 0.13, 0.13, 0.02);
        int[] armed = impactContinuations;
        impactContinuations = new int[0];
        // Keep the source in its volley until IMPACT has delivered the contact to downstream words.
        try {
            SpellExecutor.execute(program, java.util.Arrays.stream(armed).boxed().toList(), impact);
        } finally {
            if (volley != null && impactContinuations.length == 0) volley.leave(getUUID());
        }
        if (reflect && !delayed && !isRemoved()) {
            postContactMotion = getDeltaMovement();
            setDeltaMovement(Vec3.ZERO);
        }
        discardAfterImpactIfReady();
    }

    public final void discardAfterImpactIfReady() {
        if (impactSpent && !delayed && !isRemoved()) discard();
    }

    public final SpellExecutionContext context(SpellPhase phase) {
        return new SpellExecutionContext((ServerLevel) level(), casterId, castId, manifestationId,
            parentManifestationId, phase, position(), this, null, null, null,
            null, null, false, false, basePower, SpellExecutionContext.Focus.ORIGIN, excludeCaster);
    }

    public final UUID manifestationId() { return manifestationId; }
    @Nullable public final UUID parentManifestationId() { return parentManifestationId; }
    public final UUID castId() { return castId; }
    public final double spellPower() { return basePower; }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide() && level() instanceof ServerLevel serverLevel) {
            if (volley != null) volley.leave(getUUID());
            LinkRuntime.unregister(serverLevel, this);
            DelayedSpellRuntime.cancelManifestation(serverLevel, this);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (program != null) tag.put("program", program.save());
        if (path != null) path.save(tag);
        if (route != null) route.save(tag);
        if (impactGuidance != null) impactGuidance.save(tag);
        if (casterId != null) tag.putUUID("caster", casterId);
        if (castId != null) tag.putUUID("cast", castId);
        tag.putUUID("manifestation", manifestationId);
        if (parentManifestationId != null) tag.putUUID("parent_manifestation", parentManifestationId);
        if (homingTargetId != null) tag.putUUID("homing_target", homingTargetId);
        tag.putDouble("base_power", basePower);
        tag.putBoolean("exclude_caster", excludeCaster);
        tag.putBoolean("homing", homing);
        tag.putBoolean("redirected", redirected);
        tag.putBoolean("flight", flight);
        tag.putBoolean("bouncing", bouncing);
        tag.putBoolean("avoiding", avoiding);
        if (detour != null) detour.save(tag);
        tag.putBoolean("legacy_home_fallback", legacyHomeFallback);
        tag.putInt("gravity_direction", gravityDirection);
        tag.putInt("speed_trend", speedTrend);
        tag.putInt("vertical_travel", verticalTravel);
        tag.putIntArray("impact_continuations", impactContinuations);
        tag.putBoolean("delayed", delayed);
        tag.putBoolean("timer_pending", timerPending);
        tag.putBoolean("impact_spent", impactSpent);
        tag.putInt("active_lifetime_ticks", lifetime.activeTicks());
        tag.putBoolean("sustain_active", sustain.active());
        tag.putInt("sustain_paid_ticks", sustain.paidTicks());
        tag.putDouble("delay_motion_x", storedDelayMotion.x);
        tag.putDouble("delay_motion_y", storedDelayMotion.y);
        tag.putDouble("delay_motion_z", storedDelayMotion.z);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("program")) program = SpellProgram.load(tag.getCompound("program"));
        path = program != null && program.needsHistory() ? TravelPath.load(tag) : null;
        route = path != null && path.returning() ? null : Convergence.load(tag);
        impactGuidance = supportsImpact() && route == null && (path == null || !path.returning())
            ? ImpactGuidance.load(tag) : null;
        if (tag.hasUUID("caster")) casterId = tag.getUUID("caster");
        if (tag.hasUUID("cast")) castId = tag.getUUID("cast");
        if (tag.hasUUID("manifestation")) manifestationId = tag.getUUID("manifestation");
        parentManifestationId = tag.hasUUID("parent_manifestation") ? tag.getUUID("parent_manifestation") : null;
        homingTargetId = tag.hasUUID("homing_target") ? tag.getUUID("homing_target") : null;
        basePower = tag.getDouble("base_power");
        excludeCaster = tag.getBoolean("exclude_caster");
        homing = tag.getBoolean("homing");
        redirected = tag.getBoolean("redirected");
        flight = tag.getBoolean("flight");
        bouncing = tag.getBoolean("bouncing");
        avoiding = supportsImpact() && tag.getBoolean("avoiding");
        detour = avoiding && impactGuidance == null && route == null && (path == null || !path.returning())
            ? WallDetour.load(tag, position()) : null;
        legacyHomeFallback = tag.getBoolean("legacy_home_fallback");
        gravityDirection = Integer.compare(tag.getInt("gravity_direction"), 0);
        verticalTravel = Integer.signum(tag.getInt("vertical_travel"));
        speedTrend = MotionBehavior.boundedTrend(tag.getInt("speed_trend"));
        impactContinuations = tag.getIntArray("impact_continuations");
        delayed = tag.getBoolean("delayed");
        impactSpent = tag.getBoolean("impact_spent");
        orphanedDelay = delayed || tag.getBoolean("timer_pending");
        lifetime = new ManifestationLifetime(tag.getInt("active_lifetime_ticks"));
        sustain = new SustainClock(tag.getBoolean("sustain_active"), tag.getInt("sustain_paid_ticks"));
        syncAppearance();
        storedDelayMotion = new Vec3(tag.getDouble("delay_motion_x"), tag.getDouble("delay_motion_y"),
            tag.getDouble("delay_motion_z"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
