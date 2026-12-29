package com.universium.astraporta.item;

import com.universium.astraporta.Content;
import com.universium.astraporta.gate.CoreRules;
import com.universium.astraporta.gate.GateRecord;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.jspecify.annotations.Nullable;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The Core as an item: one gate, so it never stacks. */
public class CoreItem extends BlockItem {
    public CoreItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** A revoked Core disappears when placed; a Core of the world stays in its own dimension. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        GateRef ref = stack.get(Content.gateRef.get());
        if (ref != null && context.getLevel() instanceof ServerLevel level && context.canPlace()) {
            GateRecord record = GateRegistry.get(level.getServer()).byId(ref.id());
            if (record != null && !record.core().equals(ref.core())) {
                stack.shrink(1);
                tell(context.getPlayer(), "astraporta.core.recreated");
                return InteractionResult.SUCCESS;
            }
            String refusal = record == null ? null : CoreRules.refusal(record,
                    level.dimension().identifier().toString(), context.getClickedPos());
            if (refusal != null) {
                tell(context.getPlayer(), "astraporta.core." + refusal);
                if (context.getPlayer() instanceof ServerPlayer player) {
                    // The client has taken it out of the hand already.
                    player.containerMenu.sendAllDataToRemote();
                }
                return InteractionResult.FAIL;
            }
        }
        return super.place(context);
    }

    private static void tell(@Nullable Player player, String key) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable(key));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        GateRef ref = stack.get(Content.gateRef.get());
        if (ref != null && CoreStatus.invalid(ref)) {
            lines.accept(Component.translatable("astraporta.core.revoked").withStyle(ChatFormatting.RED));
        }
    }

    /** To be called for every entity that joins a server level. */
    public static void protect(Entity entity) {
        if (!(entity instanceof ItemEntity item) || !(entity.level() instanceof ServerLevel level)
                || !(item.getItem().getItem() instanceof CoreItem)) {
            return;
        }
        GateRef ref = item.getItem().get(Content.gateRef.get());
        if (ref != null && CoreRules.itemEndures(GateRegistry.get(level.getServer()).byId(ref.id()))) {
            item.setPermanentlyInvulnerable(true);
            item.setUnlimitedLifetime();
        }
    }
}
