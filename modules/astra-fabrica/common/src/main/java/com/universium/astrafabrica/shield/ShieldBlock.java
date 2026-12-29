package com.universium.astrafabrica.shield;

import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import com.universium.astrafabrica.turret.Bullet;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import java.util.function.BiFunction;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.CompoundTag;
import java.util.function.ToIntFunction;
import java.util.function.Function;
import java.util.Set;
import java.util.HashSet;
import java.util.Collection;
import com.universium.astrafabrica.core.Edges;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.core.Charge;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.universium.astrafabrica.air.Signal;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import com.universium.astrafabrica.motion.Selection;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.core.Barrier;
import com.universium.astrafabrica.motion.Turret;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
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
 * The emitter of an energy shield: while power reaches it, shots and blasts do not get through a ball about it, or a
 * shape picked for it. A use with an empty hand opens its window. Balls that overlap have no wall between them.
 */
public class ShieldBlock extends Block implements EntityBlock {
    public static final IntegerProperty RADIUS = IntegerProperty.create("radius", 3, 12);
    public static final EnumProperty<Stops> STOPS = EnumProperty.create("stops", Stops.class);

    /** Who is kept from passing besides shots, the same way. */
    public static final EnumProperty<Keeps> KEEPS = EnumProperty.create("keeps", Keeps.class);
    /** Whether its sparks are always seen; if not, only for a moment when something runs into it. */
    public static final BooleanProperty SHOWN = BooleanProperty.create("shown");
    /** What pushing somebody back costs, in blocks spared from a blast. */
    private static final int PUSH = 4;
    /** Where each entity near an emitter was a tick ago. */
    private static final Map<ShieldBlockEntity, Map<Entity, Vec3>> WERE = new WeakHashMap<>();

