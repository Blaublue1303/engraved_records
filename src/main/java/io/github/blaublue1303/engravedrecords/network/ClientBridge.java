package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.client.ClientTracks;
import io.github.blaublue1303.engravedrecords.client.ClientUploader;
import io.github.blaublue1303.engravedrecords.client.JukeboxClient;

/**
 * Leitet Client-Pakete an die Client-Klassen weiter. Wird nur auf dem Client aufgerufen,
 * daher werden die Client-Klassen auf einem reinen Server nie geladen.
 */
final class ClientBridge {
    private ClientBridge() {
    }

    static void onUploadResponse(UploadResponsePayload msg) {
        ClientUploader.onResponse(msg);
    }

    static void onTrackChunk(TrackChunkPayload msg) {
        ClientTracks.onChunk(msg);
    }

    static void onOpenThemeBox(OpenThemeBoxPayload msg) {
        io.github.blaublue1303.engravedrecords.client.ThemeBoxScreen.open(msg);
    }

    static void onPlayJukebox(PlayJukeboxTrackPayload msg) {
        JukeboxClient.play(msg.pos(), msg.track());
    }
}
