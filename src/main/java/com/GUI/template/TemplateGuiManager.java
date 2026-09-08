package com.GUI.template;

import com.GUI.template.TemplateGui.Button;
import com.SelfHome.Variable;
import java.util.ArrayList;
import java.util.List;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * M2 + M3 - 模板 GUI 的共享构建器/渲染器(独立新类)。
 * GUI.yml 中新增顶层段 TemplateGuis,每页可用 Title/Size/Layout/Buttons 高度定制:
 *
 *   TemplateGuis:
 *     Main:                                   # 页ID,与 "sh open Main" 对应(不区分大小写)
 *       Title: '&b>>> &d我的模板菜单'
 *       Size: 45
 *       Layout:                               # 每行9字符,0或空格=空位,其余字符=Buttons里的按钮
 *         - 'PPPP1PPPP'
 *         - 'P0000000P'
 *       Buttons:
 *         P:
 *           Material: 'BLACK_STAINED_GLASS_PANE'   # 支持 itemsadder:/craftengine: 等,见 TemplateItemResolver
 *           CustomName: ''
 *         '1':
 *           Material: 'itemsadder:myitems:home'
 *           CustomName: '&8[&a庄园系统&8]'
 *           Lores:
 *             - '&e总家园数量:&a%SelfHome_WorldAmount%个'
 *           Enchants:
 *             - 'POWER,1'
 *           LeftInTo: 'sh home'               # 与原按钮语义一致
 *           RightInTo: 'sh open check'
 *           KeepOpen: true                    # 点击后是否保持打开
 *
 * 只要 TemplateGuis 中存在对应页,CommandListener 的 sh open <页> 会优先走这里,
 * 不存在时仍走旧 GUI 类,行为与原来完全一致。
 */
public final class TemplateGuiManager {

    private TemplateGuiManager() {
    }

    /** 合并视图: menus/*.yml 覆盖 GUI.yml TemplateGuis; 未合并时(理论不出现)退回 GUI.yml */
    static FileConfiguration pages() {
        FileConfiguration merged = TemplateMenusLoader.current();
        return merged != null ? merged : Variable.GUI_YML;
    }

    /** 是否存在已启用布局的模板页(未配置 Layout 视为未启用) */
    public static boolean hasPage(String page) {
        String real = findRealPage(page);
        if (real == null || pages() == null) {
            return false;
        }
        List<String> layout = pages().getStringList("TemplateGuis." + real + ".Layout");
        return layout != null && !layout.isEmpty();
    }

    /** 处理 "sh open [页]" / "sh menu [页]" 命令,命中模板则打开并返回 true */
    public static boolean tryOpenCommand(Player p, String[] args) {
        if (p == null || args == null || args.length == 0) {
            return false;
        }
        if (!args[0].equalsIgnoreCase("Open") && !args[0].equalsIgnoreCase("Menu")) {
            return false;
        }
        String page = args.length >= 2 ? args[1] : "Main";
        return open(p, page);
    }

    /** 尝试以模板方式打开页面;该页未配置模板时返回 false(由调用方走旧逻辑) */
    public static boolean open(Player p, String page) {
        if (p == null) {
            return false;
        }
        String real = findRealPage(page);
        if (real == null) {
            return false;
        }
        List<String> layout = pages().getStringList("TemplateGuis." + real + ".Layout");
        if (layout == null || layout.isEmpty()) {
            return false;
        }
        // M4b - 若该页配置了动态 Kind, 交给动态模板引擎(布局占位符列表区/自动分页/IA+CE 材质)
        if (TemplateDynamic.kindOf(real) != null) {
            return TemplateDynamic.open(p, real);
        }
        TemplateGui gui = new TemplateGui(p, real);
        if (!buildStatic(gui, layout)) {
            return false;
        }
        p.openInventory(gui.getInventory());
        return true;
    }

    /** 在合并视图中按不区分大小写查找模板页ID */
    private static String findRealPage(String page) {
        if (page == null || pages() == null) {
            return null;
        }
        ConfigurationSection sec = pages().getConfigurationSection("TemplateGuis");
        if (sec == null) {
            return null;
        }
        for (String key : sec.getKeys(false)) {
            if (key.equalsIgnoreCase(page)) {
                return key;
            }
        }
        return null;
    }

