package ru.magmaworld.mystic;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Barrel;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import java.io.File;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class MysticPlugin extends JavaPlugin implements Listener {
    public Location center;
    public final List<Location> barrels = new ArrayList<>();
    public final List<UUID> holoIds = new ArrayList<>();
    public EditSession session;
    public String rarity = "common";
    public boolean locked = true;
    public int timer = 0;
    public final List<String> rarities = List.of("common", "epic", "legendary", "donate");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        new File(getDataFolder(), "schematics").mkdirs();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new LootGui(this), this);
        getServer().getPluginManager().registerEvents(new EventsGui(this), this);
        new BukkitRunnable() {
            @Override
            public void run() {
                if (center != null) {
                    if (locked) {
                        if (--timer > 0) updateHolos("&6&lМАГМАТИЧЕСКИЙ ТАЙНИК\n&7Редкость: " + rarityName(rarity) + "\n&fОткроется через: &e" + fmt(timer));
                        else {
                            locked = false;
                            LootGui.fillBarrels(MysticPlugin.this);
                            updateHolos("&6&lМАГМАТИЧЕСКИЙ ТАЙНИК\n&7Редкость: " + rarityName(rarity) + "\n&a&lОТКРЫТ!");
                            Bukkit.broadcast(color("&d⚡ Ивенты &8» &fМагматический тайник (" + rarityName(rarity) + "&f) &aоткрылся&f!"));
                            center.getWorld().playSound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.2f);
                        }
                    } else if (--timer <= -300) {
                        cleanup();
                        Bukkit.broadcast(color("&d⚡ Ивенты &8» &7Магматический тайник исчез."));
                    }
                }
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    @Override public void onDisable() { cleanup(); }
    public Component color(String s) { return LegacyComponentSerializer.legacySection().deserialize(s.replace("&", "§")); }
    public String rarityName(String r) {
        return switch (r.toLowerCase()) {
            case "epic" -> "&5Эпический";
            case "legendary" -> "&6Легендарный";
            case "donate" -> "&cДонатный";
            default -> "&fОбычный";
        };
    }

    public void spawnEvent(String forced) {
        cleanup();
        World w = Bukkit.getWorld("world");
        if (w == null) return;
        int roll = ThreadLocalRandom.current().nextInt(100);
        rarity = (forced != null && rarities.contains(forced.toLowerCase())) ? forced.toLowerCase()
                : (roll < 45 ? "common" : roll < 75 ? "epic" : roll < 92 ? "legendary" : "donate");

        Location loc = null;
        for (int i = 0; i < 30; i++) {
            int x = ThreadLocalRandom.current().nextInt(-2000, 2000), z = ThreadLocalRandom.current().nextInt(-2000, 2000);
            int y = w.getHighestBlockYAt(x, z);
            if (!w.getBlockAt(x, y, z).isLiquid() && w.getBlockAt(x, y, z).getType().isSolid()) { loc = new Location(w, x, y + 1, z); break; }
        }
        if (loc == null) return;
        center = loc; locked = true; timer = 300;
        loc.getChunk().setForceLoaded(true);

        String coordsText = loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ() + " (" + rarityName(rarity).replaceAll("&.", "") + ")";
        System.setProperty("magmaevents.last_coords", coordsText);

        File[] files = new File(getDataFolder(), "schematics").listFiles((d, n) -> n.endsWith(".schem") || n.endsWith(".schematic"));
        if (files != null && files.length > 0) session = SchematicHelper.paste(files[ThreadLocalRandom.current().nextInt(files.length)], loc, barrels, getLogger());
        if (barrels.isEmpty()) { loc.getBlock().setType(Material.BARREL); barrels.add(loc); }

        for (Location c : barrels) {
            TextDisplay td = w.spawn(c.clone().add(0.5, 1.5, 0.5), TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(true);
                d.text(color("&6&lМАГМАТИЧЕСКИЙ ТАЙНИК\n&7Редкость: " + rarityName(rarity) + "\n&fОткроется через: &e05:00"));
            });
            holoIds.add(td.getUniqueId());
        }
    }
    
