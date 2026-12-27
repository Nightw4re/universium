package com.universium.astrafabrica.client;

import com.universium.astrafabrica.turret.Bullet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** A bullet in flight is all but unseen: a speck, not the picture of its item. */
public class BulletRenderer extends ThrownItemRenderer<Bullet> {
    private static final float SIZE = 0.15F;

    public BulletRenderer(EntityRendererProvider.Context context) {
        super(context, SIZE, false);
    }
}
