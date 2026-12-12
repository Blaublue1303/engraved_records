package io.github.blaublue1303.engravedrecords.audio;

import io.github.blaublue1303.engravedrecords.thirdparty.jogg.Packet;
import io.github.blaublue1303.engravedrecords.thirdparty.jogg.Page;
import io.github.blaublue1303.engravedrecords.thirdparty.jogg.StreamState;
import io.github.blaublue1303.engravedrecords.thirdparty.jogg.SyncState;
import io.github.blaublue1303.engravedrecords.thirdparty.jorbis.Block;
import io.github.blaublue1303.engravedrecords.thirdparty.jorbis.Comment;
import io.github.blaublue1303.engravedrecords.thirdparty.jorbis.DspState;
import io.github.blaublue1303.engravedrecords.thirdparty.jorbis.Info;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Prueft hochgeladene Musik streng und baut daraus eine "saubere" Datei.
 *
 * <p>Ablauf:
 * <ol>
 *   <li>Die Datei muss ein Ogg-Container mit genau einem Vorbis-Stream sein. Jede Ogg-Seite wird
 *   per Pruefsumme kontrolliert, Muell zwischen oder nach den Seiten fuehrt zur Ablehnung.</li>
 *   <li>Jedes einzelne Audio-Paket wird komplett dekodiert. Kann irgendein Paket nicht dekodiert
 *   werden, wird die Datei abgelehnt. Dabei werden Laenge, Kanaele und Abtastrate geprueft.</li>
 *   <li>Aus den gepruefen Paketen wird eine komplett neue Ogg-Datei geschrieben: ohne Metadaten
 *   (Titel, Bilder usw.), ohne fremde Streams, ohne angehaengte Daten.</li>
 * </ol>
 * Nur diese neu gebaute Datei wird gespeichert und an Spieler verteilt.
 *
 * <p>Diese Klasse haengt nicht von Minecraft ab und wird per JUnit getestet.
 */
public final class OggVorbisSanitizer {

    /** Ergebnis einer erfolgreichen Pruefung. */
    public record Result(byte[] data, int channels, int sampleRate, long samples) {
        public double seconds() {
            return samples / (double) sampleRate;
        }

        /** Laenge in Minecraft-Ticks (20 pro Sekunde), aufgerundet. */
        public int durationTicks() {
            return (int) Math.ceil(seconds() * 20.0);
        }
    }

    /** Die Datei ist kein gueltiges/erlaubtes Ogg Vorbis. Die Nachricht ist ein Uebersetzungsschluessel. */
    public static final class InvalidAudioException extends Exception {
        private final String translationKey;
        private final Object[] args;

        public InvalidAudioException(String translationKey, Object... args) {
            super(translationKey + " " + Arrays.toString(args));
            this.translationKey = translationKey;
            this.args = args;
        }

        public String translationKey() {
            return translationKey;
        }

        public Object[] args() {
            return args;
        }
    }

    public static final int MIN_RATE = 8000;
    public static final int MAX_RATE = 48000;
    private static final long TIME_BUDGET_NANOS = 30_000_000_000L; // 30 Sekunden Rechenzeit

    private OggVorbisSanitizer() {
    }

