package io.github.blaublue1303.engravedrecords.compat.voicechat;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.server.RecordingManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anbindung an Simple Voice Chat. Wird von Simple Voice Chat selbst gefunden (Annotation) und nur
 * geladen, wenn die Mod installiert ist. Ohne Simple Voice Chat wird diese Klasse nie angefasst.
 *
 * <p>Fuer Spieler, die gerade am Mikrofon aufnehmen, werden die Opus-Pakete dekodiert und an den
 * {@link RecordingManager} weitergegeben. Die Stimme hoeren die anderen trotzdem ganz normal.
 */
@ForgeVoicechatPlugin
public final class EngravedRecordsVoicePlugin implements VoicechatPlugin {
    private final Map<UUID, OpusDecoder> decoders = new ConcurrentHashMap<>();
    private VoicechatApi api;

    @Override
    public String getPluginId() {
        return EngravedRecords.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = api;
        EngravedRecords.LOGGER.info("Simple Voice Chat gefunden: Mikrofon-Aufnahmen sind aktiv");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, event -> {
            VoicechatServerApi server = event.getVoicechat();
            RecordingManager.setVoiceChat(true, uuid -> server.getConnectionOf(uuid) != null);
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> {
            RecordingManager.setVoiceChat(false, uuid -> false);
            decoders.values().forEach(OpusDecoder::close);
            decoders.clear();
        });
        registration.registerEvent(PlayerDisconnectedEvent.class, event -> closeDecoder(event.getPlayerUuid()));
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    private void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null) {
            return;
        }
        UUID uuid = sender.getPlayer().getUuid();
        if (!RecordingManager.isRecording(uuid)) {
            closeDecoder(uuid);
            return;
        }
        byte[] data = event.getPacket().getOpusEncodedData();
        OpusDecoder decoder = decoders.computeIfAbsent(uuid, id -> api.createDecoder());
        if (data == null || data.length == 0) {
            // Leeres Paket = Spieler hat aufgehoert zu sprechen
            decoder.resetState();
            return;
        }
        try {
            RecordingManager.onVoice(uuid, decoder.decode(data));
        } catch (RuntimeException e) {
            EngravedRecords.LOGGER.debug("Konnte Voice-Chat-Paket nicht dekodieren", e);
        }
    }

    private void closeDecoder(UUID uuid) {
        OpusDecoder d = decoders.remove(uuid);
        if (d != null) {
            d.close();
        }
    }
}
