package io.github.blaublue1303.engravedrecords.audio;

import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.Result;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Bitstream;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Decoder;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.Header;
import io.github.blaublue1303.engravedrecords.thirdparty.jlayer.SampleBuffer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * Prueft hochgeladene MP3-Dateien streng und baut daraus eine saubere Datei.
 *
 * <ol>
 *   <li>Tags (ID3v2 am Anfang, ID3v1/APE am Ende) werden entfernt, also auch eingebettete Bilder.</li>
 *   <li>Der Rest muss aus lueckenlos aufeinanderfolgenden MPEG-Layer-III-Frames bestehen
 *   (gleiche Abtastrate, gleiche Kanalzahl). Fremde Daten mitten in der Datei fuehren zur Ablehnung.</li>
 *   <li>Nur die Frames werden in eine neue Datei kopiert, und jeder einzelne Frame wird komplett
 *   dekodiert. Klappt das nicht, wird die Datei abgelehnt.</li>
 * </ol>
 *
 * <p>Haengt nicht von Minecraft ab und wird per JUnit getestet.
 */
public final class Mp3Sanitizer {
    private static final long TIME_BUDGET_NANOS = 30_000_000_000L;
    private static final int MAX_LEADING_JUNK = 64 * 1024;
    private static final int MAX_TRAILING_JUNK = 4096;

    private static final int[][] BITRATES = {
            // MPEG-1 Layer III
            {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, -1},
            // MPEG-2/2.5 Layer III
            {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, -1},
    };
    private static final int[][] RATES = {
            {11025, 12000, 8000}, // 2.5
            {0, 0, 0},            // reserviert
            {22050, 24000, 16000}, // 2
            {44100, 48000, 32000}, // 1
    };

    private Mp3Sanitizer() {
    }

    /** Sieht der Anfang wie eine MP3-Datei aus (ID3-Tag oder MPEG-Frame)? */
    public static boolean looksLikeMp3(byte[] d) {
        if (d.length < 4) {
            return false;
        }
        if (d[0] == 'I' && d[1] == 'D' && d[2] == '3') {
            return true;
        }
        return (d[0] & 0xff) == 0xff && (d[1] & 0xe0) == 0xe0;
    }

    private record Frame(int version, int sampleRate, int channels, int length) {
    }

    /** Liest einen Frame-Kopf an {@code pos} oder gibt {@code null} zurueck. Nur Layer III. */
    private static Frame frameAt(byte[] d, int pos, int end) {
        if (pos + 4 > end) {
            return null;
        }
        int b1 = d[pos + 1] & 0xff;
        int b2 = d[pos + 2] & 0xff;
        int b3 = d[pos + 3] & 0xff;
        if ((d[pos] & 0xff) != 0xff || (b1 & 0xe0) != 0xe0) {
            return null;
        }
        int version = (b1 >> 3) & 3;
        int layer = (b1 >> 1) & 3;
        int bitrateIndex = b2 >> 4;
        int rateIndex = (b2 >> 2) & 3;
        int padding = (b2 >> 1) & 1;
        if (version == 1 || layer != 1 || bitrateIndex == 0 || bitrateIndex == 15 || rateIndex == 3) {
            return null;
        }
        int bitrate = BITRATES[version == 3 ? 0 : 1][bitrateIndex] * 1000;
        int rate = RATES[version][rateIndex];
        int length = (version == 3 ? 144 : 72) * bitrate / rate + padding;
        int channels = (b3 >> 6) == 3 ? 1 : 2;
        return length < 24 ? null : new Frame(version, rate, channels, length);
    }