    /** Shots and blasts always; then mobs too; then players and everything else that can be pushed. */
    public enum Keeps implements StringRepresentable {
        SHOTS, MOBS, PLAYERS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Stops implements StringRepresentable {
        IN, OUT, BOTH;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** A shield that is up, and when it was last seen so. A shape joins no ball: its ball holds nothing. */
    private record Up(Barrier.Ball ball, long seen, Set<Edges.Cell> shape, Turret.@Nullable Mount mount, Stops stops) {
    }

    private static final Map<ServerLevel, Map<BlockPos, Up>> UP = new WeakHashMap<>();
    /** A being thrown off: where they were stopped, and until when their flight is their own. */
    private record Thrown(Vec3 back, long until) {
    }

    private static final Map<LivingEntity, Thrown> THROWN = new WeakHashMap<>();
    private static final int FLIGHT = 10;
    private static final float STING = 2;
    /** What a shield is doing, as its window tells it. */
    public enum State {
        WORKING, SWITCHED_OFF, NO_POWER, COOLING, LEAKING
    }
    /** Ticks between two drawings of the surface. */
    private static final int DRAWN = 10;
    /** The most sparks of one drawing: a large shield is drawn no denser than this. */
    private static final int SPARKS = 160;

    public ShieldBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RADIUS, 5).setValue(STOPS, Stops.IN)
                .setValue(Signal.PROPERTY, Signal.STOPS).setValue(KEEPS, Keeps.SHOTS).setValue(SHOWN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RADIUS, STOPS, Signal.PROPERTY, KEEPS, SHOWN);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!ShieldBlockEntity.isCard(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (player instanceof ServerPlayer one) {
            ShieldMenu.open(one, (ServerLevel) level, pos, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one) {
            ShieldMenu.open(one, (ServerLevel) level, pos, this);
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
        all.values().removeIf(up -> time - up.seen() > 2);
        // As part of a turret it goes round with it and draws on what feeds the controller.
        Turret.Mount mount = Turret.mounted(level, pos);
        // Switched off is not run out: it comes back as soon as it is switched on.
        if (!works(level, pos, state, mount)) {
            WERE.remove(emitter);
            if (all.remove(pos) != null) {
                sound(level, pos, SoundEvents.BEACON_DEACTIVATE);
            }
            return;
        }
        Breathing breathing = Breathing.of(level.getServer());
        if (time < emitter.downUntil()) {
            WERE.remove(emitter);
            all.remove(pos);
            // While it recovers it holds nothing and takes nothing in.
            return;
        }
        Vec3 middle = mount == null ? Vec3.atCenterOf(pos) : mount.at();
        boolean shaped = !emitter.cells().isEmpty();
        int radius = state.getValue(RADIUS);
        // What it makes is paid for every tick.
        long cost = Load.passive(blocks(state, emitter), 1, breathing.perBlock());
        if (!has(breathing, level, pos, mount) || !pay(breathing, level, pos, mount, cost)) {
            WERE.remove(emitter);
            // One that was up and ran out stays down a while.
            if (all.containsKey(pos)) {
                down(level, pos, emitter, all);
            }
            return;
        }
        fill(breathing, level, pos, mount, emitter, cost);
        Barrier.Ball own = new Barrier.Ball(middle.x, middle.y, middle.z, radius);
        if (all.put(pos, new Up(shaped ? new Barrier.Ball(middle.x, middle.y, middle.z, -1) : own, time,
                shaped ? emitter.cells() : Set.of(), mount, state.getValue(STOPS))) == null) {
            sound(level, pos, SoundEvents.BEACON_ACTIVATE);
        }
        List<Barrier.Ball> others = others(all, pos);
        Stops stops = state.getValue(STOPS);
        boolean in = stops != Stops.OUT;
        boolean out = stops != Stops.IN;
        double reach = shaped ? Selection.REACH + 6 : radius + 6;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class,
                new AABB(middle, middle).inflate(reach))) {
            // Block ticks come before entities move: this is the way it is about to go.
            Vec3 from = shot.position();
            // Fireballs and skulls speed up before they move, most of all just after they are shot: without the added
            // reach one fired close to the surface steps over it between two looks and is inside for good.
            Vec3 speed = shot.getDeltaMovement();
            Vec3 to = from.add(speed.scale(1.1)).add(speed.normalize().scale(0.2));
            double along = along(all.get(pos), pos, others, from, to, in, out);
            if (along < 0) {
                continue;
            }
            // Each shot stopped takes out of the charge what it would have done; one too strong gets through.
            if (!emitter.absorb(weight(shot, breathing))) {
                down(level, pos, emitter, all);
                return;
            }
            Vec3 at = from.lerp(to, along);
            shot.discard();
            emitter.hit();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.2);
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
        }
        Keeps keeps = state.getValue(KEEPS);
        if (keeps != Keeps.SHOTS) {
            Vec3 heart = middle;
            if (!holdBack(breathing, level, pos, mount, keeps, emitter, new AABB(heart, heart).inflate(reach),
                    (from, to) -> along(all.get(pos), pos, others, from, to, in, out),
                    WERE.computeIfAbsent(emitter, key -> new WeakHashMap<>()))) {
                down(level, pos, emitter, all);
                return;
            }
        } else {
            WERE.remove(emitter);
        }
        // Hidden, it shows itself only when something runs into it, and not at every one of many blows.
        if (emitter.drawn(time, state.getValue(SHOWN), DRAWN)) {
            // The colour tells how much it still takes.
            var spark = new DustParticleOptions(Charge.tint(emitter.charge(), emitter.capacity(breathing)), 2.0F);
            if (shaped) {
                draw(level, pos, mount, emitter.shape(), spark);
            } else {
                draw(level, own, others, spark);
            }
        }
    }

