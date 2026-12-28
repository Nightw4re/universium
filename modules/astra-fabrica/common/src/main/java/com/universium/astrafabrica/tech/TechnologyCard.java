package com.universium.astrafabrica.tech;

import com.universium.astrafabrica.Content;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** A data card with a technology on it. Whoever holds it owns it; a machine keeps it and does not use it up. */
public class TechnologyCard extends Item {
    public TechnologyCard(Properties properties) {
        super(properties);
    }

    /** The key on a stack, or null when it is no card or a card without one. */
    public static @Nullable Identifier keyOf(ItemStack stack) {
        return stack.getItem() instanceof TechnologyCard ? stack.get(Content.technology.get()) : null;
    }

    public static ItemStack of(Identifier key) {
        ItemStack card = new ItemStack(Content.technologyCard.get());
        card.set(Content.technology.get(), key);
        return card;
    }

    /** What the creative tab shows of an item: of the card one of each technology. */
    public static List<ItemStack> listed(Item item) {
        return item instanceof TechnologyCard
                ? Arrays.stream(Technology.values()).map(technology -> of(technology.key())).toList()
                : List.of(new ItemStack(item));
    }

    public static Component name(Identifier key) {
        return Component.translatableWithFallback("technology." + key.getNamespace() + "." + key.getPath(),
                key.toString());
    }

    @Override
    public Component getName(ItemStack stack) {
        Identifier key = keyOf(stack);
        return key == null ? super.getName(stack)
                : Component.translatable("item.astrafabrica.technology_card.of", name(key));
    }
}
