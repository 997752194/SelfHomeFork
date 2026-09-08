package com.GUI;

import com.GUI.template.TemplateItemResolver;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * M4 - 原生几何统一图标解析。
 * 旧的原生 GUI 类(Visit/Check/Invite/Trust/Deny/Main/Create/Manage/Manage2)
 * 在按"纯原生几何"构建时,也走与模板同一套解析器,从而支持:
 *  1) 原版材质 DIAMOND / BLACK_STAINED_GLASS_PANE
 *  2) 原版+数据值 BLACK_STAINED_GLASS_PANE:15、minecraft:xxx
 *  3) ItemsAdder: itemsadder:<namespace>:<id> / ia:<namespace>:<id>
 *  4) 其它插件(CraftEngine 等,见 GUI.yml TemplateItemResolvers 注册)
 * 保留旧的 Material.valueOf 风格调用点(仅换壳),不改变原有构建流程。
 */
public final class NativeItems {

    private NativeItems() {
    }

    /** 解析材质字符串为 Material(解析不到时回退 AIR,不抛异常) */
    public static Material material(String raw) {
        if (raw == null) {
            return Material.AIR;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return Material.AIR;
        }
        ItemStack ns = TemplateItemResolver.resolve(s, 0);
        if (ns != null && ns.getType() != Material.AIR) {
            return ns.getType();
        }
        try {
            return Material.valueOf(s.toUpperCase());
        } catch (Throwable ignored) {
            return Material.AIR;
        }
    }

    /**
     * 家园图标覆盖(原生 Visit 的 getIcon() 整物品信息,支持 IA/CraftEngine 图标)。
     * 把解析出的物品类型/物品元/数据值套到占位 ItemStack 上。
     */
    public static void applyOverride(ItemStack target, String rawIcon) {
        if (target == null || rawIcon == null) {
            return;
        }
        String s = rawIcon.trim();
        if (s.isEmpty()) {
            return;
        }
        ItemStack ns = TemplateItemResolver.resolve(s, 0);
        if (ns == null) {
            return;
        }
        target.setType(ns.getType());
        target.setAmount(1);
        if (ns.hasItemMeta()) {
            target.setItemMeta(ns.getItemMeta().clone());
        }
        if (ns.getType().getMaxDurability() <= 0) {
            try {
                target.setDurability(ns.getDurability());
            } catch (Throwable ignored) {
            }
        }
    }
}
