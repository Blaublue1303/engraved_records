package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlock;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlock;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity;
import io.github.blaublue1303.engravedrecords.block.SoundZone;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlock;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.mixin.client.LevelRendererAccessor;
import io.github.blaublue1303.engravedrecords.server.RecordingManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Automatischer Ende-zu-Ende-Test im echten Client (nur Entwicklung, Run-Config {@code clientSmoke},
 * Systemeigenschaft {@value #PROPERTY}). Laeuft im CI mit virtuellem Bildschirm:
 * Welt erstellen, kaputte Datei hochladen (muss abgelehnt werden), gute Datei hochladen,
 * Platte in Plattenspieler und Musikbox legen, pruefen ob abgespielt wird, Screenshots, beenden.
 * Ergebnis im Log: "[smoke] PASS" oder "[smoke] FAIL ...".
 *
 * <p>Mit KI-Unterstuetzung (Claude von Anthropic) erstellt.
 */
public final class SmokeTestClient {
    public static final String PROPERTY = "engravedrecords.smoketest";

    private enum Phase { WAIT_TITLE, LOADING_WORLD, BAD_UPLOAD, COOLDOWN, GOOD_UPLOAD, PLAYING, MICROPHONE, DONE }

    private static Phase phase = Phase.WAIT_TITLE;
    private static int ticks;
    private static BlockPos engraverPos;
    private static BlockPos jukeboxPos;
    private static BlockPos musicBoxPos;
    private static BlockPos themePos;
    private static BlockPos micPos;
    private static final List<String> failures = new ArrayList<>();

    private SmokeTestClient() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SmokeTestClient::onClientTick);
    }

    private static void log(String msg, Object... args) {
        EngravedRecords.LOGGER.info("[smoke] " + msg, args);
    }

    private static void check(boolean ok, String what) {
        log("{} {}", ok ? "OK  " : "FAIL", what);
        if (!ok) {
            failures.add(what);
        }
    }

    private static void next(Phase p) {
        log("phase {}", p);
        phase = p;
        ticks = 0;
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        try {
            switch (phase) {
                case WAIT_TITLE -> {
                    boolean menu = mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen;
                    if (menu && mc.getOverlay() == null && ticks > 20) {
                        mc.options.pauseOnLostFocus = false;
                        mc.options.guiScale().set(3);
                        mc.resizeDisplay();
                        createWorld(mc);
                        next(Phase.LOADING_WORLD);
                    }
                }
                case LOADING_WORLD -> {
                    if (mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null
                            && mc.player.onGround() && ticks > 40) {
                        BlockPos base = mc.player.blockPosition();
                        // Spieler schaut nach Sueden (+z), leicht nach unten
                        engraverPos = base.south(3);
                        jukeboxPos = base.south(3).west(2);
                        musicBoxPos = base.south(3).east(2);
                        themePos = base.south(3).east(4);
                        micPos = base.south(3).west(4);
                        mc.player.setYRot(0);
                        mc.player.setXRot(30);
                        IntegratedServer server = mc.getSingleplayerServer();
                        server.execute(() -> buildScene(server.overworld()));
                        next(Phase.BAD_UPLOAD);
                    }
                }
                case BAD_UPLOAD -> {
                    if (ticks == 30) {
                        ClientHooks.openEngraver(engraverPos);
                    }
                    if (ticks == 40) {
                        screenshot(mc, "engravedrecords-screen.png");
                        if (mc.screen instanceof EngraverScreen engraver) {
                            engraver.select(EngraverScreen.musicDir().resolve("test.mp3"));
                            engraver.togglePreview();
                        }
                    }
                    if (ticks == 60) {
                        check(mc.screen instanceof EngraverScreen engraver && engraver.previewPlaying(), "Probehoeren laeuft");
                        screenshot(mc, "engravedrecords-screen-preview.png");
                        // grosse GUI-Stufe: das Menue muss auch dann passen
                        mc.options.guiScale().set(4);
                        mc.resizeDisplay();
                    }
                    if (ticks == 70) {
                        screenshot(mc, "engravedrecords-screen-small.png");
                        mc.options.guiScale().set(3);
                        mc.resizeDisplay();
                        if (mc.screen instanceof EngraverScreen engraver) {
                            engraver.togglePreview();
                        }
                        ClientUploader.start(engraverPos, EngraverScreen.musicDir().resolve("bad.mp3"), "Kaputt");
                    }
                    if (ticks > 70 && ClientUploader.state() == ClientUploader.State.FAILED) {
                        String msg = ClientUploader.statusLine().getString();
                        log("Kaputte Datei abgelehnt: {}", msg);
                        check(true, "kaputte Datei wird abgelehnt");
                        next(Phase.COOLDOWN);
                    } else if (ticks > 70 && ClientUploader.state() == ClientUploader.State.DONE) {
                        check(false, "kaputte Datei wurde angenommen!");
                        next(Phase.COOLDOWN);
                    } else if (ticks > 600) {
                        check(false, "keine Antwort auf kaputten Upload");
                        finish(mc);
                    }
                }
                case COOLDOWN -> {
                    if (ticks > 230) {
                        ClientUploader.acknowledge();
                        ClientUploader.start(engraverPos, EngraverScreen.musicDir().resolve("test.mp3"), "Testlied");
                        next(Phase.GOOD_UPLOAD);
                    }
                }
                case GOOD_UPLOAD -> {
                    ClientUploader.State s = ClientUploader.state();
                    if (s == ClientUploader.State.DONE) {
                        log("Upload fertig: {}", ClientUploader.statusLine().getString());
                        check(true, "gute Datei wird graviert");
                        screenshot(mc, "engravedrecords-screen-done.png");
                        mc.setScreen(null);
                        IntegratedServer server = mc.getSingleplayerServer();
                        server.execute(() -> playEverywhere(server.overworld()));
                        next(Phase.PLAYING);
                    } else if (s == ClientUploader.State.FAILED) {
                        check(false, "gute Datei abgelehnt: " + ClientUploader.statusLine().getString());
                        finish(mc);
                    } else if (ticks > 1200) {
                        check(false, "Upload haengt im Zustand " + s);
                        finish(mc);
                    }
                }
                case PLAYING -> {
                    if (ticks == 30) {
                        mc.player.setYRot(0);
                        mc.player.setXRot(30);
                        screenshot(mc, "engravedrecords-scene.png");
                    }
                    if (ticks == 100) {
                        verifyPlayback(mc);
                        IntegratedServer server = mc.getSingleplayerServer();
                        java.util.UUID id = mc.player.getUUID();
                        server.execute(() -> setupThemeBox(server.overworld(), server.getPlayerList().getPlayer(id)));
                    }
                    // Das Menue kommt vom Server; auf langsamen CI-Rechnern dauert das unterschiedlich lange
                    if (ticks >= 160 && themeShotAt < 0 && (mc.screen instanceof ThemeBoxScreen || ticks >= 460)) {
                        screenshot(mc, "engravedrecords-theme-box.png");
                        themeShotAt = ticks;
                    }
                    if (themeShotAt >= 0 && ticks == themeShotAt + 10) {
                        verifyThemeBox(mc);
                        // Mit der Maus einen dritten Bereich zeichnen
                        if (mc.screen instanceof ThemeBoxScreen theme) {
                            int[] map = theme.mapBounds();
                            double x = map[0] + map[2] * 0.08;
                            double y = map[1] + map[2] * 0.08;
                            theme.mouseClicked(x, y, 0);
                            theme.mouseDragged(x + map[2] * 0.3, y + map[2] * 0.25, 0, 0, 0);
                            theme.mouseReleased(x + map[2] * 0.3, y + map[2] * 0.25, 0);
                            check(theme.zoneCount() == 3, "Bereich mit der Maus gezeichnet");
                        }
                    }
                    if (themeShotAt >= 0 && ticks == themeShotAt + 30) {
                        check(mc.level.getBlockEntity(themePos) instanceof ThemeMusicBoxBlockEntity box
                                && box.getZones().size() == 3, "Server hat den neuen Bereich gespeichert");
                        screenshot(mc, "engravedrecords-theme-box-edit.png");
                        mc.setScreen(null);
                        IntegratedServer server = mc.getSingleplayerServer();
                        java.util.UUID id = mc.player.getUUID();
                        server.execute(() -> startMicrophone(server.overworld(), server.getPlayerList().getPlayer(id)));
                        next(Phase.MICROPHONE);
                    }
                }
                case MICROPHONE -> {
                    if (ticks == 5) {
                        // zum Mikrofon schauen (liegt links vorne)
                        mc.player.setYRot(53);
                        mc.player.setXRot(25);
                    }
                    if (ticks == 50) {
                        check(mc.level.getBlockState(micPos).getValue(MicrophoneBlock.RECORDING), "Mikrofon zeigt Aufnahme an");
                        screenshot(mc, "engravedrecords-microphone.png");
                    }
                    if (ticks == 60) {
                        IntegratedServer server = mc.getSingleplayerServer();
                        java.util.UUID id = mc.player.getUUID();
                        server.execute(() -> stopMicrophone(server.overworld(), id));
                    }
                    if (ticks == 85) {
                        // Aufnahme ist nur 2 s lang: kurz nach dem Einlegen pruefen, solange sie noch laeuft
                        verifyMicrophone(mc);
                        finish(mc);
                    }
                }
                case DONE -> {
                }
            }
        } catch (RuntimeException e) {
            EngravedRecords.LOGGER.error("[smoke] Fehler in Phase {}", phase, e);
            failures.add("Exception: " + e);
            finish(mc);
        }
    }

    private static void createWorld(Minecraft mc) {
        mc.getTutorial().setStep(TutorialSteps.NONE);
        String name = "engravedrecords-smoke-" + System.currentTimeMillis();
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(0L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(),
                mc.screen);
    }

    private static void buildScene(ServerLevel level) {
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        level.setBlockAndUpdate(engraverPos, ModContent.RECORD_ENGRAVER.get().defaultBlockState()
                .setValue(RecordEngraverBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(jukeboxPos, Blocks.JUKEBOX.defaultBlockState());
        level.setBlockAndUpdate(musicBoxPos, ModContent.MUSIC_BOX.get().defaultBlockState());
        if (level.getBlockEntity(engraverPos) instanceof RecordEngraverBlockEntity be) {
            be.setRecord(new ItemStack(ModContent.BLANK_RECORD.get()));
        }
        if (level.getBlockEntity(musicBoxPos) instanceof MusicBoxBlockEntity box) {
            box.cycleMode();
            box.cycleMode(); // -> immer
        }
    }

    private static void playEverywhere(ServerLevel level) {
        if (!(level.getBlockEntity(engraverPos) instanceof RecordEngraverBlockEntity be)) {
            return;
        }
        ItemStack record = be.getRecord().copy();
        TrackInfo track = TrackInfo.of(record);
        log("Platte im Graveur: {} {}", record, track);
        if (track == null) {
            return;
        }
        if (level.getBlockEntity(jukeboxPos) instanceof JukeboxBlockEntity jukebox) {
            jukebox.setTheItem(record.copy());
        }
        if (level.getBlockEntity(musicBoxPos) instanceof MusicBoxBlockEntity box) {
            // Rotes Etikett: muss auch auf der Platte im Block zu sehen sein
            ItemStack red = record.copy();
            red.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
                    new net.minecraft.world.item.component.DyedItemColor(0xB02E26, true));
            box.insert(red);
        }
        // Fuer den Screenshot: Platte in die Hand
        level.players().forEach(p -> {
            p.getInventory().setItem(p.getInventory().selected, record.copy());
            // Gefaerbte Etiketten (rot, blau, gruen) daneben
            int[] colors = {0xB02E26, 0x3C44AA, 0x5E7C16};
            for (int i = 0; i < colors.length; i++) {
                ItemStack dyed = record.copy();
                dyed.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
                        new net.minecraft.world.item.component.DyedItemColor(colors[i], true));
                p.getInventory().setItem((p.getInventory().selected + 1 + i) % 9, dyed);
            }
        });
    }

    /** Tick, an dem das Bild der Themen-Musikbox gemacht wurde (-1 = noch nicht). */
    private static int themeShotAt = -1;

    private static void setupThemeBox(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        level.setBlockAndUpdate(themePos, ModContent.THEME_MUSIC_BOX.get().defaultBlockState());
        if (!(level.getBlockEntity(themePos) instanceof ThemeMusicBoxBlockEntity box)
                || !(level.getBlockEntity(engraverPos) instanceof RecordEngraverBlockEntity engraver)) {
            return;
        }
        ItemStack map = net.minecraft.world.item.MapItem.create(level, themePos.getX(), themePos.getZ(), (byte) 0, true, false);
        net.minecraft.world.level.saveddata.maps.MapItemSavedData data = net.minecraft.world.item.MapItem.getSavedData(map, level);
        if (data != null) {
            // Karte "erkunden", wie wenn der Spieler sie in der Hand haelt
            for (int i = 0; i < 64; i++) {
                ((net.minecraft.world.item.MapItem) map.getItem()).update(level, player, data);
            }
        }
        box.setMap(map);
        BlockPos p = player.blockPosition();
        box.setZones(java.util.List.of(
                new SoundZone(p.getX() - 10, p.getZ() - 10, p.getX() + 10, p.getZ() + 14, 80),
                new SoundZone(p.getX() + 20, p.getZ() - 30, p.getX() + 45, p.getZ() + 5, 40)));
        box.cycleMode();
        box.cycleMode(); // -> immer
        box.insert(engraver.getRecord().copy());
        ThemeMusicBoxBlock.openScreen(player, box);
    }

    private static void verifyThemeBox(Minecraft mc) {
        check(mc.screen instanceof ThemeBoxScreen, "Menue der Themen-Musikbox ist offen (" + mc.screen + ")");
        if (!(mc.level.getBlockEntity(themePos) instanceof ThemeMusicBoxBlockEntity box)) {
            check(false, "Themen-Musikbox fehlt auf dem Client");
            return;
        }
        check(box.getZones().size() == 2, "Client kennt beide Bereiche");
        double volume = ClientMusicBoxes.zoneVolume(box);
        check(Math.abs(volume - 0.8) < 0.01, "Lautstaerke im Bereich ist 80 % (ist " + volume + ")");
        check(ClientMusicBoxes.hasStarted(themePos), "Themen-Musikbox spielt");
        log("INFO Sound aktiv in der Themen-Musikbox: {}", ClientMusicBoxes.isPlaying(themePos));
    }

    private static void verifyPlayback(Minecraft mc) {
        if (!(mc.level.getBlockEntity(engraverPos) instanceof RecordEngraverBlockEntity be)) {
            check(false, "Graveur fehlt auf dem Client");
            return;
        }
        TrackInfo track = TrackInfo.of(be.getRecord());
        check(track != null, "Client sieht gravierte Platte im Graveur");
        if (track == null) {
            return;
        }
        Path cached = ClientTracks.cachedFile(track.id());
        check(cached != null, "Lied ist im Client-Cache angekommen");
        SoundInstance jukeboxSound = ((LevelRendererAccessor) mc.levelRenderer)
                .engravedrecords$getPlayingJukeboxSongs().get(jukeboxPos);
        check(jukeboxSound instanceof RecordSoundInstance, "Plattenspieler spielt das gravierte Lied (" + jukeboxSound + ")");
        check(ClientMusicBoxes.hasStarted(musicBoxPos), "Musikbox hat das Lied gestartet");
        boolean audible = jukeboxSound != null && mc.getSoundManager().isActive(jukeboxSound);
        // Ohne Soundkarte (CI) kann der Sound-Engine fehlen, daher nur Info
        log("INFO Sound aktiv im Plattenspieler: {}, in der Musikbox: {}", audible, ClientMusicBoxes.isPlaying(musicBoxPos));
    }

    /** Mikrofon aufstellen und Aufnahme starten. Ton kommt direkt (im CI gibt es kein echtes Mikrofon). */
    private static void startMicrophone(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        boolean voice = RecordingManager.isVoiceChatAvailable();
        log("INFO Simple Voice Chat geladen: {}", net.neoforged.fml.ModList.get().isLoaded("voicechat"));
        if (net.neoforged.fml.ModList.get().isLoaded("voicechat")) {
            check(voice, "Voice-Chat-Plugin ist aktiv");
        }
        level.setBlockAndUpdate(micPos, ModContent.MICROPHONE.get().defaultBlockState()
                .setValue(MicrophoneBlock.FACING, Direction.EAST));
        if (!(level.getBlockEntity(micPos) instanceof MicrophoneBlockEntity mic)) {
            check(false, "Mikrofon fehlt");
            return;
        }
        mic.setRecord(new ItemStack(ModContent.BLANK_RECORD.get()));
        check(RecordingManager.start(player, mic, true), "Aufnahme startet");
        short[] tone = new short[48000 * 2];
        for (int i = 0; i < tone.length; i++) {
            double t = i / 48000.0;
            // "Stimme": zwei Toene mit Lautstaerke-Huelle
            tone[i] = (short) ((Math.sin(t * 2 * Math.PI * 220) + 0.5 * Math.sin(t * 2 * Math.PI * 330))
                    * 7000 * Math.abs(Math.sin(t * Math.PI * 2)));
        }
        RecordingManager.feedForTest(player.getUUID(), tone);
    }

    private static void stopMicrophone(ServerLevel level, java.util.UUID player) {
        RecordingManager.stop(level.getServer(), player, true);
        if (level.getBlockEntity(micPos) instanceof MicrophoneBlockEntity mic
                && level.getBlockEntity(jukeboxPos) instanceof JukeboxBlockEntity jukebox) {
            log("Platte im Mikrofon: {}", TrackInfo.of(mic.getRecord()));
            jukebox.popOutTheItem();
            jukebox.setTheItem(mic.getRecord().copy());
        }
    }

    private static void verifyMicrophone(Minecraft mc) {
        if (!(mc.level.getBlockEntity(micPos) instanceof MicrophoneBlockEntity mic)) {
            check(false, "Mikrofon fehlt auf dem Client");
            return;
        }
        TrackInfo track = TrackInfo.of(mic.getRecord());
        check(track != null, "Aufnahme wurde auf die Platte graviert");
        check(!mc.level.getBlockState(micPos).getValue(MicrophoneBlock.RECORDING), "Mikrofon nimmt nicht mehr auf");
        if (track == null) {
            return;
        }
        Path cached = ClientTracks.cachedFile(track.id());
        check(cached != null, "Aufnahme ist im Client-Cache");
        SoundInstance jukeboxSound = ((LevelRendererAccessor) mc.levelRenderer)
                .engravedrecords$getPlayingJukeboxSongs().get(jukeboxPos);
        check(jukeboxSound instanceof RecordSoundInstance, "Plattenspieler spielt die Aufnahme (" + jukeboxSound + ")");
        if (cached != null) {
            try (net.minecraft.client.sounds.AudioStream stream = RecordSoundInstance.openStream(cached, false, 0).join()) {
                int bytes = stream.read(8192).remaining();
                check(bytes > 0 && stream.getFormat().getSampleRate() == io.github.blaublue1303.engravedrecords.server.RecordingManager.OUTPUT_RATE,
                        "WAV-Aufnahme laesst sich abspielen (" + bytes + " Bytes, " + stream.getFormat() + ")");
            } catch (Exception e) {
                check(false, "WAV-Aufnahme laesst sich nicht oeffnen: " + e);
            }
        }
    }

    private static void screenshot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), c -> log("Screenshot {}", name));
    }

    private static void finish(Minecraft mc) {
        if (phase == Phase.DONE) {
            return;
        }
        phase = Phase.DONE;
        if (failures.isEmpty()) {
            log("PASS");
        } else {
            log("FAIL {}", failures);
        }
        mc.stop();
    }
}
