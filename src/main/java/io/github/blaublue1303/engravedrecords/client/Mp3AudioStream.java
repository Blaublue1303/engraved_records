package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Bitstream;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.BitstreamException;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Decoder;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.DecoderException;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Header;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.SampleBuffer;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Dekodiert MP3 (per JLayer) zu 16-Bit-PCM fuer die Minecraft-Soundengine. */
public final class Mp3AudioStream implements AudioStream {
    private final Bitstream bitstream;
    private final Decoder decoder = new Decoder();
    private final AudioFormat format;
    private Header pending;
    private short[] leftover;
    private int leftoverPos;
    private int leftoverLen;
    private boolean finished;

    public Mp3AudioStream(InputStream in) throws IOException {
        this.bitstream = new Bitstream(in);
        try {
            this.pending = bitstream.readFrame();
        } catch (BitstreamException e) {
            throw new IOException(e);
        }
        if (pending == null) {
            throw new IOException("Leere MP3-Datei");
        }
        int channels = pending.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
        this.format = new AudioFormat(pending.frequency(), 16, channels, true, false);
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    /** Dekodiert den naechsten Frame in {@link #leftover}; false am Ende. */
    private boolean decodeNext() throws IOException {
        if (finished) {
            return false;
        }
        try {
            Header header = pending != null ? pending : bitstream.readFrame();
            pending = null;
            if (header == null) {
                finished = true;
                return false;
            }
            SampleBuffer buffer = (SampleBuffer) decoder.decodeFrame(header, bitstream);
            bitstream.closeFrame();
            leftover = buffer.getBuffer();
            leftoverLen = buffer.getBufferLength();
            leftoverPos = 0;
            return true;
        } catch (BitstreamException | DecoderException | RuntimeException e) {
            finished = true;
            return false;
        }
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        int shorts = Math.max(2, size / 2);
        ByteBuffer out = BufferUtils.createByteBuffer(shorts * 2).order(ByteOrder.LITTLE_ENDIAN);
        while (out.remaining() >= 2) {
            if (leftover == null || leftoverPos >= leftoverLen) {
                if (!decodeNext()) {
                    break;
                }
                continue;
            }
            out.putShort(leftover[leftoverPos++]);
        }
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        try {
            bitstream.close();
        } catch (BitstreamException e) {
            throw new IOException(e);
        }
    }
}
