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
        events.addListener(RegisterWebCraftFeedsEvent.class, this::registerFeed);
        events.addListener(WebCraftListenerOpenedEvent.class, this::opened);
        events.addListener(RegisterCommandsEvent.class, this::registerCommands);
        events.addListener(WebCraftReloadEvent.class, this::reload);
        events.addListener(ServerStoppingEvent.class, this::stop);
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
                // 26.4 accepts only permission checks as requirements, so a console learns it is for players when running it.
                .then(Commands.literal("link")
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
        if (accountLinks == null || !player.level().getServer().isReady()) {
            player.sendSystemMessage(Component.literal("WebCraft account linking is unavailable."));
            return 0;
        }
        String code = accountLinks.issue(player.getUUID(), player.getGameProfile().name());
        if (code == null) {
            player.sendSystemMessage(Component.literal("WebCraft account linking is busy. Try again later."));
            return 0;
        }
        player.sendSystemMessage(Component.literal("Your WebCraft link code (expires in "
                        + AccountLinks.CODE_LIFETIME.toMinutes() + " minutes): ")
                .append(Component.literal(code).withStyle(style -> style.withClickEvent(
                        new ClickEvent.CopyToClipboard(code))))
                .append(Component.literal(". Click the code to copy it. Enter it only on your server's account-linking page.")));
        return 1;
    }

}
