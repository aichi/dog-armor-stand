package org.skliba.dogarmorstand.paper;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Slab;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import java.util.UUID;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DogArmorStandPlugin extends JavaPlugin implements Listener {
    private NamespacedKey standTag;
    private NamespacedKey displayTag;
    private NamespacedKey modelKey;
    private NamespacedKey recipeKey;
    private NamespacedKey supportXKey;
    private NamespacedKey supportYKey;
    private NamespacedKey supportZKey;
    private NamespacedKey legacyArmorKey;

    @Override
    public void onEnable() {
        standTag = new NamespacedKey(this, "dog_stand");
        displayTag = new NamespacedKey(this, "dog_stand_display");
        modelKey = new NamespacedKey("dogarmorstand", "dog_armor_stand");
        recipeKey = new NamespacedKey(this, "dog_armor_stand");
        supportXKey = new NamespacedKey(this, "support_x");
        supportYKey = new NamespacedKey(this, "support_y");
        supportZKey = new NamespacedKey(this, "support_z");
        legacyArmorKey = new NamespacedKey(this, "wolf_armor");
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, standItem());
        recipe.shape("STI", "CCC");
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('T', Material.STICK);
        recipe.setIngredient('I', Material.IRON_INGOT);
        recipe.setIngredient('C', Material.COBBLESTONE_SLAB);
        getServer().addRecipe(recipe);
        getServer().getOnlinePlayers().forEach(player -> player.discoverRecipe(recipeKey));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("give") && sender instanceof Player player) {
            player.getInventory().addItem(standItem()).values().forEach(item ->
                    player.getWorld().dropItemNaturally(player.getLocation(), item));
            return true;
        }
        return false;
    }

    private ItemStack standItem() {
        ItemStack item = new ItemStack(Material.ARMOR_STAND);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(modelKey);
        meta.setDisplayName("Dog Armor Stand");
        meta.getPersistentDataContainer().set(standTag, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onPlace(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack held = event.getItem();
        if (held == null || !held.hasItemMeta()
                || !held.getItemMeta().getPersistentDataContainer().has(standTag, PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        if (event.getBlockFace() != BlockFace.UP) return;

        Block support = event.getClickedBlock();
        double supportTop = support.getY() + 1.0;
        if (support.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.BOTTOM) {
            supportTop -= 0.5;
        }
        // Wolf entity positioning renders its feet half a block below the expected stand surface.
        // Keep the entity hitbox and body half a block higher, while placing the base model on the support.
        double standOffset = 0.625;
        var target = support.getLocation().add(0.5, supportTop - support.getY() + standOffset, 0.5);
        Wolf stand = target.getWorld().spawn(target, Wolf.class, entity -> {
            entity.setAdult();
            entity.setAgeLock(true);
            entity.setAI(false);
            entity.setAware(false);
            entity.setCanPickupItems(false);
            entity.setGravity(false);
            entity.setSilent(true);
            entity.setPersistent(true);
            var data = entity.getPersistentDataContainer();
            data.set(standTag, PersistentDataType.BYTE, (byte) 1);
            data.set(supportXKey, PersistentDataType.INTEGER, support.getX());
            data.set(supportYKey, PersistentDataType.INTEGER, support.getY());
            data.set(supportZKey, PersistentDataType.INTEGER, support.getZ());
        });
        var baseLocation = target.clone().subtract(0, standOffset, 0);
        target.getWorld().spawn(baseLocation, ItemDisplay.class, entity -> {
            entity.setItemStack(modelItem("dog_armor_stand_base"));
            entity.setTransformation(new org.bukkit.util.Transformation(
                    new org.joml.Vector3f(0.0F, 0.0F, 0.0F), new org.joml.Quaternionf(),
                    new org.joml.Vector3f(1.0F, 1.0F, 1.0F), new org.joml.Quaternionf()));
            entity.setPersistent(true);
            entity.getPersistentDataContainer().set(displayTag, PersistentDataType.STRING, stand.getUniqueId().toString());
        });
        stand.setRotation(event.getPlayer().getLocation().getYaw(), 0);
        if (!event.getPlayer().getGameMode().name().equals("CREATIVE")) held.subtract();
    }

    @EventHandler
    public void onStandUse(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        if (!isStand(entity)) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack wornArmor = getStandArmor(entity);
        if (held.getType() == Material.WOLF_ARMOR && wornArmor.isEmpty()) {
            setStandArmor(entity, held.clone());
            if (!player.getGameMode().name().equals("CREATIVE")) held.subtract();
        } else if (held.getType().isAir()) {
            if (!wornArmor.isEmpty()) {
                setStandArmor(entity, new ItemStack(Material.AIR));
                player.getInventory().addItem(wornArmor).values().forEach(item ->
                        player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipe(recipeKey);
        String resourcePackUrl = getConfig().getString("resource-pack-url", "").trim();
        if (!resourcePackUrl.isEmpty()) {
            event.getPlayer().setResourcePack(resourcePackUrl);
        }
    }

    private boolean isStand(Entity entity) {
        return (entity instanceof Wolf || entity instanceof ArmorStand)
                && entity.getPersistentDataContainer().has(standTag, PersistentDataType.BYTE);
    }

    private ItemStack getStandArmor(Entity stand) {
        if (stand instanceof Wolf wolf) {
            return wolf.getEquipment().getItem(EquipmentSlot.BODY);
        }
        byte[] serialized = stand.getPersistentDataContainer().get(legacyArmorKey, PersistentDataType.BYTE_ARRAY);
        return serialized == null ? new ItemStack(Material.AIR) : ItemStack.deserializeBytes(serialized);
    }

    private void setStandArmor(Entity stand, ItemStack armor) {
        if (stand instanceof Wolf wolf) {
            wolf.getEquipment().setItem(EquipmentSlot.BODY, armor);
            return;
        }
        var data = stand.getPersistentDataContainer();
        if (armor.isEmpty()) data.remove(legacyArmorKey);
        else data.set(legacyArmorKey, PersistentDataType.BYTE_ARRAY, armor.serializeAsBytes());
        removeDisplays(stand);
        spawnLegacyStandDisplay(stand);
    }

    private void spawnLegacyStandDisplay(Entity stand) {
        stand.getWorld().spawn(stand.getLocation(), ItemDisplay.class, display -> {
            display.setItemStack(modelItem("dog_armor_stand"));
            display.getPersistentDataContainer().set(displayTag, PersistentDataType.STRING, stand.getUniqueId().toString());
        });
    }

    private void removeDisplays(Entity stand) {
        for (Entity entity : stand.getNearbyEntities(1, 2, 1)) {
            String owner = entity.getPersistentDataContainer().get(displayTag, PersistentDataType.STRING);
            if (stand.getUniqueId().toString().equals(owner)) entity.remove();
        }
    }

    private ItemStack modelItem(String model) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("dogarmorstand", model));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onBreak(PrePlayerAttackEntityEvent event) {
        Entity stand = resolveStand(event.getAttacked());
        if (stand == null) return;
        event.setCancelled(true);
        removeStand(stand, event.getPlayer().getGameMode() != org.bukkit.GameMode.CREATIVE);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(EntityDamageByEntityEvent event) {
        Entity stand = resolveStand(event.getEntity());
        if (stand == null || !(event.getDamager() instanceof Player)) return;
        event.setCancelled(true);
        Player player = (Player) event.getDamager();
        removeStand(stand, player.getGameMode() != org.bukkit.GameMode.CREATIVE);
    }

    private Entity resolveStand(Entity hit) {
        if (isStand(hit)) return hit;
        String owner = hit.getPersistentDataContainer().get(displayTag, PersistentDataType.STRING);
        if (owner == null) return null;
        try {
            Entity stand = hit.getWorld().getEntity(UUID.fromString(owner));
            return stand != null && isStand(stand) ? stand : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSupportBreak(BlockBreakEvent event) {
        Block support = event.getBlock();
        for (Entity entity : support.getWorld().getNearbyEntities(support.getLocation().add(0.5, 1.0, 0.5), 1.5, 2.0, 1.5)) {
            if (!isStand(entity)) continue;
            var data = entity.getPersistentDataContainer();
            if (entity instanceof Wolf) {
                Integer x = data.get(supportXKey, PersistentDataType.INTEGER);
                Integer y = data.get(supportYKey, PersistentDataType.INTEGER);
                Integer z = data.get(supportZKey, PersistentDataType.INTEGER);
                if (x != null && y != null && z != null
                        && x == support.getX() && y == support.getY() && z == support.getZ()) {
                    removeStand(entity, event.getPlayer().getGameMode() != org.bukkit.GameMode.CREATIVE);
                }
            } else if (entity instanceof ArmorStand
                    && Math.floor(entity.getLocation().getX()) == support.getX()
                    && Math.floor(entity.getLocation().getZ()) == support.getZ()
                    && entity.getLocation().getY() >= support.getY()
                    && entity.getLocation().getY() <= support.getY() + 1.5) {
                removeStand(entity, event.getPlayer().getGameMode() != org.bukkit.GameMode.CREATIVE);
            }
        }
    }

    private void removeStand(Entity stand, boolean dropItems) {
        if (dropItems) {
            ItemStack armor = getStandArmor(stand);
            if (!armor.isEmpty()) stand.getWorld().dropItemNaturally(stand.getLocation(), armor);
            stand.getWorld().dropItemNaturally(stand.getLocation(), standItem());
        }
        removeDisplays(stand);
        stand.remove();
    }
}
