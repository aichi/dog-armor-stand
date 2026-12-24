package org.skliba.dogarmorstand.paper;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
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
    private NamespacedKey armorTag;
    private NamespacedKey modelKey;
    private NamespacedKey recipeKey;

    @Override
    public void onEnable() {
        standTag = new NamespacedKey(this, "dog_stand");
        displayTag = new NamespacedKey(this, "dog_stand_display");
        armorTag = new NamespacedKey(this, "wolf_armor");
        modelKey = new NamespacedKey("dogarmorstand", "dog_armor_stand");
        recipeKey = new NamespacedKey(this, "dog_armor_stand");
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
        var target = event.getClickedBlock().getRelative(event.getBlockFace()).getLocation().add(0.5, 0, 0.5);
        ArmorStand stand = target.getWorld().spawn(target, ArmorStand.class, entity -> {
            entity.setInvisible(true);
            entity.setMarker(false);
            entity.setBasePlate(false);
            entity.setArms(false);
            entity.setGravity(false);
            entity.setPersistent(true);
            entity.getPersistentDataContainer().set(standTag, PersistentDataType.BYTE, (byte) 1);
        });
        ItemDisplay display = target.getWorld().spawn(target, ItemDisplay.class, entity -> {
            entity.setItemStack(modelItem("dog_armor_stand"));
            entity.setPersistent(true);
            entity.getPersistentDataContainer().set(displayTag, PersistentDataType.STRING, stand.getUniqueId().toString());
        });
        stand.setRotation(event.getPlayer().getLocation().getYaw(), 0);
        if (!event.getPlayer().getGameMode().name().equals("CREATIVE")) held.subtract();
    }

    @EventHandler
    public void onStandUse(PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof ArmorStand stand)
                || !stand.getPersistentDataContainer().has(standTag, PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType() == Material.WOLF_ARMOR && !stand.getPersistentDataContainer().has(armorTag)) {
            stand.getPersistentDataContainer().set(armorTag, PersistentDataType.BYTE_ARRAY, held.serializeAsBytes());
            ItemDisplay armorDisplay = stand.getWorld().spawn(stand.getLocation().add(0, 0.45, 0), ItemDisplay.class,
                    display -> display.setItemStack(held.clone()));
            armorDisplay.getPersistentDataContainer().set(displayTag, PersistentDataType.STRING, stand.getUniqueId().toString());
            if (!player.getGameMode().name().equals("CREATIVE")) held.subtract();
        } else if (held.getType().isAir()) {
            byte[] data = stand.getPersistentDataContainer().get(armorTag, PersistentDataType.BYTE_ARRAY);
            if (data != null) {
                ItemStack armor = ItemStack.deserializeBytes(data);
                stand.getPersistentDataContainer().remove(armorTag);
                player.getInventory().addItem(armor).values().forEach(item ->
                        player.getWorld().dropItemNaturally(player.getLocation(), item));
                removeDisplays(stand);
                spawnStandDisplay(stand);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipe(recipeKey);
    }

    private void spawnStandDisplay(ArmorStand stand) {
        stand.getWorld().spawn(stand.getLocation(), ItemDisplay.class, display -> {
            display.setItemStack(modelItem("dog_armor_stand"));
            display.getPersistentDataContainer().set(displayTag, PersistentDataType.STRING, stand.getUniqueId().toString());
        });
    }

    private void removeDisplays(ArmorStand stand) {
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
    public void onBreak(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand)
                || !stand.getPersistentDataContainer().has(standTag, PersistentDataType.BYTE)
                || !(event.getDamager() instanceof Player)) return;
        event.setCancelled(true);
        byte[] data = stand.getPersistentDataContainer().get(armorTag, PersistentDataType.BYTE_ARRAY);
        if (data != null) stand.getWorld().dropItemNaturally(stand.getLocation(), ItemStack.deserializeBytes(data));
        stand.getWorld().dropItemNaturally(stand.getLocation(), standItem());
        removeDisplays(stand);
        stand.remove();
    }
}
