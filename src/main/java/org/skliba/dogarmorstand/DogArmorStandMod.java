package org.skliba.dogarmorstand;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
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

public final class DogArmorStandMod implements ModInitializer {
    public static final String MOD_ID = "dogarmorstand";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ResourceKey<Block> DOG_ARMOR_STAND_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, id("dog_armor_stand"));
    public static final ResourceKey<Item> DOG_ARMOR_STAND_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("dog_armor_stand"));

    public static final DogArmorStandBlock DOG_ARMOR_STAND = new DogArmorStandBlock(
            BlockBehaviour.Properties.of()
                    .setId(DOG_ARMOR_STAND_BLOCK_KEY)
                    .mapColor(MapColor.STONE)
                    .strength(1.5F, 6.0F)
                    .noOcclusion());

    public static final Item DOG_ARMOR_STAND_ITEM = new BlockItem(DOG_ARMOR_STAND, new Item.Properties()
            .setId(DOG_ARMOR_STAND_ITEM_KEY)
            .useBlockDescriptionPrefix());
    public static BlockEntityType<DogArmorStandBlockEntity> DOG_ARMOR_STAND_BLOCK_ENTITY;

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, id("dog_armor_stand"), DOG_ARMOR_STAND);
        Registry.register(BuiltInRegistries.ITEM, id("dog_armor_stand"), DOG_ARMOR_STAND_ITEM);
        DOG_ARMOR_STAND_BLOCK_ENTITY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id("dog_armor_stand"),
                FabricBlockEntityTypeBuilder.create(DogArmorStandBlockEntity::new, DOG_ARMOR_STAND).build());

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(DOG_ARMOR_STAND_ITEM));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
