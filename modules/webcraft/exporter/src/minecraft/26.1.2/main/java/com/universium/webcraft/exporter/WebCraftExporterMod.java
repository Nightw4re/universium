package com.universium.webcraft.exporter;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "webcraft_core", dist = Dist.CLIENT)
public final class WebCraftExporterMod {
    private final ExportSettings settings = new ExportSettings();
    private boolean openRequested;

    public WebCraftExporterMod(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, settings.spec, ExportSettings.FILE_NAME);
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, this::registerCommands);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, this::openExportScreen);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, this::exportFrame);
        if (Boolean.getBoolean("webcraft.automaticExport")) {
            var run = new AutomaticPreviewExport(settings);
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> run.tick());
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ScreenEvent.Opening.class, this::protectAutomaticCapture);
        }
    }

    private void protectAutomaticCapture(ScreenEvent.Opening event) {
        if (event.getCurrentScreen() instanceof PreviewExportScreen screen
                && event.getNewScreen() != screen && screen.isCapturingAutomatically()) {
            event.setCanceled(true);
        }
    }

    private void exportFrame(RenderFrameEvent.Pre event) {
        if (ClientCompat.screen(Minecraft.getInstance()) instanceof PreviewExportScreen screen) {
            screen.exportFrame();
        }
    }

    private void registerCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("webcraft").then(Commands.literal("export")
                .executes(context -> {
                    if (Minecraft.getInstance().level == null) {
                        context.getSource().sendFailure(Component.literal("Load a Minecraft world before exporting previews."));
                        return 0;
                    }
                    openRequested = true;
                    return 1;
                })));
    }

    private void openExportScreen(ClientTickEvent.Post event) {
        if (!openRequested) {
            return;
        }
        openRequested = false;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.player != null) {
            ClientCompat.open(minecraft, new PreviewExportScreen(settings));
        }
    }
}
