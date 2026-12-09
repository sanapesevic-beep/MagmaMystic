package ru.magmaworld.mystic;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class MysticPlugin extends JavaPlugin implements Listener {
    private Location center;
    private final List<Location> chests = new ArrayList<>();
    private final List<TextDisplay> holos = new ArrayList<>();
    private EditSession session;
    private String rarity = "common";
    private boolean locked = true;
    private int cooldown = 1800, timer = 0;
    private final List<String> rarities = List.of("common", "epic", "legendary", "donate");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        new File(getDataFolder(), "schematics").mkdirs();
        getServer().getPluginManager().registerEvents(this, this);
        new BukkitRunnable() {
            @Override
            public void run() {
                if (center != null) {
                    if (locked) {
                        if (--timer > 0) updateHolos("&d&lМИСТИЧЕСКИЙ СУНДУК\n&7Редкость: " + rarityName(rarity) + "\n&fОткроется через: &c" + fmt(timer));
                        else {
                            locked = false;
                            fillChests();
                            updateHolos("&d&lМИСТИЧЕСКИЙ СУНДУК\n&7Редкость: " + rarityName(rarity) + "\n&a&lОТКРЫТ!");
                            Bukkit.broadcast(color("&d[Ивенты] &fМистический сундук (" + rarityName(rarity) + "&f) &aоткрылся&f!"));
                            center.getWorld().playSound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.2f);
                        }
                    } else if (--timer <= -300) {
                        cleanup();
                        Bukkit.broadcast(color("&d[Ивенты] &fМистический сундук исчез."));
                    }
                    return;
                }
                if (--cooldown <= 0) { spawnEvent(null); cooldown = 1800; }
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    @Override public void onDisable() { cleanup(); }
    public Component color(String s) { return LegacyComponentSerializer.legacySection().deserialize(s.replace("&", "§")); }
    public String rarityName(String r) {
        return switch (r.toLowerCase()) {
            case "epic" -> "&5&lЭПИЧЕСКИЙ";
            case "legendary" -> "&6&lЛЕГЕНДАРНЫЙ";
            case "donate" -> "&c&lДОНАТНЫЙ";
            default -> "&f&lОБЫЧНЫЙ";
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

        File[] files = new File(getDataFolder(), "schematics").listFiles((d, n) -> n.endsWith(".schem") || n.endsWith(".schematic"));
        if (files != null && files.length > 0) session = SchematicHelper.paste(files[ThreadLocalRandom.current().nextInt(files.length)], loc, chests, getLogger());
        if (chests.isEmpty()) { loc.getBlock().setType(Material.CHEST); chests.add(loc); }

        for (Location c : chests) {
            holos.add(w.spawn(c.clone().add(0.5, 1.5, 0.5), TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.text(color("&d&lМИСТИЧЕСКИЙ СУНДУК\n&7Редкость: " + rarityName(rarity) + "\n&fОткроется через: &c05:00"));
            }));
        }
        Bukkit.broadcast(color("&d[Ивенты] &fМистический сундук (" + rarityName(rarity) + "&f, шт: " + chests.size() + ") на &c" + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ()));
    }

    private void updateHolos(String t) { Component c = color(t); holos.forEach(h -> { if (h != null && h.isValid()) h.text(c); }); }
    private void cleanup() {
        holos.forEach(h -> { if (h != null) h.remove(); }); holos.clear();
        chests.forEach(l -> l.getBlock().setType(Material.AIR)); chests.clear();
        if (session != null && center != null) {
            try (EditSession u = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(center.getWorld()))) { session.undo(u); } catch (Exception ignored) {}
            session = null;
        }
        center = null;
    }

    private void fillChests() {
        ConfigurationSection sec = getConfig().getConfigurationSection("loot." + rarity);
        if (sec == null) return;
        for (Location c : chests) {
            if (!(c.getBlock().getState() instanceof Chest ch)) continue;
            Inventory inv = ch.getBlockInventory(); inv.clear();
            List<Integer> slots = new ArrayList<>(); for (int i = 0; i < 27; i++) slots.add(i);
            for (String k : sec.getKeys(false)) {
                if (slots.isEmpty()) break;
                ItemStack it = sec.getItemStack(k + ".item");
                if (it != null && ThreadLocalRandom.current().nextDouble(100) < sec.getDouble(k + ".chance", 50))
                    inv.setItem(slots.remove(ThreadLocalRandom.current().nextInt(slots.size())), it.clone());
            }
        }
    }

    @EventHandler public void onOpen(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && chests.contains(e.getClickedBlock().getLocation()) && locked) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(color("&d[Ивенты] &cЗакрыто! Осталось: &e" + fmt(timer)));
        }
    }
    private boolean prot(Location l) { return center != null && l.getWorld().equals(center.getWorld()) && l.distanceSquared(center) <= 400; }
    @EventHandler public void onBreak(BlockBreakEvent e) { if (prot(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { if (prot(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onExp(EntityExplodeEvent e) { e.blockList().removeIf(b -> prot(b.getLocation())); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String l, String[] a) {
        if (a.length == 0) { s.sendMessage(color("&e/mystic start [common|epic|legendary|donate] | addloot <редкость> <шанс> | stop")); return true; }
        if (a[0].equalsIgnoreCase("start")) { spawnEvent(a.length >= 2 ? a[1] : null); cooldown = 1800; }
        else if (a[0].equalsIgnoreCase("stop")) { cleanup(); s.sendMessage(color("&aОстановлено.")); }
        else if (a[0].equalsIgnoreCase("addloot") && s instanceof Player p && a.length >= 3 && rarities.contains(a[1].toLowerCase())) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) { p.sendMessage(color("&cВозьмите предмет в руку!")); return true; }
            String path = "loot." + a[1].toLowerCase() + "." + UUID.randomUUID().toString().substring(0, 8);
            getConfig().set(path + ".chance", Double.parseDouble(a[2]));
            getConfig().set(path + ".item", hand);
            saveConfig();
            p.sendMessage(color("&aДобавлено в " + rarityName(a[1]) + " &a(" + a[2] + "%)"));
        }
        return true;
    }
    private String fmt(int s) { return String.format("%02d:%02d", s / 60, s % 60); }
                }
