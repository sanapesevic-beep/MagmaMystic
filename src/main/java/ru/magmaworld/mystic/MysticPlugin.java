package ru.magmaworld.mystic;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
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
    public final List<String> rarities = List.of("common", "rare", "epic", "legendary");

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
                            timer = 300;
                            LootGui.fillBarrels(MysticPlugin.this);
                            updateHolos("&6&lМАГМАТИЧЕСКИЙ ТАЙНИК\n&7Редкость: " + rarityName(rarity) + "\n&a&lОТКРЫТ! &7(" + fmt(timer) + ")");
                            Bukkit.broadcast(color("&d⚡ Ивенты &8» &fМагматический тайник (" + rarityName(rarity) + "&f) &aоткрылся&f!"));
                            center.getWorld().playSound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.2f);
                        }
                    } else {
                        if (--timer > 0) {
                            updateHolos("&6&lМАГМАТИЧЕСКИЙ ТАЙНИК\n&7Редкость: " + rarityName(rarity) + "\n&a&lОТКРЫТ! &7(" + fmt(timer) + ")");
                            if (timer <= 5) {
                                center.getWorld().spawnParticle(Particle.FLAME, center.clone().add(0.5, 1.0, 0.5), 25, 1.5, 1.0, 1.5, 0.05);
                                center.getWorld().playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.5f);
                            }
                        } else {
                            Location fx = center.clone().add(0.5, 1.0, 0.5);
                            fx.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, fx, 2);
                            fx.getWorld().spawnParticle(Particle.LAVA, fx, 40, 2.0, 1.5, 2.0, 0.1);
                            fx.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, fx, 60, 2.5, 1.5, 2.5, 0.08);
                            fx.getWorld().playSound(fx, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.8f);
                            fx.getWorld().playSound(fx, Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.7f);
                            cleanup();
                            Bukkit.broadcast(color("&d⚡ Ивенты &8» &7Магматический тайник красиво растворился в воздухе."));
                        }
                    }
                }
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    @Override public void onDisable() { cleanup(); }
    public Component color(String s) { return LegacyComponentSerializer.legacySection().deserialize(s.replace("&", "§")); }
    public String rarityName(String r) {
        return switch (r.toLowerCase()) {
            case "rare" -> "&bРедкий";
            case "epic" -> "&5Эпический";
            case "legendary" -> "&6Легендарный";
            default -> "&fОбычный";
        };
    }
        public void spawnEvent(String forced) {
        cleanup();
        World w = Bukkit.getWorld("world");
        if (w == null) return;
        int roll = ThreadLocalRandom.current().nextInt(100);
        rarity = (forced != null && rarities.contains(forced.toLowerCase())) ? forced.toLowerCase()
                : (roll < 45 ? "common" : roll < 75 ? "rare" : roll < 92 ? "epic" : "legendary");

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

    private void updateHolos(String t) { Component c = color(t); holoIds.forEach(id -> { if (Bukkit.getEntity(id) instanceof TextDisplay td) td.text(c); }); }

    public void cleanup() {
        LootGui.secretBarrels.clear();
        holoIds.forEach(id -> { if (Bukkit.getEntity(id) instanceof Entity e) e.remove(); }); holoIds.clear();
        barrels.forEach(l -> l.getBlock().setType(Material.AIR)); barrels.clear();
        if (center != null) center.getChunk().setForceLoaded(false);
        if (session != null && center != null) {
            try (EditSession u = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(center.getWorld()))) { session.undo(u); } catch (Exception ignored) {}
            session = null;
        }
        center = null;
    }
        @EventHandler public void onOpen(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && barrels.contains(e.getClickedBlock().getLocation()) && locked) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(color("&d⚡ Ивенты &8» &cТайник ещё закрыт! Осталось: &e" + fmt(timer)));
        }
    }

    private boolean prot(Location l) { return center != null && l.getWorld().equals(center.getWorld()) && l.distanceSquared(center) <= 400; }
    @EventHandler public void onBreak(BlockBreakEvent e) { if (prot(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { if (prot(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onExp(EntityExplodeEvent e) { e.blockList().removeIf(b -> prot(b.getLocation())); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage().toLowerCase().trim();
        if (msg.equals("/events") || msg.startsWith("/events ")) {
            e.setCancelled(true);
            EventsGui.open(this, e.getPlayer());
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String l, String[] a) {
        String name = cmd.getName().toLowerCase();
        if (name.equals("events")) {
            if (s instanceof Player p) EventsGui.open(this, p);
            else s.sendMessage("Команда только для игроков.");
            return true;
        }
        if (name.equals("event")) {
            sendEventStatus(s);
            if (a.length == 0) s.sendMessage(color("&7Все ивенты сервера: &d/events"));
            return true;
        }
        if (a.length == 0) { s.sendMessage(color("&e/mystic start [редкость] / open / stop / loot <common / rare / epic / legendary>")); return true; }
        if (a[0].equalsIgnoreCase("start")) {
            spawnEvent(a.length >= 2 ? a[1] : null);
            if (s instanceof Player && center != null) {
                s.sendMessage(color("&d⚡ Ивенты &8» &7Магматический тайник (" + rarityName(rarity) + "&7) создан на &e" + center.getBlockX() + " " + center.getBlockY() + " " + center.getBlockZ()));
            }
        }
        else if (a[0].equalsIgnoreCase("open")) { timer = 1; s.sendMessage(color("&aОткрывается через 1 секунду!")); }
        else if (a[0].equalsIgnoreCase("stop")) { cleanup(); s.sendMessage(color("&aОстановлено.")); }
        else if (a[0].equalsIgnoreCase("loot") && s instanceof Player p && a.length >= 2 && rarities.contains(a[1].toLowerCase())) {
            LootGui.open(this, p, a[1].toLowerCase());
        }
        return true;
    }

    private void sendEventStatus(CommandSender s) {
        if (center != null) {
            String state = locked ? "&eоткроется через " + fmt(timer) : "&aоткрыт (исчезнет через " + fmt(timer) + ")";
            s.sendMessage(color("&d⚡ Ивенты &8» &fМагматический тайник &7(" + rarityName(rarity) + "&7) активен на &e" + center.getBlockX() + " " + center.getBlockY() + " " + center.getBlockZ() + " &7(" + state + "&7)"));
        } else {
            s.sendMessage(color("&d⚡ Ивенты &8» &7Активного &fМагматического тайника &7сейчас нет. Голосование за ивенты: &e/golos"));
        }
    }

    public String fmt(int s) { return String.format("%02d:%02d", s / 60, s % 60); }
}
