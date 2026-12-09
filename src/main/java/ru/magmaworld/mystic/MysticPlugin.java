package ru.magmaworld.mystic;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class MysticPlugin extends JavaPlugin implements Listener {

    private Location chestLocation;
    private TextDisplay hologram;
    private boolean isLocked = true;
    private int spawnCooldown = 1800;
    private int unlockTimer = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        startMainLoop();
    }

    @Override
    public void onDisable() {
        removeActiveChest();
    }

    private Component color(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text.replace("&", "§"));
    }

    private void startMainLoop() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (chestLocation != null) {
                    if (isLocked) {
                        if (unlockTimer > 0) {
                            unlockTimer--;
                            updateHologram("&x&9&D&0&0&F&F&lМИСТИЧЕСКИЙ СУНДУК\n&fОткроется через: &x&F&F&2&A&1&F" + formatTime(unlockTimer));
                        } else {
                            isLocked = false;
                            fillChestLoot();
                            updateHologram("&x&9&D&0&0&F&F&lМИСТИЧЕСКИЙ СУНДУК\n&a&lОТКРЫТ! Забирай лут!");
                            Bukkit.broadcast(color("&x&9&D&0&0&F&F[Ивенты] &fМистический сундук &aоткрылся&f! Успей забрать награду!"));
                            chestLocation.getWorld().playSound(chestLocation, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.2f);
                        }
                    } else {
                        unlockTimer--;
                        if (unlockTimer <= -300) {
                            removeActiveChest();
                            Bukkit.broadcast(color("&x&9&D&0&0&F&F[Ивенты] &fМистический сундук исчез."));
                        }
                    }
                    return;
                }

                if (spawnCooldown > 0) {
                    spawnCooldown--;
                } else {
                    spawnMysticChest();
                    spawnCooldown = 1800;
                }
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    public void spawnMysticChest() {
        removeActiveChest();
        World world = Bukkit.getWorld("world");
        if (world == null) return;

        Location loc = null;
        for (int i = 0; i < 25; i++) {
            int x = ThreadLocalRandom.current().nextInt(-2000, 2000);
            int z = ThreadLocalRandom.current().nextInt(-2000, 2000);
            int y = world.getHighestBlockYAt(x, z);
            Block ground = world.getBlockAt(x, y, z);
            if (!ground.isLiquid() && ground.getType().isSolid()) {
                loc = new Location(world, x, y + 1, z);
                break;
            }
        }
        if (loc == null) return;

        chestLocation = loc;
        isLocked = true;
        unlockTimer = 300;

        loc.getBlock().setType(Material.CHEST);

        Location holoLoc = loc.clone().add(0.5, 1.4, 0.5);
        hologram = world.spawn(holoLoc, TextDisplay.class, display -> {
            display.setBillboard(Display.Billboard.CENTER);
            display.text(color("&x&9&D&0&0&F&F&lМИСТИЧЕСКИЙ СУНДУК\n&fОткроется через: &x&F&F&2&A&1&F05:00"));
        });

        Bukkit.broadcast(color("&x&9&D&0&0&F&F[Ивенты] &fМистический сундук появился на координатах: &x&F&F&2&A&1&F"
                + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ() + " &7(откроется через 5 мин.)"));
    }

    private void updateHologram(String text) {
        if (hologram != null && hologram.isValid()) {
            hologram.text(color(text));
        }
    }

    private void removeActiveChest() {
        if (chestLocation != null) {
            chestLocation.getBlock().setType(Material.AIR);
            chestLocation = null;
        }
        if (hologram != null) {
            hologram.remove();
            hologram = null;
        }
    }

    private void fillChestLoot() {
        if (chestLocation == null || !(chestLocation.getBlock().getState() instanceof Chest chest)) return;
        Inventory inv = chest.getBlockInventory();
        inv.clear();

        ConfigurationSection lootSection = getConfig().getConfigurationSection("loot");
        if (lootSection == null) return;

        List<Integer> freeSlots = new ArrayList<>();
        for (int i = 0; i < 27; i++) freeSlots.add(i);

        for (String key : lootSection.getKeys(false)) {
            if (freeSlots.isEmpty()) break;
            double chance = lootSection.getDouble(key + ".chance", 50.0);
            ItemStack item = lootSection.getItemStack(key + ".item");

            if (item != null && ThreadLocalRandom.current().nextDouble(100.0) < chance) {
                int randomIndex = ThreadLocalRandom.current().nextInt(freeSlots.size());
                int slot = freeSlots.remove(randomIndex);
                inv.setItem(slot, item.clone());
            }
        }
    }

    @EventHandler
    public void onChestOpen(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getClickedBlock() == null || !event.getClickedBlock().getLocation().equals(chestLocation)) return;

        if (isLocked) {
            event.setCancelled(true);
            Player p = event.getPlayer();
            p.sendMessage(color("&x&9&D&0&0&F&F[Ивенты] &cСундук заперт! &fДо открытия осталось: &x&F&F&2&A&1&F" + formatTime(unlockTimer)));
            p.playSound(p.getLocation(), Sound.BLOCK_CHEST_LOCKED, 1.0f, 1.0f);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (event.getBlock().getLocation().equals(chestLocation)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        if (chestLocation != null) {
            event.blockList().removeIf(b -> b.getLocation().equals(chestLocation));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(color("&e/mystic start &7- заспавнить сундук сейчас"));
            sender.sendMessage(color("&e/mystic addloot <шанс 1-100> &7- добавить предмет из руки"));
            return true;
        }

        if (args[0].equalsIgnoreCase("start")) {
            spawnMysticChest();
            spawnCooldown = 1800;
            return true;
        }

        if (args[0].equalsIgnoreCase("addloot") && sender instanceof Player player) {
            if (args.length < 2) {
                player.sendMessage(color("&cУкажите шанс: /mystic addloot 35"));
                return true;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) {
                player.sendMessage(color("&cВозьмите предмет в руку!"));
                return true;
            }
            double chance = Double.parseDouble(args[1]);
            String id = UUID.randomUUID().toString().substring(0, 8);
            getConfig().set("loot." + id + ".chance", chance);
            getConfig().set("loot." + id + ".item", hand);
            saveConfig();

            player.sendMessage(color("&aПредмет добавлен в лут сундука с шансом &e" + chance + "%&a!"));
            return true;
        }
        return true;
    }

    private String formatTime(int totalSeconds) {
        int mins = totalSeconds / 60;
        int secs = totalSeconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }
              }
