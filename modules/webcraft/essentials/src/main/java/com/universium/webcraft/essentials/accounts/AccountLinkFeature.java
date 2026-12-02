package com.universium.webcraft.essentials.accounts;

import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import com.universium.webcraft.api.WebCraftListenerOpenedEvent;
import com.universium.webcraft.api.WebCraftReloadEvent;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Registers the game command and the public WebCraft feed that redeems its codes. */
public final class AccountLinkFeature {
    private AccountLinks accountLinks;
    private AccountLinks pending;

    public AccountLinkFeature(IEventBus events) {
        events.addListener(this::registerFeed);
        events.addListener(this::opened);
        events.addListener(this::registerCommands);
        events.addListener(this::reload);
        events.addListener(this::stop);
    }

    private void registerFeed(RegisterWebCraftFeedsEvent event) {
        if (!event.server().isDedicatedServer() || !event.enabled(AccountLinkRoute.PATH)) return;
        pending = new AccountLinks();
        event.register(AccountLinkRoute.PATH, new AccountLinkRoute(pending));
    }

    private void opened(WebCraftListenerOpenedEvent event) {
        accountLinks = pending;
        pending = null;
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("webcraft")
                .then(Commands.literal("link").requires(source -> source.getEntity() instanceof ServerPlayer)
                        .executes(context -> link(context.getSource().getPlayerOrException()))));
    }

    private void reload(WebCraftReloadEvent event) {
        accountLinks = null;
        pending = null;
    }

    private void stop(ServerStoppingEvent event) {
        accountLinks = null;
        pending = null;
    }

    private int link(ServerPlayer player) {
        if (accountLinks == null || !player.server.isReady()) {
            player.sendSystemMessage(Component.literal("WebCraft account linking is unavailable."));
            return 0;
        }
        String code = accountLinks.issue(player.getUUID(), player.getDisplayName().getString());
        if (code == null) {
            player.sendSystemMessage(Component.literal("WebCraft account linking is busy. Try again later."));
            return 0;
        }
        player.sendSystemMessage(Component.literal("Your WebCraft link code (expires in "
                        + AccountLinks.CODE_LIFETIME.toMinutes() + " minutes): ")
                .append(Component.literal(code).withStyle(style -> style.withClickEvent(
                        new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, code))))
                .append(Component.literal(". Click the code to copy it. Enter it only on your server's account-linking page.")));
        return 1;
    }

}
