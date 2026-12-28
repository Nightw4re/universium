package com.universium.additum;

import com.google.gson.Gson;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The creatures of config/additum/entities: their two entity types, their egg and how they get into the world. */
final class Mobs {
    private static final DeferredRegister.Entities TYPES = DeferredRegister.createEntities(AdditumMod.ID);

    static final DeferredHolder<EntityType<?>, EntityType<AdditumMob>> FRIENDLY = TYPES.registerEntityType(
            "mob", AdditumMob::new, MobCategory.CREATURE, type -> type.sized(0.6f, 1.95f).clientTrackingRange(8));
    static final DeferredHolder<EntityType<?>, EntityType<AdditumMob.Hostile>> HOSTILE = TYPES.registerEntityType(
            "hostile_mob", AdditumMob.Hostile::new, MobCategory.MONSTER,
            type -> type.sized(0.6f, 1.95f).clientTrackingRange(8).notInPeaceful());

    /** The egg of any of them; its definition component says which. */
    static DeferredItem<Item> egg;

    static void register(IEventBus modBus, DeferredRegister.Items items) {
        egg = items.registerItem("mob_egg", Egg::new, properties -> properties);
        TYPES.register(modBus);
        modBus.addListener(Mobs::attributes);
        NeoForge.EVENT_BUS.addListener(Mobs::check);
        NeoForge.EVENT_BUS.addListener(Mobs::naturally);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(FRIENDLY.get(), AdditumMob.attributes().build());
        event.put(HOSTILE.get(), AdditumMob.attributes().build());
    }

    /** Width and height of a creature with a .glb model whose size is not known, before its scale. */
    static final float COMPANION_SIZE = 0.65f;

    /** A new one of the given definition, or null if there is no such mob. */
    static AdditumMob spawn(ServerLevel level, String id, Vec3 at, EntitySpawnReason reason) {
        MobDef def = Definitions.local().mobs.get(id);
        if (def == null || def.hostile && level.getDifficulty() == Difficulty.PEACEFUL) return null;
        EntityType<? extends AdditumMob> type = def.hostile ? HOSTILE.get() : FRIENDLY.get();
        AdditumMob mob = type.create(level, reason);
        if (mob == null) return null;
        mob.define(id);
        mob.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
        return level.addFreshEntity(mob) ? mob : null;
    }

    /** An item of the game or of a definition; empty if there is no such thing. */
    static ItemStack stack(ServerLevel level, String item, String definition, int count) {
        ItemStack stack = definition != null
                ? Stamp.stack(Definitions.local(), definition, level.registryAccess())
                : BuiltInRegistries.ITEM.getOptional(Identifier.parse(item)).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (!stack.isEmpty()) stack.setCount(Math.min(count, stack.getMaxStackSize()));
        return stack;
    }

