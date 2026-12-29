package com.universium.webcraft.exporter;

import com.universium.webcraft.loader.fml.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.config.ModConfig;

public final class WebCraftExporterMod {
    private static final ExportSettings SETTINGS = new ExportSettings();
    private static boolean openRequested;

    public static void initialize(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SETTINGS.spec, ExportSettings.FILE_NAME);
        RegisterClientCommandsEvent.BUS.addListener(event -> {
            event.getDispatcher().register(Commands.literal("webcraft").then(Commands.literal("export").executes(context -> {
                if (Minecraft.getInstance().level == null) {
                    context.getSource().sendFailure(Component.literal("Load a Minecraft world before exporting previews."));
                    return 0;
                }
                openRequested = true;
                return 1;
            })));
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> { openExportScreen(Minecraft.getInstance()); });
        if (Boolean.getBoolean("webcraft.automaticExport")) {
            var run = new AutomaticPreviewExport(SETTINGS);
            TickEvent.ClientTickEvent.Post.BUS.addListener(event -> { run.tick(); });
        }
    }

    /** Called before every frame, from a mixin. */
    public static void exportFrame() {
        if (ClientCompat.screen(Minecraft.getInstance()) instanceof PreviewExportScreen screen) {
            screen.exportFrame();
        }
    }

    /** Whether replacing the current screen would interrupt an automatic export. */
    public static boolean protectsScreen(Object replacement) {
        return Boolean.getBoolean("webcraft.automaticExport")
                && ClientCompat.screen(Minecraft.getInstance()) instanceof PreviewExportScreen screen
                && replacement != screen && screen.isCapturingAutomatically();
    }

    private static void openExportScreen(Minecraft minecraft) {
        if (!openRequested) {
            return;
        }
        openRequested = false;
        if (minecraft.level != null && minecraft.player != null) {
            ClientCompat.open(minecraft, new PreviewExportScreen(SETTINGS));
        }
    }
}
