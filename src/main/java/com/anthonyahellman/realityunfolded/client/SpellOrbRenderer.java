package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.entity.SpellOrbEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class SpellOrbRenderer extends ManifestationRenderer<SpellOrbEntity> {
    public SpellOrbRenderer(EntityRendererProvider.Context context) {
        super(context, true);
    }
}
