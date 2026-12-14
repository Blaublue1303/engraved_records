package io.github.blaublue1303.engravedrecords.client;

import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Huelle um einen Minecraft-AudioStream:
 * <ul>
 *   <li>macht aus Stereo Mono (nur Mono-Sounds werden von OpenAL raeumlich abgespielt, also
 *   leiser mit Abstand),</li>
 *   <li>ueberspringt am Anfang eine bestimmte Anzahl Samples (damit spaeter dazukommende
 *   Spieler dieselbe Stelle hoeren),</li>
 *   <li>gleicht die Lautstaerke an: leise Lieder werden bis zu 4-fach angehoben, die lautesten
 *   Stellen bleiben knapp unter Vollaussteuerung (Spitzenwert-Begrenzer ohne Uebersteuern).</li>
 * </ul>
 */
public final class TrackAudioStream implements AudioStream {
    private final AudioStream source;
    private final AudioFormat sourceFormat;
    private final AudioFormat format;
    private final boolean downmix;
    private final boolean pcm16;
    private long bytesToSkip;

    /** Ziel-Spitzenpegel (ca. -1 dB) und maximale Verstaerkung. */
    private static final float TARGET = 0.89F;
    private static final float MAX_GAIN = 4.0F;
    /** Huellkurve des Spitzenwerts: steigt sofort, faellt mit ca. 3 s Zeitkonstante. */
    private final float release;
    private float envelope = TARGET / MAX_GAIN;

    public TrackAudioStream(AudioStream source, long skipFrames) {
        this.source = source;
        this.sourceFormat = source.getFormat();
        int channels = sourceFormat.getChannels();
        this.pcm16 = sourceFormat.getSampleSizeInBits() == 16;
        this.downmix = channels == 2 && pcm16;
        this.release = (float) Math.exp(-1.0 / (3.0 * Math.max(8000F, sourceFormat.getSampleRate())));
        this.format = downmix
                ? new AudioFormat(sourceFormat.getSampleRate(), 16, 1, true, sourceFormat.isBigEndian())
                : sourceFormat;
        this.bytesToSkip = Math.max(0, skipFrames) * channels * (sourceFormat.getSampleSizeInBits() / 8);
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        while (bytesToSkip > 0) {
            ByteBuffer skipped = source.read((int) Math.min(bytesToSkip, 1 << 16));
            if (skipped == null || !skipped.hasRemaining()) {
                bytesToSkip = 0;
                return skipped;
            }
            bytesToSkip -= skipped.remaining();
            if (bytesToSkip < 0) {
                // Teil des letzten Puffers gehoert schon zum Lied
                int keep = (int) -bytesToSkip;
                bytesToSkip = 0;
                skipped.position(skipped.limit() - keep);
                return convert(skipped);
            }
        }
        ByteBuffer buf = source.read(downmix ? size * 2 : size);
        return buf == null ? null : convert(buf);
    }

    private ByteBuffer convert(ByteBuffer in) {
        if (!pcm16) {
            return in;
        }
        int channels = downmix ? 2 : 1;
        int frames = in.remaining() / (2 * channels);
        ByteBuffer out = BufferUtils.createByteBuffer(frames * 2).order(in.order());
        for (int i = 0; i < frames; i++) {
            float x;
            if (downmix) {
                int l = in.getShort();
                int r = in.getShort();
                x = (l + r) / 65536F;
            } else {
                x = in.getShort() / 32768F;
            }
            out.putShort(level(x));
        }
        out.flip();
        return out;
    }

    /** Lautstaerke angleichen: Verstaerkung = Ziel / Spitzenwert-Huellkurve, nie mehr als MAX_GAIN. */
    private short level(float x) {
        float a = Math.abs(x);
        envelope = a > envelope ? a : Math.max(TARGET / MAX_GAIN, envelope * release);
        float y = x * (TARGET / envelope);
        return (short) Math.max(-32768, Math.min(32767, Math.round(y * 32767F)));
    }

    @Override
    public void close() throws IOException {
        source.close();
    }
}
