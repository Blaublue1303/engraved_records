package io.github.blaublue1303.engravedrecords.item;

import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Platte kopieren: gravierte Platte + leere Platte = eine Kopie. Die Vorlage bleibt im Craftingfeld
 * liegen (wie bei beschriebenen Buechern). Titel, Autor, eigener Name und Etikettfarbe werden mitkopiert.
 */
public class RecordCopyRecipe extends CustomRecipe {
    public RecordCopyRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !original(input).isEmpty();
    }

    /** Die Vorlage, wenn im Feld genau eine gravierte und eine leere Platte liegen, sonst leer. */
    private static ItemStack original(CraftingInput input) {
        ItemStack original = ItemStack.EMPTY;
        int blanks = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModContent.BLANK_RECORD.get())) {
                blanks++;
            } else if (original.isEmpty() && stack.is(ModContent.ENGRAVED_RECORD.get()) && TrackInfo.of(stack) != null) {
                original = stack;
            } else {
                return ItemStack.EMPTY;
            }
        }
        return blanks == 1 ? original : ItemStack.EMPTY;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return original(input).copyWithCount(1);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).is(ModContent.ENGRAVED_RECORD.get())) {
                remaining.set(i, input.getItem(i).copyWithCount(1));
            }
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.RECORD_COPY.get();
    }
}
