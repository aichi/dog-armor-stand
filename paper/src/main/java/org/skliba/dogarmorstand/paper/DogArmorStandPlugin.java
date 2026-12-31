package org.skliba.dogarmorstand.paper;

import com.google.gson.JsonParser;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.skliba.dogarmorstand.Stand;

public class DogArmorStandPlugin extends JavaPlugin implements Listener {
    static final NamespacedKey MODEL = Objects.requireNonNull(NamespacedKey.fromString(Stand.ID));
    static final NamespacedKey MARKER = key("dog_stand"); // Also used by 0.1.x items and entities.
    private ResourcePackRequest pack;
    private StandManager stands;

    static NamespacedKey key(String path) {
        return Objects.requireNonNull(NamespacedKey.fromString(Stand.NAMESPACE + ":" + path));
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        pack = configuredPack();
        registerRecipe();
        stands = new StandManager(this);
        var manager = getServer().getPluginManager();
        manager.registerEvents(this, this);
        manager.registerEvents(stands, this);
        manager.registerEvents(new StandEvents(this, stands), this);
        stands.start();
    }

    @Override
    public void onDisable() {
        if (stands != null) {
            stands.stop();
            var recipe = getServer().getRecipe(MODEL);
            if (recipe != null && isStandItem(recipe.getResult())) getServer().removeRecipe(MODEL);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("give") || !(sender instanceof Player player)) return false;
        player.getInventory().addItem(standItem()).values().forEach(item ->
                player.getWorld().dropItemNaturally(player.getLocation(), item));
        return true;
    }

    static ItemStack standItem() {
        ItemStack item = ItemStack.of(Material.ARMOR_STAND);
        item.editMeta(meta -> {
            meta.setItemModel(MODEL);
            meta.customName(Component.translatable(Stand.TRANSLATION, "Dog Armor Stand"));
            meta.getPersistentDataContainer().set(MARKER, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    static boolean isStandItem(ItemStack item) {
        return item != null && item.getType() == Material.ARMOR_STAND
                && item.getPersistentDataContainer().getOrDefault(MARKER, PersistentDataType.BYTE, (byte) 0) == 1;
    }

    private void registerRecipe() {
        var existing = getServer().getRecipe(MODEL);
        if (existing != null && !isStandItem(existing.getResult())) {
            throw new IllegalStateException("Recipe id already occupied: " + MODEL);
        }
        if (existing == null) {
            // Package the very same recipe that Minecraft loads on Fabric.
            var stream = Objects.requireNonNull(getResource(Stand.PATH + ".json"));
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                var recipe = new ShapedRecipe(MODEL, standItem());
                recipe.shape(json.getAsJsonArray("pattern").asList().stream()
                        .map(row -> row.getAsString()).toArray(String[]::new));
                json.getAsJsonObject("key").entrySet().forEach(entry -> {
                    String id = entry.getValue().getAsString();
                    recipe.setIngredient(entry.getKey().charAt(0), Objects.requireNonNull(Material.matchMaterial(id), id));
                });
                recipe.setGroup("");
                recipe.setCategory(CraftingBookCategory.MISC);
                if (!getServer().addRecipe(recipe)) throw new IllegalStateException("Could not register " + MODEL);
                getLogger().info("Registered recipe " + MODEL);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot load recipe " + MODEL, e);
            }
        }
        getServer().getOnlinePlayers().forEach(this::unlock);
    }

    private void unlock(Player player) {
        if (!player.hasDiscoveredRecipe(MODEL) && !player.discoverRecipe(MODEL)
                && !player.hasDiscoveredRecipe(MODEL)) {
            getLogger().warning("Recipe " + MODEL + " was not unlocked for " + player.getName());
        }
    }

    @EventHandler
    public void reload(ServerResourcesReloadedEvent event) {
        getServer().getScheduler().runTask(this, this::registerRecipe);
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        unlock(event.getPlayer());
        if (pack != null) event.getPlayer().sendResourcePacks(pack);
    }

    ResourcePackRequest configuredPack() {
        if (!getConfig().getBoolean("resource-pack-enabled", true)) return null;
        String url = getConfig().getString("resource-pack-url", "").trim();
        String hash = getConfig().getString("resource-pack-sha1", "").trim().toLowerCase(Locale.ROOT);
        try {
            if (url.isEmpty()) {
                var metadata = new Properties();
                try (var stream = getResource("release-pack.properties")) {
                    if (stream == null) throw new IOException("Missing release-pack.properties");
                    metadata.load(stream);
                }
                url = metadata.getProperty("url", "");
                hash = metadata.getProperty("sha1", "");
                if (hash.isEmpty()) throw new IOException("Missing release pack SHA-1");
            }
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || !hash.matches("([0-9a-f]{40})?")) {
                throw new IllegalArgumentException();
            }
            UUID id = UUID.nameUUIDFromBytes(Stand.ID.getBytes(StandardCharsets.UTF_8));
            return ResourcePackRequest.resourcePackRequest().replace(false)
                    .packs(ResourcePackInfo.resourcePackInfo(id, uri, hash))
                    .required(getConfig().getBoolean("resource-pack-required")).build();
        } catch (IOException | IllegalArgumentException ex) {
            getLogger().warning("Pack delivery disabled: check release-pack.properties or custom HTTPS URL and SHA-1 in config.yml");
            return null;
        }
    }
}
