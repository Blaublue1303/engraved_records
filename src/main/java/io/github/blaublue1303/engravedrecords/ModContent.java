package io.github.blaublue1303.engravedrecords;

import io.github.blaublue1303.engravedrecords.block.MicrophoneBlock;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlock;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlock;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlock;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.item.EngravedRecordItem;
import io.github.blaublue1303.engravedrecords.item.RecordCopyRecipe;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Alle Registrierungen der Mod. */
public final class ModContent {
    private static final String MOD_ID = EngravedRecords.MOD_ID;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);

    // ------------------------------------------------------------------ Datenkomponente
    /** Welches Lied auf einer gravierten Platte ist. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TrackInfo>> TRACK =
            COMPONENTS.register("track", () -> DataComponentType.<TrackInfo>builder()
                    .persistent(TrackInfo.CODEC)
                    .networkSynchronized(TrackInfo.STREAM_CODEC)
                    .build());

    // ------------------------------------------------------------------ Sound + Plattenspieler-Lied
    /** Platzhalter-Sound fuer den Plattenspieler. Wird auf dem Client nie abgespielt (siehe LevelRendererMixin). */
    public static final DeferredHolder<SoundEvent, SoundEvent> ENGRAVED_SOUND =
            SOUNDS.register("engraved_record", () -> SoundEvent.createVariableRangeEvent(EngravedRecords.id("engraved_record")));

    /** Datengetriebenes Lied in data/engravedrecords/jukebox_song/engraved.json. */
    public static final ResourceKey<JukeboxSong> ENGRAVED_SONG =
            ResourceKey.create(Registries.JUKEBOX_SONG, EngravedRecords.id("engraved"));

    // ------------------------------------------------------------------ Bloecke
    public static final DeferredBlock<RecordEngraverBlock> RECORD_ENGRAVER = BLOCKS.registerBlock("record_engraver",
            RecordEngraverBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredBlock<MusicBoxBlock> MUSIC_BOX = BLOCKS.registerBlock("music_box",
            MusicBoxBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredBlock<ThemeMusicBoxBlock> THEME_MUSIC_BOX = BLOCKS.registerBlock("theme_music_box",
            ThemeMusicBoxBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());

    /** Mikrofon fuer Aufnahmen per Simple Voice Chat. Leuchtet leicht, waehrend es aufnimmt. */
    public static final DeferredBlock<MicrophoneBlock> MICROPHONE = BLOCKS.registerBlock("microphone",
            MicrophoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                    .lightLevel(state -> state.getValue(MicrophoneBlock.RECORDING) ? 7 : 0));

    // ------------------------------------------------------------------ Items
    public static final DeferredItem<Item> BLANK_RECORD = ITEMS.registerSimpleItem("blank_record",
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<EngravedRecordItem> ENGRAVED_RECORD = ITEMS.registerItem("engraved_record",
            EngravedRecordItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(ENGRAVED_SONG));

    public static final DeferredItem<BlockItem> RECORD_ENGRAVER_ITEM = ITEMS.registerSimpleBlockItem(RECORD_ENGRAVER);
    public static final DeferredItem<BlockItem> MUSIC_BOX_ITEM = ITEMS.registerSimpleBlockItem(MUSIC_BOX);
    public static final DeferredItem<BlockItem> THEME_MUSIC_BOX_ITEM = ITEMS.registerSimpleBlockItem(THEME_MUSIC_BOX);
    public static final DeferredItem<BlockItem> MICROPHONE_ITEM = ITEMS.registerSimpleBlockItem(MICROPHONE);

    // ------------------------------------------------------------------ Rezepte
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

    /** Gravierte Platte + leere Platte = Kopie (data/engravedrecords/recipe/record_copy.json). */
    public static final Supplier<RecipeSerializer<RecordCopyRecipe>> RECORD_COPY =
            RECIPE_SERIALIZERS.register("record_copy", () -> new SimpleCraftingRecipeSerializer<>(RecordCopyRecipe::new));

    // ------------------------------------------------------------------ Block-Entities
    public static final Supplier<BlockEntityType<RecordEngraverBlockEntity>> RECORD_ENGRAVER_BE =
            BLOCK_ENTITIES.register("record_engraver", () -> BlockEntityType.Builder
                    .of(RecordEngraverBlockEntity::new, RECORD_ENGRAVER.get()).build(null));

    public static final Supplier<BlockEntityType<MusicBoxBlockEntity>> MUSIC_BOX_BE =
            BLOCK_ENTITIES.register("music_box", () -> BlockEntityType.Builder
                    .of(MusicBoxBlockEntity::new, MUSIC_BOX.get()).build(null));

    public static final Supplier<BlockEntityType<ThemeMusicBoxBlockEntity>> THEME_MUSIC_BOX_BE =
            BLOCK_ENTITIES.register("theme_music_box", () -> BlockEntityType.Builder
                    .of(ThemeMusicBoxBlockEntity::new, THEME_MUSIC_BOX.get()).build(null));

    public static final Supplier<BlockEntityType<MicrophoneBlockEntity>> MICROPHONE_BE =
            BLOCK_ENTITIES.register("microphone", () -> BlockEntityType.Builder
                    .of(MicrophoneBlockEntity::new, MICROPHONE.get()).build(null));

    private ModContent() {
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        COMPONENTS.register(bus);
        SOUNDS.register(bus);
        RECIPE_SERIALIZERS.register(bus);
    }
}
