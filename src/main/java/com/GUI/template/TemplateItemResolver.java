package com.GUI.template;

import com.SelfHome.Variable;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

/**
 * M1 - 按钮材质解析器(独立新类,旧 GUI 类的构建代码保持原样)。
 * 在原本只支持原版 Material 的基础上,让模板按钮的 Material 支持:
 *  1) 原版:  DIAMOND、BLACK_STAINED_GLASS_PANE
 *  2) 原版+数据值: BLACK_STAINED_GLASS_PANE:15、minecraft:xxx
 *  3) ItemsAdder: itemsadder:<namespace>:<id> 或 ia:<namespace>:<id>
 *  4) 其它插件(CraftEngine 等): 通过 GUI.yml 的 TemplateItemResolvers 段注册
 *     命名空间 -> 插件名/全限定类名/静态方法名,运行期用反射调用,无编译期依赖。
 *     例:
 *       TemplateItemResolvers:
 *         craftengine:
 *           Plugin: CraftEngine
 *           Class:  你的插件提供物品的类
 *           Method: 静态方法名(入参 String 物品ID)
 *           DirectItem: false   # true=方法直接返回 ItemStack;false=返回对象再调 CreateMethod
 *           CreateMethod: create  # 可选,DirectItem=false 时第二步的无参方法名,默认 create
 */
public final class TemplateItemResolver {

    private TemplateItemResolver() {
    }

    public static ItemStack resolve(String materialRaw, int subId) {
        ItemStack base = resolveRaw(materialRaw);
        if (base == null) {
            return null;
        }
        if (subId != 0) {
            try {
                base.setDurability((short) subId);
            } catch (Throwable ignored) {
            }
        }
        return base;
    }

    private static ItemStack resolveRaw(String materialRaw) {
        if (materialRaw == null) {
            return null;
        }
        String m = materialRaw.trim();
        if (m.isEmpty()) {
            return null;
        }

        int idx = m.indexOf(':');
        if (idx > 0) {
            String prefix = m.substring(0, idx).toLowerCase(Locale.ENGLISH);
            String value = m.substring(idx + 1).trim();

            // 1) minecraft: 前缀 = 原版材质
            if (prefix.equals("minecraft")) {
                return fromVanilla(value);
            }
            // 2) 配置注册的命名空间解析器(ItemsAdder / CraftEngine / 其它)
            ItemStack ns = fromRegistry(prefix, value);
            if (ns != null) {
                return ns;
            }
            // 3) 内置 ItemsAdder 快捷支持(未在配置中注册也可用)
            if (prefix.equals("itemsadder") || prefix.equals("ia")) {
                return fromItemsAdder(value);
            }
            // 4) 其它: 尝试当作 "原版材质:数据值"(如 BLACK_STAINED_GLASS_PANE:15)
            ItemStack vanillaWithData = fromVanillaWithData(m.substring(0, idx), value);
            if (vanillaWithData != null) {
                return vanillaWithData;
            }
            return null;
        }
        return fromVanilla(m);
    }

    private static ItemStack fromVanilla(String mat) {
        try {
            return new ItemStack(Material.valueOf(mat.toUpperCase(Locale.ENGLISH)));
        } catch (Throwable t) {
            warn("无法解析的物品材质 '" + mat + "',已忽略该槽位");
            return null;
        }
    }

    private static ItemStack fromVanillaWithData(String mat, String dataStr) {
        ItemStack base = fromVanilla(mat);
        if (base == null) {
            return null;
        }
        try {
            base.setDurability(Short.parseShort(dataStr.trim()));
        } catch (Throwable ignored) {
        }
        return base;
    }

    private static ItemStack fromRegistry(String prefix, String id) {
        if (Variable.GUI_YML == null || id.isEmpty()) {
            return null;
        }
        ConfigurationSection reg = Variable.GUI_YML.getConfigurationSection("TemplateItemResolvers");
        if (reg == null) {
            return null;
        }
        for (String key : reg.getKeys(false)) {
            if (!key.equalsIgnoreCase(prefix)) {
                continue;
            }
            String pluginName = reg.getString(key + ".Plugin", key);
            if (Bukkit.getPluginManager().getPlugin(pluginName) == null) {
                warn("命名空间 '" + prefix + "' 对应插件 " + pluginName + " 未安装,忽略物品 " + id);
                return null;
            }
            String clazz = reg.getString(key + ".Class");
            String method = reg.getString(key + ".Method");
            boolean direct = reg.getBoolean(key + ".DirectItem", false);
            String createMethod = reg.getString(key + ".CreateMethod", "create");
            if (clazz == null || method == null) {
                return null;
            }
            return reflectResolve(clazz, method, id, direct, createMethod, prefix);
        }
        return null;
    }

    private static ItemStack fromItemsAdder(String id) {
        if (Bukkit.getPluginManager().getPlugin("ItemsAdder") == null) {
            warn("服务端未安装 ItemsAdder,无法解析物品 " + id);
            return null;
        }
        return reflectResolve("dev.lone.itemsadder.api.CustomStack", "byId", id, false, "create", "itemsadder");
    }

    private static ItemStack reflectResolve(String className, String methodName, String id, boolean directItem, String createMethod, String logPrefix) {
        try {
            Class<?> clazz = Class.forName(className);
            Object result = clazz.getMethod(methodName, String.class).invoke(null, id);
            if (result == null) {
                warn("插件物品 " + id + " 不存在(" + logPrefix + ")");
                return null;
            }
            if (directItem) {
                return result instanceof ItemStack ? (ItemStack) result : null;
            }
            Object stack = result.getClass().getMethod(createMethod).invoke(result);
            return stack instanceof ItemStack ? (ItemStack) stack : null;
        } catch (Throwable t) {
            warn("调用 " + className + "." + methodName + " 解析物品 " + id + " 失败: " + t.getMessage());
            return null;
        }
    }

    private static void warn(String message) {
        try {
            Bukkit.getLogger().warning("[SelfHome-Template] " + message);
        } catch (Throwable ignored) {
        }
    }
}