    /**
     * Puts back whoever went through the surface since the last tick, where they were before. False when that cannot be
     * paid for.
     */
    private static boolean holdBack(Breathing breathing, ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount,
                                    Keeps keeps, ShieldBlockEntity emitter, AABB around, BiFunction<Vec3, Vec3, Double> crosses, Map<Entity, Vec3> were) {
        List<Entity> near = level.getEntitiesOfClass(Entity.class, around,
                entity -> heldBack(entity, keeps));
        // Who went out of reach starts afresh when they come back.
        were.keySet().retainAll(new HashSet<>(near));
        for (Entity entity : near) {
            Vec3 half = new Vec3(0, entity.getBbHeight() / 2, 0);
            Vec3 now = entity.position();
            Vec3 before = were.get(entity);
            Thrown thrown = entity instanceof LivingEntity being ? THROWN.get(being) : null;
            if (thrown != null) {
                if (level.getGameTime() < thrown.until()) {
                    // On the way back they may cross it, whichever way it stops.
                    were.put(entity, now);
                    continue;
                }
                THROWN.remove((LivingEntity) entity);
                // Whoever the throw did not bring back is put there.
                if (thrown.back().distanceToSqr(now) <= 64
                        && crosses.apply(thrown.back().add(half), now.add(half)) >= 0) {
                    put(entity, thrown.back());
                    were.put(entity, thrown.back());
                    continue;
                }
            }
            // A jump that long is a teleport, not a walk.
            if (before == null || before.distanceToSqr(now) > 64 || before.equals(now)
                    || crosses.apply(before.add(half), now.add(half)) < 0) {
                were.put(entity, now);
                continue;
            }
            if (!pay(breathing, level, pos, mount, (long) Math.ceil(PUSH * breathing.perBlast()))) {
                return false;
            }
            emitter.hit();
            // Thrown rather than moved: one set back every step only stutters at the surface. What rides or is ridden
            // and what is not alive is put back whole, unhurt.
            if (entity instanceof LivingEntity being && !(entity instanceof ArmorStand)) {
                Vec3 away = before.subtract(now).normalize();
                being.hurtServer(level, level.damageSources().magic(), STING);
                being.setDeltaMovement(away.x * 0.9, away.y < -0.5 ? away.y * 0.6 : Math.max(0.35, away.y * 0.9),
                        away.z * 0.9);
                being.syncVelocity = true;
                THROWN.put(being, new Thrown(before, level.getGameTime() + FLIGHT));
                were.put(entity, now);
            } else {
                put(entity, before);
            }
        }
        return true;
    }

    private static void put(Entity entity, Vec3 at) {
        if (entity instanceof ServerPlayer player) {
            // The way they look stays theirs.
            player.connection.teleport(new PositionMoveRotation(at, Vec3.ZERO, 0, 0), Relative.ROTATION);
        } else {
            entity.setPos(at);
            entity.setDeltaMovement(Vec3.ZERO);
            entity.syncPosition = true;
            entity.syncVelocity = true;
        }
    }

    private static boolean heldBack(Entity entity, Keeps keeps) {
        if (entity instanceof Projectile || entity.isSpectator() || entity.isPassenger()
                || entity instanceof ArmorStand stand && stand.isMarker()) {
            return false;
        }
        if (keeps == Keeps.PLAYERS) {
            return entity instanceof LivingEntity || entity instanceof ItemEntity || entity.isPushable();
        }
        // Mobs, on their own feet or aboard something, but never what carries a player.
        if (entity instanceof Player || entity.getPassengers().stream().anyMatch(rider -> rider instanceof Player)) {
            return false;
        }
        return entity instanceof LivingEntity && !(entity instanceof ArmorStand)
                || entity.getPassengers().stream().anyMatch(rider -> rider instanceof LivingEntity);
    }

