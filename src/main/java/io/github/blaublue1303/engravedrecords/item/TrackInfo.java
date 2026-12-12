package io.github.blaublue1303.engravedrecords.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Was auf einer gravierten Platte gespeichert ist.
 *
 * @param id            SHA-256 (hex, 64 Zeichen) der gepruefen OGG-Datei, gleichzeitig ihr Dateiname
 * @param title         Titel, den der Spieler eingegeben hat
 * @param author        Name des Spielers, der das Lied hochgeladen hat
 * @param durationTicks Laenge in Ticks (20 pro Sekunde)
 */
public record TrackInfo(String id, String title, String author, int durationTicks) {
    public static final int MAX_TITLE_LENGTH = 48;

    public static final Codec<TrackInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(TrackInfo::id),
            Codec.STRING.fieldOf("title").forGetter(TrackInfo::title),
            Codec.STRING.optionalFieldOf("author", "").forGetter(TrackInfo::author),
            Codec.INT.fieldOf("duration_ticks").forGetter(TrackInfo::durationTicks)
    ).apply(i, TrackInfo::new));

    public static final StreamCodec<FriendlyByteBuf, TrackInfo> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), TrackInfo::id,
            ByteBufCodecs.stringUtf8(MAX_TITLE_LENGTH * 4), TrackInfo::title,
            ByteBufCodecs.stringUtf8(64), TrackInfo::author,
            ByteBufCodecs.VAR_INT, TrackInfo::durationTicks,
            TrackInfo::new);

    @Nullable
    public static TrackInfo of(ItemStack stack) {
        return stack.get(ModContent.TRACK.get());
    }

    /** Hex-ID pruefen, damit niemand ueber Dateinamen ausserhalb des Ordners zugreifen kann. */
    public static boolean isValidId(String id) {
        if (id == null || id.length() != 64) {
            return false;
        }
        for (int i = 0; i < 64; i++) {
            char c = id.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) {
                return false;
            }
        }
        return true;
    }

    public boolean hasValidId() {
        return isValidId(id);
    }

    public Component displayTitle() {
        return Component.literal(title);
    }

    /** "3:07" */
    public String formattedDuration() {
        int seconds = Math.max(0, durationTicks / 20);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    /** Titel bereinigen: keine Steuer- oder Formatierungszeichen, Laenge begrenzt. */
    public static String sanitizeTitle(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        raw.codePoints().forEach(cp -> {
            if (cp == '§' || Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT) {
                return;
            }
            sb.appendCodePoint(cp);
        });
        String s = sb.toString().strip().replaceAll("\\s+", " ");
        if (s.length() > MAX_TITLE_LENGTH) {
            s = s.substring(0, MAX_TITLE_LENGTH).strip();
        }
        return s;
    }
}
