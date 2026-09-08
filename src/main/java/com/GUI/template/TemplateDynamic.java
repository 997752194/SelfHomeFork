package com.GUI.template;

import com.GUI.template.TemplateGui.Button;
import com.SelfHome.Main;
import com.SelfHome.Variable;
import com.Util.Home;
import com.Util.HomeAPI;
import com.Util.MySQL;
import com.Util.Util;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * M4b - 动态模板页引擎。
 *
 * Visit/Check/Invite/Trust/Deny 这类"运行时动态生成列表"的页面,过去无法套用静态 Layout。
 * 本类让它们能以模板方式呈现:
 *   - Layout 中用 ListChar(默认 '#') 标出列表占位区,引擎按行序逐格填入列表项;
 *   - 每页容量 = 占位符个数,超出自动分页;
 *   - 分页按钮 = 布局里某个按钮配置 PageAction: NEXT/PREV;
 *   - 列表项图标/名称/Lore/点击指令可用页面 List 段覆盖(材质支持 itemsadder:/craftengine: 等),
 *     缺省则沿用各 Kind 的原生外观与命令语义。
 *
 * 数据源语义(哪些列表/过滤/排序/权限)保留在原版逻辑中,这里按 Kind 复刻:
 *   Visit : 家园(Public/ALL/本服,按人气+花朵排序)
 *   Check : 当前玩家有权限(本人/Member/OP 或 *)的家园
 *   Invite/Trust/Deny: 在线玩家
 */
public final class TemplateDynamic {

    private static final String VISIT = "VISIT";
    private static final String CHECK = "CHECK";
    private static final String INVITE = "INVITE";
    private static final String TRUST = "TRUST";
    private static final String DENY = "DENY";

    /** 一条待展示的列表数据: token=显示名/指令参数, home=可空的关联家园(Visit/Check 用) */
    private static final class Row {
        final String token;
        final Home home;

        Row(String token, Home home) {
            this.token = token;
            this.home = home;
        }
    }

    private TemplateDynamic() {
    }

    private static FileConfiguration cfg() {
        FileConfiguration merged = TemplateMenusLoader.current();
        return merged != null ? merged : Variable.GUI_YML;
    }

    private static String root(String real) {
        return "TemplateGuis." + real;
    }

    /** 页面是否配置了动态 Kind; 命中返回大写 Kind, 否则 null */
    public static String kindOf(String realPage) {
        FileConfiguration c = cfg();
        if (c == null || realPage == null) {
            return null;
        }
        String kind = c.getString(root(realPage) + ".Kind", "");
        String upper = kind.toUpperCase();
        if (upper.equals(VISIT) || upper.equals(CHECK) || upper.equals(INVITE) || upper.equals(TRUST) || upper.equals(DENY)) {
            return upper;
        }
        return null;
    }

    /** 打开动态模板页(仅当该页已判定为动态 Kind 时由 Manager 调用) */
    public static boolean open(Player p, String real) {
        FileConfiguration c = cfg();
        if (c == null) {
            return false;
        }
        String kind = kindOf(real);
        if (kind == null) {
            return false;
        }
        String r = root(real);
        List<String> layout = c.getStringList(r + ".Layout");
        if (layout == null || layout.isEmpty()) {
            return false;
        }
        int size = c.getInt(r + ".Size", 45);
        int rows = Math.max(1, Math.min(6, size / 9));
        char lc = listChar(c, r);
        List<Integer> slots = listSlots(layout, rows, lc);
        if (slots.isEmpty()) {
            warn("动态页 '" + real + "' 的 Layout 中没有找到列表占位符 '" + lc + "',已退回旧版界面。");
            return false;
        }
        TemplateGui gui = new TemplateGui(p, real);
        gui.setKind(kind);
        if (!TemplateGuiManager.buildStatic(gui, layout)) {
            return false;
        }
        Inventory inv = gui.getInventory();
        if (inv == null) {
            return false;
        }
        p.openInventory(inv);
        fillAsync(gui, layout, lc);
        return true;
    }

