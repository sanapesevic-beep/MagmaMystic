package ru.magmaworld.mystic;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.*;
import com.sk89q.worldedit.function.operation.*;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.io.*;
import java.util.*;
import java.util.logging.Logger;

public class SchematicHelper {
    public static EditSession paste(File file, Location loc, List<Location> chests, Logger log) {
        ClipboardFormat format = ClipboardFormats.findByFile(file);
        if (format == null) return null;
        try (ClipboardReader reader = format.getReader(new FileInputStream(file))) {
            Clipboard clip = reader.read();
            EditSession session = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(loc.getWorld()));
            BlockVector3 to = BlockVector3.at(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
            Operation op = new ClipboardHolder(clip).createPaste(session).to(to).ignoreAirBlocks(true).build();
            Operations.complete(op);
            session.close();

            BlockVector3 min = clip.getMinimumPoint().subtract(clip.getOrigin()).add(to);
            BlockVector3 max = clip.getMaximumPoint().subtract(clip.getOrigin()).add(to);
            List<Location> found = new ArrayList<>();
            for (int x = min.x(); x <= max.x(); x++) {
                for (int y = min.y(); y <= max.y(); y++) {
                    for (int z = min.z(); z <= max.z(); z++) {
                        Block b = loc.getWorld().getBlockAt(x, y, z);
                        if (b.getType() == Material.CHEST || b.getType() == Material.TRAPPED_CHEST) found.add(b.getLocation());
                    }
                }
            }
            Collections.shuffle(found);
            for (int i = 0; i < Math.min(4, found.size()); i++) chests.add(found.get(i));
            for (int i = 4; i < found.size(); i++) found.get(i).getBlock().setType(Material.AIR);
            return session;
        } catch (Exception e) {
            log.warning("Ошибка схематики: " + e.getMessage());
            return null;
        }
    }
}
