package com.universium.webcraft.core;

import com.electronwill.nightconfig.core.CommentedConfig;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.io.IOException;
import java.nio.file.Path;

final class InstanceSettings {
    static final String FILE_NAME = "webcraft-instance.toml";

    final ModConfigSpec spec;
    CommentedConfig config;
    final ModConfigSpec.BooleanValue singleplayerAllowNetwork;
    final ModConfigSpec.ConfigValue<String> bindAddress;
    final ModConfigSpec.IntValue port;
    final ModConfigSpec.ConfigValue<String> tlsCertificate;
    final ModConfigSpec.ConfigValue<String> tlsPrivateKey;
    final ModConfigSpec.ConfigValue<String> viewerUuid;
    final ModConfigSpec.ConfigValue<List<? extends String>> websocketOrigins;
    final ModConfigSpec.BooleanValue accountLinksAllowRemote;
    final ModConfigSpec.BooleanValue playerHistoryLoopbackOnly;
    final ModConfigSpec.BooleanValue onlinePlayersLoopbackOnly;
    final ModConfigSpec.BooleanValue playerRosterLoopbackOnly;
    final ModConfigSpec.BooleanValue advancementsLoopbackOnly;
    final ModConfigSpec.ConfigValue<String> serverName;
    final ModConfigSpec.ConfigValue<String> joinAddress;
    final ModConfigSpec.BooleanValue serverInfoLoopbackOnly;
    final ModConfigSpec.EnumValue<FeedExposure> serverInfoExposure;
    final ModConfigSpec.BooleanValue serverStatusLoopbackOnly;
    final ModConfigSpec.EnumValue<FeedExposure> serverStatusExposure;

    InstanceSettings() {
        var builder = new ModConfigSpec.Builder();
        singleplayerAllowNetwork = builder.comment("Use bindAddress in singleplayer instead of forcing 127.0.0.1.")
                .define("singleplayerAllowNetwork", false);
        bindAddress = builder.comment("API bind address. Use a private interface for a remote reverse proxy.")
                .define("bindAddress", "127.0.0.1");
        port = builder.comment("Fixed API port shared by HTTP and WebSocket.").defineInRange("port", 8765, 1, 65535);
        tlsCertificate = builder.comment("PEM certificate chain for HTTPS and WSS. Leave both TLS paths blank for HTTP.")
                .define("tlsCertificate", "");
        tlsPrivateKey = builder.comment("PEM PKCS#8 private key for HTTPS and WSS.")
                .define("tlsPrivateKey", "");
        viewerUuid = builder.comment("UUID of the consenting player authorized by WEBCRAFT_TOKEN.")
                .define("viewerUuid", "");
        websocketOrigins = builder.comment("Additional browser origins for WebSocket, such as the HTTPS frontend origin.")
                .defineListAllowEmpty("websocketOrigins", List.of(), () -> "https://webcraft.example.org", value -> value instanceof String);
        accountLinksAllowRemote = builder.comment("Allow account link redemption from non-loopback TCP peers.",
                        "Enable only on a protected private connection. Never forward the internal route from a public proxy.")
                .define("accountLinksAllowRemote", false);
        playerHistoryLoopbackOnly = builder.comment("Restrict the player history feed to direct loopback connections.")
                .define("playerHistoryLoopbackOnly", false);
        onlinePlayersLoopbackOnly = builder.comment("Restrict the online player feed to direct loopback connections.")
                .define("onlinePlayersLoopbackOnly", true);
        playerRosterLoopbackOnly = builder.comment("Restrict the player roster feed to direct loopback connections.")
                .define("playerRosterLoopbackOnly", true);
        advancementsLoopbackOnly = builder.comment("Restrict the advancements route to direct loopback connections.")
                .define("advancementsLoopbackOnly", true);
        serverName = builder.comment("Public display name. Leave blank to omit it.").define("serverName", "");
        joinAddress = builder.comment("Public Minecraft address players use to join. Leave blank to omit it.")
                .define("joinAddress", "");
        serverInfoLoopbackOnly = builder.comment("Restrict the server information feed to direct loopback connections.")
                .define("serverInfoLoopbackOnly", false);
        serverInfoExposure = builder.comment("Choose the public or internal route prefix. Both require WEBCRAFT_TOKEN.")
                .defineEnum("serverInfoExposure", FeedExposure.PUBLIC);
        serverStatusLoopbackOnly = builder.comment("Restrict the server status feed to direct loopback connections.")
                .define("serverStatusLoopbackOnly", false);
        serverStatusExposure = builder.comment("Choose the public or internal route prefix. Both require WEBCRAFT_TOKEN.")
                .defineEnum("serverStatusExposure", FeedExposure.INTERNAL);
        spec = builder.build();
    }

    <T> T value(ModConfigSpec.ConfigValue<T> setting) {
        return config.get(setting.getPath());
    }

    <E extends Enum<E>> E value(ModConfigSpec.EnumValue<E> setting) {
        return config.getEnum(setting.getPath(), setting.getDefault().getDeclaringClass());
    }

    String listenerHost(boolean dedicated) {
        return dedicated || value(singleplayerAllowNetwork) ? value(bindAddress) : "127.0.0.1";
    }

    SslContext sslContext(Path gameDirectory) throws IOException {
        String certificate = value(tlsCertificate);
        String privateKey = value(tlsPrivateKey);
        if (certificate.isBlank() && privateKey.isBlank()) return null;
        if (certificate.isBlank() || privateKey.isBlank()) {
            throw new IllegalArgumentException("Set both tlsCertificate and tlsPrivateKey to enable TLS");
        }
        return SslContextBuilder.forServer(gameDirectory.resolve(certificate).toFile(),
                gameDirectory.resolve(privateKey).toFile()).protocols("TLSv1.3", "TLSv1.2").build();
    }
}
