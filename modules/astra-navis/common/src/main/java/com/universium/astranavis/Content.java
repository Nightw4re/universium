package com.universium.astranavis;

import com.universium.astranavis.block.AmmoStoreBlockEntity;
import com.universium.astranavis.ship.ShipEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What the mod adds, once the loader has registered it. */
public final class Content {
    public static Supplier<Block> helm;
    public static Supplier<EntityType<ShipEntity>> ship;
    public static Supplier<BlockEntityType<AmmoStoreBlockEntity>> ammoStore;

    /** Blocks that stay behind when a ship is put together: the ground and what grows or flows on it. */
    public static final TagKey<Block> NOT_SHIP = TagKey.create(Registries.BLOCK, id("not_ship"));
    /** The dimension that holds the blocks of ships while they fly. */
    public static final ResourceKey<Level> SHIPYARD = ResourceKey.create(Registries.DIMENSION, id("shipyard"));

    /** Where the travel drive takes a ship: no ground, no weight and no air. */
    public static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, id("space"));

    private Content() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AstraNavis.MOD_ID, path);
    }
}
