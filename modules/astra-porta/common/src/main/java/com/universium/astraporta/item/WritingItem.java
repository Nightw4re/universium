package com.universium.astraporta.item;

import com.universium.astraporta.core.address.Puzzle;
import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.world.ReservedGates;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A scroll, journal, crystal or fragment found while exploring. What it says is decided when it is first read, from
 * the destinations the data of the server defines. A fragment holds one part of an address; reading one while carrying
 * all the others gives the whole.
 */
public class WritingItem extends Item {
    private final boolean fragment;

    public WritingItem(Properties properties, boolean fragment) {
        super(properties);
        this.fragment = fragment;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag data = ItemData.read(stack);
        if (data.getString("definition").isEmpty()) {
            if (stack.getCount() > 1) {
                // Each one of a pile says something of its own.
                ItemStack one = stack.split(1);
                write(server, one);
                player.getInventory().placeItemBackInInventory(one, Prediction.SERVER_ONLY);
            } else {
                write(server, stack);
            }
        } else if (fragment) {
            combine(player, stack, data.getStringOr("definition", ""));
        }
        return InteractionResult.SUCCESS;
    }

    private void write(ServerLevel level, ItemStack stack) {
        GateRegistry registry = GateRegistry.get(level.getServer());
        ReservedGates.register(level.getServer(), registry);
        ReservedGates.Found found = ReservedGates.random(registry, level.getRandom(), fragment);
        if (found == null) {
            ItemData.lore(stack, Component.translatable("astraporta.writing.illegible"));
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putString("definition", found.definition().id());
        data.putString("address", found.address());
        List<Component> lines = new ArrayList<>();
        for (String key : List.of(found.definition().description(), found.definition().history())) {
            if (!key.isEmpty()) {
                lines.add(Component.translatable(key));
            }
        }
        if (fragment) {
            int count = Math.clamp(found.definition().fragments(), 2, Addresses.LENGTH);
            Addresses.Fragment part = Addresses.split(found.address(), count).get(level.getRandom().nextInt(count));
            data.remove("address");
            data.putInt("index", part.index());
            data.putInt("count", part.count());
            data.putString("text", part.text());
            lines.add(Component.translatable("astraporta.writing.fragment", part.index() + 1, part.count(),
                    part.text()));
        } else {
            String shown = Puzzle.conceal(found.address(), found.definition().puzzle());
            if (!shown.equals(found.address())) {
                // The item is sent to the client, so it must not hold the answer.
                data.remove("address");
            }
            lines.add(Component.translatable("astraporta.item.address", shown));
        }
        for (String key : List.of(found.definition().hint(), found.definition().warning())) {
            if (!key.isEmpty()) {
                lines.add(Component.translatable(key));
            }
        }
        ItemData.write(stack, data);
        ItemData.lore(stack, lines.toArray(Component[]::new));
    }

    private void combine(Player player, ItemStack held, String definition) {
        List<Addresses.Fragment> parts = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() == this) {
                CompoundTag data = ItemData.read(stack);
                if (data.getStringOr("definition", "").equals(definition)) {
                    parts.add(new Addresses.Fragment(data.getIntOr("index", 0), data.getIntOr("count", 0),
                            data.getStringOr("text", "")));
                }
            }
        }
        Addresses.join(parts).ifPresentOrElse(
                address -> player.sendSystemMessage(Component.translatable("astraporta.writing.complete", address)),
                () -> player.sendOverlayMessage(Component.translatable("astraporta.writing.missing")));
    }
}
