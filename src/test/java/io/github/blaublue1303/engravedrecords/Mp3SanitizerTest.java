package io.github.blaublue1303.engravedrecords;

import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.Result;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Prueft die MP3-Pruefung (Testdateien mit ffmpeg/LAME erzeugt). */
class Mp3SanitizerTest {
    private static byte[] load(String name) throws IOException {
        try (InputStream in = Mp3SanitizerTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(in, name);
            return in.readAllBytes();
        }
    }

    private static String reject(String name) throws IOException {
        byte[] data = load(name);
        return assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(data, 600)).translationKey();
    }

    @Test
    void acceptsMonoAndRemovesId3() throws Exception {
        Result r = AudioSanitizer.sanitize(load("mono.mp3"), 600);
        assertEquals(1, r.channels());
        assertEquals(44100, r.sampleRate());
        assertEquals(5.0, r.seconds(), 0.2);
        String text = new String(r.data(), StandardCharsets.ISO_8859_1);
        assertFalse(text.startsWith("ID3"));
        assertFalse(text.contains("Hallo"));
    }

    @Test
    void acceptsStereoAndIsStable() throws Exception {
        Result r = AudioSanitizer.sanitize(load("stereo.mp3"), 600);
        assertEquals(2, r.channels());
        assertEquals(48000, r.sampleRate());
        assertEquals(7.0, r.seconds(), 0.2);
        assertArrayEquals(r.data(), AudioSanitizer.sanitize(r.data(), 600).data());
    }

    @Test
    void trailingDataIsRemoved() throws Exception {
        Result clean = AudioSanitizer.sanitize(load("stereo.mp3"), 600);
        Result withJunk = AudioSanitizer.sanitize(load("trailing.mp3"), 600);
        assertArrayEquals(clean.data(), withJunk.data());
    }

    @Test
    void rejectsBadFiles() throws Exception {
        assertEquals("engravedrecords.upload.error.extra_data", reject("junk_middle.mp3"));
        assertEquals("engravedrecords.upload.error.not_audio", reject("random.mp3"));
        assertEquals("engravedrecords.upload.error.not_audio", reject("layer2.mp3"));
        byte[] mono = load("mono.mp3");
        assertEquals("engravedrecords.upload.error.too_long",
                assertThrows(InvalidAudioException.class, () -> AudioSanitizer.sanitize(mono, 3)).translationKey());
    }

    @Test
    void survivesRandomGarbage() throws Exception {
        byte[] base = load("stereo.mp3");
        Random random = new Random(1303);
        for (int i = 0; i < 500; i++) {
            byte[] data = base.clone();
            for (int f = 0, n = 1 + random.nextInt(30); f < n; f++) {
                data[random.nextInt(data.length)] = (byte) random.nextInt(256);
            }
            try {
                AudioSanitizer.sanitize(data, 600);
            } catch (InvalidAudioException expected) {
                // Ablehnen ist ok, nur abstuerzen darf es nicht
            }
        }
    }
}