    /** 翻页: delta=+1/-1, 重建本页数据 */
    public static void repage(Player p, TemplateGui gui, int delta) {
        if (gui == null || gui.getKind() == null || p == null) {
            return;
        }
        if (!p.equals(gui.getViewer())) {
            return;
        }
        gui.setDynIndex(gui.getDynIndex() + delta);
        FileConfiguration c = cfg();
        String r = root(gui.getPage());
        if (c == null) {
            return;
        }
        List<String> layout = c.getStringList(r + ".Layout");
        if (layout == null || layout.isEmpty()) {
            return;
        }
        fillAsync(gui, layout, listChar(c, r));
    }

    private static void fillAsync(final TemplateGui gui, final List<String> layout, final char lc) {
        (new BukkitRunnable() {
            @Override
            public void run() {
                render(gui, layout, lc);
            }
        }).runTaskAsynchronously(Main.JavaPlugin);
    }

    /** 异步: 取全量数据 -> 切片当前页 -> 清占位槽 -> 逐格填入 */
    private static void render(TemplateGui gui, List<String> layout, char lc) {
        String kind = gui.getKind();
        String real = gui.getPage();
        Player viewer = gui.getViewer();
        if (kind == null || viewer == null) {
            return;
        }
        FileConfiguration c = cfg();
        if (c == null) {
            return;
        }
        String r = root(real);
        int size = c.getInt(r + ".Size", 45);
        int rows = Math.max(1, Math.min(6, size / 9));
        List<Integer> slots = listSlots(layout, rows, lc);
        if (slots.isEmpty()) {
            return;
        }
        int per = slots.size();
        List<Row> data;
        try {
            data = collect(kind, viewer);
        } catch (Throwable t) {
            warn("动态页 '" + real + "' 数据加载失败: " + t);
            return;
        }
        if (data == null) {
            data = new ArrayList<>();
        }
        int max = Math.max(1, (int) Math.ceil(data.size() / (double) per));
        int idx = gui.getDynIndex();
        if (idx > max - 1) {
            idx = max - 1;
        }
        if (idx < 0) {
            idx = 0;
        }
        gui.setDynIndex(idx);
        Inventory inv = gui.getInventory();
        if (inv == null) {
            return;
        }
        // 先清空全部占位槽,避免上一页残留
        for (Integer slot : slots) {
            inv.setItem(slot, null);
            gui.getButtons().remove(slot);
        }
        ConfigurationSection listCfg = c.getConfigurationSection(r + ".List");
        int start = idx * per;
        int end = Math.min(start + per, data.size());
        for (int i = start, s = 0; i < end; i++, s++) {
            Row row = data.get(i);
            try {
                ItemStack item = buildCell(c, kind, viewer, row, listCfg);
                if (item != null) {
                    inv.setItem(slots.get(s), item);
                    gui.getButtons().put(slots.get(s), actionFor(kind, row, listCfg));
                }
            } catch (Throwable t) {
                warn("动态页 '" + real + "' 渲染列表项 '" + row.token + "' 失败: " + t);
            }
        }
    }

