package org.skliba.dogarmorstand;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StandTest {
    @BeforeAll
    static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        new DogArmorStandMod().onInitialize();
        var lookup = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(components -> components.apply());
    }

    @Test
    void interactionRules() {
        assertEquals(Stand.Action.INSERT, Stand.action(false, true, false));
        assertEquals(Stand.Action.NONE, Stand.action(true, true, false));
        assertEquals(Stand.Action.TAKE, Stand.action(true, false, true));
        assertEquals(Stand.Action.NONE, Stand.action(false, false, true));
        assertEquals(Stand.Action.NONE, Stand.action(true, false, false));
    }

    @Test
    void recipeLoadsInMinecraft() throws Exception {
        try (var stream = getClass().getResourceAsStream("/data/dogarmorstand/recipe/dog_armor_stand.json")) {
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            var recipe = ShapedRecipe.MAP_CODEC.codec().parse(registries.createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
            assertEquals(3, recipe.getWidth());
            assertEquals(2, recipe.getHeight());
            assertEquals(1, recipe.display().size());
        }
    }

    @Test
    void lootTableLoadsInMinecraft() throws Exception {
        try (var stream = getClass().getResourceAsStream("/data/dogarmorstand/loot_table/blocks/dog_armor_stand.json")) {
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            LootTable.DIRECT_CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
        }
    }

    @Test
    void storedItemSurvivesBlockEntityRoundTrip() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var state = DogArmorStandMod.DOG_ARMOR_STAND.defaultBlockState();
        var stand = new DogArmorStandBlockEntity(BlockPos.ZERO, state);
        var armor = new ItemStack(Items.WOLF_ARMOR);
        armor.setDamageValue(23);
        armor.set(DataComponents.CUSTOM_NAME, Component.literal("Rex"));
        stand.setArmor(armor);
        var tag = stand.saveWithFullMetadata(registries);
        var loaded = assertInstanceOf(DogArmorStandBlockEntity.class,
                BlockEntity.loadStatic(BlockPos.ZERO, state, tag, registries));
        assertTrue(ItemStack.isSameItemSameComponents(armor, loaded.takeArmor()));
        assertTrue(loaded.takeArmor().isEmpty());
    }
}
