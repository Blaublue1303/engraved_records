package io.github.blaublue1303.engravedrecords;

import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.Result;
import io.github.blaublue1303.engravedrecords.audio.WavSanitizer;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Prueft die WAV-Pruefung (wird fuer Mikrofon-Aufnahmen benutzt). */
class WavSanitizerTest {
    private static short[] sine(int rate, double seconds) {
        short[] s = new short[(int) (rate * seconds)];
        for (int i = 0; i < s.length; i++) {
            s[i] = (short) (Math.sin(i * 2 * Math.PI * 440 / rate) * 12000);
        }
        return s;
    }

    @Test
    void acceptsMonoRecording() throws Exception {
        byte[] wav = WavSanitizer.writeMono(sine(24000, 2), 48000, 24000);
        Result r = AudioSanitizer.sanitize(wav, 600);
        assertEquals(1, r.channels());
        assertEquals(24000, r.sampleRate());
        assertEquals(2.0, r.seconds(), 0.01);
        assertArrayEquals(wav, r.data());
    }

    @Test
    void stripsExtraChunks() throws Exception {
        byte[] clean = WavSanitizer.writeMono(sine(16000, 1), 16000, 16000);
        // LIST-Block mit "Metadaten" zwischen fmt und data einschieben
        byte[] list = "LIST\u0008\u0000\u0000\u0000INFOgeheim".substring(0, 16).getBytes(StandardCharsets.ISO_8859_1);
        byte[] dirty = new byte[clean.length + list.length];
        System.arraycopy(clean, 0, dirty, 0, 36);
        System.arraycopy(list, 0, dirty, 36, list.length);
        System.arraycopy(clean, 36, dirty, 36 + list.length, clean.length - 36);
        Result r = AudioSanitizer.sanitize(dirty, 600);
        assertArrayEquals(clean, r.data());
        assertFalse(new String(r.data(), StandardCharsets.ISO_8859_1).contains("INFO"));
    }

    @Test
    void rejectsCompressedAndBadFormats() {
        byte[] wav = WavSanitizer.writeMono(sine(24000, 1), 24000, 24000);
        byte[] alaw = wav.clone();
        alaw[20] = 6; // Format-Tag A-law
        assertEquals("engravedrecords.upload.error.wav_format",
                assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(alaw, 600)).translationKey());
        byte[] sixChannels = wav.clone();
        sixChannels[22] = 6;
        assertEquals("engravedrecords.upload.error.channels",
                assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(sixChannels, 600)).translationKey());
        byte[] rate = wav.clone();
        ByteBuffer.wrap(rate).order(ByteOrder.LITTLE_ENDIAN).putInt(24, 192000);
        assertEquals("engravedrecords.upload.error.rate",
                assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(rate, 600)).translationKey());
    }

    @Test
    void rejectsTooLong() {
        byte[] wav = WavSanitizer.writeMono(sine(8000, 10), 80000, 8000);
        assertEquals("engravedrecords.upload.error.too_long",
                assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(wav, 5)).translationKey());
    }

    @Test
    void truncatedFileKeepsWholeFrames() throws Exception {
        byte[] wav = WavSanitizer.writeMono(sine(24000, 1), 24000, 24000);
        byte[] cut = Arrays.copyOf(wav, wav.length - 1001);
        Result r = AudioSanitizer.sanitize(cut, 600);
        assertEquals((wav.length - 44 - 1001) / 2, r.samples());
    }

    @Test
    void fuzzNeverThrowsUnexpected() {
        Random rnd = new Random(1303);
        byte[] base = WavSanitizer.writeMono(sine(24000, 0.2), 4800, 24000);
        for (int i = 0; i < 5000; i++) {
            byte[] d = base.clone();
            int flips = 1 + rnd.nextInt(8);
            for (int f = 0; f < flips; f++) {
                d[rnd.nextInt(Math.min(d.length, 64))] = (byte) rnd.nextInt(256);
            }
            if (rnd.nextBoolean()) {
                d = Arrays.copyOf(d, rnd.nextInt(d.length));
            }
            try {
                AudioSanitizer.sanitize(d, 600);
            } catch (InvalidAudioException expected) {
                // ok
            }
        }
    }
}
