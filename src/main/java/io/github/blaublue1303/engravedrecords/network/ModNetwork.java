package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.server.ThemeBoxHandler;
import io.github.blaublue1303.engravedrecords.server.TrackSender;
import io.github.blaublue1303.engravedrecords.server.UploadManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Netzwerk-Pakete. Server und Client brauchen beide die Mod.
 * Client-Handler stehen in {@code client.ClientPayloadHandlers} und werden nur auf dem Client geladen.
 */
public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(UploadStartPayload.TYPE, UploadStartPayload.STREAM_CODEC,
                (msg, ctx) -> UploadManager.onStart(player(ctx), msg));
        registrar.playToServer(UploadChunkPayload.TYPE, UploadChunkPayload.STREAM_CODEC,
                (msg, ctx) -> UploadManager.onChunk(player(ctx), msg));
        registrar.playToServer(RequestTrackPayload.TYPE, RequestTrackPayload.STREAM_CODEC,
                (msg, ctx) -> TrackSender.request(player(ctx), msg.trackId()));

        registrar.playToServer(ThemeBoxActionPayload.TYPE, ThemeBoxActionPayload.STREAM_CODEC,
                (msg, ctx) -> ThemeBoxHandler.onAction(player(ctx), msg));
        registrar.playToServer(ThemeBoxZonesPayload.TYPE, ThemeBoxZonesPayload.STREAM_CODEC,
                (msg, ctx) -> ThemeBoxHandler.onZones(player(ctx), msg));

        registrar.playToClient(OpenThemeBoxPayload.TYPE, OpenThemeBoxPayload.STREAM_CODEC,
                (msg, ctx) -> ClientBridge.onOpenThemeBox(msg));
        registrar.playToClient(UploadResponsePayload.TYPE, UploadResponsePayload.STREAM_CODEC,
                (msg, ctx) -> ClientBridge.onUploadResponse(msg));
        registrar.playToClient(TrackChunkPayload.TYPE, TrackChunkPayload.STREAM_CODEC,
                (msg, ctx) -> ClientBridge.onTrackChunk(msg));
        registrar.playToClient(PlayJukeboxTrackPayload.TYPE, PlayJukeboxTrackPayload.STREAM_CODEC,
                (msg, ctx) -> ClientBridge.onPlayJukebox(msg));
    }

    private static ServerPlayer player(IPayloadContext ctx) {
        return (ServerPlayer) ctx.player();
    }
}