    /** Layout 前 rows 行中, 指定字符出现的槽位(行序) */
    private static List<Integer> listSlots(List<String> layout, int rows, char lc) {
        List<Integer> out = new ArrayList<>();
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
                if (line.charAt(col) == lc) {
                    out.add(row * 9 + col);
                }
            }
        }
        return out;
    }

    private static char listChar(FileConfiguration c, String r) {
        String s = c.getString(r + ".ListChar", "#");
        if (s == null || s.isEmpty()) {
            return '#';
        }
        return s.charAt(0);
    }

    /* ---------------- 数据源: 复刻原版逻辑 ---------------- */

    private static List<Row> collect(String kind, Player viewer) {
        if (VISIT.equals(kind)) {
            return collectVisit();
        }
        if (CHECK.equals(kind)) {
            return collectCheck(viewer);
        }
        if (INVITE.equals(kind) || TRUST.equals(kind) || DENY.equals(kind)) {
            List<Row> out = new ArrayList<>();
            for (Player op : Bukkit.getOnlinePlayers()) {
                out.add(new Row(op.getName(), null));
            }
            return out;
        }
        return new ArrayList<>();
    }

    private static boolean visitMode(String mode) {
        return mode != null && mode.equalsIgnoreCase("Public");
    }

    private static boolean visitModeAll(String mode) {
        return mode != null && mode.equalsIgnoreCase("ALL");
    }

    private static Home loadHome(String name) {
        try {
            return HomeAPI.getHome(name);
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<Row> collectVisit() {
        List<Row> out = new ArrayList<>();
        String mode = Main.JavaPlugin.getConfig().getString("VisitGuiShowAll", "ALL");
        if (Variable.bungee) {
            try {
                for (String world : MySQL.getAllWorlds()) {
                    Home h = loadHome(world);
                    if (h == null) {
                        continue;
                    }
                    if (visitMode(mode) && !h.isAllowStranger()) {
                        continue;
                    }
                    if (!visitMode(mode) && !visitModeAll(mode) && Bukkit.getWorld(Variable.world_prefix + world) == null) {
                        continue; // 其它模式: 只显示本服已加载
                    }
                    out.add(new Row(displayName(h), h));
                }
            } catch (Throwable t) {
                warn("Visit 数据加载失败(Bungee): " + t);
            }
        } else {
            File folder = new File(Variable.Tempf);
            File[] files = folder.listFiles();
            if (files == null) {
                return out;
            }
            for (File f : files) {
                String raw = f.getName();
                if (!raw.endsWith(".yml")) {
                    continue;
                }
                String name = raw.substring(0, raw.length() - 4);
                String stripped = name.replace(Variable.world_prefix, "");
                Home h = loadHome(stripped);
                if (h == null) {
                    continue;
                }
                if (visitMode(mode)) {
                    if (!h.isAllowStranger()) {
                        continue;
                    }
                } else if (!visitModeAll(mode)) {
                    if (Bukkit.getWorld(Variable.world_prefix + stripped) == null) {
                        continue;
                    }
                }
                try {
                    if (!Util.CheckIsHome(stripped)) {
                        continue;
                    }
                } catch (Throwable ignored) {
                }
                out.add(new Row(displayName(h), h));
            }
        }
        // 按 花朵*FlowerAdd + 人气*PopularityAdd 降序(与原 VisitGui 一致)
        final double fa = Main.JavaPlugin.getConfig().getDouble("FlowerAdd", 0);
        final double pa = Main.JavaPlugin.getConfig().getDouble("PopularityAdd", 0);
        Collections.sort(out, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                return Double.compare(value(b, fa, pa), value(a, fa, pa));
            }
        });
        return out;
    }

    private static double value(Row row, double fa, double pa) {
        try {
            return row.home.getFlowers() * fa + row.home.getPopularity() * pa;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 家园名去掉世界名前缀后的显示名(与原 VisitGui 一致) */
    private static String displayName(Home h) {
        String n = h.getName();
        String s = n == null ? "" : n.replace(Variable.world_prefix, "");
        return s.isEmpty() ? (n == null ? "" : n) : s;
    }

    private static List<Row> collectCheck(Player viewer) {
        List<Row> out = new ArrayList<>();
        String name = viewer.getName();
        if (Variable.bungee) {
            try {
                for (String world : MySQL.getAllWorlds()) {
                    boolean has = false;
                    if (world.equalsIgnoreCase(name)) {
                        has = true;
                    }
                    if (!has) {
                        for (String m : MySQL.getMembers(world)) {
                            if (m.equalsIgnoreCase(name) || m.equals("*")) {
                                has = true;
                                break;
                            }
                        }
                    }
                    if (!has) {
                        for (String m : MySQL.getOP(world)) {
                            if (m.equalsIgnoreCase(name) || m.equals("*")) {
                                has = true;
                                break;
                            }
                        }
                    }
                    if (has) {
                        out.add(new Row(world, loadHome(world)));
                    }
                }
            } catch (Throwable t) {
                warn("Check 数据加载失败(Bungee): " + t);
            }
        } else {
            File folder = new File(Variable.Tempf);
            File[] files = folder.listFiles();
            if (files == null) {
                return out;
            }
            for (File f : files) {
                String rawName = f.getName();
                if (!rawName.endsWith(".yml")) {
                    continue;
                }
                String token = rawName.substring(0, rawName.length() - 4);
                try {
                    YamlConfiguration yml = YamlConfiguration.loadConfiguration(f);
                    boolean has = token.equalsIgnoreCase(name); // 自己的家园总是可见
                    for (String m : yml.getStringList("Members")) {
                        if (m.equalsIgnoreCase(name) || m.equals("*")) {
                            has = true;
                            break;
                        }
                    }
                    if (!has) {
                        for (String m : yml.getStringList("OP")) {
                            if (m.equalsIgnoreCase(name) || m.equals("*")) {
                                has = true;
                                break;
                            }
                        }
                    }
                    if (has) {
                        out.add(new Row(token, loadHome(token)));
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    /* ---------------- 列表项外观与动作 ---------------- */

    /** 生成一个列表项; 返回 null 表示跳过该格 */
    private static ItemStack buildCell(FileConfiguration c, String kind, Player viewer, Row row, ConfigurationSection listCfg) {
        String overrideMat = listCfg == null ? "" : nz(listCfg.getString("Material", ""));
        String icon = (row.home != null && VISIT.equals(kind)) ? nz(row.home.getIcon()) : "";
        ItemStack base = null;
        boolean skullOwner = false;
        if (!overrideMat.isEmpty()) {
            base = resolve(overrideMat, 0);
        } else if (!icon.isEmpty()) {
            base = resolveIcon(icon);
        } else {
            String hm = cfgString(c, "HeadMaterial", "PLAYER_HEAD");
            boolean headish = hm.toUpperCase().contains("HEAD") || hm.toUpperCase().contains("SKULL");
            base = resolve(hm, 0);
            skullOwner = headish;
        }
        if (base == null) {
            return null;
        }
        if (skullOwner) {
            try {
                if (cfgBoolean(c, "EnableSkullSkin", true)) {
                    Player op = Bukkit.getPlayer(row.token);
                    if (op != null) {
                        ItemMeta im = base.getItemMeta();
                        if (im instanceof SkullMeta) {
                            ((SkullMeta) im).setOwningPlayer(op);
                            base.setItemMeta(im);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        String nm = listCfg == null ? "" : nz(listCfg.getString("Name", ""));
        if (nm.isEmpty()) {
            nm = defaultName(kind, row.token);
        }
        nm = nm.replace("<Name>", row.token).replace("<Player>", row.token);
        ItemMeta meta = base.getItemMeta();
        if (meta == null) {
            return null;
        }
        meta.setDisplayName(TemplateGuiManager.color(TemplateGuiManager.papi(viewer, nm)));
        List<String> lores = (listCfg != null && !listCfg.getStringList("Lores").isEmpty())
            ? listCfg.getStringList("Lores")
            : defaultLores(c, kind, viewer, row);
        List<String> outLores = new ArrayList<>();
        for (String line : lores) {
            if (line == null) {
                continue;
            }
            String s = line.replace("<Name>", row.token).replace("<Player>", row.token);
            outLores.add(TemplateGuiManager.color(TemplateGuiManager.papi(viewer, s)));
        }
        if (!outLores.isEmpty()) {
            meta.setLore(outLores);
        }
        base.setItemMeta(meta);
        return base;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** 兜底名称: 复刻原版 Lang 前后缀拼法 */
    private static String defaultName(String kind, String token) {
        String pfx = "", sfx = "";
        if (VISIT.equals(kind)) {
            pfx = nz(Variable.Lang_YML.getString("VisitGuiHomePrefix"));
            sfx = nz(Variable.Lang_YML.getString("VisitGuiHomeSuffix"));
        } else if (CHECK.equals(kind)) {
            pfx = nz(Variable.Lang_YML.getString("CheckGuiHomePrefix"));
            sfx = nz(Variable.Lang_YML.getString("CheckGuiHomeSuffix"));
        } else if (INVITE.equals(kind)) {
            pfx = nz(Variable.Lang_YML.getString("InviteGuiPrefix"));
        } else if (TRUST.equals(kind)) {
            pfx = nz(Variable.Lang_YML.getString("TrustGuiPrefix"));
        } else if (DENY.equals(kind)) {
            pfx = nz(Variable.Lang_YML.getString("DenyGuiPrefix"));
        }
        if (pfx.isEmpty() && sfx.isEmpty()) {
            return "&f" + token;
        }
        return pfx + token + sfx;
    }

    /** 模板配置项: 模板页未定义时回退到 GUI.yml 同名根键(保持原版样式生效) */
    private static String cfgString(FileConfiguration c, String key, String def) {
        String v = c.getString(key);
        if (v == null || v.isEmpty()) {
            v = Variable.GUI_YML == null ? null : Variable.GUI_YML.getString(key);
        }
        return v == null || v.isEmpty() ? def : v;
    }

    private static boolean cfgBoolean(FileConfiguration c, String key, boolean def) {
        if (c.contains(key)) {
            return c.getBoolean(key, def);
        }
        return Variable.GUI_YML != null && Variable.GUI_YML.contains(key)
            ? Variable.GUI_YML.getBoolean(key, def) : def;
    }

    /** 兜底 Lore: Visit 用 GUI.yml 的 VisitGuiLores(可插 <Name>),玩家类用语言文件 */
    private static List<String> defaultLores(FileConfiguration c, String kind, Player viewer, Row row) {
        List<String> out = new ArrayList<>();
        if (VISIT.equals(kind)) {
            List<String> def = c.getStringList("VisitGuiLores");
            if (def.isEmpty()) {
                def = Variable.GUI_YML == null ? new ArrayList<String>()
                    : Variable.GUI_YML.getStringList("VisitGuiLores");
            }
            if (!def.isEmpty()) {
                for (int i = 0; i < def.size() - 1; i++) {
                    out.add(nz(def.get(i)));
                }
                if (cfgBoolean(c, "VisitSlogan", false) && row.home != null) {
                    try {
                        out.addAll(row.home.getAdvertisement());
                    } catch (Throwable ignored) {
                    }
                }
                String last = def.get(def.size() - 1);
                if (last != null) {
                    out.add(last);
                }
            }
        } else if (INVITE.equals(kind) || TRUST.equals(kind) || DENY.equals(kind)) {
            String key = kind.equals(INVITE) ? "InviteGuiLores" : (kind.equals(TRUST) ? "TrustGuiLores" : "DenyGuiLores");
            List<String> def = Variable.Lang_YML.getStringList(key);
            for (String line : def) {
                if (line != null) {
                    out.add(line);
                }
            }
        }
        return out;
    }

    /** 点击动作: 页面 List 段未给 LeftInTo/RightInTo 时, 用各 Kind 原生命令语义 */
    private static Button actionFor(String kind, Row row, ConfigurationSection listCfg) {
        String left = listCfg == null ? "" : nz(listCfg.getString("LeftInTo", ""));
        String right = listCfg == null ? "" : nz(listCfg.getString("RightInTo", ""));
        boolean keepOpen = listCfg == null ? true : listCfg.getBoolean("KeepOpen", true);
        if (left.isEmpty() || right.isEmpty()) {
            String dl = "", dr = "";
            if (VISIT.equals(kind) || CHECK.equals(kind)) {
                dl = "sh v <Name>";
                dr = "sh v <Name>";
            } else if (INVITE.equals(kind)) {
                dl = "sh invite <Name>";
                dr = "sh kick <Name>";
            } else if (TRUST.equals(kind)) {
                dl = "sh trust <Name>";
                dr = "sh remove <Name>";
            } else if (DENY.equals(kind)) {
                dl = "sh deny <Name>";
                dr = "sh undeny <Name>";
            }
            if (left.isEmpty()) {
                left = dl;
            }
            if (right.isEmpty()) {
                right = dr;
            }
        }
        Button b = new Button();
        b.leftCommand = left.replace("<Name>", row.token).replace("<Player>", row.token);
        b.rightCommand = right.replace("<Name>", row.token).replace("<Player>", row.token);
        b.keepOpen = keepOpen;
        return b;
    }

    /** 解析材质字符串: 原版/带数据值/ItemsAdder/CraftEngine 等命名空间 */
    private static ItemStack resolve(String material, int subId) {
        try {
            return TemplateItemResolver.resolve(material, subId);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 家园图标(Home.getIcon): 兼容旧 Material:耐久 与 namespace:id 两种写法 */
    private static ItemStack resolveIcon(String icon) {
        int idx = icon.indexOf(':');
        if (idx > 0) {
            String head = icon.substring(0, idx);
            String tail = icon.substring(idx + 1);
            if (!tail.contains(":") && isInt(tail)) {
                // 旧格式 Material:数据值
                return resolve(head, Integer.parseInt(tail));
            }
        }
        // 多段或非数字耐久 => namespace:id 交给解析器(craftengine:ns:id / itemsadder:id ...)
        return resolve(icon, 0);
    }

    private static boolean isInt(String s) {
        try {
            Integer.parseInt(s);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void warn(String msg) {
        try {
            Main.JavaPlugin.getLogger().warning("[SelfHome-Template] " + msg);
        } catch (Throwable ignored) {
        }
    }
}
