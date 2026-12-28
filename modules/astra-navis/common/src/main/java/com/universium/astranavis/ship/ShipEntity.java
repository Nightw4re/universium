package com.universium.astranavis.ship;

import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What players see and use of a flying ship: it stands where the helm is. The ship itself belongs to the
 * {@link Shipyard}, which makes this again when it is gone, so it is never saved.
 */
public class ShipEntity extends Entity {
    private static final EntityDataAccessor<Quaternionfc> ROTATION =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<Integer> SHIP =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    /** Where in the grid the cushions riding this are, as "id x y z;" for each. */
    private static final EntityDataAccessor<String> SEATS =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    /** The cannons and their groups, as "x y z mask;" for each. */
    private static final EntityDataAccessor<String> GUNS =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    /** What the engines are doing, packed by {@link Thrust}; told to everybody who sees the ship. */
    private static final EntityDataAccessor<Integer> THRUST =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    /** How full the shields are, from 0 to 1. */
    private static final EntityDataAccessor<Float> SHIELD =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    /** Counts the blows the shields have taken. */
    private static final EntityDataAccessor<Integer> HITS =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    /**
     * The turrets somebody is at, as "stand gunner controller-xyz pivot-xyz rest cells-xyz...;" for each, in the grid.
     */
    private static final EntityDataAccessor<String> TURRETS =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    /** Where the pilot sits, from the middle of the floor of the helm: behind it. */
    private static final Vector3f SEAT = new Vector3f(0.0F, 0.0F, -1.0F);

