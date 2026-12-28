package com.universium.astranavis.client;

import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astranavis.block.HelmBlock;
import com.universium.astranavis.ship.Aboard;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipUse;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Using a block of a flying ship: the game does not see those, so what is aimed at is found here. */
public final class ShipAim {
    private static Consumer<CustomPacketPayload> send;
    private static int used = -100;

    private ShipAim() {
    }

    static void sender(Consumer<CustomPacketPayload> loader) {
        send = loader;
    }

    /** Called before the game uses what is aimed at. True when a block of a ship took the use. */
    public static boolean use(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || send == null || player.isSpectator() || player.isSecondaryUseActive()) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange();
        HitResult seen = minecraft.hitResult;
        // Something of the world nearer than the block comes first. The box of a ship itself does not count.
        if (seen != null && seen.getType() != HitResult.Type.MISS
                && !(seen instanceof EntityHitResult entity && entity.getEntity() instanceof ShipEntity)) {
            reach = Math.min(reach, eye.distanceTo(seen.getLocation()));
        }
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        ShipEntity hit = null;
        BlockPos at = null;
        double nearest = Double.MAX_VALUE;
        for (ShipEntity ship : player.level().getEntitiesOfClass(ShipEntity.class,
                player.getBoundingBox().inflate(96))) {
            Vec3 from = ship.toShip(eye);
            Vec3 to = ship.toShip(end);
            AABB way = new AABB(from, to);
            for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(way.minX, way.minY, way.minZ),
                    BlockPos.containing(way.maxX, way.maxY, way.maxZ))) {
                BlockState state = ship.blocks().get(cell);
                if (state == null) {
                    continue;
                }
                var met = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).clip(from, to, cell);
                if (met != null && met.getLocation().distanceToSqr(from) < nearest) {
                    nearest = met.getLocation().distanceToSqr(from);
                    hit = ship;
                    at = cell.immutable();
                }
            }
        }
        if (hit == null) {
            return false;
        }
        BlockState state = hit.blocks().get(at);
        boolean turret = state.getBlock() instanceof ControllerBlock && player.getMainHandItem().isEmpty();
        if (state.getBlock() instanceof HelmBlock || !turret && !Aboard.opens(state)) {
            return false;
        }
        // Held down, the button asks again every tick until the window is there.
        if (Math.abs(player.tickCount - used) >= 5) {
            used = player.tickCount;
            send.accept(new ShipUse(hit.getId(), at));
        }
        return true;
    }
}
