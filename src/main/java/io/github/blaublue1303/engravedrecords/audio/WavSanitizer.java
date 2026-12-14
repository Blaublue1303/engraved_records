package io.github.blaublue1303.engravedrecords.audio;

import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.Result;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Prueft WAV-Dateien (unkomprimiertes 16-Bit-PCM) und baut daraus eine saubere Datei.
 *
 * <p>Wird vor allem fuer Mikrofon-Aufnahmen benutzt, die der Server selbst erzeugt, geht aber
 * genauso durch dieselbe strenge Pruefung wie ein Upload. Erlaubt sind nur die Bloecke
 * {@code fmt } und {@code data}; alle anderen Bloecke (Metadaten, Bilder, ...) werden verworfen.
 * Die Ausgabe hat immer den gleichen 44-Byte-Kopf.
 *
 * <p>Haengt nicht von Minecraft ab und wird per JUnit getestet.
 */
public final class WavSanitizer {
    public static final int HEADER_SIZE = 44;
    private static final int MAX_CHUNKS = 64;

    /** Format einer sauberen WAV-Datei (immer 16 Bit, little endian). */
    public record Format(int channels, int sampleRate, int dataOffset, int dataLength) {
        public int frameSize() {
            return channels * 2;
        }
    }

    private WavSanitizer() {
    }

    public static boolean looksLikeWav(byte[] d) {
        return d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'A' && d[10] == 'V' && d[11] == 'E';
    }

    public static Result sanitize(byte[] input, int maxSeconds) throws InvalidAudioException {
        try {
            Format f = parse(input);
            long frames = f.dataLength() / f.frameSize();
            if (frames <= 0) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }
            if (frames > (long) maxSeconds * f.sampleRate()) {
                throw new InvalidAudioException("engravedrecords.upload.error.too_long", maxSeconds);
            }
            byte[] pcm = new byte[(int) (frames * f.frameSize())];
            System.arraycopy(input, f.dataOffset(), pcm, 0, pcm.length);
            return new Result(write(pcm, f.channels(), f.sampleRate()), f.channels(), f.sampleRate(), frames);
        } catch (InvalidAudioException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
        }
    }

    /** Liest den Kopf einer WAV-Datei und prueft ihn streng. */
    public static Format parse(byte[] d) throws InvalidAudioException {
        if (!looksLikeWav(d)) {
            throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
        }
        ByteBuffer b = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
        int pos = 12;
        int channels = -1;
        int rate = -1;
        for (int i = 0; i < MAX_CHUNKS && pos + 8 <= d.length; i++) {
            String id = new String(d, pos, 4, java.nio.charset.StandardCharsets.US_ASCII);
            long size = b.getInt(pos + 4) & 0xffffffffL;
            int body = pos + 8;
            if (id.equals("fmt ")) {
                if (size < 16 || body + 16 > d.length) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                int tag = b.getShort(body) & 0xffff;
                channels = b.getShort(body + 2) & 0xffff;
                rate = b.getInt(body + 4);
                int bits = b.getShort(body + 14) & 0xffff;
                if (tag != 1 || bits != 16) {
                    throw new InvalidAudioException("engravedrecords.upload.error.wav_format");
                }
                if (channels < 1 || channels > 2) {
                    throw new InvalidAudioException("engravedrecords.upload.error.channels");
                }
                if (rate < OggVorbisSanitizer.MIN_RATE || rate > OggVorbisSanitizer.MAX_RATE) {
                    throw new InvalidAudioException("engravedrecords.upload.error.rate");
                }
            } else if (id.equals("data")) {
                if (channels < 0) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                // Abgeschnittene Dateien: nur nehmen, was wirklich da ist
                long available = Math.min(size, d.length - body);
                return new Format(channels, rate, body, (int) available);
            }
            pos = (int) Math.min(Integer.MAX_VALUE, body + size + (size & 1));
        }
        throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
    }

    /** Baut eine WAV-Datei mit Standardkopf aus 16-Bit-PCM (little endian). */
    public static byte[] write(byte[] pcm, int channels, int sampleRate) {
        ByteBuffer b = ByteBuffer.allocate(HEADER_SIZE + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R', 'I', 'F', 'F'}).putInt(36 + pcm.length).put(new byte[]{'W', 'A', 'V', 'E'});
        b.put(new byte[]{'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) channels)
                .putInt(sampleRate).putInt(sampleRate * channels * 2).putShort((short) (channels * 2))
                .putShort((short) 16);
        b.put(new byte[]{'d', 'a', 't', 'a'}).putInt(pcm.length).put(pcm);
        return b.array();
    }

    /** Baut eine Mono-WAV-Datei aus Samples. */
    public static byte[] writeMono(short[] samples, int length, int sampleRate) {
        ByteBuffer pcm = ByteBuffer.allocate(length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < length; i++) {
            pcm.putShort(samples[i]);
        }
        return write(pcm.array(), 1, sampleRate);
    }
}
