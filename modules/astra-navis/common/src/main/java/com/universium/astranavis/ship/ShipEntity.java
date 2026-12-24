package com.universium.astranavis.ship;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import java.util.List;

/**
 * What players see and use of a flying ship: it stands where the helm is. The ship itself belongs to the
 * {@link Shipyard}, which makes this again when it is gone, so it is never saved.
 */
public class ShipEntity extends Entity {
    private static final EntityDataAccessor<Quaternionfc> ROTATION =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<Integer> SHIP =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    /** Where the pilot sits, from the middle of the floor of the helm: behind it. */
    private static final Vector3f SEAT = new Vector3f(0.0F, 0.0F, -1.0F);

    /** On the server the blocks as they were put together; on a client the ones it was told. */
    private List<ShipBlocks.Part> parts = List.of();
    private final Quaternionf turned = new Quaternionf();
    private final Quaternionf turnedBefore = new Quaternionf();

    public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public List<ShipBlocks.Part> parts() {
        return parts;
    }

    public void parts(List<ShipBlocks.Part> parts) {
        this.parts = List.copyOf(parts);
    }

    /** The turning between the last tick and this one, for drawing on a client. */
    public Quaternionf rotation(float partial) {
        return turnedBefore.slerp(turned, partial, new Quaternionf());
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            interpolationHandler.interpolate();
            turnedBefore.set(turned);
            turned.set(rotation());
        }
    }

    public int ship() {
        return entityData.get(SHIP);
    }

    void ship(int id) {
        entityData.set(SHIP, id);
    }

    public Quaternionfc rotation() {
        return entityData.get(ROTATION);
    }

    void rotation(Quaternionfc rotation) {
        entityData.set(ROTATION, rotation);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ROTATION, new Quaternionf());
        builder.define(SHIP, 0);
    }

    // Not saved, but not through the entity type's noSave: nothing can ride a type that says so.
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean saveAsPassenger(ValueOutput output) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    /** Used, the player takes the helm; used while sneaking, the ship is set down as blocks again. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 hit) {
        if (level() instanceof ServerLevel level && player instanceof ServerPlayer) {
            if (player.isSecondaryUseActive()) {
                player.sendOverlayMessage(Shipyard.of(level.getServer()).disassemble(ship()).message());
            } else {
                player.startRiding(this);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vector3f seat = rotation().transform(new Vector3f(SEAT));
        move.accept(passenger, getX() + seat.x, getY() + seat.y, getZ() + seat.z);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
