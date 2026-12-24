package com.universium.additum;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Every item of the mod. What it is, and whether it can be set down, depends on the definition on the stack. */
final class GenericItem extends Item {
    GenericItem(Properties properties) {
        super(properties);
    }

    /**
     * Never merged in the crafting grid: the game would make a fresh stack of the generic item, without its
     * definition, name or enchantments, and would merge two different things of this mod just as well.
     */
    @Override
    public boolean isCombineRepairable(ItemStack stack) {
        return false;
    }

    static Definitions.Def definition(Definitions definitions, ItemStack stack) {
        String name = stack.get(AdditumMod.DEFINITION.get());
        return name == null ? null : definitions.byName.get(name);
    }

    /** Recipes, loot and /give only name the definition; the rest is filled in here. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        Stamp.apply(Definitions.local(), stack, level.registryAccess());
    }

    /** Right click that places nothing: a companion is sent away or called back, and its bonus with it. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Definitions.Def def = definition(Definitions.of(level.isClientSide()), stack);
        if (def == null || !(def.source() instanceof Companion companion) || !companion.needsItem()) {
            // Everything else behaves like any item: armor is put on, through its equippable component.
            return super.use(level, player, hand);
        }
        String does = companion.onUse(Modifiers.held(player));
        if (does.equals("none")) return super.use(level, player, hand);
        if (!does.equals("toggle")) {
            if (!level.isClientSide()) Abilities.use(player, does);
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            boolean off = !stack.has(AdditumMod.OFF.get());
            // Sending it away also ends a wait order, so a pet left far behind can always be fetched.
            stack.remove(AdditumMod.STAY.get());
            if (off) stack.set(AdditumMod.OFF.get(), true);
            else stack.remove(AdditumMod.OFF.get());
            Bonuses.update(player);
            PetSounds.play(player, companion, off ? "off" : "on", player.getX(), player.getY(), player.getZ());
            player.sendOverlayMessage(Component.translatableWithFallback("additum.companion." + (off ? "off" : "on"),
                    off ? "%s: off" : "%s: on", stack.getHoverName()));
        }
        return InteractionResult.SUCCESS;
    }

    /** The stack that decides about this companion: the first active one in the inventory, or an empty one. */
    static ItemStack find(Player player, Companion companion) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (active(inventory.getItem(slot), companion)) return inventory.getItem(slot);
        }
        return ItemStack.EMPTY;
    }

    /** True for a stack that brings the given companion along. */
    static boolean active(ItemStack stack, Companion companion) {
        return companion.id.equals(stack.get(AdditumMod.DEFINITION.get())) && !stack.has(AdditumMod.OFF.get());
    }

    @Override
    public InteractionResult useOn(UseOnContext use) {
        var player = use.getPlayer();
        Definitions.Def def = definition(Definitions.of(use.getLevel().isClientSide()), use.getItemInHand());
        if (player == null || def == null || def.place() == null || !def.place().wanted(Modifiers.held(player))) {
            return InteractionResult.PASS;
        }
        BlockPlaceContext context = new BlockPlaceContext(use);
        if (!context.canPlace() || !player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(),
                context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = AdditumMod.PLACED_BLOCK.get().stateFor(context, def.place());
        if (!level.isUnobstructed(state, pos, CollisionContext.empty())) return InteractionResult.FAIL;
        if (!level.isClientSide()) {
            ItemStack stack = context.getItemInHand();
            if (!level.setBlock(pos, state, 3)) return InteractionResult.FAIL;
            if (level.getBlockEntity(pos) instanceof PlacedBlockEntity placed) {
                placed.hold(stack.copyWithCount(1));
            }
            SoundType sound = PlacedBlock.sound(def.place());
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
