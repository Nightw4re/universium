package com.universium.astranavis.neoforge.mixin;

import com.universium.astranavis.client.ShipView;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns the third person camera of a pilot on the whole ship. The ground does not push it in. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    private Entity entity;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void move(float forwards, float up, float right);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void astranavis$ship(float partial, CallbackInfo info) {
        ShipEntity ship = detached ? ShipView.of(entity) : null;
        if (ship != null) {
            setPosition(ShipView.target(ship, partial));
            move(-ShipView.distance(ship), 0.0F, 0.0F);
        }
    }
}