    /**
     * @param input      die hochgeladenen Bytes
     * @param maxSeconds maximale Laenge des Liedes in Sekunden
     */
    public static Result sanitize(byte[] input, int maxSeconds) throws InvalidAudioException {
        try {
            return sanitizeUnchecked(input, maxSeconds);
        } catch (InvalidAudioException e) {
            throw e;
        } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) {
            // JOrbis wirft bei kaputten Daten teils ArrayIndexOutOfBounds o. Ae.
            throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
        }
    }

    private static Result sanitizeUnchecked(byte[] input, int maxSeconds) throws InvalidAudioException {
        long start = System.nanoTime();
        if (input.length < 58 || input[0] != 'O' || input[1] != 'g' || input[2] != 'g' || input[3] != 'S') {
            throw new InvalidAudioException("engravedrecords.upload.error.not_audio");
        }

        // ---------------------------------------------------------------- 1. Seiten lesen
        SyncState sync = new SyncState();
        sync.init();
        int index = sync.buffer(input.length);
        System.arraycopy(input, 0, sync.data, index, input.length);
        sync.wrote(input.length);

        StreamState in = new StreamState();
        Page page = new Page();
        Packet packet = new Packet();
        Info info = new Info();
        Comment comment = new Comment();
        info.init();
        comment.init();

        List<byte[]> audioPackets = new ArrayList<>();
        byte[] identHeader = null;
        byte[] setupHeader = null;
        int headerCount = 0;
        long consumed = 0;
        int serial = 0;
        int expectedPageNo = 0;
        long lastGranule = -1;
        boolean sawEos = false;

        DspState dsp = null;
        Block block = null;
        long totalSamples = 0;
        List<Long> granules = new ArrayList<>();
        long maxSamples = -1;
        float[][][] pcm = new float[1][][];
        int[] pcmIndex = null;

        while (true) {
            int r = sync.pageout(page);
            if (r == 0) {
                break;
            }
            if (r < 0) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }
            if (sawEos) {
                // Daten nach dem Ende des Streams (z. B. angehaengte Dateien)
                throw new InvalidAudioException("engravedrecords.upload.error.extra_data");
            }
            consumed += page.header_len + page.body_len;

            int version = page.header_base[page.header + 4] & 0xff;
            int pageNo = readInt32(page.header_base, page.header + 18);
            if (version != 0) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }
            if (expectedPageNo == 0) {
                if (page.bos() == 0) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                serial = page.serialno();
                in.init(serial);
            } else if (page.serialno() != serial || page.bos() != 0) {
                // Mehrere Streams in einer Datei (z. B. Video, Bilder) sind nicht erlaubt
                throw new InvalidAudioException("engravedrecords.upload.error.multiple_streams");
            }
            if (pageNo != expectedPageNo) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }
            expectedPageNo++;
            if (page.granulepos() != -1) {
                lastGranule = page.granulepos();
            }
            if (page.eos() != 0) {
                sawEos = true;
            }
            if (in.pagein(page) != 0) {
                throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
            }

            // ------------------------------------------------------------ 2. Pakete pruefen
            while (true) {
                int pr = in.packetout(packet);
                if (pr == 0) {
                    break;
                }
                if (pr < 0) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                byte[] bytes = Arrays.copyOfRange(packet.packet_base, packet.packet, packet.packet + packet.bytes);

                if (headerCount < 3) {
                    if (info.synthesis_headerin(comment, packet) != 0) {
                        throw new InvalidAudioException("engravedrecords.upload.error.not_vorbis");
                    }
                    if (headerCount == 0) {
                        if (info.channels < 1 || info.channels > 2) {
                            throw new InvalidAudioException("engravedrecords.upload.error.channels", info.channels);
                        }
                        if (info.rate < MIN_RATE || info.rate > MAX_RATE) {
                            throw new InvalidAudioException("engravedrecords.upload.error.rate", info.rate);
                        }
                        identHeader = bytes;
                        maxSamples = (long) maxSeconds * info.rate;
                    } else if (headerCount == 2) {
                        setupHeader = bytes;
                        dsp = new DspState();
                        if (dsp.synthesis_init(info) != 0) {
                            throw new InvalidAudioException("engravedrecords.upload.error.not_vorbis");
                        }
                        block = new Block(dsp);
                        pcmIndex = new int[info.channels];
                    }
                    headerCount++;
                    continue;
                }

                // Audio-Paket komplett dekodieren
                if (block.synthesis(packet) != 0) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                if (dsp.synthesis_blockin(block) != 0) {
                    throw new InvalidAudioException("engravedrecords.upload.error.corrupt");
                }
                int samples;
                while ((samples = dsp.synthesis_pcmout(pcm, pcmIndex)) > 0) {
                    totalSamples += samples;
                    dsp.synthesis_read(samples);
                }
                if (totalSamples > maxSamples) {
                    throw new InvalidAudioException("engravedrecords.upload.error.too_long", maxSeconds);
                }
                audioPackets.add(bytes);
                granules.add(totalSamples);

                if (System.nanoTime() - start > TIME_BUDGET_NANOS) {
                    throw new InvalidAudioException("engravedrecords.upload.error.timeout");
                }
            }
        }

        if (consumed != input.length) {
            // Unvollstaendige Seite am Ende oder fremde Daten
            throw new InvalidAudioException("engravedrecords.upload.error.extra_data");
        }
        if (headerCount < 3 || audioPackets.isEmpty() || totalSamples <= 0) {
            throw new InvalidAudioException("engravedrecords.upload.error.not_vorbis");
        }

        // Am Ende darf der Encoder ein paar Samples abschneiden (granulepos der letzten Seite).
        long finalGranule = totalSamples;
        if (lastGranule > 0 && lastGranule < totalSamples && totalSamples - lastGranule < 8192) {
            finalGranule = lastGranule;
        }

        // ---------------------------------------------------------------- 3. Neu schreiben
        byte[] cleaned = write(identHeader, setupHeader, audioPackets, granules, finalGranule, serial);
        return new Result(cleaned, info.channels, info.rate, finalGranule);
    }

    private static byte[] write(byte[] ident, byte[] setup, List<byte[]> audio, List<Long> granules,
                                long finalGranule, int originalSerial) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(estimateSize(ident, setup, audio));
        StreamState os = new StreamState();
        // Feste, vom Inhalt abhaengige Seriennummer: gleiche Musik -> gleiche Datei -> gleiche ID
        os.init(Arrays.hashCode(ident) ^ Arrays.hashCode(setup) ^ audio.size());
        Page page = new Page();
        long packetNo = 0;

        os.packetin(packet(ident, true, false, 0, packetNo++));
        while (os.flush(page) != 0) {
            writePage(out, page);
        }

        Packet commentPacket = new Packet();
        Comment emptyComment = new Comment();
        emptyComment.init();
        emptyComment.header_out(commentPacket);
        commentPacket.packetno = packetNo++;
        os.packetin(commentPacket);
        os.packetin(packet(setup, false, false, 0, packetNo++));
        while (os.flush(page) != 0) {
            writePage(out, page);
        }

        for (int i = 0; i < audio.size(); i++) {
            boolean last = i == audio.size() - 1;
            long granule = last ? finalGranule : Math.min(granules.get(i), finalGranule);
            os.packetin(packet(audio.get(i), false, last, granule, packetNo++));
            while (os.pageout(page) != 0) {
                writePage(out, page);
            }
        }
        while (os.flush(page) != 0) {
            writePage(out, page);
        }
        return out.toByteArray();
    }

    private static Packet packet(byte[] data, boolean bos, boolean eos, long granule, long packetNo) {
        Packet p = new Packet();
        p.packet_base = data;
        p.packet = 0;
        p.bytes = data.length;
        p.b_o_s = bos ? 1 : 0;
        p.e_o_s = eos ? 1 : 0;
        p.granulepos = granule;
        p.packetno = packetNo;
        return p;
    }

    private static void writePage(ByteArrayOutputStream out, Page page) {
        out.write(page.header_base, page.header, page.header_len);
        out.write(page.body_base, page.body, page.body_len);
    }

    private static int estimateSize(byte[] ident, byte[] setup, List<byte[]> audio) {
        long size = ident.length + setup.length + 64;
        for (byte[] a : audio) {
            size += a.length + 2;
        }
        return (int) Math.min(Integer.MAX_VALUE - 8, size + size / 50 + 1024);
    }

    private static int readInt32(byte[] b, int off) {
        return (b[off] & 0xff) | (b[off + 1] & 0xff) << 8 | (b[off + 2] & 0xff) << 16 | (b[off + 3] & 0xff) << 24;
    }
}
