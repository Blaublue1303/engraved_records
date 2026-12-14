package io.github.blaublue1303.engravedrecords;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-Einstellungen (Datei: config/engravedrecords-client.toml). Kommentare englisch und deutsch. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_CACHE_MB = BUILDER
            .comment("How much disk space downloaded songs may use in .minecraft/engravedrecords_cache (megabytes, 0 = no limit).",
                    "The songs not played for the longest time are deleted first; they are downloaded again when needed.",
                    "DE: Wie viel Speicher heruntergeladene Lieder in .minecraft/engravedrecords_cache belegen duerfen (Megabyte, 0 = kein Limit).",
                    "Die am laengsten nicht gespielten Lieder werden zuerst geloescht und bei Bedarf neu geladen.")
            .defineInRange("maxCacheMegabytes", 512, 0, 1_048_576);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }

    public static long maxCacheBytes() {
        return (SPEC.isLoaded() ? MAX_CACHE_MB.get() : MAX_CACHE_MB.getDefault()) * 1024L * 1024L;
    }
}
