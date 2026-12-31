package org.skliba.dogarmorstand.paper;

import static org.skliba.dogarmorstand.paper.DogArmorStandPlugin.MARKER;
import static org.skliba.dogarmorstand.paper.DogArmorStandPlugin.key;
import static org.skliba.dogarmorstand.paper.DogArmorStandPlugin.standItem;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.skliba.dogarmorstand.Stand;

/** Only the Interaction is saved. Its UUID owns the disposable display and armor view. */
final class StandManager implements Listener {
    private static final NamespacedKey SUPPORT_Y = key("support_y");
    private static final NamespacedKey ARMOR = key("wolf_armor");
    private static final NamespacedKey SCHEMA = key("schema");
    private static final NamespacedKey OWNER = key("dog_stand_display");
    private final DogArmorStandPlugin plugin;
    private final Map<UUID, Loaded> loaded = new HashMap<>();

    StandManager(DogArmorStandPlugin plugin) { this.plugin = plugin; }

    void start() {
        for (var world : plugin.getServer().getWorlds()) {
            restore(world.getEntitiesByClasses(Interaction.class, Wolf.class, ArmorStand.class, ItemDisplay.class));
        }
        // Catches non-player changes (fire, explosions, world editing) and removed views.
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (var stand : List.copyOf(loaded.values())) stand.check();
        }, 40, 40);
    }

    void stop() {
        for (var stand : List.copyOf(loaded.values())) stand.clearViews();
        loaded.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void load(EntitiesLoadEvent event) {
        List<Entity> entities = event.getEntities().stream().filter(e -> marked(e) || view(e)).toList();
        if (!entities.isEmpty()) plugin.getServer().getScheduler().runTask(plugin, () -> restore(entities));
    }

    @EventHandler
    public void unload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Interaction) loaded.remove(entity.getUniqueId());
        }
    }

    private void restore(Collection<? extends Entity> entities) {
        // Old persistent displays may coexist with a 0.1.x stand until migration succeeds.
        for (Entity entity : entities) {
            if (!entity.isValid() || !marked(entity) || loaded.containsKey(entity.getUniqueId())) continue;
            try {
                if (entity instanceof Interaction root) {
                    if (root.getPersistentDataContainer().getOrDefault(SCHEMA, PersistentDataType.INTEGER, 0) != 1) {
                        throw new IllegalStateException("Unsupported stand schema");
                    }
                    Loaded stand = new Loaded(root, readArmor(entity));
                    loaded.put(root.getUniqueId(), stand);
                    stand.check();
                } else if (entity instanceof Wolf || entity instanceof ArmorStand) {
                    migrate(entity);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "Preserving unreadable stand " + entity.getUniqueId(), ex);
            }
        }
        for (Entity entity : entities) {
            if (!entity.isValid() || !view(entity)) continue;
            Loaded stand = find(entity);
            if (stand != null && (entity.equals(stand.frame) || entity.equals(stand.wolf))) continue;
            Entity old = entity.getWorld().getEntity(owner(entity));
            if (old == null || !marked(old) || old instanceof Interaction) entity.remove();
        }
    }

    private static ItemStack readArmor(Entity root) {
        var data = root.getPersistentDataContainer();
        if (!data.has(ARMOR)) return ItemStack.empty();
        ItemStack armor = ItemStack.deserializeBytes(data.get(ARMOR, PersistentDataType.BYTE_ARRAY));
        if (armor.getType() != Material.WOLF_ARMOR || armor.getAmount() != 1) {
            throw new IllegalStateException("Unexpected stored armor");
        }
        return armor;
    }

    private void migrate(Entity old) {
        var data = old.getPersistentDataContainer();
        Location loc = old.getLocation();
        Block support = old.getWorld().getBlockAt(
                data.getOrDefault(key("support_x"), PersistentDataType.INTEGER, loc.getBlockX()),
                data.getOrDefault(SUPPORT_Y, PersistentDataType.INTEGER, loc.clone().subtract(0, 0.01, 0).getBlockY()),
                data.getOrDefault(key("support_z"), PersistentDataType.INTEGER, loc.getBlockZ()));
        ItemStack armor = old instanceof Wolf wolf ? wolf.getEquipment().getItem(EquipmentSlot.BODY) : readArmor(old);
        if (!armor.isEmpty() && (armor.getType() != Material.WOLF_ARMOR || armor.getAmount() != 1)) {
            throw new IllegalStateException("Unexpected legacy equipment");
        }
        if ((support.getX() >> 4) != (loc.getBlockX() >> 4) || (support.getZ() >> 4) != (loc.getBlockZ() >> 4)
                || !supported(support)) {
            plugin.getLogger().warning("Leaving legacy stand intact at " + loc);
            return;
        }
        var parts = old.getNearbyEntities(2, 3, 2).stream()
                .filter(part -> old.getUniqueId().equals(owner(part))).toList();
        if (!create(support, loc.getYaw(), armor, null, null)) {
            plugin.getLogger().warning("Migration blocked at " + loc + "; legacy stand retained");
            return;
        }
        old.remove();
        parts.forEach(Entity::remove);
    }

    static boolean marked(Entity entity) {
        return (entity instanceof Interaction || entity instanceof Wolf || entity instanceof ArmorStand)
                && entity.getPersistentDataContainer().getOrDefault(MARKER, PersistentDataType.BYTE, (byte) 0) == 1;
    }

    static boolean view(Entity entity) {
        return (entity instanceof Wolf || entity instanceof ItemDisplay) && owner(entity) != null;
    }

    private static UUID owner(Entity entity) {
        String value = entity.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING);
        if (value == null) return null;
        try { return UUID.fromString(value); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    Loaded find(Entity entity) {
        if (entity instanceof Interaction) return loaded.get(entity.getUniqueId());
        return view(entity) ? loaded.get(owner(entity)) : null;
    }

    private static boolean lowerSlab(Block block) {
        return block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.BOTTOM;
    }

    static boolean supported(Block block) {
        return lowerSlab(block) || block.getBlockData().isFaceSturdy(BlockFace.UP, BlockSupport.FULL);
    }

    static Location base(Block support, float yaw) {
        Location loc = new Location(support.getWorld(), support.getX() + 0.5,
                support.getY() + (lowerSlab(support) ? 0.5 : 1), support.getZ() + 0.5);
        loc.setYaw(Math.round(yaw / 90f) * 90f);
        return loc;
    }

    boolean create(Block support, float yaw, ItemStack armor, Player player, EquipmentSlot hand) {
        Location loc = base(support, yaw);
        Interaction root = support.getWorld().spawn(loc, Interaction.class, entity -> {
            entity.setRotation(loc.getYaw(), 0);
            entity.setInteractionWidth(1);
            entity.setInteractionHeight(1.125f);
            entity.setResponsive(true);
            entity.setPersistent(true);
            var data = entity.getPersistentDataContainer();
            data.set(MARKER, PersistentDataType.BYTE, (byte) 1);
            data.set(SCHEMA, PersistentDataType.INTEGER, 1);
            data.set(SUPPORT_Y, PersistentDataType.INTEGER, support.getY());
        });
        Loaded stand = new Loaded(root, armor);
        boolean committed = false;
        try {
            if (!root.isValid()) return false;
            if (player != null && !new EntityPlaceEvent(root, player, support, BlockFace.UP, hand).callEvent()) return false;
            stand.store(armor);
            if (!stand.ensureViews() || !root.isValid()) return false;
            if (player != null && !DogArmorStandPlugin.isStandItem(player.getInventory().getItem(hand))) return false;
            loaded.put(root.getUniqueId(), stand);
            committed = true;
            return true;
        } finally {
            if (!committed) {
                stand.clearViews();
                root.remove();
            }
        }
    }

    final class Loaded {
        private final Interaction root;
        private final int supportY;
        private ItemStack armor;
        private ItemDisplay frame;
        private Wolf wolf;
        private boolean broken;
        private boolean failed;

        Loaded(Interaction root, ItemStack armor) {
            this.root = root;
            this.armor = armor;
            supportY = root.getPersistentDataContainer().get(SUPPORT_Y, PersistentDataType.INTEGER);
        }

        private void store(ItemStack item) {
            var data = root.getPersistentDataContainer();
            if (item.isEmpty()) data.remove(ARMOR);
            else data.set(ARMOR, PersistentDataType.BYTE_ARRAY, item.serializeAsBytes());
            armor = item;
        }

        boolean occupied() { return !armor.isEmpty(); }

        boolean insert(ItemStack item) {
            if (broken || occupied() || !root.isValid() || item.getType() != Material.WOLF_ARMOR) return false;
            ItemStack one = item.asOne();
            Wolf candidate = spawnWolf(one);
            if (!candidate.isValid()) return false;
            try {
                if (broken || occupied() || !root.isValid()) return false;
                store(one);
                wolf = candidate;
                return true;
            } finally {
                if (wolf != candidate) candidate.remove();
            }
        }

        void take(Player player) {
            if (broken || !occupied() || !root.isValid() || !player.getInventory().getItemInMainHand().isEmpty()) return;
            ItemStack result = armor;
            store(ItemStack.empty());
            player.getInventory().setItemInMainHand(result);
            if (wolf != null) wolf.remove();
            wolf = null;
        }

        void destroy(boolean dropFrame) {
            if (broken || !root.isValid()) return;
            broken = true;
            loaded.remove(root.getUniqueId());
            Location loc = root.getLocation().add(0, 0.25, 0);
            clearViews();
            root.remove();
            if (occupied()) loc.getWorld().dropItemNaturally(loc, armor);
            if (dropFrame) loc.getWorld().dropItemNaturally(loc, standItem());
        }

        boolean on(Block block) {
            Location loc = root.getLocation();
            return block.getWorld().equals(loc.getWorld()) && supportY == block.getY()
                    && loc.getBlockX() == block.getX() && loc.getBlockZ() == block.getZ();
        }

        void check() {
            if (broken) return;
            if (!root.isValid()) {
                loaded.remove(root.getUniqueId());
                clearViews();
                return;
            }
            Location loc = root.getLocation();
            Block floor = root.getWorld().getBlockAt(loc.getBlockX(), supportY, loc.getBlockZ());
            if (!supported(floor) || base(floor, 0).getY() != loc.getY()) {
                destroy(true);
                return;
            }
            boolean ok = ensureViews();
            if (!ok && !failed) plugin.getLogger().warning("View blocked at " + loc + "; armor remains stored");
            failed = !ok;
        }

        private void tag(Entity entity) {
            entity.setPersistent(false);
            entity.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, root.getUniqueId().toString());
        }

        private boolean ensureViews() {
            if (frame == null || !frame.isValid()) {
                frame = root.getWorld().spawn(root.getLocation().add(0, 0.5, 0), ItemDisplay.class, display -> {
                    tag(display);
                    display.setRotation(root.getLocation().getYaw(), 0);
                    display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    display.setItemStack(standItem());
                });
            }
            if (occupied()) {
                Location target = root.getLocation().add(0, Stand.ARMOR_HEIGHT, 0);
                if (wolf != null && wolf.isValid() && (wolf.getWorld() != root.getWorld()
                        || wolf.getLocation().distanceSquared(target) > 0.001)) wolf.remove();
                if (wolf == null || !wolf.isValid()) wolf = spawnWolf(armor);
            }
            return frame.isValid() && (!occupied() || wolf.isValid());
        }

        private Wolf spawnWolf(ItemStack item) {
            Location loc = root.getLocation().add(0, Stand.ARMOR_HEIGHT, 0);
            return root.getWorld().spawn(loc, Wolf.class, entity -> {
                tag(entity);
                entity.setAdult();
                entity.setAgeLock(true);
                entity.setTamed(false);
                entity.setAI(false);
                entity.setGravity(false);
                entity.setSilent(true);
                entity.setInvulnerable(true);
                entity.setCollidable(false);
                entity.setCanPickupItems(false);
                entity.setInvisible(true);
                entity.setPersistenceRequired(true);
                entity.setRotation(loc.getYaw(), 0);
                entity.setBodyYaw(loc.getYaw());
                entity.getEquipment().setItem(EquipmentSlot.BODY, item.clone(), true);
                entity.getEquipment().setDropChance(EquipmentSlot.BODY, 0f);
            });
        }

        private void clearViews() {
            if (wolf != null) wolf.remove();
            if (frame != null) frame.remove();
        }
    }
}
