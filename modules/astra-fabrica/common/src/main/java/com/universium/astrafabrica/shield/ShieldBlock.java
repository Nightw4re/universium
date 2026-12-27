package com.universium.astrafabrica.shield;

import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import com.universium.astrafabrica.motion.Selection;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.core.Barrier;
import com.universium.astrafabrica.motion.Turret;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The emitter of an energy shield: while power reaches it, shots do not get through a ball about it. A use with an
 * empty hand widens the ball, sneaking changes which way it stops them. Balls that overlap have no wall between them.
 */
public class ShieldBlock extends Block implements EntityBlock {
    public static final IntegerProperty RADIUS = IntegerProperty.create("radius", 3, 12);
    public static final EnumProperty<Stops> STOPS = EnumProperty.create("stops", Stops.class);

    public enum Stops implements StringRepresentable {
        IN, OUT, BOTH;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** A shield that is up, and when it was last seen so. */
    private record Up(Barrier.Ball ball, long seen) {
    }

    private static final Map<ServerLevel, Map<BlockPos, Up>> UP = new WeakHashMap<>();
    /** What stopping one shot costs, in the units ships count energy by. */
    private static final int HIT = 10;
    /** Ticks between two drawings of the surface. */
    private static final int DRAWN = 10;

    public ShieldBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RADIUS, 5).setValue(STOPS, Stops.IN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RADIUS, STOPS);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one) {
            BlockState now = one.isShiftKeyDown() ? state.cycle(STOPS) : state.cycle(RADIUS);
            level.setBlock(pos, now, Block.UPDATE_CLIENTS);
            one.sendOverlayMessage(Component.translatable("astrafabrica.shield.set", now.getValue(RADIUS),
                    Component.translatable("astrafabrica.shield.stops." + now.getValue(STOPS).getSerializedName())));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShieldBlockEntity(pos, state);
    }

    /** Creative mode drops nothing: an emitter that was set up drops all the same, so that nothing set is lost. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative() && level.getBlockEntity(pos) instanceof ShieldBlockEntity kept
                && (!kept.shape().isEmpty() || state != defaultBlockState())) {
            Block.dropResources(state, (ServerLevel) level, pos, kept);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        if (!(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)) {
            return;
        }
        Map<BlockPos, Up> all = UP.computeIfAbsent(level, key -> new java.util.HashMap<>());
        long time = level.getGameTime();
        if (time < emitter.downUntil()) {
            all.remove(pos);
            return;
        }
        Breathing breathing = Breathing.of(level.getServer());
        // As part of a turret it goes round with it and draws on what feeds the controller.
        Turret.Mount mount = Turret.mounted(level, pos);
        // Power is paid for every two seconds, as the holders of air pay.
        Up before = all.get(pos);
        boolean paid = before != null && time % AirBlock.PERIOD != 0;
        if (!paid && !breathing.powered(level, pos, state)
                && (mount == null || !breathing.powered(level, mount.power(), state))) {
            // One that was up and ran out stays down a while.
            if (before != null) {
                down(level, pos, emitter, all);
            }
            return;
        }
        Vec3 middle = mount == null ? Vec3.atCenterOf(pos) : mount.at();
        boolean shaped = !emitter.cells().isEmpty();
        int radius = state.getValue(RADIUS);
        Barrier.Ball own = new Barrier.Ball(middle.x, middle.y, middle.z, radius);
        // A shape joins no ball: for the others it is not there.
        all.put(pos, new Up(shaped ? new Barrier.Ball(middle.x, middle.y, middle.z, -1) : own, time));
        all.values().removeIf(up -> time - up.seen() > 2);
        List<Barrier.Ball> others = new ArrayList<>();
        all.forEach((at, up) -> {
            if (!at.equals(pos) && up.ball().radius() > 0) {
                others.add(up.ball());
            }
        });
        Stops stops = state.getValue(STOPS);
        boolean in = stops != Stops.OUT;
        boolean out = stops != Stops.IN;
        double reach = shaped ? Selection.REACH + 6 : radius + 6;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class,
                new AABB(middle, middle).inflate(reach))) {
            // Block ticks come before entities move: this is the way it is about to go.
            Vec3 from = shot.position();
            Vec3 to = from.add(shot.getDeltaMovement().scale(1.1));
            double along;
            if (shaped) {
                // The shape is kept as it stands at rest: the way is turned back to it.
                Vec3 a = rest(mount, pos, from);
                Vec3 b = rest(mount, pos, to);
                along = Barrier.entering(emitter.cells(), new double[] {0.5, 0.5, 0.5},
                        new double[] {a.x, a.y, a.z}, new double[] {b.x, b.y, b.z}, in, out);
            } else {
                along = Barrier.crossing(own, others, new double[] {from.x, from.y, from.z},
                        new double[] {to.x, to.y, to.z}, in, out);
            }
            if (along < 0) {
                continue;
            }
            // Each shot stopped is paid for; what cannot pay lets it through and goes down.
            if (!breathing.shoot(level, pos, HIT) && (mount == null || !breathing.shoot(level, mount.power(), HIT))) {
                down(level, pos, emitter, all);
                return;
            }
            Vec3 at = from.lerp(to, along);
            shot.discard();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.3);
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
        }
        if (time % DRAWN == 0) {
            if (shaped) {
                draw(level, pos, mount, emitter.shape());
            } else {
                draw(level, own, others);
            }
        }
    }

    private void down(ServerLevel level, BlockPos pos, ShieldBlockEntity emitter, Map<BlockPos, Up> all) {
        all.remove(pos);
        emitter.downUntil(level.getGameTime() + 20L * Breathing.of(level.getServer()).shieldCooldown());
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 1.4F);
    }

    /** A place of the level as it is from the emitter at rest. */
    private static Vec3 rest(Turret.@Nullable Mount mount, BlockPos pos, Vec3 at) {
        return mount == null ? at.subtract(pos.getX(), pos.getY(), pos.getZ())
                : mount.rest(at).subtract(pos.getX(), pos.getY(), pos.getZ());
    }

    /** A spark in the blocks of a shape, a random lot of them when there are many. */
    private static void draw(ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount,
                             List<ShieldBlockEntity.Cell> shape) {
        int sparks = Math.min(400, shape.size());
        for (int i = 0; i < sparks; i++) {
            var cell = shape.get(sparks == shape.size() ? i : level.getRandom().nextInt(shape.size()));
            Vec3 at = Vec3.atCenterOf(pos.offset(cell.at()));
            if (mount != null) {
                at = mount.drawn(at);
            }
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0);
        }
    }
    /** Sparks spread evenly over the part of the surface that is its own. */
    private static void draw(ServerLevel level, Barrier.Ball ball, List<Barrier.Ball> others) {
        int sparks = (int) Math.min(600, ball.radius() * ball.radius() * 6);
        for (int i = 0; i < sparks; i++) {
            double y = 1 - 2 * (i + 0.5) / sparks;
            double ring = Math.sqrt(1 - y * y);
            double turn = i * 2.399963229728653;
            double x = ball.x() + Math.cos(turn) * ring * ball.radius();
            double z = ball.z() + Math.sin(turn) * ring * ball.radius();
            double up = ball.y() + y * ball.radius();
            if (others.stream().noneMatch(other -> Math.pow(x - other.x(), 2) + Math.pow(up - other.y(), 2)
                    + Math.pow(z - other.z(), 2) < other.radius() * other.radius())) {
                level.sendParticles(ParticleTypes.END_ROD, x, up, z, 1, 0, 0, 0, 0);
            }
        }
    }
}
