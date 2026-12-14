package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.Config;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.TrackChunkPayload;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Schickt Lieder stueckweise an Spieler, die sie angefragt haben.
 *
 * <ul>
 *   <li>Die Datei wird in einem Hintergrund-Thread gelesen (bis 32 MB), nicht auf dem Server-Hauptthread.</li>
 *   <li>Pro Tick gehen hoechstens {@code sendChunksPerTick} Stuecke an einen Spieler und
 *   {@code sendChunksPerTickTotal} an alle zusammen. Die Spieler sind reihum dran.</li>
 * </ul>
 */
public final class TrackSender {
    public static final int CHUNK_SIZE = 30_000;
    private static final int MAX_QUEUED_PER_PLAYER = 8;

    private static final Map<UUID, Deque<Transfer>> QUEUES = new HashMap<>();
    /** Lieder, die gerade fuer einen Spieler von der Festplatte gelesen werden ("uuid/id"). */
    private static final Set<String> LOADING = new HashSet<>();
    /** Wer im naechsten Tick zuerst dran ist (reihum). */
    private static int rotation;
    /** Wird bei jedem Serverstopp erhoeht, damit spaete Leseergebnisse verworfen werden. */
    private static int generation;

    private static final class Transfer {
        final String id;
        final byte[] data;
        final int total;
        int next;

        Transfer(String id, byte[] data) {
            this.id = id;
            this.data = data;
            this.total = Math.max(1, (data.length + CHUNK_SIZE - 1) / CHUNK_SIZE);
        }
    }

    private TrackSender() {
    }

    /** Ein Spieler moechte ein Lied haben. */
    public static void request(ServerPlayer player, String id) {
        if (!TrackInfo.isValidId(id)) {
            return;
        }
        UUID uuid = player.getUUID();
        Deque<Transfer> queue = QUEUES.get(uuid);
        int queued = queue == null ? 0 : queue.size();
        long loading = LOADING.stream().filter(k -> k.startsWith(uuid + "/")).count();
        String key = uuid + "/" + id;
        if (queued + loading >= MAX_QUEUED_PER_PLAYER || LOADING.contains(key)
                || (queue != null && queue.stream().anyMatch(t -> t.id.equals(id)))) {
            return;
        }
        LOADING.add(key);
        MinecraftServer server = player.server;
        int gen = generation;
        CompletableFuture.supplyAsync(() -> TrackStorage.read(id), Util.ioPool())
                .exceptionally(t -> null)
                .thenAccept(data -> server.execute(() -> loaded(server, uuid, id, data, gen)));
    }

    private static void loaded(MinecraftServer server, UUID uuid, String id, byte[] data, int gen) {
        if (gen != generation || !LOADING.remove(uuid + "/" + id)) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player == null) {
            return;
        }
        if (data == null) {
            // Lied gibt es auf diesem Server nicht: Client bekommt total = 0
            PacketDistributor.sendToPlayer(player, new TrackChunkPayload(id, 0, 0, new byte[0]));
            return;
        }
        QUEUES.computeIfAbsent(uuid, u -> new ArrayDeque<>()).add(new Transfer(id, data));
    }

    public static void tick(MinecraftServer server) {
        if (QUEUES.isEmpty()) {
            return;
        }
        int perPlayer = Config.SEND_CHUNKS_PER_TICK.get();
        int total = Config.SEND_CHUNKS_PER_TICK_TOTAL.get();
        List<UUID> players = new ArrayList<>(QUEUES.keySet());
        int start = Math.floorMod(rotation++, players.size());
        Map<UUID, Integer> sent = new HashMap<>();
        // Runde um Runde je ein Stueck pro Spieler, bis das Gesamtbudget oder alle Spielerbudgets aufgebraucht sind
        boolean progress = true;
        while (total > 0 && progress) {
            progress = false;
            for (int i = 0; i < players.size() && total > 0; i++) {
                UUID uuid = players.get((start + i) % players.size());
                Deque<Transfer> queue = QUEUES.get(uuid);
                if (queue == null || queue.isEmpty() || sent.getOrDefault(uuid, 0) >= perPlayer) {
                    continue;
                }
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player == null) {
                    QUEUES.remove(uuid);
                    continue;
                }
                Transfer t = queue.peek();
                int from = t.next * CHUNK_SIZE;
                int to = Math.min(t.data.length, from + CHUNK_SIZE);
                PacketDistributor.sendToPlayer(player,
                        new TrackChunkPayload(t.id, t.next, t.total, Arrays.copyOfRange(t.data, from, to)));
                t.next++;
                if (t.next >= t.total) {
                    queue.poll();
                }
                sent.merge(uuid, 1, Integer::sum);
                total--;
                progress = true;
            }
        }
        QUEUES.values().removeIf(Deque::isEmpty);
    }

    public static void forget(UUID player) {
        QUEUES.remove(player);
        LOADING.removeIf(k -> k.startsWith(player + "/"));
    }

    public static void clear() {
        QUEUES.clear();
        LOADING.clear();
        generation++;
    }
}