    public static Result sanitize(byte[] input, int maxSeconds) throws InvalidAudioException {
        try {
            return sanitizeUnchecked(input, maxSeconds);
        } catch (InvalidAudioException e) {
            throw e;
        } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) {
            throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
        }
    }

    private static Result sanitizeUnchecked(byte[] d, int maxSeconds) throws InvalidAudioException {
        long start = System.nanoTime();
        int pos = 0;
        int end = d.length;

        // ---------------------------------------------------------------- Tags entfernen
        if (end >= 10 && d[0] == 'I' && d[1] == 'D' && d[2] == '3') {
            int size = (d[6] & 0x7f) << 21 | (d[7] & 0x7f) << 14 | (d[8] & 0x7f) << 7 | (d[9] & 0x7f);
            boolean footer = (d[5] & 0x10) != 0;
            pos = 10 + size + (footer ? 10 : 0);
            if (pos >= end) {
                throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
            }
        }
        if (end - pos >= 128 && d[end - 128] == 'T' && d[end - 127] == 'A' && d[end - 126] == 'G') {
            end -= 128;
        }
        if (end - pos >= 32 && new String(d, end - 32, 8, java.nio.charset.StandardCharsets.ISO_8859_1).equals("APETAGEX")) {
            int apeSize = (d[end - 20] & 0xff) | (d[end - 19] & 0xff) << 8 | (d[end - 18] & 0xff) << 16 | (d[end - 17] & 0xff) << 24;
            boolean hasHeader = (d[end - 9] & 0x80) != 0;
            int total = apeSize + (hasHeader ? 32 : 0);
            if (apeSize < 32 || total > end - pos) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }
            end -= total;
        }

        // ---------------------------------------------------------------- Ersten Frame finden
        int first = -1;
        for (int p = pos; p < Math.min(end, pos + MAX_LEADING_JUNK); p++) {
            Frame f = frameAt(d, p, end);
            if (f != null && frameAt(d, p + f.length, end) != null) {
                first = p;
                break;
            }
        }
        if (first < 0) {
            throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
        }

        // ---------------------------------------------------------------- Frames einsammeln
        ByteArrayOutputStream out = new ByteArrayOutputStream(end - first);
        Frame firstFrame = frameAt(d, first, end);
        int frames = 0;
        pos = first;
        while (pos < end) {
            Frame f = frameAt(d, pos, end);
            if (f == null) {
                if (end - pos <= MAX_TRAILING_JUNK) {
                    break; // Rest am Ende (z. B. abgeschnittener Frame) wird weggelassen
                }
                throw new InvalidAudioException("engravedrecords.upload.error.extra_data");
            }
            if (f.version != firstFrame.version || f.sampleRate != firstFrame.sampleRate
                    || f.channels != firstFrame.channels) {
                throw new InvalidAudioException("engravedrecords.upload.error.mixed_format");
            }
            if (pos + f.length > end) {
                break; // letzter Frame unvollstaendig
            }
            out.write(d, pos, f.length);
            pos += f.length;
            frames++;
        }
        if (frames < 2) {
            throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
        }
        byte[] cleaned = out.toByteArray();

        // ---------------------------------------------------------------- Komplett dekodieren
        long maxSamples = (long) maxSeconds * firstFrame.sampleRate;
        long samples = 0;
        int decodedFrames = 0;
        Bitstream bitstream = new Bitstream(new ByteArrayInputStream(cleaned));
        Decoder decoder = new Decoder();
        try {
            while (true) {
                Header header = bitstream.readFrame();
                if (header == null) {
                    break;
                }
                if (header.layer() != 3 || header.frequency() != firstFrame.sampleRate) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                SampleBuffer buffer = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                if (buffer.getChannelCount() != firstFrame.channels) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                samples += buffer.getBufferLength() / buffer.getChannelCount();
                bitstream.closeFrame();
                decodedFrames++;
                if (samples > maxSamples) {
                    throw new InvalidAudioException("engravedrecords.upload.error.too_long", maxSeconds);
                }
                if (System.nanoTime() - start > TIME_BUDGET_NANOS) {
                    throw new InvalidAudioException("engravedrecords.upload.error.timeout");
                }
            }
        } catch (InvalidAudioException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
        }
        if (decodedFrames != frames || samples <= 0) {
            throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
        }
        return new Result(cleaned, firstFrame.channels, firstFrame.sampleRate, samples);
    }
}
