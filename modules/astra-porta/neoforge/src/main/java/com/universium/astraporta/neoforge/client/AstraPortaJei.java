package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astraporta.client.CoreScreen;
import com.universium.astraporta.client.SkinSlot;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Lets a block be dragged from JEI onto the look slots of a Core. JEI finds this class; without JEI nothing does. */
@JeiPlugin
public final class AstraPortaJei implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "jei");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(CoreScreen.class, new Looks());
    }

    private static final class Looks implements IGhostIngredientHandler<CoreScreen> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(CoreScreen screen, ITypedIngredient<I> ingredient, boolean start) {
            ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
            if (!(stack.getItem() instanceof BlockItem item) || !Camouflage.lends(item.getBlock().defaultBlockState())) {
                return List.of();
            }
            return screen.skinSlots().stream().map(slot -> target(slot, stack, (I) null)).toList();
        }

        private static <I> Target<I> target(SkinSlot slot, ItemStack stack, I type) {
            return new Target<>() {
                @Override
                public Rect2i getArea() {
                    return new Rect2i(slot.getX(), slot.getY(), slot.getWidth(), slot.getHeight());
                }

                @Override
                public void accept(I ingredient) {
                    slot.offer(stack);
                }
            };
        }

        @Override
        public void onComplete() {
        }
    }
}
