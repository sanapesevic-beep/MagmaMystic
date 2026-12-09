package ru.magmaworld.mystic;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Barrel;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class LootGui implements Listener {
    private final MysticPlugin plugin;
    public LootGui(MysticPlugin plugin) { this.plugin = plugin; }

    public static void open(MysticPlugin plugin, Player p, String rarity) {
        Inventory gui = Bukkit.createInventory(null, 54, plugin.color("&8Лут мистика: " + rarity));
        List<?> saved = plugin.getConfig().getList("guiloot." + rarity);
        if (saved != null) {
            for (int i = 0; i < Math.min(54, saved.size()); i++) {
                if (saved.get(i) instanceof ItemStack item) gui.setItem(i, item);
            }
        }
        p.openInventory(gui);
    }

    @EventHandler
    public void onGuiClose(InventoryCloseEvent e) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(e.getView().title());
        if (!title.startsWith("Лут мистика: ")) return;
        String rarity = title.replace("Лут мистика: ", "").trim();

        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : e.getInventory().getContents()) {
            if (it != null && !it.getType().isAir()) items.add(it);
        }
        plugin.getConfig().set("guiloot." + rarity, items);
        plugin.saveConfig();
        e.getPlayer().sendMessage(plugin.color("&aСохранено &e" + items.size() + " &aпредметов для редкости " + plugin.rarityName(rarity) + "&a!"));
    }

    public static void fillBarrels(MysticPlugin plugin) {
        List<?> raw = plugin.getConfig().getList("guiloot." + plugin.rarity);
        if (raw == null || raw.isEmpty()) return;
        List<ItemStack> pool = new ArrayList<>();
        for (Object o : raw) if (o instanceof ItemStack it) pool.add(it);

        for (Location loc : plugin.barrels) {
            if (!(loc.getBlock().getState() instanceof Barrel barrel)) continue;
            Inventory inv = barrel.getBlockInventory();
            inv.clear();
            Collections.shuffle(pool);
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < 27; i++) slots.add(i);

            int count = Math.min(pool.size(), ThreadLocalRandom.current().nextInt(6, 15));
            for (int i = 0; i < count && !slots.isEmpty(); i++) {
                int slot = slots.remove(ThreadLocalRandom.current().nextInt(slots.size()));
                inv.setItem(slot, pool.get(i).clone());
            }
        }
    }
    }
