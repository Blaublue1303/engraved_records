package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.ClientConfig;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.RequestTrackPayload;
import io.github.blaublue1303.engravedrecords.network.TrackChunkPayload;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Lieder auf dem Client: Download vom Server und Cache auf der Festplatte
 * ({@code .minecraft/engravedrecords_cache/<id>.ogg}). Weil die ID der SHA-256 des Inhalts ist,
 * wird jede heruntergeladene Datei gegen ihre ID geprueft.
 */
public final class ClientTracks {
    private static final int MAX_TOTAL_CHUNKS = 2200; // ca. 64 MB

    private static final Map<String, Download> DOWNLOADS = new HashMap<>();
    /** Lieder, die der Server nicht hat. Nicht erneut anfragen bis zum naechsten Einloggen. */
    private static final Set<String> MISSING = new HashSet<>();
    /** Lieder, deren Datei in dieser Sitzung schon als "zuletzt benutzt" markiert wurde. */
    private static final Set<String> TOUCHED = new HashSet<>();

    private static final class Download {
        byte[][] chunks;
        int received;
        final long startedAt = System.currentTimeMillis();
    }

    private ClientTracks() {
    }

    public static Path cacheDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("engravedrecords_cache");
    }

    @Nullable
    public static Path cachedFile(String id) {
        if (!TrackInfo.isValidId(id)) {
            return null;
        }
        Path p = cacheDir().resolve(id + ".ogg");
        if (!Files.isRegularFile(p)) {
            return null;
        }
        if (TOUCHED.add(id)) {
            // Zeitstempel = zuletzt benutzt; danach raeumt trimCache() auf
            try {
                Files.setLastModifiedTime(p, FileTime.fromMillis(System.currentTimeMillis()));
            } catch (IOException ignored) {
                // nicht schlimm
            }
        }
        return p;
    }

    public static boolean isAvailable(String id) {
        return cachedFile(id) != null;
    }

    public static boolean isMissing(String id) {
        return MISSING.contains(id);
    }

    /** Fragt das Lied beim Server an, falls es noch nicht da ist und nicht schon geladen wird. */
    public static void request(String id) {
        if (!TrackInfo.isValidId(id) || isAvailable(id) || MISSING.contains(id)) {
            return;
        }
        Download d = DOWNLOADS.get(id);
        if (d != null && System.currentTimeMillis() - d.startedAt < 120_000) {
            return;
        }
        DOWNLOADS.put(id, new Download());
        PacketDistributor.sendToServer(new RequestTrackPayload(id));
    }

    public static void onChunk(TrackChunkPayload msg) {
        String id = msg.trackId();
        Download d = DOWNLOADS.get(id);
        if (d == null) {
            return;
        }
        if (msg.total() <= 0) {
            DOWNLOADS.remove(id);
            MISSING.add(id);
            return;
        }
        if (msg.total() > MAX_TOTAL_CHUNKS || msg.index() < 0 || msg.index() >= msg.total()) {
            DOWNLOADS.remove(id);
            return;
        }
        if (d.chunks == null) {
            d.chunks = new byte[msg.total()][];
        } else if (d.chunks.length != msg.total()) {
            DOWNLOADS.remove(id);
            return;
        }
        if (d.chunks[msg.index()] == null) {
            d.chunks[msg.index()] = msg.data();
            d.received++;
        }
        if (d.received == d.chunks.length) {
            DOWNLOADS.remove(id);
            finish(id, d);
        }
    }

    private static void finish(String id, Download d) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] c : d.chunks) {
            out.writeBytes(c);
        }
        byte[] data = out.toByteArray();
        if (!TrackStorage.sha256(data).equals(id)) {
            EngravedRecords.LOGGER.warn("Lied {} vom Server hat eine falsche Pruefsumme, wird verworfen", id);
            return;
        }
        try {
            Files.createDirectories(cacheDir());
            Path tmp = cacheDir().resolve(id + ".tmp");
            Files.write(tmp, data);
            Files.move(tmp, cacheDir().resolve(id + ".ogg"), StandardCopyOption.REPLACE_EXISTING);
            TOUCHED.add(id);
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Lied {} nicht im Cache speichern", id, e);
        }
        long limit = ClientConfig.maxCacheBytes();
        Path dir = cacheDir();
        Util.ioPool().execute(() -> trimCache(dir, limit, id));
    }

    /**
     * Loescht die am laengsten nicht benutzten Lieder, bis der Cache unter {@code limit} Bytes liegt
     * ({@code 0} = kein Limit). Das Lied {@code keep} bleibt immer.
     */
    static void trimCache(Path dir, long limit, String keep) {
        if (limit <= 0 || !Files.isDirectory(dir)) {
            return;
        }
        record Cached(Path path, long size, long used) {
        }
        List<Cached> files = new ArrayList<>();
        try (Stream<Path> list = Files.list(dir)) {
            list.filter(p -> p.getFileName().toString().endsWith(".ogg")).forEach(p -> {
                try {
                    files.add(new Cached(p, Files.size(p), Files.getLastModifiedTime(p).toMillis()));
                } catch (IOException ignored) {
                    // Datei ist gerade weg
                }
            });
        } catch (IOException e) {
            return;
        }
        long total = files.stream().mapToLong(Cached::size).sum();
        files.sort(Comparator.comparingLong(Cached::used));
        for (Cached c : files) {
            if (total <= limit) {
                break;
            }
            if (c.path().getFileName().toString().equals(keep + ".ogg")) {
                continue;
            }
            try {
                Files.deleteIfExists(c.path());
                total -= c.size();
            } catch (IOException ignored) {
                // wird vielleicht gerade abgespielt, beim naechsten Mal
            }
        }
    }

    public static void reset() {
        DOWNLOADS.clear();
        MISSING.clear();
        TOUCHED.clear();
    }
}