    static ItemStack egg(MobDef def) {
        ItemStack stack = new ItemStack(egg.get());
        stack.set(AdditumMod.DEFINITION.get(), def.id);
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback(
                "item." + AdditumMod.ID + ".mob_egg.of", "%s Spawn Egg", name(def)));
        return stack;
    }

    /** The creature's name in the reader's language. */
    static Component name(MobDef def) {
        return Component.translatableWithFallback("entity." + AdditumMod.ID + "." + def.id, def.title());
    }

    /**
     * Where a creature could stand in the column of {@code near}, or null. Under a ceiling the surface is the
     * roof, so a floor close to the given height is looked for instead.
     */
    static BlockPos floor(ServerLevel level, MobDef def, BlockPos near, boolean ceiling) {
        EntityDimensions size = size(def);
        if (!ceiling) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near);
            return fits(level, size, top) ? top : null;
        }
        // The nearest one first: at the given height, then one down, one up, two down...
        for (int step = 0; step <= 16; step++) {
            BlockPos at = near.above((step & 1) == 0 ? step / 2 : -(step + 1) / 2);
            if (fits(level, size, at)) return at;
        }
        return null;
    }

    private static boolean fits(ServerLevel level, EntityDimensions size, BlockPos at) {
        BlockPos below = at.below();
        AABB box = size.makeBoundingBox(Vec3.atBottomCenterOf(at));
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && level.noCollision(box)
                && !level.containsAnyLiquid(box);
    }

    private static EntityDimensions size(MobDef def) {
        EntityDimensions size;
        if (def.look.companion != null || def.look.model != null) {
            Definitions.Body body = Definitions.local().bodies.get(def.look.shown());
            size = body == null ? EntityDimensions.scalable(COMPANION_SIZE, COMPANION_SIZE)
                    : EntityDimensions.scalable(body.width(), body.height());
        } else {
            size = def.look.entity == null ? EntityDimensions.scalable(1, 1)
                    : BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(def.look.entity)).getDimensions();
        }
        return size.scale(def.look.scale);
    }

    static int tradesRevision(MobDef def) {
        return new Gson().toJson(def.trades).hashCode();
    }

    private static final class Egg extends Item {
        Egg(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            String id = context.getItemInHand().get(AdditumMod.DEFINITION.get());
            if (id == null) return InteractionResult.PASS;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            BlockPos at = context.getClickedPos().relative(context.getClickedFace());
            if (spawn(level, id, Vec3.atBottomCenterOf(at), EntitySpawnReason.SPAWN_ITEM_USE) == null) {
                return InteractionResult.FAIL;
            }
            if (context.getPlayer() == null || !context.getPlayer().isCreative()) {
                context.getItemInHand().shrink(1);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
    }

    /** Ids of the game and of other mods are only known by now; a wrong one stops the server with its name. */
    private static void check(ServerAboutToStartEvent event) {
        for (MobDef def : Definitions.local().mobs.values()) {
            looks(def, def.look);
            minds(def, def.ai);
            abilities(def, def.abilities);
            def.equipment.values().forEach(stack -> thing(def, stack.item, stack.definition));
            for (MobDef.Phase phase : def.phases) {
                if (phase.equipment != null) {
                    phase.equipment.values().forEach(stack -> thing(def, stack.item, stack.definition));
                }
                if (phase.look != null) looks(def, phase.look);
                minds(def, phase.ai);
                if (phase.abilities != null) abilities(def, phase.abilities);
            }
            for (MobDef.Trade trade : def.trades) {
                for (MobDef.Stack stack : new MobDef.Stack[] {trade.buy, trade.buy2, trade.sell}) {
                    if (stack != null) thing(def, stack.item, stack.definition);
                }
            }
            def.drops.forEach(reward -> thing(def, reward.item, reward.definition));
        }
    }

    private static void thing(MobDef def, String item, String definition) {
        if (definition != null) {
            known(def, Definitions.local().byName.containsKey(definition), "definition " + definition);
        } else {
            known(def, BuiltInRegistries.ITEM.containsKey(Identifier.parse(item)), "item " + item);
        }
    }

    private static void looks(MobDef def, MobDef.Look look) {
        if (look.entity != null) entity(def, look.entity);
        // A model of its own was read and baked with the definitions.
        else if (look.model != null) return;
        else if (look.companion != null) {
            known(def, Definitions.local().companions.stream()
                    .anyMatch(c -> c.id.equals(look.companion) && c.model != null),
                    "companion with a model " + look.companion);
        } else {
            Identifier id = Identifier.parse(look.block);
            known(def, BuiltInRegistries.BLOCK.containsKey(id) || BuiltInRegistries.ITEM.containsKey(id),
                    "block " + look.block);
        }
    }

    private static void minds(MobDef def, MobDef.Ai ai) {
        if (ai == null) return;
        Consumer<String> who = name -> {
            if (!name.equals("players") && !name.equals("monsters")) entity(def, name);
        };
        ai.targets.forEach(who);
        ai.flee.forEach(who);
        if (ai.follows != null) thing(def, ai.follows, null);
    }

    private static void abilities(MobDef def, java.util.List<MobDef.Ability> abilities) {
        for (MobDef.Ability ability : abilities) {
            if (ability.type.equals("effect")) {
                known(def, BuiltInRegistries.MOB_EFFECT.containsKey(Identifier.parse(ability.effect)),
                        "effect " + ability.effect);
            }
            if (ability.type.equals("summon") && !Definitions.local().mobs.containsKey(ability.summon)) {
                entity(def, ability.summon);
            }
        }
    }

    private static void entity(MobDef def, String id) {
        known(def, BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id)), "entity " + id);
    }

    private static void known(MobDef def, boolean there, String what) {
        if (!there) throw new IllegalStateException("Additum: " + def.id + ": there is no " + what);
    }

    /** Every ten seconds each player gets a chance of company. */
    private static void naturally(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 200 != 0
                || !level.getGameRules().get(GameRules.SPAWN_MOBS)) {
            return;
        }
        for (MobDef def : Definitions.local().mobs.values()) {
            if (def.natural == null) continue;
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator() || level.getRandom().nextFloat() >= def.natural.chance) continue;
                double angle = level.getRandom().nextDouble() * Math.PI * 2;
                double distance = 24 + level.getRandom().nextDouble() * 24;
                BlockPos near = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(),
                        player.getZ() + Math.sin(angle) * distance);
                if (!level.isLoaded(near)) continue;
                BlockPos at = floor(level, def, near, level.dimensionType().hasCeiling());
                if (at == null) continue;
                if (def.natural.dark && level.getMaxLocalRawBrightness(at) > 7) continue;
                if (!def.natural.biomes.isEmpty() && level.getBiome(at).unwrapKey()
                        .map(key -> !def.natural.biomes.contains(key.identifier().toString())).orElse(true)) {
                    continue;
                }
                int near64 = level.getEntitiesOfClass(AdditumMob.class, new AABB(at).inflate(64),
                        mob -> mob.definition().equals(def.id)).size();
                if (near64 < def.natural.max_nearby) {
                    spawn(level, def.id, Vec3.atBottomCenterOf(at), EntitySpawnReason.NATURAL);
                }
            }
        }
    }
}
