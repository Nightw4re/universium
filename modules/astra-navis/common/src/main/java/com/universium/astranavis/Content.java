package com.universium.astranavis;

import com.universium.astranavis.menu.UpgradeMenu;
import com.universium.astranavis.fluid.ShipFluid;
import com.universium.astranavis.ship.ShipEntity;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What the mod adds, once the loader has registered it. */
public final class Content {
    public static Supplier<Block> helm;
    public static Supplier<MenuType<UpgradeMenu>> upgradeMenu;
    public static Supplier<EntityType<ShipEntity>> ship;
    /** Aboard, a shield that is always shown and keeps creatures out. */
    public static Supplier<Block> projector;
    public static final Map<ShipFluid, Supplier<Fluid>> fluids = new EnumMap<>(ShipFluid.class);

    /** Blocks that stay behind when a ship is put together: the ground and what grows or flows on it. */
    /** Blocks of networks and gates that would lose what they are by being taken along. */
    public static final TagKey<Block> NOT_PORTABLE = TagKey.create(Registries.BLOCK, id("not_portable"));
    public static final TagKey<Block> NOT_SHIP = TagKey.create(Registries.BLOCK, id("not_ship"));
    /** Blocks aboard that blow up when a shot or a blast destroys them. */
    public static final TagKey<Block> VOLATILE = TagKey.create(Registries.BLOCK, id("volatile"));
    /** The dimension that holds the blocks of ships while they fly. */
    public static final ResourceKey<Level> SHIPYARD = ResourceKey.create(Registries.DIMENSION, id("shipyard"));

    /** Whether nothing weighs or drags there: the space of Astra Mundis, when that mod is there. */
    public static boolean weightless(ResourceKey<Level> dimension) {
        Identifier id = dimension.identifier();
        return id.getNamespace().equals("astramundis") && (id.getPath().equals("space") || id.getPath().equals("void"));
    }

    private Content() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AstraNavis.MOD_ID, path);
    }
}