    /** 构建静态模板页(动态页也复用此方法先搭边框/按钮骨架) */
    static boolean buildStatic(TemplateGui gui, List<String> layout) {
        return build(gui, layout);
    }

    private static boolean build(TemplateGui gui, List<String> layout) {
        Player p = gui.getViewer();
        String root = "TemplateGuis." + gui.getPage();
        FileConfiguration cfg = pages();

        String title = color(papi(p, cfg.getString(root + ".Title", "")));
        int size = cfg.getInt(root + ".Size", 45);
        int rows = Math.max(1, Math.min(6, size / 9));
        Inventory inv = Bukkit.createInventory(gui, rows * 9, title);
        gui.setInventory(inv);

        ConfigurationSection buttons = cfg.getConfigurationSection(root + ".Buttons");
        if (buttons == null) {
            return true;
        }
        for (int row = 0; row < rows; row++) {
            if (row >= layout.size()) {
                break;
            }
            String line = layout.get(row);
            if (line == null) {
                continue;
            }
            int length = Math.min(9, line.length());
            for (int col = 0; col < length; col++) {
                char c = line.charAt(col);
                if (c == ' ' || c == '0') {
                    continue;
                }
                int slot = row * 9 + col;
                ConfigurationSection b = findButtonSection(buttons, c);
                if (b == null) {
                    continue;
                }
                ItemStack item = buildItem(p, b);
                if (item == null) {
                    continue;
                }
                inv.setItem(slot, item);
                gui.getButtons().put(slot, buildAction(b));
            }
        }
        return true;
    }

    /** 在 Buttons 中按不区分大小写查找字符对应按钮 */
    private static ConfigurationSection findButtonSection(ConfigurationSection buttons, char c) {
        String wanted = String.valueOf(c);
        for (String key : buttons.getKeys(false)) {
            if (key.equalsIgnoreCase(wanted)) {
                return buttons.getConfigurationSection(key);
            }
        }
        return null;
    }

    private static ItemStack buildItem(Player p, ConfigurationSection b) {
        String material = b.getString("Material");
        int subId = b.getInt("SubID", 0);
        ItemStack item = TemplateItemResolver.resolve(material, subId);
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String customName = b.getString("CustomName");
        if (customName != null) {
            meta.setDisplayName(color(papi(p, customName)));
        }
        List<String> lore = new ArrayList<>();
        for (String line : b.getStringList("Lores")) {
            if (line != null) {
                lore.add(color(papi(p, line)));
            }
        }
        if (!lore.isEmpty()) {
            meta.setLore(lore);
        }
        int amount = b.getInt("Amount", 1);
        if (amount > 1) {
            item.setAmount(Math.min(amount, item.getMaxStackSize()));
        }
        for (String ench : b.getStringList("Enchants")) {
            if (ench == null) {
                continue;
            }
            String[] parts = ench.split(",");
            if (parts.length < 2) {
                continue;
            }
            try {
                Enchantment en = Enchantment.getByName(parts[0].trim());
                if (en != null) {
                    meta.addEnchant(en, Integer.parseInt(parts[1].trim()), true);
                }
            } catch (Throwable ignored) {
            }
        }
        item.setItemMeta(meta);
        return item;
    }

    /** 读取与原按钮同语义的动作字段 */
    static Button buildAction(ConfigurationSection b) {
        Button button = new Button();
        button.leftCommand = b.getString("LeftInTo", "");
        button.rightCommand = b.getString("RightInTo", "");
        button.keepOpen = b.getBoolean("KeepOpen", true);
        String pageAction = b.getString("PageAction", "");
        if (pageAction.equalsIgnoreCase("NEXT")) {
            button.page = 1;
        } else if (pageAction.equalsIgnoreCase("PREV")) {
            button.page = 2;
        }
        return button;
    }

    /** 颜色字符:&x -> §x(已含 § 的文本不受影响) */
    static String color(String s) {
        if (s == null) {
            return null;
        }
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    static String papi(Player p, String s) {
        if (s == null) {
            return null;
        }
        try {
            return PlaceholderAPI.setPlaceholders(p, s);
        } catch (Throwable t) {
            return s;
        }
    }
}
