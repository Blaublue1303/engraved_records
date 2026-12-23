package io.github.blaublue1303.engravedrecords.compat.automation;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Trichter und die Item-Rohre/Foerderer anderer Mods: ein Platz pro Block, ueber die normale
 * NeoForge-Schnittstelle {@link IItemHandler}, also ohne Abhaengigkeit zu diesen Mods.
 *
 * <ul>
 *   <li>Musikbox / Themen-Musikbox: gravierte Platte hinein; heraus erst, wenn das Lied im Modus
 *   "Redstone, einmal" zu Ende gespielt wurde.</li>
 *   <li>Graveur / Mikrofon: leere Platte hinein, gravierte Platte heraus.</li>
 * </ul>
 */
public final class Automation {
    private Automation() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModContent.MUSIC_BOX_BE.get(), (be, side) -> musicBox(be));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModContent.THEME_MUSIC_BOX_BE.get(), (be, side) -> musicBox(be));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModContent.RECORD_ENGRAVER_BE.get(), (be, side) -> engraver(be));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModContent.MICROPHONE_BE.get(), (be, side) -> engraver(be));
    }

    private static IItemHandler musicBox(MusicBoxBlockEntity be) {
        return new RecordSlot() {
            @Override
            public ItemStack getStackInSlot(int slot) {
                return be.getRecord();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(ModContent.ENGRAVED_RECORD.get());
            }

            @Override
            boolean canExtract() {
                return be.isFinished();
            }

            @Override
            void put(ItemStack stack) {
                be.insert(stack);
            }

            @Override
            void take() {
                be.eject();
            }
        };
    }

    private static IItemHandler engraver(RecordEngraverBlockEntity be) {
        return new RecordSlot() {
            @Override
            public ItemStack getStackInSlot(int slot) {
                return be.getRecord();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(ModContent.BLANK_RECORD.get());
            }

            @Override
            boolean canExtract() {
                return !be.isBusy() && be.getRecord().is(ModContent.ENGRAVED_RECORD.get());
            }

            @Override
            void put(ItemStack stack) {
                be.setRecord(stack);
            }

            @Override
            void take() {
                be.takeRecord();
            }
        };
    }

    /** Ein Platz fuer genau eine Platte. */
    private abstract static class RecordSlot implements IItemHandler {
        abstract boolean canExtract();

        abstract void put(ItemStack stack);

        abstract void take();

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !getStackInSlot(slot).isEmpty() || !isItemValid(slot, stack)) {
                return stack;
            }
            if (!simulate) {
                put(stack.copyWithCount(1));
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || getStackInSlot(slot).isEmpty() || !canExtract()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = getStackInSlot(slot).copy();
            if (!simulate) {
                take();
            }
            return out;
        }
    }
}
