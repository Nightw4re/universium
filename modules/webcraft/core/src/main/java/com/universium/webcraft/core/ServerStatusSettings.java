package com.universium.webcraft.core;

import net.neoforged.neoforge.common.ModConfigSpec;

final class ServerStatusSettings {
    static final String FILE_NAME = "webcraft-server-status.toml";

    final ModConfigSpec spec;
    final ModConfigSpec.BooleanValue enabled;
    final ModConfigSpec.EnumValue<ApiTransport> transport;

    ServerStatusSettings() {
        var builder = new ModConfigSpec.Builder();
        enabled = builder.comment("Expose the server lifecycle feed.").define("enabled", false);
        transport = builder.comment("Override apiTransport for this feed.").defineEnum("transport", ApiTransport.INHERIT);
        spec = builder.build();
    }
}
