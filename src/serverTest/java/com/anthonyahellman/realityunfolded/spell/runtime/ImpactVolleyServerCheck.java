package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.ManifestationAppearance;
import com.anthonyahellman.realityunfolded.entity.SpellBoltEntity;
import com.anthonyahellman.realityunfolded.entity.SpellOrbEntity;
import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.spell.SpellCastService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** Live projectile collisions, with one harmless marker spawned per physical hit. */
final class ImpactVolleyServerCheck {
    private final ServerLevel level;
    private final ServerPlayer owner;
    private final Zombie target;
    private final UUID cast;
    private final List<SpellBoltEntity> bolts;
    private final AABB area;
    private final boolean linked;
    private final Vec3 origin;
    private int sample;
    private boolean shifted;
    private boolean arrived;

    ImpactVolleyServerCheck(ServerLevel level, ServerPlayer owner, Vec3 eye, boolean linked) throws Exception {
        this.level = level;
        this.origin = eye;
        this.owner = owner;
        this.linked = linked;
        this.area = new AABB(eye, eye.add(0,0,12)).inflate(4);
        owner.teleportTo(eye.x, eye.y - owner.getEyeHeight(), eye.z);
        owner.setDeltaMovement(Vec3.ZERO);
        owner.setYRot(0);
        owner.setXRot(0);
        target = new Zombie(level);
        target.setBaby(false);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setInvulnerable(true);
        // One central bolt for the triple, or one offset bolt for the direct pair.
        target.setPos(eye.add(linked ? 0 : .64, -.9, 6));
        require(level.addFreshEntity(target), "volley target spawn");
        ManaData.get(owner).regenerate(4000);
        String split = linked ? "SPLIT(3) LINK" : "SPLIT";
        var result = SpellCastService.cast(owner, "OTHER BOLT FLIGHT VELOCITY(5) " + split + " IMPACT CONVERGE ORB");
        cast = result.castId();
        bolts = level.getEntitiesOfClass(SpellBoltEntity.class, area, b -> cast.equals(b.castId()));
        require(bolts.size() == (linked ? 3 : 2), "incorrect volley count");
        require(result.manaCost() == (linked ? 78 : 51), "incorrect volley price");
        sample(List.of());
    }

    private List<SpellOrbEntity> markers() {
        return level.getEntitiesOfClass(SpellOrbEntity.class, area, orb -> cast.equals(orb.castId()));
    }

    /** Compact, caster-relative samples for replaying the isolated server test. */
    private void sample(List<SpellOrbEntity> effects) {
        if (!linked) return;
        StringBuilder row = new StringBuilder().append(sample++).append(' ');
        writePoint(row, target.position());
        for (var bolt : bolts) {
            row.append(bolt.isRemoved() ? -1 : bolt.appearance()).append(' ');
            writePoint(row, bolt.position());
        }
        for (var orb : effects) writePoint(row, orb.position());
        RealityUnfolded.LOGGER.info("[RU VOLLEY PATH] {}", row);
    }

    private void writePoint(StringBuilder row, Vec3 p) {
        row.append(Math.round((p.x - origin.x) * 10000)).append(' ')
            .append(Math.round((p.z - origin.z) * 10000)).append(' ');
    }

    void tick() {
        if (arrived) return;
        require(DelayedSpellRuntime.continuationCount(level, cast) == 0, "impact unexpectedly used a timer");
        var live = bolts.stream().filter(b -> !b.isRemoved()).toList();
        var markers = markers();
        sample(markers);
        require(markers.size() + live.size() == bolts.size(), "suffix skipped or replayed");
        if (!shifted && live.size() < bolts.size()) {
            require(markers.size() == 1 && !live.isEmpty(), "first contact must be isolated");
            require(live.stream().allMatch(b -> (b.appearance() & ManifestationAppearance.CONVERGING) != 0),
                "a surviving bolt did not receive the first contact");
            target.setPos(target.position().add(0, 0, 3));
            shifted = true;
        }
        if (live.isEmpty()) {
            require(shifted, "target never moved");
            long newHits = markers.stream().filter(o -> o.getZ() > target.getZ() - 1).count();
            require(newHits == bolts.size() - 1, "followers returned to an old location");
            require(bolts.stream().allMatch(SpellBoltEntity::impactSpent), "unspent follower disappeared");
            arrived = true;
            RealityUnfolded.LOGGER.info("[RU SERVER TEST] {} bolts followed one moving target, one effect per hit, linked={}",
                bolts.size(), linked);
        }
    }

    void finish() {
        require(arrived, "moving target not reached");
        require(DelayedSpellRuntime.continuationCount(level, cast) == 0, "unexpected continuation");
        require(ManaData.get(owner).current() >= (linked ? 22 : 49), "second debit for redirected bolts");
        markers().forEach(SpellOrbEntity::discard);
        target.discard();
    }

    static final class Terrain {
        private final ServerLevel world;
        private final BlockPos obstacle;
        private final boolean fixed;
        private final List<SpellBoltEntity> shots;
        private boolean sawTurn;

        Terrain(ServerLevel world, ServerPlayer owner, Vec3 eye, boolean fixed) throws Exception {
            this.world = world;
            this.fixed = fixed;
            obstacle = BlockPos.containing(eye.add(0, 0, 6));
            require(world.getBlockState(obstacle).isAir(), "needs clear block test cell");
            world.setBlockAndUpdate(obstacle, Blocks.STONE.defaultBlockState());
            ManaData.get(owner).regenerate(4000);
            var cast = SpellCastService.cast(owner, "OTHER BOLT FLIGHT VELOCITY(5) SPLIT(3) IMPACT "
                + (fixed ? "POSITION " : "") + "CONVERGE");
            shots = world.getEntitiesOfClass(SpellBoltEntity.class, new AABB(obstacle).inflate(9),
                bolt -> cast.castId().equals(bolt.castId()));
            require(shots.size() == 3, "expected one terrain volley");
        }

        void tick() {
            boolean steering = shots.stream().anyMatch(b -> !b.isRemoved()
                && (b.appearance() & ManifestationAppearance.CONVERGING) != 0);
            if (steering) sawTurn = true;
            if (!fixed) require(!steering, "wall stole a living-target signal");
        }

        void finish() {
            require(sawTurn == fixed, "missing fixed-point turn");
            long hits = shots.stream().filter(SpellBoltEntity::impactSpent).count();
            require(hits == (fixed ? 3 : 1), "wrong number of terrain contacts: " + hits);
            shots.forEach(SpellBoltEntity::discard);
            world.setBlockAndUpdate(obstacle, Blocks.AIR.defaultBlockState());
        }
    }

    private static void require(boolean passed, String why) {
        if (!passed) throw new AssertionError(why);
    }
}
