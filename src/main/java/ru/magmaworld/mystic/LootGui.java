package ru.magmaworld.mystic;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Barrel;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class LootGui implements Listener {
    private final MysticPlugin plugin;
    // Хранилище реального лута: Координаты бочки -> (Слот -> Реальный предмет)
    public static final Map<Location, Map<Integer, ItemStack>> secretBarrels = new HashMap<>();
    // Кулдаун на клики (0.2 секунды = 200 мс)
    private static final Map<UUID, Long> clickCooldowns = new HashMap<>();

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

    // Создает случайную заглушку: сгусток магмы или стержень ифрита
    private static ItemStack createMaskItem(MysticPlugin plugin) {
        boolean isMagma = ThreadLocalRandom.current().nextBoolean();
        Material mat = isMagma ? Material.MAGMA_CREAM : Material.BLAZE_ROD;
        String name = isMagma ? "&6Магматический сгусток &8[&c?&8]" : "&eИфритовый стержень &8[&c?&8]";

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plugin.color(name));
        meta.lore(List.of(
                plugin.color("&7Нажмите, чтобы забрать"),
                plugin.color("&7засекреченный предмет!")
        ));
        item.setItemMeta(meta);
        return item;
    }

    public static void fillBarrels(MysticPlugin plugin) {
        secretBarrels.clear();
        clickCooldowns.clear();

        List<?> raw = plugin.getConfig().getList("guiloot." + plugin.rarity);
        if (raw == null || raw.isEmpty()) return;
        List<ItemStack> pool = new ArrayList<>();
        for (Object o : raw) if (o instanceof ItemStack it) pool.add(it);

        for (Location loc : plugin.barrels) {
            if (!(loc.getBlock().getState() instanceof Barrel barrel)) continue;
            Inventory inv = barrel.getInventory();
            inv.clear();
            Collections.shuffle(pool);

            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < 27; i++) slots.add(i);

            Map<Integer, ItemStack> barrelLoot = new HashMap<>();
            int count = Math.min(pool.size(), ThreadLocalRandom.current().nextInt(6, 15));
            for (int i = 0; i < count && !slots.isEmpty(); i++) {
                int slot = slots.remove(ThreadLocalRandom.current().nextInt(slots.size()));
                // Сохраняем настоящий предмет в память, а в бочку кладем заглушку
                barrelLoot.put(slot, pool.get(i).clone());
                inv.setItem(slot, createMaskItem(plugin));
            }
            secretBarrels.put(loc.getBlock().getLocation(), barrelLoot);
        }
    }

    // Обработка забора засекреченного лута из бочки мистика
    @EventHandler
    public void onBarrelClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        Inventory topInv = e.getView().getTopInventory();
        if (!(topInv.getHolder() instanceof Barrel barrel)) return;

        Location loc = barrel.getLocation().getBlock().getLocation();
        if (!plugin.barrels.contains(loc)) return; // Это обычная бочка игрока, не трогаем

        // Всегда отменяем стандартное перетаскивание, чтобы нельзя было забрать саму заглушку
        e.setCancelled(true);

        if (plugin.locked) return; // На всякий случай, если тайник закрыт
        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(topInv)) return;

        Map<Integer, ItemStack> barrelLoot = secretBarrels.get(loc);
        if (barrelLoot == null) return;

        int slot = e.getSlot();
        ItemStack realItem = barrelLoot.get(slot);
        if (realItem == null) return; // Слот уже пустой

        // Проверка задержки 0.2 секунды (200 мс) как на FunTime
        long now = System.currentTimeMillis();
        if (now - clickCooldowns.getOrDefault(player.getUniqueId(), 0L) < 200L) return;
        clickCooldowns.put(player.getUniqueId(), now);

        // Удаляем заглушку из бочки и выдаем реальный лут в инвентарь игрока
        barrelLoot.remove(slot);
        topInv.setItem(slot, null);

        player.getInventory().addItem(realItem).values()
                .forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.2f);
    }

    @EventHandler
    public void onBarrelDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Barrel barrel) {
            if (plugin.barrels.contains(barrel.getLocation().getBlock().getLocation())) {
                e.setCancelled(true);
            }
        }
    }
}