    /** On the server the blocks as they were put together; on a client the ones it was told. */
    private List<ShipBlocks.Part> parts = List.of();
    private Map<BlockPos, BlockState> blocks = Map.of();
    /** The middle of the box around the blocks, in the grid, and how far from it the blocks reach. */
    private Vec3 middle = new Vec3(0.5, 0.5, 0.5);
    private double radius = 1;
    private final Quaternionf turned = new Quaternionf();
    /** The ticks left to reach the turning last told, as the position takes them. */
    private int turning;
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
        // Not an immutable map of the JDK: positions in a grid collide so much there that a big ship takes minutes.
        Map<BlockPos, BlockState> found = new HashMap<>(parts.size() * 2);
        parts.forEach(part -> found.put(part.at(), part.state()));
        this.blocks = Collections.unmodifiableMap(found);
        measure();
    }

    private void measure() {
        if (parts.isEmpty()) {
            return;
        }
        BlockPos first = parts.get(0).at();
        AABB box = new AABB(first);
        for (ShipBlocks.Part part : parts) {
            box = box.minmax(new AABB(part.at()));
        }
        middle = box.getCenter();
        radius = new Vec3(box.getXsize(), box.getYsize(), box.getZsize()).length() / 2;
    }

    public Vec3 middle() {
        return middle;
    }

    public double radius() {
        return radius;
    }

    /** The blocks of a ship that arrives in pieces, until the last one. */
    private final List<ShipBlocks.Part> arriving = new ArrayList<>();

    /** Takes one message of the blocks, on a client. */
    public void receive(ShipBlocks piece) {
        if (piece.from() == -2) {
            change(piece.parts());
            return;
        }
        if (piece.from() < 0) {
            Set<BlockPos> gone = piece.parts().stream().map(ShipBlocks.Part::at).collect(Collectors.toSet());
            parts(parts.stream().filter(part -> !gone.contains(part.at())).toList());
            return;
        }
        if (piece.from() == 0) {
            arriving.clear();
        }
        if (piece.from() != arriving.size()) {
            return;
        }
        arriving.addAll(piece.parts());
        if (arriving.size() == piece.total()) {
            parts(arriving);
            arriving.clear();
        }
    }

    /** Puts other blocks where some of the ship are. */
    void change(List<ShipBlocks.Part> changed) {
        Map<BlockPos, ShipBlocks.Part> now = changed.stream()
                .collect(Collectors.toMap(ShipBlocks.Part::at, part -> part));
        parts(parts.stream().map(part -> now.getOrDefault(part.at(), part)).toList());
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
            if (turning > 0) {
                turned.slerp(rotation(), 1.0F / turning--);
            }
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (accessor == ROTATION && level() != null && level().isClientSide()) {
            if (firstTick) {
                // A ship seen for the first time is as it is turned. Turning up to it would take whoever stands on it
                // around the helm.
                turned.set(rotation());
                turnedBefore.set(rotation());
            } else {
                turning = 3;
            }
        }
    }

    /** The turning this side draws, seats and collides with: the latest on a server, smoothed on a client. */
    public Quaternionf turning() {
        return level().isClientSide() ? new Quaternionf(turned) : new Quaternionf(rotation());
    }

    /** A point of the world in the grid of the ship's blocks. */
    public Vec3 toShip(Vec3 point, Vec3 origin, Quaternionf turn) {
        Vector3d local = new Quaterniond(turn).normalize().conjugate()
                .transform(new Vector3d(point.x - origin.x, point.y - origin.y, point.z - origin.z));
        return new Vec3(local.x + 0.5, local.y, local.z + 0.5);
    }

    /** A point of the grid of the ship's blocks in the world. */
    public Vec3 toWorld(Vec3 local, Vec3 origin, Quaternionf turn) {
        Vector3d out = new Quaterniond(turn).normalize()
                .transform(new Vector3d(local.x - 0.5, local.y, local.z - 0.5));
        return origin.add(out.x, out.y, out.z);
    }

    public Vec3 toShip(Vec3 point) {
        return toShip(point, position(), turning());
    }

    /** Whether a point of the grid is on a ship: at most a jump above one of its blocks. */
    public boolean over(Vec3 local) {
        BlockPos at = BlockPos.containing(local);
        for (int down = 0; down <= 3; down++) {
            if (blocks().containsKey(at.below(down))) {
                return true;
            }
        }
        return false;
    }

    /** The blocks by where they are in the grid. */
    public Map<BlockPos, BlockState> blocks() {
        return blocks;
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

    /** A cannon of this ship and the weapon groups it is in, as bits. */
    public record Gun(BlockPos at, int mask) {
    }

    public List<Gun> guns() {
        List<Gun> guns = new ArrayList<>();
        for (String one : entityData.get(GUNS).split(";")) {
            String[] parts = one.split(" ");
            if (parts.length == 4) {
                guns.add(new Gun(new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2])), Integer.parseInt(parts[3])));
            }
        }
        return guns;
    }

    void guns(List<Gun> guns) {
        StringBuilder told = new StringBuilder();
        guns.forEach(gun -> told.append(gun.at().getX()).append(' ').append(gun.at().getY()).append(' ')
                .append(gun.at().getZ()).append(' ').append(gun.mask()).append(';'));
        entityData.set(GUNS, told.toString());
    }

    public Thrust thrust() {
        return Thrust.unpack(entityData.get(THRUST));
    }

    void thrust(Thrust thrust) {
        entityData.set(THRUST, thrust.pack());
    }

    public float shield() {
        return entityData.get(SHIELD);
    }

    /** A drop in the shields counts as a blow. */
    void shield(float fraction) {
        if (fraction < shield() - 0.001F) {
            entityData.set(HITS, hits() + 1);
        }
        entityData.set(SHIELD, fraction);
    }

    public int hits() {
        return entityData.get(HITS);
    }

    void seats(String places) {
        entityData.set(SEATS, places);
    }

    public String turretData() {
        return entityData.get(TURRETS);
    }

    public List<Turret> turrets() {
        return Turret.read(turretData());
    }

    void turrets(List<Turret> turrets) {
        entityData.set(TURRETS, Turret.write(turrets));
    }

    /** Where in the grid an entity riding this is, or null when it is not a cushion. */
    private Vec3 seatOf(Entity passenger) {
        for (String one : entityData.get(SEATS).split(";")) {
            String[] parts = one.split(" ");
            if (parts.length == 4 && Integer.parseInt(parts[0]) == passenger.getId()) {
                return new Vec3(Float.parseFloat(parts[1]), Float.parseFloat(parts[2]), Float.parseFloat(parts[3]));
            }
        }
        return null;
    }

    /** Who sits at the helm, or null. Cushions ride along too. */
    public Entity pilot() {
        return getPassengers().stream().filter(passenger -> passenger instanceof Player).findFirst().orElse(null);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Cushion || passenger instanceof ArmorStand
                || passenger instanceof Player && pilot() == null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ROTATION, new Quaternionf());
        builder.define(SHIP, 0);
        builder.define(SEATS, "");
        builder.define(TURRETS, "");
        builder.define(THRUST, 0);
        builder.define(GUNS, "");
        builder.define(SHIELD, 0.0F);
        builder.define(HITS, 0);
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

    /** A ship is far larger than the box of its entity; it is seen as far as it is told of. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    // Its own shots start beside it; what hits a ship is found against its blocks.
    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    /** Used, the player takes the helm; used while sneaking, the ship is set down as blocks again. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 hit) {
        if (level() instanceof ServerLevel level && player instanceof ServerPlayer one) {
            if (player.isSecondaryUseActive()) {
                player.sendOverlayMessage(Shipyard.of(level.getServer()).disassemble(ship()).message());
            } else if (player.getItemInHand(hand).is(Items.COMPASS)) {
                Shipyard.of(level.getServer()).claim(ship(), one.getUUID());
                ShipCompass.bind(player.getItemInHand(hand).split(1), ship(), one);
            } else {
                player.startRiding(this);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Where in the grid a pilot stands up: at the seat behind the helm, or on top of the helm when a block is there.
     */
    public Vec3 standUp() {
        return blocks.containsKey(new BlockPos(0, 0, -1)) ? new Vec3(0.5, 1.05, 0.5) : new Vec3(0.5, 0.05, -0.5);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return toWorld(standUp(), position(), turning());
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (passenger instanceof Cushion) {
            Vec3 local = seatOf(passenger);
            if (local != null) {
                Vec3 to = toWorld(local, position(), turning());
                move.accept(passenger, to.x, to.y, to.z);
            }
            return;
        }
        if (passenger instanceof ArmorStand) {
            for (Turret turret : turrets()) {
                if (turret.stand() == passenger.getId()) {
                    Entity gunner = level().getEntity(turret.gunner());
                    if (gunner != null) {
                        Vec3 to = toWorld(turret.seat(turret.look(gunner.getViewVector(1.0F), turning())),
                                position(), turning());
                        move.accept(passenger, to.x, to.y, to.z);
                    }
                    break;
                }
            }
            return;
        }
        Vector3f seat = turning().transform(new Vector3f(SEAT));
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
