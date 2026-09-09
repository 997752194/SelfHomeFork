package com.Listeners;

import com.SelfHome.Variable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;

public class WorldInitListener implements Listener {
    @EventHandler
    public void onInit(WorldInitEvent event) {
        /*
         * WorldInitEvent 在世界初始化早期触发, 此时世界尚未完全就绪。
         * 此阶段只能做轻量配置, 严禁读取/生成区块 (例如 getHighestBlockAt),
         * 否则会在世界初始化中途提前触发区块/实体加载, 造成第三方核心(CraftEngine 等)适配异常。
         *
         * 出生点计算等涉及区块读取的逻辑已迁移至 WorldLoadEvent
         * (见 WorldLoadListener#onSetupHomeSpawn), 在世界完全加载后执行。
         *
         * 注意: create_list_home 不在本阶段移除, 保留至 WorldLoadEvent 阶段消费,
         * 用于识别刚创建、尚未写入 playerdata 的玩家家园世界。
         */
        if (Variable.create_list_home.contains(event.getWorld().getName())) {
            event.getWorld().setAutoSave(false);
            event.getWorld().setKeepSpawnInMemory(false);
        }
    }
}
