package com.universium.webcraft.essentials.server;

import net.neoforged.neoforge.common.ModConfigSpec;
import com.universium.webcraft.api.RegisterWebCraftFeedsEvent.Transport;

final class ServerStatusSettings {
    static final String FILE_NAME = "webcraft-server-status.toml";

    final ModConfigSpec spec;
    final ModConfigSpec.BooleanValue enabled;
    final ModConfigSpec.EnumValue<Transport> transport;

    ServerStatusSettings() {
        var builder = new ModConfigSpec.Builder();
        enabled = builder.comment("Expose the server lifecycle feed.").define("enabled", false);
        transport = builder.comment("Override apiTransport for this feed.").defineEnum("transport", Transport.INHERIT);
        spec = builder.build();
    }
}
