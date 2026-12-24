package com.Listeners;

import com.SelfHome.Main;
import com.SelfHome.Variable;
import com.Util.MySQL;
import com.Util.Util;
import java.io.File;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

public class WorldLoadListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLoad(WorldLoadEvent event) {
        String worldname = event.getWorld().getName().replace(Variable.world_prefix, "");
        World world = event.getWorld();
        if (Variable.bungee) {
            if (MySQL.CheckIsAHome(worldname) && Main.JavaPlugin.getConfig().getBoolean("HDSwitch")) {
                Util.refreshBorder(world);
            }
        } else {
            File f2 = new File(Variable.Tempf, String.valueOf(worldname) + ".yml");
            if (f2.exists() && Main.JavaPlugin.getConfig().getBoolean("HDSwitch")) {
                Util.refreshBorder(world);
            }
        }
    }

    /*
     * 家园世界出生点设置。
     *
     * 原先这段逻辑位于 WorldInitListener#onInit(WorldInitEvent):
     * WorldInitEvent 在世界初始化早期触发, 此时世界尚未完全就绪, 直接执行
     * getHighestBlockAt() 会在 init 中途同步触发区块/实体加载, 从而造成
     * 第三方核心(CraftEngine 等)在世界适配阶段的异常。
     *
     * 现迁移到 WorldLoadEvent: 该事件在世界创建/加载流程完成、世界可安全读取
     * 区块后触发 (同步, 仍在 createWorld() 返回之前), 语义不变但时序安全。
     *
     * 判定说明:
     *   - create_list_home  新建中/离线 reset 重建的家园(其 playerdata 尚未写入, CheckIsHome 无法命中),
     *                       由 WorldInitListener 保留该标记至此消费
     *   - check_is_home     在线玩家名与家园世界名匹配
     *   - CheckIsHome       该世界为已登记的玩家家园(重启加载既有家园时命中)
     *
     * 原 init 阶段 "非 Paper/Purpur 核心则再 createWorld 一次" 的兼容分支一并移除:
     * 其目的是绕过 init 期 setSpawnLocation 不生效的问题, 而此处世界已加载完成,
     * setSpawnLocation 可直接生效, 无需再次创建世界。
     */
    @EventHandler
    public void onSetupHomeSpawn(WorldLoadEvent event) {
        World world = event.getWorld();
        String worldName = world.getName();

        boolean check_is_home = false;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (worldName.replace(Variable.world_prefix, "").equalsIgnoreCase(p.getName())) {
                check_is_home = true;
                break;
            }
        }

        if (!Util.isHomeWorld(world) && !check_is_home && !Variable.create_list_home.contains(worldName)) {
            return;
        }

        Variable.create_list_home.remove(worldName);
        Util.applyHomeGameRules(world, Util.homeNameOf(world));   // 重启/加载后也应用, 避免只在传送时生效


        world.setKeepSpawnInMemory(Main.JavaPlugin.getConfig().getBoolean("KeepSpawnInMemory"));
        // 出生点检查: 扫描真实方块柱并修正高度(兼容 1.16 的 0~255 高度范围, 避免刚建家时出生区块未就绪导致出生点落在虚空)
        boolean protect = Main.JavaPlugin.getConfig().getBoolean("EnableSpawnProtection");
        Util.HomeSafeLocation safe = Util.ensureSafeHomeLocation(world, world.getSpawnLocation(), protect);
        Location loc = safe != null && safe.location != null ? safe.location : world.getSpawnLocation();
        Util.setWorldSpawnCompat(world, loc);
    }
}
