package com.Listeners;

import com.SelfHome.Main;
import com.SelfHome.Variable;
import com.Util.MySQL;
import com.Util.Util;
import java.io.File;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class PlayerRespawnListener implements Listener {
    @EventHandler
    public void onSpawn(final PlayerRespawnEvent event) {
        if (Main.JavaPlugin.getConfig().getBoolean("EnableAutoRespawnInHome")) {
            if (Variable.wait_to_spawn_home.containsKey(event.getPlayer().getName())) {
                String worldname = Variable.wait_to_spawn_home.get(event.getPlayer().getName()).replace(Variable.world_prefix, "");
                World world = Bukkit.getWorld(Variable.world_prefix + worldname);
                if (world == null) {
                    Variable.wait_to_spawn_home.remove(event.getPlayer().getName());
                    return;
                }

                Location loc = world.getSpawnLocation();
                if (Variable.bungee) {
                    loc.setX(Double.valueOf(MySQL.getX(worldname)));
                    loc.setY(Double.valueOf(MySQL.getY(worldname)));
                    loc.setZ(Double.valueOf(MySQL.getZ(worldname)));
                } else {
                    File f2 = new File(Variable.Tempf, String.valueOf(worldname) + ".yml");
                    YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration(f2);
                    loc.setX(yamlConfiguration.getDouble("X"));
                    loc.setY(yamlConfiguration.getDouble("Y"));
                    loc.setZ(yamlConfiguration.getDouble("Z"));
                }

                // 重生前同样做落点检查(兼容 1.16 高度范围), 确认安全后再放人
                boolean protect = Main.JavaPlugin.getConfig().getBoolean("EnableSpawnProtection");
                Util.HomeSafeLocation safe = Util.ensureSafeHomeLocation(world, loc, protect);
                final Location respawnLoc = safe != null && safe.location != null ? safe.location : loc;
                event.setRespawnLocation(respawnLoc);
                (new BukkitRunnable() {
                    public void run() {
                        Util.teleportHomeSafely(event.getPlayer(), respawnLoc, true);
                    }
                }).runTaskLater(Main.JavaPlugin, 5L);

                Variable.wait_to_spawn_home.remove(event.getPlayer().getName());
            }
        }
    }
}
