package io.github.blaublue1303.engravedrecords.audio;

import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.InvalidAudioException;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer.Result;

/** Erkennt das Format (MP3, OGG oder WAV) und prueft die Datei mit dem passenden Pruefer. */
public final class AudioSanitizer {
    private AudioSanitizer() {
    }

    public static boolean isOgg(byte[] d) {
        return d.length >= 4 && d[0] == 'O' && d[1] == 'g' && d[2] == 'g' && d[3] == 'S';
    }

    /** Grobe Vorpruefung auf dem Client: koennte das MP3 oder OGG sein? */
    public static boolean looksSupported(byte[] d) {
        return isOgg(d) || WavSanitizer.looksLikeWav(d) || Mp3Sanitizer.looksLikeMp3(d);
    }

    public static Result sanitize(byte[] input, int maxSeconds) throws InvalidAudioException {
        if (isOgg(input)) {
            return OggVorbisSanitizer.sanitize(input, maxSeconds);
        }
        if (WavSanitizer.looksLikeWav(input)) {
            return WavSanitizer.sanitize(input, maxSeconds);
        }
        if (Mp3Sanitizer.looksLikeMp3(input)) {
            return Mp3Sanitizer.sanitize(input, maxSeconds);
        }
        throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
    }
}
