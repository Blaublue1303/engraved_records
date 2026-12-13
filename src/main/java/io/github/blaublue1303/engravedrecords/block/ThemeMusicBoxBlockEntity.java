package io.github.blaublue1303.engravedrecords.block;

import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Themen-Musikbox: wie die Musikbox, aber die Musik ist nicht um den Block herum zu hoeren,
 * sondern ueberall in den Bereichen, die auf der eingelegten Karte eingezeichnet sind.
 */
public class ThemeMusicBoxBlockEntity extends MusicBoxBlockEntity {
    private ItemStack map = ItemStack.EMPTY;
    private List<SoundZone> zones = new ArrayList<>();

    public ThemeMusicBoxBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.THEME_MUSIC_BOX_BE.get(), pos, state);
    }

    public ItemStack getMap() {
        return map;
    }

    public void setMap(ItemStack map) {
        this.map = map;
        changed();
    }

    public ItemStack takeMap() {
        ItemStack out = map;
        map = ItemStack.EMPTY;
        changed();
        return out;
    }

    public List<SoundZone> getZones() {
        return zones;
    }

    public void setZones(List<SoundZone> newZones) {
        List<SoundZone> list = new ArrayList<>();
        for (SoundZone z : newZones) {
            if (list.size() >= SoundZone.MAX_ZONES) {
                break;
            }
            list.add(z.normalized());
        }
        this.zones = list;
        changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!map.isEmpty()) {
            tag.put("Map", map.save(registries));
        }
        ListTag list = new ListTag();
        for (SoundZone z : zones) {
            SoundZone.CODEC.encodeStart(NbtOps.INSTANCE, z).result().ifPresent(list::add);
        }
        tag.put("Zones", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        map = tag.contains("Map") ? ItemStack.parse(registries, tag.getCompound("Map")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        List<SoundZone> list = new ArrayList<>();
        for (Tag t : tag.getList("Zones", Tag.TAG_COMPOUND)) {
            SoundZone.CODEC.parse(NbtOps.INSTANCE, t).result().ifPresent(z -> list.add(z.normalized()));
        }
        zones = list;
    }

    /** Noten steigen hier ueber dem Plattenteller auf statt aus einem Trichter. */
    @Override
    protected net.minecraft.world.phys.Vec3 noteOrigin() {
        return new net.minecraft.world.phys.Vec3(8.5 + (Math.random() - 0.5) * 6, 12, 7.5 + (Math.random() - 0.5) * 6);
    }
}
