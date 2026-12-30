package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.block.MusicBoxMode;
import io.github.blaublue1303.engravedrecords.block.SoundZone;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlock;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxActionPayload;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxZonesPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Verarbeitet Eingaben aus dem Menue der Themen-Musikbox (mit Abstands- und Groessenpruefung). */
public final class ThemeBoxHandler {
    private static final double MAX_DISTANCE_SQR = 8 * 8;
    /** Bereiche duerfen hoechstens so weit von der Box entfernt sein (eine Karte der Stufe 4 ist 2048 breit). */
    private static final int MAX_OFFSET = 4096;

    private ThemeBoxHandler() {
    }

    @Nullable
    private static ThemeMusicBoxBlockEntity box(ServerPlayer player, BlockPos pos) {
        if (!player.level().isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > MAX_DISTANCE_SQR) {
            return null;
        }
        return player.level().getBlockEntity(pos) instanceof ThemeMusicBoxBlockEntity be ? be : null;
    }

    public static void onAction(ServerPlayer player, ThemeBoxActionPayload msg) {
        ThemeMusicBoxBlockEntity be = box(player, msg.pos());
        if (be == null) {
            return;
        }
        switch (msg.action()) {
            case ThemeBoxActionPayload.CYCLE_MODE -> player.displayClientMessage(
                    Component.translatable("engravedrecords.music_box.mode", be.cycleMode().displayName()), true);
            case ThemeBoxActionPayload.EJECT_RECORD -> give(player, be.eject());
            case ThemeBoxActionPayload.EJECT_MAP -> {
                give(player, be.takeMap());
                ThemeMusicBoxBlock.openScreen(player, be); // Menue ohne Karte neu oeffnen
            }
            default -> {
                int mode = msg.action() - ThemeBoxActionPayload.SET_MODE;
                int volume = msg.action() - ThemeBoxActionPayload.SET_VOLUME;
                if (mode >= 0 && mode < MusicBoxMode.values().length) {
                    be.setMode(MusicBoxMode.values()[mode]);
                } else if (volume >= 0 && volume <= 100) {
                    be.setVolume(volume);
                }
            }
        }
    }

    public static void onZones(ServerPlayer player, ThemeBoxZonesPayload msg) {
        ThemeMusicBoxBlockEntity be = box(player, msg.pos());
        if (be == null) {
            return;
        }
        BlockPos p = msg.pos();
        List<SoundZone> zones = new ArrayList<>();
        for (SoundZone z : msg.zones()) {
            SoundZone n = z.normalized();
            if (Math.abs(n.minX() - p.getX()) > MAX_OFFSET || Math.abs(n.maxX() - p.getX()) > MAX_OFFSET
                    || Math.abs(n.minZ() - p.getZ()) > MAX_OFFSET || Math.abs(n.maxZ() - p.getZ()) > MAX_OFFSET) {
                continue;
            }
            zones.add(n);
        }
        be.setZones(zones);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
