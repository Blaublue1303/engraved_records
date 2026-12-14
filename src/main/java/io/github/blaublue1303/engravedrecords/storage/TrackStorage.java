package io.github.blaublue1303.engravedrecords.storage;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Speichert gepruefte Lieder im Weltordner unter {@code engravedrecords/<sha256>.ogg}.
 * Der Dateiname ist der SHA-256 des Inhalts, gleiche Lieder werden also nur einmal gespeichert.
 */
public final class TrackStorage {
    @Nullable
    private static Path dir;
    private static long usedBytes;
    /** Wer welches Lied hochgeladen hat (Datei {@code index.tsv}), fuer Admin-Befehl und Limit pro Spieler. */
    private static final Map<String, Entry> INDEX = new LinkedHashMap<>();
    private static final String INDEX_FILE = "index.tsv";

    /** Ein gespeichertes Lied. {@code uploader} ist null bei Liedern aus Versionen ohne Index. */
    public record Entry(String id, long size, @Nullable UUID uploader, String uploaderName, String title, long createdMillis) {
    }

    private TrackStorage() {
    }

    public static void init(MinecraftServer server) {
        dir = server.getWorldPath(LevelResource.ROOT).resolve(EngravedRecords.MOD_ID).normalize();
        usedBytes = 0;
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                usedBytes = files.filter(p -> p.getFileName().toString().endsWith(".ogg"))
                        .mapToLong(p -> {
                            try {
                                return Files.size(p);
                            } catch (IOException e) {
                                return 0;
                            }
                        }).sum();
            }
        } catch (IOException e) {
            EngravedRecords.LOGGER.error("Konnte Ordner fuer Lieder nicht anlegen: {}", dir, e);
        }
        loadIndex();
    }

    public static void shutdown() {
        dir = null;
        INDEX.clear();
    }

    private static void loadIndex() {
        INDEX.clear();
        if (dir == null) {
            return;
        }
        Path file = dir.resolve(INDEX_FILE);
        if (Files.isRegularFile(file)) {
            try {
                for (String line : Files.readAllLines(file)) {
                    String[] f = line.split("\t", 6);
                    if (f.length < 6 || !TrackInfo.isValidId(f[0])) {
                        continue;
                    }
                    try {
                        INDEX.put(f[0], new Entry(f[0], Long.parseLong(f[1]), f[2].isEmpty() ? null : UUID.fromString(f[2]),
                                f[3], f[4], Long.parseLong(f[5])));
                    } catch (IllegalArgumentException ignored) {
                        // kaputte Zeile ueberspringen
                    }
                }
            } catch (IOException e) {
                EngravedRecords.LOGGER.warn("Konnte {} nicht lesen", file, e);
            }
        }
        // Lieder ohne Eintrag (aeltere Versionen) aufnehmen, verschwundene entfernen
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(p -> p.getFileName().toString().endsWith(".ogg")).forEach(p -> {
                String id = p.getFileName().toString().replace(".ogg", "");
                if (TrackInfo.isValidId(id) && !INDEX.containsKey(id)) {
                    long size;
                    try {
                        size = Files.size(p);
                    } catch (IOException e) {
                        size = 0;
                    }
                    INDEX.put(id, new Entry(id, size, null, "?", "?", 0));
                }
            });
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Liederordner nicht lesen", e);
        }
        INDEX.keySet().removeIf(id -> !exists(id));
    }

    private static void saveIndex() {
        if (dir == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Entry e : INDEX.values()) {
            lines.add(String.join("\t", e.id(), Long.toString(e.size()), e.uploader() == null ? "" : e.uploader().toString(),
                    clean(e.uploaderName()), clean(e.title()), Long.toString(e.createdMillis())));
        }
        try {
            Path tmp = dir.resolve(INDEX_FILE + ".tmp");
            Files.write(tmp, lines);
            Files.move(tmp, dir.resolve(INDEX_FILE), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte den Liederindex nicht speichern", e);
        }
    }

    private static String clean(String s) {
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    /** Alle gespeicherten Lieder, neueste zuletzt. */
    public static List<Entry> entries() {
        return List.copyOf(INDEX.values());
    }

    /** Bytes, die dieser Spieler schon belegt. */
    public static long usedBytesBy(UUID uploader) {
        return INDEX.values().stream().filter(e -> uploader.equals(e.uploader())).mapToLong(Entry::size).sum();
    }

    /** Loescht ein Lied. Platten mit diesem Lied bleiben stumm. */
    public static boolean delete(String id) {
        Path p = path(id);
        if (p == null) {
            return false;
        }
        try {
            long size = Files.isRegularFile(p) ? Files.size(p) : 0;
            boolean deleted = Files.deleteIfExists(p);
            if (deleted) {
                usedBytes = Math.max(0, usedBytes - size);
            }
            boolean known = INDEX.remove(id) != null;
            saveIndex();
            return deleted || known;
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Lied {} nicht loeschen", id, e);
            return false;
        }
    }

    public static long usedBytes() {
        return usedBytes;
    }

    public static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Nullable
    private static Path path(String id) {
        if (dir == null || !TrackInfo.isValidId(id)) {
            return null;
        }
        return dir.resolve(id + ".ogg");
    }

    public static boolean exists(String id) {
        Path p = path(id);
        return p != null && Files.isRegularFile(p);
    }

    /** Liest ein Lied. {@code null}, wenn es nicht existiert. */
    @Nullable
    public static byte[] read(String id) {
        Path p = path(id);
        if (p == null || !Files.isRegularFile(p)) {
            return null;
        }
        try {
            return Files.readAllBytes(p);
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Lied {} nicht lesen", id, e);
            return null;
        }
    }

    /** Wuerde das Speichern von {@code size} neuen Bytes das Limit sprengen? */
    public static boolean wouldExceed(long size, long limitBytes) {
        return usedBytes + size > limitBytes;
    }

    /** Speichert die (bereits gepruefte) Datei, merkt sich, wer sie hochgeladen hat, und gibt ihre ID zurueck. */
    public static String store(byte[] data, @Nullable UUID uploader, String uploaderName, String title) throws IOException {
        String id = store(data);
        if (!INDEX.containsKey(id)) {
            INDEX.put(id, new Entry(id, data.length, uploader, uploaderName, title, System.currentTimeMillis()));
            saveIndex();
        }
        return id;
    }

    /** Speichert die (bereits gepruefte) Datei und gibt ihre ID zurueck. */
    public static String store(byte[] data) throws IOException {
        String id = sha256(data);
        Path p = path(id);
        if (p == null) {
            throw new IOException("Speicher nicht bereit");
        }
        if (!Files.exists(p)) {
            Path tmp = dir.resolve(id + ".tmp");
            Files.write(tmp, data);
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            usedBytes += data.length;
        }
        return id;
    }
}
