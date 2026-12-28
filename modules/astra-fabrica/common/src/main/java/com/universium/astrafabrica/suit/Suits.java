package com.universium.astrafabrica.suit;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What a wearer's pieces do in one tick of breathing and of cold. */
public final class Suits {
    private static final EquipmentSlot[] WORN = {EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private Suits() {
    }

    /** Takes a tick of air from a piece that lets the wearer breathe here; false when none does. */
    public static boolean breathe(LivingEntity entity, boolean vacuum) {
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof SuitItem piece && piece.suit.breathes(piece.air(stack), vacuum)) {
                piece.air(stack, piece.air(stack) - 1);
                return true;
            }
        }
        return false;
    }

    /** Takes a tick of warmth; false when no piece has the energy. */
    public static boolean warm(LivingEntity entity) {
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof SuitItem piece && piece.suit.warms(piece.energy(stack))) {
                piece.energy(stack, piece.energy(stack) - com.universium.astrafabrica.core.Suit.HEAT);
                return true;
            }
        }
        return false;
    }

    /** Fills the air of what is worn, in good air. */
    public static void refill(LivingEntity entity) {
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof SuitItem piece && piece.air(stack) < piece.suit.air) {
                piece.air(stack, piece.suit.refilled(piece.air(stack), 1));
            }
        }
    }
}
