package org.skliba.dogarmorstand;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class DogArmorStandMod implements ModInitializer {
    public static final String MOD_ID = Stand.NAMESPACE;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ResourceKey<Block> DOG_ARMOR_STAND_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, id(Stand.PATH));
    public static final ResourceKey<Item> DOG_ARMOR_STAND_ITEM_KEY = ResourceKey.create(Registries.ITEM, id(Stand.PATH));

    public static final DogArmorStandBlock DOG_ARMOR_STAND = new DogArmorStandBlock(
            BlockBehaviour.Properties.of()
                    .setId(DOG_ARMOR_STAND_BLOCK_KEY)
                    .mapColor(MapColor.STONE)
                    .pushReaction(PushReaction.IMMOVEABLE)
                    .strength(1.5F, 6.0F)
                    .noOcclusion());

    public static final Item DOG_ARMOR_STAND_ITEM = new BlockItem(DOG_ARMOR_STAND, new Item.Properties()
            .setId(DOG_ARMOR_STAND_ITEM_KEY)
            .useBlockDescriptionPrefix());
    public static BlockEntityType<DogArmorStandBlockEntity> DOG_ARMOR_STAND_BLOCK_ENTITY;

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, id(Stand.PATH), DOG_ARMOR_STAND);
        Registry.register(BuiltInRegistries.ITEM, id(Stand.PATH), DOG_ARMOR_STAND_ITEM);
        DOG_ARMOR_STAND_BLOCK_ENTITY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id(Stand.PATH),
                FabricBlockEntityTypeBuilder.create(DogArmorStandBlockEntity::new, DOG_ARMOR_STAND).build());

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(DOG_ARMOR_STAND_ITEM));
        var recipe = ResourceKey.create(Registries.RECIPE, id(Stand.PATH));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                handler.player.awardRecipesByKey(List.of(recipe)));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
