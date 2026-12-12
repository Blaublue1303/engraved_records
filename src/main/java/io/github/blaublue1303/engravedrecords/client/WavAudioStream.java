package io.github.blaublue1303.engravedrecords.client;

import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Liest gepruefte WAV-Dateien (16-Bit-PCM) fuer die Minecraft-Soundengine, z. B. Mikrofon-Aufnahmen. */
public final class WavAudioStream implements AudioStream {
    private final InputStream in;
    private final AudioFormat format;
    private long remaining;

    public WavAudioStream(InputStream in) throws IOException {
        this.in = in;
        byte[] riff = in.readNBytes(12);
        if (riff.length < 12 || riff[0] != 'R' || riff[8] != 'W') {
            throw new IOException("Keine WAV-Datei");
        }
        int channels = -1;
        int rate = -1;
        for (int i = 0; i < 64; i++) {
            byte[] head = in.readNBytes(8);
            if (head.length < 8) {
                throw new IOException("WAV ohne Daten");
            }
            String id = new String(head, 0, 4, java.nio.charset.StandardCharsets.US_ASCII);
            long size = ByteBuffer.wrap(head, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt() & 0xffffffffL;
            if (id.equals("fmt ")) {
                byte[] fmt = in.readNBytes((int) Math.min(size, 1024));
                ByteBuffer b = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN);
                channels = b.getShort(2) & 0xffff;
                rate = b.getInt(4);
                in.skipNBytes(size - fmt.length + (size & 1));
            } else if (id.equals("data")) {
                if (channels < 1) {
                    throw new IOException("WAV ohne Format");
                }
                this.remaining = size;
                this.format = new AudioFormat(rate, 16, channels, true, false);
                return;
            } else {
                in.skipNBytes(size + (size & 1));
            }
        }
        throw new IOException("WAV ohne Daten");
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        int frame = format.getFrameSize();
        int want = (int) Math.min(remaining, Math.max(frame, size - size % frame));
        byte[] bytes = in.readNBytes(want);
        int usable = bytes.length - bytes.length % frame;
        remaining -= bytes.length;
        if (bytes.length < want) {
            remaining = 0;
        }
        ByteBuffer out = BufferUtils.createByteBuffer(usable);
        out.put(bytes, 0, usable);
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }
}
