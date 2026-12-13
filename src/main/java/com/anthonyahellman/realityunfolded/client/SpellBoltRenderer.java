package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.entity.SpellBoltEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class SpellBoltRenderer extends ManifestationRenderer<SpellBoltEntity> {
    public SpellBoltRenderer(EntityRendererProvider.Context context) {
        super(context, false);
    }
}
