package com.GUI.template;

import com.SelfHome.Main;
import com.SelfHome.Variable;
import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * M4c - 模板菜单的分文件加载器(仿 UltimateShop 的"一页一配置文件")。
 *
 * 目录: 插件目录/menus/ 下的每个 *.yml = 一个页面(文件名即页面ID, 与 "sh open <页>" 对应)。
 * 文件内直接写该页的模板配置, 结构与 GUI.yml 里 TemplateGuis.<页ID> 完全相同:
 *
 *   # menus/Visit.yml
 *   Kind: Visit            # 动态页类型(可选): Visit/Check/Invite/Trust/Deny
 *   Title: '&b>>> &d访问家园'
 *   Size: 54
 *   Layout:                # '#'(可改 ListChar) = 列表占位区, 引擎按序填入并按数量自动分页
 *     - 'PPPPPPPPP'
 *     - 'P#######P'
 *     ...
 *   Buttons: ...           # 边框/功能按钮, 材质支持 itemsadder:/craftengine:/ia: 等
 *
 * 合并顺序: 先取 GUI.yml 的 TemplateGuis 全部页, 再用 menus/*.yml 覆盖同名页。
 * 因此两种写法可共存, 单文件便于排版/查找; sh reload 时由 Main.init() 重建合并视图。
 */
public final class TemplateMenusLoader {

    private TemplateMenusLoader() {
    }

    /** 当前生效的合并视图(GUI.yml TemplateGuis + menus/*.yml), 每次 sh reload 重建 */
    private static volatile FileConfiguration current;

    public static FileConfiguration current() {
        return current;
    }

    /** 重建合并视图; 需要在 GUI.yml 加载之后调用 */
    public static void reload() {
        YamlConfiguration out = new YamlConfiguration();
        ConfigurationSection pages = out.createSection("TemplateGuis");
        FileConfiguration gui = Variable.GUI_YML;
        if (gui != null) {
            ConfigurationSection builtin = gui.getConfigurationSection("TemplateGuis");
            if (builtin != null) {
                copyAll(builtin, pages);
            }
        }
        File dir = new File(Main.JavaPlugin.getDataFolder(), "menus");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        File[] files = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".yml"));
        if (files != null) {
            Arrays.sort(files, Comparator.comparing(File::getName));
            for (File f : files) {
                String id = f.getName().substring(0, f.getName().length() - 4);
                try {
                    YamlConfiguration fc = YamlConfiguration.loadConfiguration(f);
                    if (fc.getKeys(false).isEmpty()) {
                        continue; // 纯注释/空文件, 跳过
                    }
                    pages.set(id, null); // 整页替换同名内置页, 避免残留旧字段
                    ConfigurationSection dst = pages.createSection(id);
                    copyAll(fc.getConfigurationSection(""), dst);
                } catch (Throwable t) {
                    Main.JavaPlugin.getLogger().warning("[TemplateMenus] 加载菜单文件失败: " + f.getName() + " - " + t.getMessage());
                }
            }
        }
        current = out;
    }

    /** 深拷贝 src 全部叶子节点到 dst(src 需含整棵子树) */
    private static void copyAll(ConfigurationSection src, ConfigurationSection dst) {
        if (src == null || dst == null) {
            return;
        }
        for (Map.Entry<String, Object> e : src.getValues(true).entrySet()) {
            dst.set(e.getKey(), e.getValue());
        }
    }
}
