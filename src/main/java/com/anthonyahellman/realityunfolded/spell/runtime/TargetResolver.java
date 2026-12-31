package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.spell.EntityQuery;
import com.anthonyahellman.realityunfolded.spell.SpellExecutionContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.level.entity.EntityTypeTest;
import java.util.ArrayList;
import net.minecraftforge.common.ForgeMod;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

public final class TargetResolver {
    public static final double QUERY_RADIUS = 32.0D;
    public static final int MAX_CANDIDATES = 64;

    public static final double HOP_RADIUS = 8.0D;

    private TargetResolver() {}

    public static List<LivingEntity> candidates(SpellExecutionContext context, EntityQuery query) {
        AABB area = new AABB(context.position(), context.position()).inflate(QUERY_RADIUS);
        return context.level().getEntitiesOfClass(LivingEntity.class, area, entity -> matches(context, query, entity))
            .stream()
            .sorted(Comparator.comparingDouble((LivingEntity entity) -> entity.distanceToSqr(context.position()))
                .thenComparing(Entity::getUUID))
            .limit(MAX_CANDIDATES)
            .toList();
    }

    @Nullable
    public static LivingEntity nearest(SpellExecutionContext context, EntityQuery query) {
        AABB area = new AABB(context.position(), context.position()).inflate(QUERY_RADIUS);
        return context.level().getEntitiesOfClass(LivingEntity.class, area, entity -> matches(context, query, entity))
            .stream().min(Comparator.comparingDouble((LivingEntity entity) -> entity.distanceToSqr(context.position()))
                .thenComparing(Entity::getUUID))
            .orElse(null);
    }

    @Nullable
    public static LivingEntity nextHop(SpellExecutionContext context, EntityQuery query,
                                       Vec3 origin, Set<UUID> visited) {
        AABB area = new AABB(origin, origin).inflate(HOP_RADIUS);
        return context.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> !visited.contains(e.getUUID()) && matches(context, query, e)
                    && e.getBoundingBox().getCenter().distanceToSqr(origin) <= HOP_RADIUS * HOP_RADIUS)
            .stream().min(Comparator.comparingDouble((LivingEntity e) ->
                e.getBoundingBox().getCenter().distanceToSqr(origin)).thenComparing(Entity::getUUID))
            .orElse(null);
    }

    public static boolean any(SpellExecutionContext context, EntityQuery query) {
        AABB area = new AABB(context.position(), context.position()).inflate(QUERY_RADIUS);
        List<LivingEntity> first = new ArrayList<>(1);
        context.level().getEntities(EntityTypeTest.forClass(LivingEntity.class), area,
            entity -> matches(context, query, entity), first, 1);
        return !first.isEmpty();
    }

    public static boolean matches(SpellExecutionContext context, EntityQuery query, LivingEntity entity) {
        if (!context.permits(entity) || !entity.isAlive() || entity.isSpectator()) return false;
        if (!query.includeCaster() && entity.getUUID().equals(context.casterId())) return false;
        if (query.kind() == EntityQuery.Kind.PLAYER && !(entity instanceof Player)) return false;
        if (query.requires(EntityQuery.Property.HOSTILE) && !(entity instanceof Enemy)) return false;
        if (query.requires(EntityQuery.Property.UNDEAD) && entity.getMobType() != MobType.UNDEAD) return false;
        return !query.requires(EntityQuery.Property.AQUATIC) || entity.getMobType() == MobType.WATER;
    }

    public static double blockReach(ServerPlayer player) {
        return Math.max(1.0D, player.getAttributeValue(ForgeMod.BLOCK_REACH.get()));
    }

    public static double entityReach(ServerPlayer player) {
        return Math.max(1.0D, player.getAttributeValue(ForgeMod.ENTITY_REACH.get()));
    }
}

