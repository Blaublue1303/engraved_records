package io.github.blaublue1303.engravedrecords.gametest;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.block.MusicBoxMode;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automatische Tests auf einem Server ohne Grafik ({@code ./gradlew runGameTestServer}, laeuft im CI).
 * Laufen nur, wenn der Namespace fuer Game-Tests aktiviert ist, im normalen Spiel also nie.
 * Mit KI-Unterstuetzung (Claude von Anthropic) erstellt.
 */
@GameTestHolder(EngravedRecords.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EngravedRecordsGameTests {
    private static final String EMPTY = "empty";
    private static final String FAKE_ID = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    private EngravedRecordsGameTests() {
    }

    private static ItemStack record(int durationTicks) {
        ItemStack stack = new ItemStack(ModContent.ENGRAVED_RECORD.get());
        stack.set(ModContent.TRACK.get(), new TrackInfo(FAKE_ID, "Test", "Tester", durationTicks));
        return stack;
    }

    @GameTest(template = EMPTY)
    public static void jukeboxSongIsRegistered(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().registryAccess().registryOrThrow(Registries.JUKEBOX_SONG)
                .containsKey(ModContent.ENGRAVED_SONG.location()), "Jukebox-Lied engravedrecords:engraved fehlt");
        helper.succeed();
    }

    /** Der Plattenspieler muss nach der echten Laenge stoppen (JukeboxBlockEntityMixin), nicht nach 1 Stunde. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void jukeboxStopsAfterTrackLength(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.JUKEBOX);
        if (!(helper.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox)) {
            helper.fail("Kein Plattenspieler");
            return;
        }
        jukebox.setTheItem(record(40));
        helper.runAfterDelay(5, () -> helper.assertTrue(jukebox.getSongPlayer().isPlaying(), "Plattenspieler spielt nicht"));
        helper.runAfterDelay(90, () -> {
            helper.assertFalse(jukebox.getSongPlayer().isPlaying(), "Plattenspieler hat nicht nach der Liedlaenge gestoppt");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void musicBoxFollowsRedstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockPos power = pos.east();
        helper.setBlock(pos, ModContent.MUSIC_BOX.get());
        if (!(helper.getBlockEntity(pos) instanceof MusicBoxBlockEntity box)) {
            helper.fail("Keine Musikbox");
            return;
        }
        box.insert(record(60));
        helper.assertFalse(box.isPlaying(), "Spielt ohne Redstone");
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(2, () -> helper.assertTrue(box.isPlaying(), "Spielt nicht mit Redstone"));
        helper.runAfterDelay(4, () -> helper.setBlock(power, Blocks.AIR));
        helper.runAfterDelay(6, () -> helper.assertFalse(box.isPlaying(), "Spielt weiter ohne Redstone"));
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(box.cycleMode() == MusicBoxMode.REDSTONE_LOOP, "Modus 2 falsch");
            helper.assertTrue(box.cycleMode() == MusicBoxMode.ALWAYS, "Modus 3 falsch");
            helper.assertTrue(box.isPlaying(), "Modus 'immer' spielt nicht");
            helper.assertTrue(box.getComparatorOutput() == 15, "Komparator sollte 15 sein");
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(box.isPlaying(), "Schleife hat aufgehoert");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void musicBoxPlaysOnceInRedstoneOnceMode(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModContent.MUSIC_BOX.get());
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        if (!(helper.getBlockEntity(pos) instanceof MusicBoxBlockEntity box)) {
            helper.fail("Keine Musikbox");
            return;
        }
        helper.runAfterDelay(2, () -> {
            box.insert(record(20));
            helper.assertTrue(box.isPlaying(), "Startet nicht beim Einlegen mit Signal");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(box.isPlaying(), "Hat nach einmal Abspielen nicht gestoppt");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void soundZoneVolumes(GameTestHelper helper) {
        java.util.List<io.github.blaublue1303.engravedrecords.block.SoundZone> zones = java.util.List.of(
                new io.github.blaublue1303.engravedrecords.block.SoundZone(0, 0, 9, 9, 50),
                new io.github.blaublue1303.engravedrecords.block.SoundZone(5, 5, 20, 20, 100));
        helper.assertTrue(Math.abs(io.github.blaublue1303.engravedrecords.block.SoundZone.volumeAt(zones, 2, 2) - 0.5) < 1e-6, "Bereich 1 sollte 50 % sein");
        helper.assertTrue(Math.abs(io.github.blaublue1303.engravedrecords.block.SoundZone.volumeAt(zones, 7, 7) - 1.0) < 1e-6, "Ueberlappung: lautester gewinnt");
        helper.assertTrue(io.github.blaublue1303.engravedrecords.block.SoundZone.volumeAt(zones, 100, 100) == 0, "Weit weg muss still sein");
        double edge = io.github.blaublue1303.engravedrecords.block.SoundZone.volumeAt(zones, 24, 12);
        helper.assertTrue(edge > 0 && edge < 1, "Am Rand weich leiser, ist " + edge);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void themeBoxKeepsZonesAndMap(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModContent.THEME_MUSIC_BOX.get());
        if (!(helper.getBlockEntity(pos) instanceof io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity box)) {
            helper.fail("Keine Themen-Musikbox");
            return;
        }
        box.setZones(java.util.List.of(new io.github.blaublue1303.engravedrecords.block.SoundZone(10, 10, 0, 0, 150)));
        helper.assertTrue(box.getZones().get(0).equals(new io.github.blaublue1303.engravedrecords.block.SoundZone(0, 0, 10, 10, 100)),
                "Bereich wird nicht normalisiert: " + box.getZones());
        net.minecraft.nbt.CompoundTag tag = box.saveWithoutMetadata(helper.getLevel().registryAccess());
        box.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.assertTrue(box.getZones().size() == 1, "Bereiche gehen beim Speichern verloren");
        helper.succeed();
    }
}
