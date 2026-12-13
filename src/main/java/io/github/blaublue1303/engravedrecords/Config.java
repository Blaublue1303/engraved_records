package io.github.blaublue1303.engravedrecords;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-Einstellungen (Datei: world/serverconfig/engravedrecords-server.toml). */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_UPLOAD_KB = BUILDER
            .comment("Maximale Groesse einer hochgeladenen Musikdatei in Kilobyte.")
            .defineInRange("maxUploadKilobytes", 32768, 64, 131072);

    public static final ModConfigSpec.IntValue MAX_SECONDS = BUILDER
            .comment("Maximale Laenge eines Liedes in Sekunden.")
            .defineInRange("maxTrackSeconds", 600, 5, 3600);

    public static final ModConfigSpec.IntValue MAX_STORAGE_MB = BUILDER
            .comment("Wie viel Speicher alle Lieder zusammen im Weltordner belegen duerfen (Megabyte).")
            .defineInRange("maxStorageMegabytes", 1024, 16, 1_048_576);

    public static final ModConfigSpec.IntValue UPLOAD_COOLDOWN_SECONDS = BUILDER
            .comment("Wartezeit pro Spieler zwischen zwei Uploads in Sekunden.")
            .defineInRange("uploadCooldownSeconds", 10, 0, 3600);

    public static final ModConfigSpec.BooleanValue UPLOAD_REQUIRES_OP = BUILDER
            .comment("Wenn true, duerfen nur Operatoren (Level 2) Lieder hochladen.")
            .define("uploadRequiresOp", false);

    public static final ModConfigSpec.IntValue SEND_CHUNKS_PER_TICK = BUILDER
            .comment("Wie viele 30-KB-Stuecke pro Tick und Spieler beim Verteilen der Lieder gesendet werden.")
            .defineInRange("sendChunksPerTick", 8, 1, 64);

    public static final ModConfigSpec.IntValue MAX_RECORDING_SECONDS = BUILDER
            .comment("Maximale Laenge einer Mikrofon-Aufnahme (Simple Voice Chat) in Sekunden.")
            .defineInRange("maxRecordingSeconds", 300, 5, 600);

    public static final ModConfigSpec.ConfigValue<String> RECORDING_TITLE = BUILDER
            .comment("Titel von Mikrofon-Aufnahmen. %s wird durch den Spielernamen ersetzt.")
            .define("recordingTitle", "Aufnahme von %s");

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}
