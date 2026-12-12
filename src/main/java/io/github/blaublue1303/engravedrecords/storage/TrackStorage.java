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
import java.util.HexFormat;
import java.util.stream.Stream;

/**
 * Speichert gepruefte Lieder im Weltordner unter {@code engravedrecords/<sha256>.ogg}.
 * Der Dateiname ist der SHA-256 des Inhalts, gleiche Lieder werden also nur einmal gespeichert.
 */
public final class TrackStorage {
    @Nullable
    private static Path dir;
    private static long usedBytes;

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
    }

    public static void shutdown() {
        dir = null;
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
