package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.entity.ManifestationAppearance;
import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Emissive procedural geometry stays visible even with minimal client particles. */
abstract class ManifestationRenderer<T extends SpellManifestationEntity> extends EntityRenderer<T> {
    private final boolean orb;

    protected ManifestationRenderer(EntityRendererProvider.Context context, boolean orb) {
        super(context);
        this.orb = orb;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        int flags = entity.appearance();
        double age = entity.tickCount + partialTick;
        double spin = (flags & ManifestationAppearance.HELD) == 0 ? age : 0;
        VertexConsumer vertices = buffers.getBuffer(RenderType.lightning());
        if (!orb) {
            Vec3 travel = entity.getDeltaMovement();
            poses.pushPose();
            if (travel.lengthSqr() > 1.0e-8) {
                poses.mulPose(Axis.YP.rotation((float) Math.atan2(travel.x, travel.z)));
                poses.mulPose(Axis.XP.rotation((float) -Math.atan2(travel.y, travel.horizontalDistance())));
            } else {
                poses.mulPose(entityRenderDispatcher.cameraOrientation());
            }
            VoidMesh.bolt(sink(poses.last().pose(), vertices), spin);
            poses.popPose();
        }
        poses.pushPose();
        poses.mulPose(entityRenderDispatcher.cameraOrientation());
        VoidMesh.Vertex face = sink(poses.last().pose(), vertices);
        if (orb) VoidMesh.orb(face, spin);
        VoidMesh.accents(face, orb, age, flags);
        poses.popPose();
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    private static VoidMesh.Vertex sink(Matrix4f pose, VertexConsumer buffer) {
        return (x, y, z, rgb, alpha) -> buffer.vertex(pose, (float) x, (float) y, (float) z)
            .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
    }

    @Override public ResourceLocation getTextureLocation(T entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
