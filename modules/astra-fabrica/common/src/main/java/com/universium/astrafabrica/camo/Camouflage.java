package com.universium.astrafabrica.camo;

import net.minecraft.nbt.NbtOps;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * A block in the tag {@code astrafabrica:camouflage} may look like any full block, and stays what it is. The looks are
 * kept here by place, so that the block itself needs nothing for it: whichever mod it is of, the tag is enough.
 */
public final class Camouflage {
    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, Content.id("camouflage"));

    /** Whether a player may change the look at a place. */
    public interface Rule {
        boolean allows(ServerLevel level, BlockPos pos, ServerPlayer player);
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();
    /** On a client: what the server told of its disguised places. Replaced whole, as chunks are drawn off thread. */
    public static volatile Map<Long, CamoLooks.Place> told = Map.of();
    private static BiPredicate<ServerPlayer, CamoLooks> network = (player, message) -> false;
    private static final Map<ServerPlayer, Sent> SENT = new WeakHashMap<>();
    private static int changes;

    private record Sent(Looks looks, int version) {
    }

    private Camouflage() {
    }

    /** For the loader: how a message reaches a player, and whether it could. */
    public static void network(BiPredicate<ServerPlayer, CamoLooks> send) {
        network = send;
    }

    public static void rule(Rule rule) {
        RULES.add(rule);
    }

    /** What the block at a place looks like instead of itself, or null. */
    public static @Nullable BlockState look(ServerLevel level, BlockPos pos) {
        CamoLooks.Place place = Looks.of(level).places.get(pos.asLong());
        return place != null && level.getBlockState(pos).is(place.on().getBlock()) ? place.look() : null;
    }

    /** On a client: what is drawn for a state at a place. */
    public static BlockState drawn(BlockPos pos, BlockState state) {
        Map<Long, CamoLooks.Place> places = told;
        if (places.isEmpty()) {
            return state;
        }
        CamoLooks.Place place = places.get(pos.asLong());
        return place != null && state.is(place.on().getBlock()) ? place.look() : state;
    }

    /** Gives a block of the tag a look, or with null its own back. False when the block cannot take one. */
    public static boolean set(ServerLevel level, BlockPos pos, @Nullable BlockState look) {
        Looks looks = Looks.of(level);
        BlockState on = level.getBlockState(pos);
        if (look == null) {
            if (looks.places.remove(pos.asLong()) == null) {
                return false;
            }
        } else {
            if (!on.is(TAG)) {
                return false;
            }
            looks.places.put(pos.asLong(), new CamoLooks.Place(pos.asLong(), on.getBlock().defaultBlockState(), look));
        }
        looks.changed();
        return true;
    }

    /** Whether a disguised block can look like this one: a full block that could not be disguised itself. */
    public static boolean lends(BlockState look) {
        return !look.is(TAG) && look.getRenderShape() == RenderShape.MODEL
                && look.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /**
     * A full block in the hand lends its look; sneaking with empty hands gives it back. Null when this is not about a
     * disguise, so that the click does what it always does.
     */
    public static @Nullable InteractionResult onBlock(Player player, InteractionHand hand, BlockPos pos) {
        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        if (hand != InteractionHand.MAIN_HAND || !state.is(TAG) || !player.mayBuild() || player.isSpectator()) {
            return null;
        }
        BlockState look;
        if (player.isShiftKeyDown()) {
            boolean disguised = level instanceof ServerLevel server ? look(server, pos) != null
                    : told.containsKey(pos.asLong());
            if (!disguised || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
                return null;
            }
            look = null;
        } else {
            if (!(player.getMainHandItem().getItem() instanceof BlockItem item)
                    || !lends(item.getBlock().defaultBlockState())) {
                return null;
            }
            look = item.getBlock().defaultBlockState();
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer one && server.mayInteract(one, pos)
                && RULES.stream().allMatch(rule -> rule.allows(server, pos, one)) && set(server, pos, look)) {
            server.playSound(null, pos, look == null ? SoundEvents.ITEM_FRAME_REMOVE_ITEM
                    : SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Forgets looks of blocks that are gone, and tells players of what changed. */
    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Looks looks = Looks.of(level);
            if (!looks.places.isEmpty() && looks.places.values().removeIf(place -> {
                BlockPos pos = BlockPos.of(place.pos());
                return level.isLoaded(pos) && !level.getBlockState(pos).is(place.on().getBlock());
            })) {
                looks.changed();
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Looks looks = Looks.of(player.level());
            Sent now = new Sent(looks, looks.version);
            // What could not be sent is tried again on the next tick.
            if (!now.equals(SENT.get(player)) && network.test(player,
                    new CamoLooks(List.copyOf(looks.places.values())))) {
                SENT.put(player, now);
            }
        }
    }

    public static void stopped(MinecraftServer server) {
        SENT.clear();
    }

    /** For the game tests: the looks of a level, written out as they are saved and read back. */
    public static Map<Long, CamoLooks.Place> reread(ServerLevel level) {
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return Looks.CODEC.parse(ops, Looks.CODEC.encodeStart(ops, Looks.of(level)).getOrThrow()).getOrThrow().places;
    }

    /** The disguised places of one level, saved with it. */
    private static final class Looks extends SavedData {
        private record Saved(BlockPos pos, BlockState on, BlockState look) {
            static final Codec<Saved> CODEC = RecordCodecBuilder.create(saved -> saved.group(
                    BlockPos.CODEC.fieldOf("pos").forGetter(Saved::pos),
                    BlockState.CODEC.fieldOf("on").forGetter(Saved::on),
                    BlockState.CODEC.fieldOf("look").forGetter(Saved::look)).apply(saved, Saved::new));
        }

        private static final Codec<Looks> CODEC = Saved.CODEC.listOf().xmap(Looks::new, looks -> looks.places.values()
                .stream().map(place -> new Saved(BlockPos.of(place.pos()), place.on(), place.look())).toList());
        private static final SavedDataType<Looks> TYPE = new SavedDataType<>(Content.id("camouflage"),
                () -> new Looks(new ArrayList<>()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

        private final Map<Long, CamoLooks.Place> places = new java.util.LinkedHashMap<>();
        private int version;

        private Looks(List<Saved> saved) {
            saved.forEach(one -> places.put(one.pos().asLong(),
                    new CamoLooks.Place(one.pos().asLong(), one.on(), one.look())));
        }

        static Looks of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(TYPE);
        }

        void changed() {
            version = ++changes;
            setDirty();
        }
    }
}
