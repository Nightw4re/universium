package com.universium.astrafabrica.suit;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.core.Suit;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Protective wear. A new piece is full. Its bar shows what of air and energy is lowest; air comes back in good air,
 * energy when the piece is used, sneaking, on an Energy Interface or the creative source.
 */
public class SuitItem extends Item {
    public final Suit suit;

    public SuitItem(Properties properties, Suit suit) {
        super(properties);
        this.suit = suit;
    }

    public int air(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(Content.suitAir.get(), suit.air), 0, suit.air);
    }

    public int energy(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(Content.suitEnergy.get(), suit.energy), 0, suit.energy);
    }

    /** A full piece keeps no number, so that new and filled ones are alike. */
    void air(ItemStack stack, int left) {
        if (left >= suit.air) {
            stack.remove(Content.suitAir.get());
        } else {
            stack.set(Content.suitAir.get(), Math.max(left, 0));
        }
    }

    void energy(ItemStack stack, int left) {
        if (left >= suit.energy) {
            stack.remove(Content.suitEnergy.get());
        } else {
            stack.set(Content.suitEnergy.get(), Math.max(left, 0));
        }
    }

    private float lowest(ItemStack stack) {
        float air = suit.air == 0 ? 1 : (float) air(stack) / suit.air;
        float energy = suit.energy == 0 ? 1 : (float) energy(stack) / suit.energy;
        return Math.min(air, energy);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return lowest(stack) < 1;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13 * lowest(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return lowest(stack) > 0.2F ? 0x6FD6FF : 0xF2571E;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var block = level.getBlockState(context.getClickedPos()).getBlock();
        boolean endless = block instanceof CreativeSourceBlock;
        var port = level.getBlockEntity(context.getClickedPos()) instanceof EnergyInterfaceBlockEntity found
                ? found : null;
        if (suit.energy == 0 || !endless && port == null) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            ItemStack stack = context.getItemInHand();
            int missing = suit.energy - energy(stack);
            int given = endless ? missing : (int) Math.min(missing, port.stored());
            if (port != null && !endless) {
                port.store(port.stored() - given);
            }
            energy(stack, energy(stack) + given);
            player.sendOverlayMessage(Component.translatable("astrafabrica.suit.charged", energy(stack), suit.energy));
        }
        return InteractionResult.SUCCESS;
    }
}
