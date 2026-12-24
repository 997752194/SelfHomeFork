package com.Listeners;

import com.SelfHome.Main;
import com.SelfHome.Variable;
import com.Util.Util;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;

public class TeleportHomeProtectListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(final PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to == null || to.getWorld() == null) {
            return;
        }

        World world = to.getWorld();
        if (!Util.isHomeWorld(world)) {
            return;
        }

        boolean protect = Main.JavaPlugin.getConfig().getBoolean("EnableSpawnProtection");
        // 传送真正执行前先检查落点(1.16 高度兼容 + 虚空垫块), 再让玩家进入家园世界
        Util.HomeSafeLocation safe = Util.ensureSafeHomeLocation(world, to, protect);
        if (safe == null || safe.location == null) {
            return;
        }

        if (!safe.location.equals(to)) {
            event.setTo(safe.location);
        }

        if (safe.placedPlatform) {
            Player p = event.getPlayer();
            String message = Variable.Lang_YML.getString("SpawnProtection");
            if (p != null && message != null) {
                p.sendMessage(message);
            }
        }
    }
}
