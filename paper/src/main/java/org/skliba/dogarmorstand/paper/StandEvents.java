package org.skliba.dogarmorstand.paper;

import java.util.Collection;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.skliba.dogarmorstand.Stand;

final class StandEvents implements Listener {
    private final DogArmorStandPlugin plugin;
    private final StandManager stands;

    StandEvents(DogArmorStandPlugin plugin, StandManager stands) {
        this.plugin = plugin;
        this.stands = stands;
    }

    private static boolean allowed(Player player) {
        return (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.CREATIVE)
                && player.hasPermission("dogarmorstand.use");
    }

    private static void consume(Player player, EquipmentSlot hand) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            var inventory = player.getInventory();
            inventory.setItem(hand, inventory.getItem(hand).subtract());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void place(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !DogArmorStandPlugin.isStandItem(event.getItem())) return;
        boolean denied = event.useInteractedBlock() == Event.Result.DENY || event.useItemInHand() == Event.Result.DENY;
        event.setCancelled(true); // Never let either hand place a vanilla armor stand.
        Player player = event.getPlayer();
        if (denied || !allowed(player) || event.getBlockFace() != BlockFace.UP) return;
        Block support = event.getClickedBlock();
        if (support == null || !StandManager.supported(support)) return;
        float yaw = player.getLocation().getYaw();
        Location loc = StandManager.base(support, yaw);
        if (loc.getY() + 1.125 > loc.getWorld().getMaxHeight() || !loc.getWorld().getWorldBorder().isInside(loc)) return;
        if (!support.getRelative(BlockFace.UP).isPassable() || !loc.clone().add(0, 1.1, 0).getBlock().isPassable()) return;
        BoundingBox space = BoundingBox.of(loc.clone().add(0, 0.5625, 0), 0.49, 0.5625, 0.49);
        if (!loc.getWorld().getNearbyEntities(space, e -> e instanceof Interaction || e instanceof LivingEntity).isEmpty()) return;
        if (stands.create(support, yaw, ItemStack.empty(), player, event.getHand())) consume(player, event.getHand());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void use(PlayerInteractEntityEvent event) {
        Entity target = event.getRightClicked();
        if (!StandManager.marked(target) && !StandManager.view(target)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        var stand = stands.find(target);
        if (stand == null || !allowed(player)) return;
        EquipmentSlot hand = event.getHand();
        ItemStack held = player.getInventory().getItem(hand);
        switch (Stand.action(stand.occupied(), held.getType() == Material.WOLF_ARMOR,
                hand == EquipmentSlot.HAND && held.isEmpty())) {
            case INSERT -> {
                if (stand.insert(held)) consume(player, hand);
            }
            case TAKE -> stand.take(player);
            case NONE -> { }
        }
    }

    // Paper emits an EntityDamageByEntityEvent for Interaction.skipAttackInteraction.
    // Wait for the protection plugins instead of breaking it in PrePlayerAttackEntityEvent.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        Entity target = event.getEntity();
        if (!StandManager.marked(target) && !StandManager.view(target)) return;
        event.setCancelled(true);
        var stand = stands.find(target);
        if (stand != null && event instanceof EntityDamageByEntityEvent attack
                && attack.getDamager() instanceof Player player && allowed(player)
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            stand.destroy(player.getGameMode() != GameMode.CREATIVE);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void supportBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        for (var root : nearby(block)) {
            var stand = stands.find(root);
            if (stand == null || !stand.on(block)) continue;
            boolean survival = event.getPlayer().getGameMode() != GameMode.CREATIVE;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (root.isValid() && !StandManager.supported(block)) stand.destroy(survival);
            });
        }
    }

    private static Collection<Interaction> nearby(Block block) {
        return block.getWorld().getNearbyEntitiesByType(Interaction.class,
                block.getLocation().clone().add(0.5, 0.5, 0.5), 0.49, 1.5, 0.49, StandManager::marked);
    }

    private boolean occupied(Block block) {
        for (var root : nearby(block)) {
            var stand = stands.find(root);
            if (stand != null && (stand.on(block) || root.getBoundingBox().overlaps(BoundingBox.of(block)))) return true;
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void blockPlacement(BlockPlaceEvent event) {
        if (occupied(event.getBlockPlaced())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void extend(BlockPistonExtendEvent event) {
        if (occupied(event.getBlock().getRelative(event.getDirection()))
                || event.getBlocks().stream().anyMatch(b -> occupied(b) || occupied(b.getRelative(event.getDirection())))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void retract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::occupied)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void dispense(BlockDispenseEvent event) {
        if (DogArmorStandPlugin.isStandItem(event.getItem())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void equip(BlockDispenseArmorEvent event) {
        if (StandManager.view(event.getTargetEntity())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void leash(PlayerLeashEntityEvent event) {
        if (StandManager.view(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void mount(EntityMountEvent event) {
        if (StandManager.view(event.getEntity()) || StandManager.view(event.getMount())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void target(EntityTargetEvent event) {
        if (event.getTarget() != null && StandManager.view(event.getTarget())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void death(EntityDeathEvent event) {
        if (StandManager.view(event.getEntity())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }
}
