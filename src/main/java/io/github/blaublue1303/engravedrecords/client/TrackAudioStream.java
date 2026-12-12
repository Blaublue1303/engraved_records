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
 *   Spieler dieselbe Stelle hoeren).</li>
 * </ul>
 */
public final class TrackAudioStream implements AudioStream {
    private final AudioStream source;
    private final AudioFormat sourceFormat;
    private final AudioFormat format;
    private final boolean downmix;
    private long bytesToSkip;

    public TrackAudioStream(AudioStream source, long skipFrames) {
        this.source = source;
        this.sourceFormat = source.getFormat();
        int channels = sourceFormat.getChannels();
        this.downmix = channels == 2 && sourceFormat.getSampleSizeInBits() == 16;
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
        if (!downmix) {
            return in;
        }
        int frames = in.remaining() / 4;
        ByteBuffer out = BufferUtils.createByteBuffer(frames * 2).order(in.order());
        for (int i = 0; i < frames; i++) {
            int l = in.getShort();
            int r = in.getShort();
            out.putShort((short) ((l + r) / 2));
        }
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        source.close();
    }
}
