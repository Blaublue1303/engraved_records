package io.github.blaublue1303.engravedrecords;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-Einstellungen (Datei: world/serverconfig/engravedrecords-server.toml). Kommentare englisch und deutsch. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_UPLOAD_KB = BUILDER
            .comment("Maximum size of an uploaded music file in kilobytes.", "DE: Maximale Groesse einer hochgeladenen Musikdatei in Kilobyte.")
            .defineInRange("maxUploadKilobytes", 32768, 64, 131072);

    public static final ModConfigSpec.IntValue MAX_SECONDS = BUILDER
            .comment("Maximum length of a song in seconds.", "DE: Maximale Laenge eines Liedes in Sekunden.")
            .defineInRange("maxTrackSeconds", 600, 5, 3600);

    public static final ModConfigSpec.IntValue MAX_STORAGE_MB = BUILDER
            .comment("How much disk space all songs together may use in the world folder (megabytes).", "DE: Wie viel Speicher alle Lieder zusammen im Weltordner belegen duerfen (Megabyte).")
            .defineInRange("maxStorageMegabytes", 1024, 16, 1_048_576);

    public static final ModConfigSpec.IntValue UPLOAD_COOLDOWN_SECONDS = BUILDER
            .comment("Cooldown per player between two uploads in seconds.", "DE: Wartezeit pro Spieler zwischen zwei Uploads in Sekunden.")
            .defineInRange("uploadCooldownSeconds", 10, 0, 3600);

    public static final ModConfigSpec.BooleanValue UPLOAD_REQUIRES_OP = BUILDER
            .comment("If true, only operators (level 2) may upload songs.", "DE: Wenn true, duerfen nur Operatoren (Level 2) Lieder hochladen.")
            .define("uploadRequiresOp", false);

    public static final ModConfigSpec.IntValue SEND_CHUNKS_PER_TICK = BUILDER
            .comment("How many 30 KB pieces are sent per tick and player when songs are distributed (2 = about 1.2 MB/s).",
                    "DE: Wie viele 30-KB-Stuecke pro Tick und Spieler beim Verteilen der Lieder gesendet werden (2 = ca. 1,2 MB/s).")
            .defineInRange("sendChunksPerTick", 2, 1, 64);

    public static final ModConfigSpec.IntValue SEND_CHUNKS_PER_TICK_TOTAL = BUILDER
            .comment("How many 30 KB pieces are sent per tick to all players together (8 = about 4.8 MB/s). Players take turns.",
                    "DE: Wie viele 30-KB-Stuecke pro Tick an alle Spieler zusammen gesendet werden (8 = ca. 4,8 MB/s). Die Spieler sind abwechselnd dran.")
            .defineInRange("sendChunksPerTickTotal", 8, 1, 512);

    public static final ModConfigSpec.IntValue MAX_STORAGE_MB_PER_PLAYER = BUILDER
            .comment("How much disk space the songs of one player may use (megabytes, 0 = no limit per player).",
                    "DE: Wie viel Speicher die Lieder eines Spielers belegen duerfen (Megabyte, 0 = kein Limit pro Spieler).")
            .defineInRange("maxStorageMegabytesPerPlayer", 0, 0, 1_048_576);

    public static final ModConfigSpec.IntValue MAX_CONCURRENT_UPLOADS = BUILDER
            .comment("How many players may upload at the same time. Each upload reserves its full size in memory.",
                    "DE: Wie viele Spieler gleichzeitig hochladen duerfen. Jeder Upload reserviert seine volle Groesse im Arbeitsspeicher.")
            .defineInRange("maxConcurrentUploads", 2, 1, 64);

    public static final ModConfigSpec.IntValue MAX_RECORDING_SECONDS = BUILDER
            .comment("Maximum length of a microphone recording (Simple Voice Chat) in seconds.", "DE: Maximale Laenge einer Mikrofon-Aufnahme (Simple Voice Chat) in Sekunden.")
            .defineInRange("maxRecordingSeconds", 300, 5, 600);

    public static final ModConfigSpec.ConfigValue<String> RECORDING_TITLE = BUILDER
            .comment("Title of microphone recordings. %s is replaced by the player name. Empty = in the language of the recording player",
                    "(\"Recording by %s\", German: \"Aufnahme von %s\").",
                    "DE: Titel von Mikrofon-Aufnahmen. %s wird durch den Spielernamen ersetzt. Leer = in der Sprache des aufnehmenden Spielers.")
            .define("recordingTitle", "");

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}
