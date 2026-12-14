package io.github.blaublue1303.engravedrecords;

import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Prueft die Upload-Pruefung mit echten und kaputten Dateien (Testdateien mit ffmpeg erzeugt). */
class OggVorbisSanitizerTest {
    private static byte[] load(String name) throws IOException {
        try (InputStream in = OggVorbisSanitizerTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(in, name);
            return in.readAllBytes();
        }
    }

    private static String reject(String name, int maxSeconds) throws IOException {
        byte[] data = load(name);
        InvalidAudioException e = assertThrows(InvalidAudioException.class, () -> OggVorbisSanitizer.sanitize(data, maxSeconds));
        return e.translationKey();
    }

    @Test
    void acceptsMonoAndRemovesMetadata() throws Exception {
        byte[] in = load("mono.ogg");
        OggVorbisSanitizer.Result r = OggVorbisSanitizer.sanitize(in, 600);
        assertEquals(1, r.channels());
        assertEquals(44100, r.sampleRate());
        assertEquals(5.0, r.seconds(), 0.01);
        assertEquals(100, r.durationTicks());
        // Titel-Metadaten "Hallo" duerfen nicht mehr drin sein
        assertFalse(new String(r.data(), java.nio.charset.StandardCharsets.ISO_8859_1).contains("Hallo"));
    }

    @Test
    void acceptsStereoAndIsStable() throws Exception {
        OggVorbisSanitizer.Result r = OggVorbisSanitizer.sanitize(load("stereo.ogg"), 600);
        assertEquals(2, r.channels());
        assertEquals(7.0, r.seconds(), 0.01);
        // Saubere Datei nochmal pruefen: muss genau gleich herauskommen
        OggVorbisSanitizer.Result again = OggVorbisSanitizer.sanitize(r.data(), 600);
        assertArrayEquals(r.data(), again.data());
        assertEquals(r.samples(), again.samples());
    }

    @Test
    void rejectsBadFiles() throws Exception {
        assertEquals("engravedrecords.upload.error.not_audio", reject("fake.mp3", 600));
        assertEquals("engravedrecords.upload.error.extra_data", reject("trailing.ogg", 600));
        assertEquals("engravedrecords.upload.error.extra_data", reject("truncated.ogg", 600));
        assertEquals("engravedrecords.upload.error.multiple_streams", reject("multi.ogg", 600));
        assertEquals("engravedrecords.upload.error.corrupt", reject("flipped.ogg", 600));
        assertEquals("engravedrecords.upload.error.too_long", reject("mono.ogg", 3));
    }

    @Test
    void survivesRandomGarbage() throws Exception {
        byte[] base = load("stereo.ogg");
        Random random = new Random(1303);
        for (int i = 0; i < 300; i++) {
            byte[] data = base.clone();
            int flips = 1 + random.nextInt(20);
            for (int f = 0; f < flips; f++) {
                data[58 + random.nextInt(data.length - 58)] = (byte) random.nextInt(256);
            }
            try {
                OggVorbisSanitizer.sanitize(data, 600);
            } catch (InvalidAudioException expected) {
                // Ablehnen ist ok, nur abstuerzen darf es nicht
            }
        }
    }
}
