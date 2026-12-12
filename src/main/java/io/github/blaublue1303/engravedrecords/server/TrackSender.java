package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.Config;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.TrackChunkPayload;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Schickt Lieder stueckweise an Spieler, die sie angefragt haben (ein paar Stuecke pro Tick). */
public final class TrackSender {
    public static final int CHUNK_SIZE = 30_000;
    private static final int MAX_QUEUED_PER_PLAYER = 8;

    private static final Map<UUID, Deque<Transfer>> QUEUES = new HashMap<>();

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
        Deque<Transfer> queue = QUEUES.computeIfAbsent(player.getUUID(), u -> new ArrayDeque<>());
        if (queue.size() >= MAX_QUEUED_PER_PLAYER || queue.stream().anyMatch(t -> t.id.equals(id))) {
            return;
        }
        byte[] data = TrackStorage.read(id);
        if (data == null) {
            // Lied gibt es auf diesem Server nicht: Client bekommt total = 0
            PacketDistributor.sendToPlayer(player, new TrackChunkPayload(id, 0, 0, new byte[0]));
            return;
        }
        queue.add(new Transfer(id, data));
    }

    public static void tick(MinecraftServer server) {
        if (QUEUES.isEmpty()) {
            return;
        }
        int perTick = Config.SEND_CHUNKS_PER_TICK.get();
        Iterator<Map.Entry<UUID, Deque<Transfer>>> it = QUEUES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Deque<Transfer>> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Deque<Transfer> queue = entry.getValue();
            if (player == null) {
                it.remove();
                continue;
            }
            int budget = perTick;
            while (budget > 0 && !queue.isEmpty()) {
                Transfer t = queue.peek();
                int from = t.next * CHUNK_SIZE;
                int to = Math.min(t.data.length, from + CHUNK_SIZE);
                PacketDistributor.sendToPlayer(player,
                        new TrackChunkPayload(t.id, t.next, t.total, Arrays.copyOfRange(t.data, from, to)));
                t.next++;
                budget--;
                if (t.next >= t.total) {
                    queue.poll();
                }
            }
            if (queue.isEmpty()) {
                it.remove();
            }
        }
    }

    public static void forget(UUID player) {
        QUEUES.remove(player);
    }

    public static void clear() {
        QUEUES.clear();
    }
}
