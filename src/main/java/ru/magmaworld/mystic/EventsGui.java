package ru.magmaworld.mystic;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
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

    private static Component line(MysticPlugin p, String text) {
        return p.color(text).decoration(TextDecoration.ITALIC, false);
    }

    public static void open(MysticPlugin plugin, Player player) {
        Inventory inv = Bukkit.createInventory(new EventsHolder(), 27, line(plugin, "&8Ивенты | MagmaWorld"));
        ItemStack border = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta bMeta = border.getItemMeta();
        bMeta.displayName(line(plugin, "&7"));
        border.setItemMeta(bMeta);

        int[] slots = {0,1,2,3,4,5,6,7,8,9,17,18,19,20,21,22,23,24,25,26};
        for (int s : slots) inv.setItem(s, border);

        ItemStack chest = new ItemStack(Material.RESPAWN_ANCHOR);
        ItemMeta meta = chest.getItemMeta();
        meta.displayName(line(plugin, "&6&lМагматический тайник"));

        List<Component> lore = new ArrayList<>();
        lore.add(line(plugin, "&7Появляется в случайном"));
        lore.add(line(plugin, "&7месте с ценным лутом."));
        lore.add(line(plugin, ""));

        if (plugin.center != null) {
            lore.add(line(plugin, "&8▪ &fСтатус: &aАктивен"));
            lore.add(line(plugin, "&8▪ &fРедкость: " + plugin.rarityName(plugin.rarity)));
            lore.add(line(plugin, "&8▪ &fКоординаты: &e" + plugin.center.getBlockX() + " " + plugin.center.getBlockY() + " " + plugin.center.getBlockZ()));
            lore.add(line(plugin, plugin.locked ? "&8▪ &fДо открытия: &e" + plugin.fmt(plugin.timer) : "&8▪ &fИсчезнет через: &c" + plugin.fmt(plugin.timer)));
        } else {
            lore.add(line(plugin, "&8▪ &fСтатус: &eОжидание"));
            lore.add(line(plugin, "&8▪ &fЗапуск: &eЧерез /golos"));
        }

        lore.add(line(plugin, ""));
        lore.add(line(plugin, "&7Возможные редкости:"));
        lore.add(line(plugin, " &8• &fОбычный  &8• &bРедкий"));
        lore.add(line(plugin, " &8• &5Эпический  &8• &6Легендарный"));

        meta.lore(lore);
        chest.setItemMeta(meta);
        inv.setItem(13, chest);

        ItemStack soon = new ItemStack(Material.GRAY_DYE);
        ItemMeta sMeta = soon.getItemMeta();
        sMeta.displayName(line(plugin, "&7Скоро..."));
        sMeta.lore(List.of(line(plugin, "&8В разработке")));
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
