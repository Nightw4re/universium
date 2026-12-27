package com.universium.astrafabrica.shield;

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
public class ShieldBlock extends Block {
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
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        Map<BlockPos, Up> all = UP.computeIfAbsent(level, key -> new java.util.HashMap<>());
        long time = level.getGameTime();
        // Power is paid for every two seconds, as the holders of air pay.
        Up before = all.get(pos);
        boolean paid = before != null && time % AirBlock.PERIOD != 0;
        // As part of a turret it goes round with it and draws on what feeds the controller.
        Turret.Mount mount = Turret.mounted(level, pos);
        if (!paid && !Breathing.of(level.getServer()).powered(level, pos, state)
                && (mount == null || !Breathing.of(level.getServer()).powered(level, mount.power(), state))) {
            all.remove(pos);
            return;
        }
        Vec3 middle = mount == null ? Vec3.atCenterOf(pos) : mount.at();
        int radius = state.getValue(RADIUS);
        Barrier.Ball own = new Barrier.Ball(middle.x, middle.y, middle.z, radius);
        all.put(pos, new Up(own, time));
        all.values().removeIf(up -> time - up.seen() > 2);
        List<Barrier.Ball> others = new ArrayList<>();
        all.forEach((at, up) -> {
            if (!at.equals(pos)) {
                others.add(up.ball());
            }
        });
        Stops stops = state.getValue(STOPS);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class,
                new AABB(middle, middle).inflate(radius + 6))) {
            // Block ticks come before entities move: this is the way it is about to go.
            Vec3 from = shot.position();
            Vec3 to = from.add(shot.getDeltaMovement().scale(1.1));
            double along = Barrier.crossing(own, others, new double[] {from.x, from.y, from.z},
                    new double[] {to.x, to.y, to.z}, stops != Stops.OUT, stops != Stops.IN);
            if (along >= 0) {
                Vec3 at = from.lerp(to, along);
                shot.discard();
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.3);
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 2.0F,
                        0.6F);
            }
        }
        if (time % DRAWN == 0) {
            draw(level, own, others);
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
