package org.skliba.dogarmorstand.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.WolfMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

class PaperTest {
    @Test
    void packDefaultsFollowTheJarAndAllowCustomHostingOrOptOut() {
        MockBukkit.mock();
        try {
            var plugin = MockBukkit.load(DogArmorStandPlugin.class);
            var config = plugin.getConfig();
            var request = plugin.configuredPack();
            assertFalse(request.required());
            assertFalse(request.replace());
            assertEquals(1, request.packs().size());
            var pack = request.packs().getFirst();
            String version = plugin.getPluginMeta().getVersion();
            assertEquals("github.com", pack.uri().getHost());
            assertTrue(pack.uri().getPath().endsWith("/releases/download/v" + version
                    + "/dogarmorstand-paper-resourcepack-" + version + ".zip"));
            assertTrue(pack.hash().matches("[0-9a-f]{40}"));

            config.set("resource-pack-enabled", null); // Existing 0.2.0 config, empty URL.
            config.set("resource-pack-url", "");
            assertEquals(pack, plugin.configuredPack().packs().getFirst());
            config.set("resource-pack-url", "https://example.org/custom.zip");
            config.set("resource-pack-sha1", "a".repeat(40));
            config.set("resource-pack-required", true);
            assertTrue(plugin.configuredPack().required());
            var custom = plugin.configuredPack().packs().getFirst();
            assertEquals("https://example.org/custom.zip", custom.uri().toString());
            assertEquals("a".repeat(40), custom.hash());
            config.set("resource-pack-enabled", false);
            assertNull(plugin.configuredPack());
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void cancelledPlaceLeavesNoPartsOrConsumedItem() {
        var server = MockBukkit.mock();
        try {
            var plugin = MockBukkit.load(DogArmorStandPlugin.class);
            var world = server.addSimpleWorld("cancelled");
            var player = server.addPlayer();
            var support = world.getBlockAt(3, 65, 3);
            support.setType(Material.STONE);
            var stands = new StandManager(plugin);
            server.getPluginManager().registerEvents(new Listener() {
                @EventHandler public void cancel(EntityPlaceEvent event) { event.setCancelled(true); }
            }, plugin);
            player.getInventory().setItemInOffHand(DogArmorStandPlugin.standItem());
            assertFalse(stands.create(support, 0, ItemStack.empty(), player, EquipmentSlot.OFF_HAND));
            assertTrue(DogArmorStandPlugin.isStandItem(player.getInventory().getItemInOffHand()));
            assertTrue(world.getEntitiesByClass(Interaction.class).isEmpty());
            assertTrue(world.getEntitiesByClass(ItemDisplay.class).isEmpty());
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void frameAndArmorHaveSeparateLifetimes() {
        var server = MockBukkit.mock();
        try {
            var plugin = MockBukkit.load(DogArmorStandPlugin.class);
            var world = new WorldMock() {
                @Override
                public <T extends Entity> T spawn(Location loc, Class<T> type, Consumer<? super T> init) {
                    if (type != Wolf.class) return super.spawn(loc, type, init);
                    // These two setters are still missing from MockBukkit 4.134.1.
                    var wolf = new WolfMock(server, UUID.randomUUID()) {
                        @Override public void setCanPickupItems(boolean value) { assertFalse(value); }
                        @Override public void setBodyYaw(float yaw) { assertEquals(90f, yaw); }
                    };
                    wolf.setLocation(loc);
                    init.accept(type.cast(wolf));
                    server.registerEntity(wolf);
                    return type.cast(wolf);
                }
            };
            server.addWorld(world);
            var player = server.addPlayer();
            var support = world.getBlockAt(5, 65, 5);
            var floor = (Slab) Material.COBBLESTONE_SLAB.createBlockData();
            floor.setType(Slab.Type.BOTTOM);
            support.setBlockData(floor);
            assertTrue(StandManager.supported(support));
            var stands = new StandManager(plugin);
            player.getInventory().setItemInMainHand(DogArmorStandPlugin.standItem());
            assertTrue(stands.create(support, 90, ItemStack.empty(), player, EquipmentSlot.HAND));
            var root = world.getEntitiesByClass(Interaction.class).iterator().next();
            var stand = stands.find(root);
            assertEquals(1, world.getEntitiesByClass(ItemDisplay.class).size());
            assertEquals(0, world.getEntitiesByClass(Wolf.class).size());
            assertTrue(root.isPersistent());
            assertFalse(stand.occupied());
            player.getInventory().setItemInMainHand(ItemStack.empty());
            var armor = ItemStack.of(Material.WOLF_ARMOR);
            assertTrue(stand.insert(armor));
            assertFalse(stand.insert(armor));
            var wolf = world.getEntitiesByClass(Wolf.class).iterator().next();
            assertTrue(wolf.isInvisible());
            assertFalse(wolf.isPersistent());
            assertTrue(stand.occupied());
            stands.stop();
            assertFalse(wolf.isValid());
            assertTrue(root.isValid());
            stands = new StandManager(plugin);
            stands.start();
            stand = stands.find(root);
            assertTrue(stand.occupied());
            assertEquals(1, world.getEntitiesByClass(Wolf.class).size());
            stand.take(player);
            assertFalse(stand.occupied());
            assertEquals(Material.WOLF_ARMOR, player.getInventory().getItemInMainHand().getType());
            assertTrue(world.getEntitiesByClass(Wolf.class).isEmpty());
            stand.destroy(false);
            assertFalse(root.isValid());
            // 0.1.10 stored its original item on a visible wolf 0.625 blocks above the support.
            var legacy = world.spawn(StandManager.base(support, 90).add(0, 0.625, 0), Wolf.class, old -> {
                old.getPersistentDataContainer().set(DogArmorStandPlugin.MARKER, PersistentDataType.BYTE, (byte) 1);
                old.getPersistentDataContainer().set(DogArmorStandPlugin.key("support_y"), PersistentDataType.INTEGER, 65);
                old.getEquipment().setItem(EquipmentSlot.BODY, armor);
            });
            legacy.setRotation(90, 0);
            var migrated = new StandManager(plugin);
            migrated.start();
            assertFalse(legacy.isValid());
            assertEquals(1, world.getEntitiesByClass(Interaction.class).size());
            var replacement = world.getEntitiesByClass(Interaction.class).iterator().next();
            assertTrue(migrated.find(replacement).occupied());
            assertEquals(1, world.getEntitiesByClass(Wolf.class).size());
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void enableRegistersRecipeForNewPlayers() {
        var server = MockBukkit.mock();
        try {
            MockBukkit.load(DogArmorStandPlugin.class);
            var recipe = assertInstanceOf(ShapedRecipe.class, server.getRecipe(DogArmorStandPlugin.MODEL));
            assertArrayEquals(new String[]{"STI", "CCC"}, recipe.getShape());
            assertEquals(Material.COBBLESTONE_SLAB, recipe.getIngredientMap().get('C').getType());
            assertTrue(DogArmorStandPlugin.isStandItem(recipe.getResult()));
            assertEquals(DogArmorStandPlugin.MODEL, recipe.getResult().getItemMeta().getItemModel());
            var player = server.addPlayer();
            assertTrue(player.hasDiscoveredRecipe(DogArmorStandPlugin.MODEL));
        } finally {
            MockBukkit.unmock();
        }
    }
}
