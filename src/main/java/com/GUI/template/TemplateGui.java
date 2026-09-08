package com.GUI.template;

import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * 模板化 GUI 的 InventoryHolder(新系统,独立于旧 GUI 类).
 * 一个实例代表"某位玩家正在打开某个模板页",按槽位记录可点击按钮的动作。
 * 旧版点击监听器(InventoryClickListener)不认识本类,因此不会被其处理,避免冲突。
 */
public class TemplateGui implements InventoryHolder {

    /** 单个槽位上按钮的动作定义(与原 GUI.yml 的 LeftInTo/RightInTo/KeepOpen 语义一致) */
    public static class Button {
        public String leftCommand = "";
        public String rightCommand = "";
        public boolean keepOpen = true;
        /** 动态页专用: 1=下一页, 2=上一页(来自按钮配置的 PageAction: NEXT/PREV) */
        public int page = 0;
    }

    private final Player viewer;
    private final String page;
    private Inventory inventory;
    /** 动态页填充在异步线程写、点击在主线程读, 用并发 Map 防竞争 */
    private final Map<Integer, Button> buttons = new java.util.concurrent.ConcurrentHashMap<>();
    /** 动态页(Kind)标识, 静态页为 null */
    private String kind;
    /** 动态页当前页码(0起), 静态页恒为 0 */
    private int dynIndex = 0;

    public TemplateGui(Player viewer, String page) {
        this.viewer = viewer;
        this.page = page;
    }

    public Player getViewer() {
        return viewer;
    }

    public String getPage() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public Map<Integer, Button> getButtons() {
        return buttons;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public int getDynIndex() {
        return dynIndex;
    }

    public void setDynIndex(int dynIndex) {
        this.dynIndex = Math.max(0, dynIndex);
    }
}
