package com.GUI.template;

import com.GUI.template.TemplateGui.Button;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

/**
 * 模板 GUI 的点击/拖拽处理(独立新类)。
 * 只处理顶层容器 holder 为 TemplateGui 的事件;旧 GUI 的点击仍由
 * 原有的 InventoryClickListener 处理,两者互不干扰。
 * 左键执行 LeftInTo、其余键执行 RightInTo,KeepOpen=false 时执行后关闭,
 * 与原 GUI 按钮语义一致。
 */
public class TemplateGuiListener implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof TemplateGui) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getInventory();
        if (!(top.getHolder() instanceof TemplateGui)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) {
            return;
        }
        if (e.getClickedInventory() == null || e.getClickedInventory() != top) {
            return;
        }
        if (e.getSlot() < 0 || e.getSlot() >= top.getSize()) {
            return;
        }
        Player p = (Player) e.getWhoClicked();
        TemplateGui gui = (TemplateGui) top.getHolder();
        Button button = gui.getButtons().get(e.getSlot());
        if (button == null) {
            return;
        }
        // M4b - 动态页翻页按钮(PageAction: NEXT/PREV)
        if (button.page != 0 && gui.getKind() != null) {
            TemplateDynamic.repage(p, gui, button.page == 1 ? 1 : -1);
            return;
        }
        String command = e.getClick() == ClickType.LEFT ? button.leftCommand : button.rightCommand;
        if (command == null || command.trim().isEmpty()) {
            return;
        }
        Bukkit.dispatchCommand(p, command.trim());
        if (!button.keepOpen) {
            p.closeInventory();
        }
    }
}