    private static boolean works(ServerLevel level, BlockPos pos, BlockState state, Turret.@Nullable Mount mount) {
        return state.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos)
                || mount != null && level.hasNeighborSignal(mount.power()));
    }

    /** The blocks it makes, and pays for. */
    private static long blocks(BlockState state, ShieldBlockEntity emitter) {
        return emitter.cells().isEmpty() ? Load.surface(state.getValue(RADIUS)) : emitter.cells().size();
    }

    private static boolean has(Breathing breathing, ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount) {
        return breathing.supply(level, pos).any()
                || mount != null && breathing.supply(level, mount.power()).any();
    }

    private static boolean pay(Breathing breathing, ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount,
                               long cost) {
        return breathing.draw(level, pos, cost) || mount != null && breathing.draw(level, mount.power(), cost);
    }

    /** Takes energy into the charge, as fast as its cards let it. */
    private static void fill(Breathing breathing, ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount,
                             ShieldBlockEntity emitter, long reserve) {
        long capacity = emitter.capacity(breathing);
        // A card taken out takes its room with it.
        emitter.charge(Math.min(emitter.charge(), capacity));
        Breathing.Supply supply = breathing.supply(level, pos);
        if (!supply.any() && mount != null) {
            supply = breathing.supply(level, mount.power());
        }
        long in = Charge.filled(emitter.charge(), capacity, emitter.recharge(breathing),
                supply.endless() ? Long.MAX_VALUE : supply.stored(), reserve);
        if (in > 0 && pay(breathing, level, pos, mount, in)) {
            emitter.charge(emitter.charge() + in);
        }
    }

    private static long weight(Projectile shot, Breathing breathing) {
        if (shot instanceof LargeFireball || shot instanceof AbstractArrow) {
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, shot.registryAccess());
            shot.saveWithoutId(saved);
            CompoundTag tag = saved.buildResult();
            return shot instanceof LargeFireball
                    ? Load.fireball(tag.getByteOr("ExplosionPower", (byte) 1), breathing.perBlast())
                    : Load.arrow(tag.getDoubleOr("damage", 2));
        }
        // A bullet weighs what it hurts, as an arrow of that damage a third of it: arrows are counted before their speed.
        if (shot instanceof WitherSkull) {
            return Load.BURST;
        }
        return shot instanceof Bullet bullet ? Load.bullet(bullet.damage()) : Load.TRIFLE;
    }

    private static List<Barrier.Ball> others(Map<BlockPos, Up> all, BlockPos pos) {
        List<Barrier.Ball> others = new ArrayList<>();
        all.forEach((at, up) -> {
            if (!at.equals(pos) && up.ball().radius() > 0) {
                others.add(up.ball());
            }
        });
        return others;
    }

    /** The blocks the emitter at a place makes. */
    public static long blocks(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter
                ? blocks(level.getBlockState(pos), emitter) : 0;
    }

    /** What an emitter is doing, for its window: its state, ticks left of cooling and the FE it costs a tick. */
    public static long[] report(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)) {
            return new long[] {State.NO_POWER.ordinal(), 0, 0};
        }
        Breathing breathing = Breathing.of(level.getServer());
        Turret.Mount mount = Turret.mounted(level, pos);
        long left = Math.max(0, emitter.downUntil() - level.getGameTime());
        Up up = UP.getOrDefault(level, Map.of()).get(pos);
        State now = !works(level, pos, state, mount) ? State.SWITCHED_OFF : left > 0 ? State.COOLING
                : up != null && level.getGameTime() - up.seen() <= 2 ? State.WORKING : State.NO_POWER;
        return new long[] {now.ordinal(), left, Load.passive(blocks(state, emitter), 1, breathing.perBlock())};
    }

    /**
     * Keeps a blast off what shields cover: blocks and entities that lie behind a shield, seen from its middle, are not
     * to be harmed. Each shield pays for what it spares; one that cannot goes down and spares nothing.
     */
    public static <T> Set<T> spared(ServerLevel level, Vec3 centre, Collection<T> targets, Function<T, Vec3> place,
                                    ToIntFunction<T> weight) {
        Set<T> spared = new HashSet<>();
        Map<BlockPos, Up> all = UP.get(level);
        if (all == null) {
            return spared;
        }
        Breathing breathing = Breathing.of(level.getServer());
        long time = level.getGameTime();
        for (Map.Entry<BlockPos, Up> entry : List.copyOf(all.entrySet())) {
            BlockPos pos = entry.getKey();
            Up up = entry.getValue();
            if (time - up.seen() > 2 || !(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)) {
                continue;
            }
            List<Barrier.Ball> others = others(all, pos);
            boolean in = up.stops() != Stops.OUT;
            boolean out = up.stops() != Stops.IN;
            List<T> mine = new ArrayList<>();
            long harm = 0;
            for (T target : targets) {
                if (spared.contains(target)) {
                    continue;
                }
                Vec3 to = place.apply(target);
                double along = along(up, pos, others, centre, to, in, out);
                if (along >= 0) {
                    mine.add(target);
                    harm += weight.applyAsInt(target);
                }
            }
            if (mine.isEmpty()) {
                continue;
            }
            if (emitter.absorb((long) Math.ceil(harm * breathing.perBlast()))) {
                spared.addAll(mine);
                emitter.hit();
                level.playSound(null, pos, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
            } else {
                down(level, pos, emitter, all);
            }
        }
        return spared;
    }

    /** How far along a step the surface of a shield is met, going a way it stops; below 0 when it is not. */
    private static double along(Up up, BlockPos pos, List<Barrier.Ball> others, Vec3 from, Vec3 to, boolean in,
                                boolean out) {
        if (up.shape().isEmpty()) {
            return Barrier.crossing(up.ball(), others, new double[] {from.x, from.y, from.z},
                    new double[] {to.x, to.y, to.z}, in, out);
        }
        // The shape is kept as it stands at rest: the step is turned back to it.
        Vec3 a = rest(up.mount(), pos, from);
        Vec3 b = rest(up.mount(), pos, to);
        return Barrier.entering(up.shape(), new double[] {0.5, 0.5, 0.5}, new double[] {a.x, a.y, a.z},
                new double[] {b.x, b.y, b.z}, in, out);
    }

    /**
     * Whether a shield with the card for it takes a spell for its victim: the sonic boom of a warden, the fangs of an evoker, the beam of a
     * guardian. They hurt at once, with nothing flying to be met, so they are met as the harm is done: cast from beyond
     * the surface at somebody within, the way the shield stops.
     */
    public static boolean wards(LivingEntity victim, DamageSource source) {
        Entity caster = source.getEntity();
        boolean boom = source.is(DamageTypes.SONIC_BOOM);
        if (caster == null || caster == victim || !(victim.level() instanceof ServerLevel level)
                // The beam of a guardian is a spell and then a blow from where it floats.
                || !(boom || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.MAGIC)
                || caster instanceof Guardian && source.is(DamageTypes.MOB_ATTACK))) {
            return false;
        }
        Map<BlockPos, Up> all = UP.get(level);
        if (all == null) {
            return false;
        }
        long time = level.getGameTime();
        Vec3 from = caster.getEyePosition();
        Vec3 to = victim.position().add(0, victim.getBbHeight() / 2, 0);
        for (Map.Entry<BlockPos, Up> entry : List.copyOf(all.entrySet())) {
            BlockPos pos = entry.getKey();
            Up up = entry.getValue();
            if (time - up.seen() > 2 || !(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)
                    || !emitter.takesSpells() || along(up, pos, others(all, pos), from, to, up.stops() != Stops.OUT,
                    up.stops() != Stops.IN) < 0) {
                continue;
            }
            if (!emitter.absorb(boom ? Load.BURST : Load.TRIFLE)) {
                down(level, pos, emitter, all);
                continue;
            }
            emitter.hit();
            level.playSound(null, victim.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 2.0F,
                    0.6F);
            return true;
        }
        return false;
    }

    /** See {@link com.universium.astrafabrica.api.Shields#stops}. */
    public static boolean stops(ServerLevel level, List<Vec3> before, List<Vec3> after) {
        Map<BlockPos, Up> all = UP.get(level);
        if (all == null || before.isEmpty() || before.size() != after.size()) {
            return false;
        }
        Breathing breathing = Breathing.of(level.getServer());
        long time = level.getGameTime();
        for (Map.Entry<BlockPos, Up> entry : List.copyOf(all.entrySet())) {
            BlockPos pos = entry.getKey();
            Up up = entry.getValue();
            if (time - up.seen() > 2 || !(level.getBlockEntity(pos) instanceof ShieldBlockEntity emitter)
                    || level.getBlockState(pos).getValue(KEEPS) == Keeps.SHOTS) {
                continue;
            }
            List<Barrier.Ball> others = others(all, pos);
            boolean in = up.stops() != Stops.OUT;
            boolean out = up.stops() != Stops.IN;
            boolean meets = false;
            for (int i = 0; i < before.size() && !meets; i++) {
                meets = along(up, pos, others, before.get(i), after.get(i), in, out) >= 0;
            }
            // What the surface already runs through, say since it was switched on, would be held for good.
            for (int i = 1; meets && i < before.size(); i++) {
                meets = along(up, pos, others, before.get(0), before.get(i), true, true) < 0;
            }
            if (!meets) {
                continue;
            }
            if (!pay(breathing, level, pos, up.mount(), (long) Math.ceil(PUSH * breathing.perBlast()))) {
                down(level, pos, emitter, all);
                continue;
            }
            emitter.hit();
            return true;
        }
        return false;
    }

    private static void down(ServerLevel level, BlockPos pos, ShieldBlockEntity emitter, Map<BlockPos, Up> all) {
        all.remove(pos);
        emitter.charge(0);
        emitter.downUntil(level.getGameTime() + 20L * Breathing.of(level.getServer()).shieldCooldown());
        sound(level, pos, SoundEvents.BEACON_DEACTIVATE);
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        Map<BlockPos, Up> all = UP.get(level);
        if (all != null && all.remove(pos) != null) {
            sound(level, pos, SoundEvents.BEACON_DEACTIVATE);
        }
    }

    /** A place of the level as it is from the emitter at rest. */
    private static Vec3 rest(Turret.@Nullable Mount mount, BlockPos pos, Vec3 at) {
        return mount == null ? at.subtract(pos.getX(), pos.getY(), pos.getZ())
                : mount.rest(at).subtract(pos.getX(), pos.getY(), pos.getZ());
    }

    /** A spark in the blocks of a shape, a random lot of them when there are many. */
    private static void draw(ServerLevel level, BlockPos pos, Turret.@Nullable Mount mount,
                             List<ShieldBlockEntity.Cell> shape, ParticleOptions spark) {
        int sparks = Math.min(SPARKS, shape.size());
        for (int i = 0; i < sparks; i++) {
            var cell = shape.get(sparks == shape.size() ? i : level.getRandom().nextInt(shape.size()));
            Vec3 at = Vec3.atCenterOf(pos.offset(cell.at()));
            if (mount != null) {
                at = mount.drawn(at);
            }
            level.sendParticles(spark, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0);
        }
    }
    /** Sparks spread evenly over the part of the surface that is its own. */
    private static void draw(ServerLevel level, Barrier.Ball ball, List<Barrier.Ball> others,
                             ParticleOptions spark) {
        int sparks = (int) Math.min(SPARKS, ball.radius() * ball.radius() * 2);
        for (int i = 0; i < sparks; i++) {
            double y = 1 - 2 * (i + 0.5) / sparks;
            double ring = Math.sqrt(1 - y * y);
            double turn = i * 2.399963229728653;
            double x = ball.x() + Math.cos(turn) * ring * ball.radius();
            double z = ball.z() + Math.sin(turn) * ring * ball.radius();
            double up = ball.y() + y * ball.radius();
            if (others.stream().noneMatch(other -> Math.pow(x - other.x(), 2) + Math.pow(up - other.y(), 2)
                    + Math.pow(z - other.z(), 2) < other.radius() * other.radius())) {
                level.sendParticles(spark, x, up, z, 1, 0, 0, 0, 0);
            }
        }
    }
}
