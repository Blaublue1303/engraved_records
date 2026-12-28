package io.github.blaublue1303.engravedrecords.gametest;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlock;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.block.MusicBoxMode;
import io.github.blaublue1303.engravedrecords.block.MusicBoxVolume;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.server.RecordingManager;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.server.level.ServerPlayer;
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

    @GameTest(template = EMPTY)
    public static void musicBoxVolumeStepsAndSaves(GameTestHelper helper) {
        // Schrittlogik: 10er-Schritte, 10..100, Standard 100
        helper.assertTrue(MusicBoxVolume.DEFAULT == 100, "Standard muss 100 % sein");
        helper.assertTrue(MusicBoxVolume.next(100) == 10, "Nach 100 % muss 10 % kommen");
        helper.assertTrue(MusicBoxVolume.next(10) == 20, "Nach 10 % muss 20 % kommen");
        helper.assertTrue(MusicBoxVolume.next(90) == 100, "Nach 90 % muss 100 % kommen");
        helper.assertTrue(MusicBoxVolume.clamp(0) == 10, "Unter 10 % muss auf 10 % begrenzt werden");
        helper.assertTrue(MusicBoxVolume.clamp(55) == 60, "55 % muss auf 60 % gerundet werden");
        helper.assertTrue(MusicBoxVolume.clamp(250) == 100, "Ueber 100 % muss auf 100 % begrenzt werden");

        // Block: Stufen weiterschalten, speichern, wieder laden
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModContent.MUSIC_BOX.get());
        if (!(helper.getBlockEntity(pos) instanceof MusicBoxBlockEntity box)) {
            helper.fail("Keine Musikbox");
            return;
        }
        helper.assertTrue(box.getVolume() == 100, "Neue Musikbox muss 100 % haben, ist " + box.getVolume());
        helper.assertTrue(box.cycleVolume() == 10, "Erste Stufe nach 100 % muss 10 % sein");
        helper.assertTrue(box.cycleVolume() == 20, "Zweite Stufe muss 20 % sein");
        net.minecraft.nbt.CompoundTag tag = box.saveWithoutMetadata(helper.getLevel().registryAccess());
        MusicBoxBlockEntity loaded = new MusicBoxBlockEntity(box.getBlockPos(), box.getBlockState());
        loaded.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.assertTrue(loaded.getVolume() == 20, "Lautstaerke geht beim Speichern verloren, ist " + loaded.getVolume());

        // Alte Welten ohne Wert: Standard 100 %
        MusicBoxBlockEntity old = new MusicBoxBlockEntity(box.getBlockPos(), box.getBlockState());
        old.loadWithComponents(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(old.getVolume() == 100, "Ohne gespeicherten Wert muss 100 % gelten");
        helper.succeed();
    }

    /**
     * Mikrofon ohne echten Voice-Chat: Ton wird direkt eingespeist. Prueft Start, Gravieren,
     * Speichern als gepruefte WAV-Datei und dass der Block danach wieder frei ist.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void microphoneRecordsAndEngraves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModContent.MICROPHONE.get());
        if (!(helper.getBlockEntity(pos) instanceof MicrophoneBlockEntity mic)) {
            helper.fail("Kein Mikrofon");
            return;
        }
        mic.setRecord(new ItemStack(ModContent.BLANK_RECORD.get()));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos abs = helper.absolutePos(pos);
        player.moveTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);

        // Ohne Simple Voice Chat muss der normale Start mit Hinweis abbrechen
        if (!RecordingManager.isVoiceChatAvailable()) {
            helper.assertFalse(RecordingManager.start(player, mic, false), "Start ohne Voice-Chat erlaubt");
        }

        helper.assertTrue(RecordingManager.start(player, mic, true), "Aufnahme startet nicht");
        helper.assertTrue(helper.getLevel().getBlockState(abs).getValue(MicrophoneBlock.RECORDING), "Block zeigt keine Aufnahme");
        helper.assertTrue(mic.isBusy(), "Mikrofon nicht belegt");
        short[] tone = new short[48000 * 3 / 2];
        for (int i = 0; i < tone.length; i++) {
            tone[i] = (short) (Math.sin(i * 2 * Math.PI * 330 / 48000.0) * 10000);
        }
        RecordingManager.feedForTest(player.getUUID(), tone);
        RecordingManager.stop(helper.getLevel().getServer(), player.getUUID(), true);

        helper.assertFalse(RecordingManager.isRecording(player.getUUID()), "Aufnahme laeuft noch");
        helper.assertFalse(mic.isBusy(), "Mikrofon noch belegt");
        helper.assertFalse(helper.getLevel().getBlockState(abs).getValue(MicrophoneBlock.RECORDING), "Block zeigt noch Aufnahme");
        helper.assertTrue(mic.getRecord().is(ModContent.ENGRAVED_RECORD.get()), "Platte wurde nicht graviert");
        TrackInfo track = mic.getRecord().get(ModContent.TRACK.get());
        helper.assertTrue(track != null && TrackStorage.exists(track.id()), "Aufnahme nicht gespeichert");
        helper.assertTrue(Math.abs(track.durationTicks() - 30) <= 2, "Falsche Laenge: " + track.durationTicks());
        byte[] stored = TrackStorage.read(track.id());
        helper.assertTrue(stored != null && stored.length > 44 && stored[0] == 'R' && stored[8] == 'W', "Keine WAV-Datei gespeichert");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** Der Speicher merkt sich, wer ein Lied hochgeladen hat, und Admins koennen es loeschen. */
    @GameTest(template = EMPTY)
    public static void storageKnowsUploaderAndDeletes(GameTestHelper helper) throws java.io.IOException {
        byte[] data = new byte[1234];
        new java.util.Random(42).nextBytes(data);
        java.util.UUID uploader = java.util.UUID.randomUUID();
        long before = TrackStorage.usedBytes();
        String id = TrackStorage.store(data, uploader, "Tester", "Index-Test");
        helper.assertTrue(TrackStorage.entries().stream().anyMatch(e -> e.id().equals(id) && uploader.equals(e.uploader())),
                "Lied fehlt im Index");
        helper.assertTrue(TrackStorage.usedBytesBy(uploader) == data.length, "Speicher pro Spieler falsch: " + TrackStorage.usedBytesBy(uploader));
        helper.assertTrue(TrackStorage.delete(id), "Loeschen fehlgeschlagen");
        helper.assertFalse(TrackStorage.exists(id), "Datei ist noch da");
        helper.assertTrue(TrackStorage.usedBytesBy(uploader) == 0, "Index nicht aufgeraeumt");
        helper.assertTrue(TrackStorage.usedBytes() == before, "Belegter Speicher stimmt nicht");
        helper.succeed();
    }

    /** Andere Mods erkennen gravierte Platten ueber das Tag c:music_discs. */
    @GameTest(template = EMPTY)
    public static void engravedRecordIsMusicDisc(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(ModContent.ENGRAVED_RECORD.get()).is(net.neoforged.neoforge.common.Tags.Items.MUSIC_DISCS),
                "Gravierte Platte fehlt im Tag c:music_discs");
        helper.succeed();
    }

    /** Gravierte + leere Platte ergibt eine Kopie, die Vorlage bleibt liegen. */
    @GameTest(template = EMPTY)
    public static void recordsCanBeCopied(GameTestHelper helper) {
        ItemStack original = record(100);
        ItemStack blank = new ItemStack(ModContent.BLANK_RECORD.get());
        net.minecraft.world.item.crafting.CraftingInput input =
                net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(original, blank));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "Kopier-Rezept fehlt");
        ItemStack copy = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.isSameItemSameComponents(copy, original) && copy.getCount() == 1, "Kopie stimmt nicht: " + copy);
        helper.assertTrue(ItemStack.isSameItemSameComponents(recipe.get().value().getRemainingItems(input).get(0), original),
                "Vorlage geht verloren");
        helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                net.minecraft.world.item.crafting.CraftingInput.of(3, 1, java.util.List.of(original, blank, blank.copy())),
                helper.getLevel()).isEmpty(), "Zwei leere Platten duerfen kein Rezept sein");
        helper.succeed();
    }

    /** Farbstoff faerbt das Etikett (Vanilla-Faerberezept ueber das Tag minecraft:dyeable), das Lied bleibt. */
    @GameTest(template = EMPTY)
    public static void recordLabelsCanBeDyed(GameTestHelper helper) {
        net.minecraft.world.item.crafting.CraftingInput input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1,
                java.util.List.of(record(100), new ItemStack(net.minecraft.world.item.Items.RED_DYE)));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "Faerben geht nicht");
        ItemStack dyed = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(dyed.has(net.minecraft.core.component.DataComponents.DYED_COLOR) && TrackInfo.of(dyed) != null,
                "Farbe oder Lied fehlt: " + dyed);
        helper.succeed();
    }

    /**
     * Echte Trichter als Plattenwechsler: oben fuellt einer die Musikbox, unten holt einer die Platte
     * erst ab, wenn das Lied zu Ende ist; dann kommt die naechste dran.
     */
    @GameTest(template = EMPTY, timeoutTicks = 300)
    public static void hoppersChangeRecords(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(1, 1, 1);
        BlockPos pos = bottom.above();
        BlockPos top = pos.above();
        helper.setBlock(bottom, Blocks.HOPPER);
        helper.setBlock(pos, ModContent.MUSIC_BOX.get());
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(top, Blocks.HOPPER);
        if (!(helper.getBlockEntity(pos) instanceof MusicBoxBlockEntity box)
                || !(helper.getBlockEntity(top) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity in)
                || !(helper.getBlockEntity(bottom) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity out)) {
            helper.fail("Aufbau fehlt");
            return;
        }
        in.setItem(0, record(40));
        in.setItem(1, record(60));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(box.isPlaying(), "Trichter hat keine Platte eingelegt oder sie spielt nicht");
            helper.assertTrue(out.isEmpty(), "Platte wurde waehrend des Lieds herausgezogen");
        });
        helper.runAfterDelay(250, () -> {
            helper.assertTrue(in.isEmpty() && box.getRecord().isEmpty(), "Platten sind nicht durchgelaufen");
            helper.assertTrue(out.countItem(ModContent.ENGRAVED_RECORD.get()) == 2, "Unten fehlen Platten");
            helper.succeed();
        });
    }

    /** Trichter legt leere Platten in den Graveur, holt sie aber erst graviert wieder ab. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void hoppersFeedEngraver(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(1, 1, 1);
        BlockPos pos = bottom.above();
        BlockPos top = pos.above();
        helper.setBlock(bottom, Blocks.HOPPER);
        helper.setBlock(pos, ModContent.RECORD_ENGRAVER.get());
        helper.setBlock(top, Blocks.HOPPER);
        if (!(helper.getBlockEntity(pos) instanceof io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity engraver)
                || !(helper.getBlockEntity(top) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity in)
                || !(helper.getBlockEntity(bottom) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity out)) {
            helper.fail("Aufbau fehlt");
            return;
        }
        in.setItem(0, new ItemStack(ModContent.BLANK_RECORD.get(), 2));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(engraver.hasBlankRecord() && engraver.getComparatorOutput() == 1, "Leere Platte fehlt");
            helper.assertTrue(out.isEmpty(), "Leere Platte wurde wieder herausgezogen");
            engraver.engrave(new TrackInfo(FAKE_ID, "Test", "Tester", 40));
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(out.countItem(ModContent.ENGRAVED_RECORD.get()) == 1, "Gravierte Platte nicht abgeholt");
            helper.assertTrue(engraver.hasBlankRecord() && in.isEmpty(), "Naechste leere Platte fehlt");
            helper.succeed();
        });
    }

    /** Ohne diese Fortschritte erscheinen die Rezepte nie im Rezeptbuch. */
    @GameTest(template = EMPTY)
    public static void recipesUnlockInRecipeBook(GameTestHelper helper) {
        for (String name : new String[]{"blank_record", "record_engraver", "music_box", "theme_music_box", "microphone"}) {
            helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(EngravedRecords.id("recipes/" + name)) != null,
                    "Rezept-Freischaltung fehlt: " + name);
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(EngravedRecords.id(name)).isPresent(),
                    "Rezept fehlt: " + name);
        }
        helper.succeed();
    }

    /** /engravedrecords give stellt eine verlorene Platte aus dem Speicher wieder her. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void commandGivesStoredRecord(GameTestHelper helper) throws java.io.IOException {
        // 1 Sekunde Stille als WAV (8 kHz, 16 Bit, mono)
        java.nio.ByteBuffer wav = java.nio.ByteBuffer.allocate(44 + 16000).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(36 + 16000).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1)
                .putShort((short) 1).putInt(8000).putInt(16000).putShort((short) 2).putShort((short) 16)
                .put("data".getBytes()).putInt(16000);
        String id = TrackStorage.store(wav.array(), java.util.UUID.randomUUID(), "Tester", "Wiederfinden");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                "engravedrecords give " + id.substring(0, 8));
        helper.succeedWhen(() -> {
            ItemStack found = player.getInventory().items.stream().filter(s -> s.is(ModContent.ENGRAVED_RECORD.get()))
                    .findFirst().orElse(ItemStack.EMPTY);
            TrackInfo track = TrackInfo.of(found);
            helper.assertTrue(track != null && track.id().equals(id) && track.title().equals("Wiederfinden")
                    && track.durationTicks() == 20, "Keine passende Platte: " + track);
            TrackStorage.delete(id);
            server.getPlayerList().remove(player);
        });
    }
}
