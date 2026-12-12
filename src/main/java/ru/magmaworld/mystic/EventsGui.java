package ru.magmaworld.mystic;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.ArrayList;
import java.util.List;

public class EventsGui implements Listener {
    private final MysticPlugin plugin;
    public EventsGui(MysticPlugin plugin) { this.plugin = plugin; }

    public static class EventsHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static void open(MysticPlugin plugin, Player player) {
        Inventory inv = Bukkit.createInventory(new EventsHolder(), 27, plugin.color("&8Ивенты сервера | MagmaWorld"));
        ItemStack border = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta bMeta = border.getItemMeta();
        bMeta.displayName(plugin.color("&7"));
        border.setItemMeta(bMeta);

        int[] slots = {0,1,2,3,4,5,6,7,8,9,17,18,19,20,21,22,23,24,25,26};
        for (int s : slots) inv.setItem(s, border);

        ItemStack chest = new ItemStack(Material.RESPAWN_ANCHOR);
        ItemMeta meta = chest.getItemMeta();
        meta.displayName(plugin.color("&6&lМагмовый тайник"));

        List<Component> lore = new ArrayList<>();
        lore.add(plugin.color("&7В случайной точке мира появляется тайник"));
        lore.add(plugin.color("&7с ценными ресурсами и артефактами."));
        lore.add(plugin.color(""));

        if (plugin.center != null) {
            lore.add(plugin.color("&fСтатус: &aАктивен"));
            lore.add(plugin.color("&fРедкость: " + plugin.rarityName(plugin.rarity)));
            lore.add(plugin.color("&fКоординаты: &e" + plugin.center.getBlockX() + " " + plugin.center.getBlockY() + " " + plugin.center.getBlockZ()));
            lore.add(plugin.color(plugin.locked ? "&fДо открытия: &e" + plugin.fmt(plugin.timer) : "&fСостояние: &aУже открыт!"));
        } else {
            lore.add(plugin.color("&fСтатус: &eОжидание"));
            lore.add(plugin.color("&fДо следующего спавна: &e" + plugin.fmt(plugin.cooldown)));
        }

        lore.add(plugin.color(""));
        lore.add(plugin.color("&7Редкости: &fОбычный&7, &5Эпический&7, &6Легендарный&7, &cДонатный"));
        meta.lore(lore);
        chest.setItemMeta(meta);
        inv.setItem(13, chest);

        ItemStack soon = new ItemStack(Material.GRAY_DYE);
        ItemMeta sMeta = soon.getItemMeta();
        sMeta.displayName(plugin.color("&7Скоро..."));
        sMeta.lore(List.of(plugin.color("&8Новый ивент в разработке")));
        soon.setItemMeta(sMeta);
        inv.setItem(11, soon);
        inv.setItem(15, soon);

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof EventsHolder) e.setCancelled(true);
    }
          }
