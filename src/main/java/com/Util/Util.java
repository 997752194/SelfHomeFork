package com.Util;

import com.SelfHome.Main;
import com.SelfHome.Redis;
import com.SelfHome.Variable;
import de.tr7zw.nbtapi.NBTItem;
import de.tr7zw.nbtapi.NBTTileEntity;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

public class Util {
    public static void clearCache(final String p, final String papi_name) {
        (new BukkitRunnable() {
            public void run() {
                List<Redis> list = Variable.cache;

                for (int i = 0; i < list.size(); i++) {
                    Redis redis = list.get(i);
                    if (redis != null && redis.name.equalsIgnoreCase(p) && redis.papi_name.equalsIgnoreCase(papi_name)) {
                        list.remove(redis);
                    }
                }

                Variable.cache = list;
            }
        }).runTaskLater(Main.JavaPlugin, Variable.Lang_YML.getLong("PlaceHolders.RefreshTime") * 20L);
    }

    public static Location getAir(Location loc) {
        Location clo = loc.clone();

        double i;
        for (i = 255.0; i >= 0.0; i--) {
            Location temp = clo.clone();
            temp.setY(i + 20.0);
            if (loc.getWorld().getBlockAt(temp).getType() != Material.AIR) {
                break;
            }
        }

        if (i != 0.0) {
            return clo;
        }

        loc.setY(i);
        return loc;
    }

    public static Location getNotAir(Location loc) {
        return loc;
    }

    public static List<Chunk> getchunkmap(Location loc1, Location loc2, Location loc3, Location loc4) {
        List<Chunk> chunkmap = new ArrayList<>();
        double Ax = loc1.getX();
        double Az = loc1.getZ();
        double Bx = loc2.getX();
        double Bz = loc2.getZ();
        double Dx = loc3.getX();
        double Dz = loc3.getZ();
        double Ex = loc4.getX();
        double Ez = loc4.getZ();
        double minX = Math.min(Ax, Math.min(Bx, Math.min(Dx, Ex)));
        double maxX = Math.max(Ax, Math.max(Bx, Math.max(Dx, Ex)));
        double minZ = Math.min(Az, Math.min(Bz, Math.min(Dz, Ez)));
        double maxZ = Math.max(Az, Math.max(Bz, Math.max(Dz, Ez)));

        for (double x = minX; x <= maxX; x += 16.0) {
            for (double z = minZ; z <= maxZ; z += 16.0) {
                Location temp = loc1.getWorld().getSpawnLocation();
                temp.setX(x);
                temp.setZ(z);
                Chunk chunk = loc1.getWorld().getBlockAt(temp).getChunk();
                chunkmap.add(chunk);
            }
        }

        return chunkmap;
    }

    public static String getNBTString(BlockState state) {
        NBTTileEntity tent = new NBTTileEntity(state);
        String name = "";

        try {
            name = "id:" + state.getType().toString().toUpperCase() + ":" + state.getData() + ",nbt:" + tent.asNBTString().toUpperCase();
        } catch (Exception e) {
            name = String.valueOf(state.getType().toString().toUpperCase()) + ":" + state.getData();
        }

        return name;
    }

    public static String getItemNBTString(ItemStack i) {
        if (i == null) {
            return "AIR";
        }

        if (i.getType() == Material.AIR) {
            return "AIR";
        }

        NBTItem nbti = new NBTItem(i);
        String name = "";

        try {
            name = "id:" + i.getType().toString().toUpperCase() + ":" + i.getDurability() + ",nbt:" + nbti.asNBTString().toUpperCase();
        } catch (Exception e) {
            name = String.valueOf(i.getType().toString().toUpperCase()) + ":" + i.getDurability();
        }

        return name;
    }

    public static String getAliasName(String name) {
        String result = null;
        if (Variable.Lang_YML.getStringList("PlaceHolders.OtherWorldAlias") == null) {
            result = name;
        } else {
            for (int e = 0; e < Variable.Lang_YML.getStringList("PlaceHolders.OtherWorldAlias").size(); e++) {
                String[] temp = ((String)Variable.Lang_YML.getStringList("PlaceHolders.OtherWorldAlias").get(e)).split(",");
                if (temp[0].equalsIgnoreCase(name)) {
                    result = temp[1];
                }
            }
        }

        return result;
    }

    public static boolean CheckIsHome(String name) {
        return Variable.list_home.contains(name.replace(Variable.world_prefix, ""));
    }

    public static void deleteFile(File file) {
        if (file.exists()) {
            try {
                if (file.isDirectory()) {
                    File[] files = file.listFiles();
                    if (files.length > 0) {
                        File[] arrayOfFile = files;
                        int i = files.length;

                        for (int b = 0; b < i; b++) {
                            File aFile = arrayOfFile[b];
                            deleteFile(aFile);
                        }
                    }
                }

                file.delete();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // 计算家园世界的磁盘目录候选: 真实目录优先, 再按不同版本存档布局推导;
    // 每个候选末段必须等于家园名, 且不等于世界容器/主世界目录, 防止误删
    public static List<File> getHomeWorldFolderCandidates(String name, World capturedWorld) {
        String key = String.valueOf(name).replace(Variable.world_prefix, "");
        LinkedHashSet<File> set = new LinkedHashSet<>();
        File container = Bukkit.getWorldContainer();
        File mainFolder = null;
        if (!Bukkit.getWorlds().isEmpty()) {
            mainFolder = Bukkit.getWorlds().get(0).getWorldFolder();
        }
        // 1. 世界卸载前捕获的真实目录 (Paper 26.x 实际为 <主世界>\dimensions\minecraft\<前缀><家>)
        if (capturedWorld != null) {
            try {
                File wf = capturedWorld.getWorldFolder();
                if (wf != null) {
                    set.add(wf);
                }
            } catch (Throwable ignored) {
            }
        }
        if (mainFolder != null) {
            // 2. Paper 1.21.2+/26.x 新存档布局
            set.add(new File(new File(mainFolder, "dimensions" + File.separator + "minecraft"), Variable.world_prefix + key));
        }
        File root = new File(Variable.single_server_gen);
        // 3. 旧 Paper 目录嵌套布局 (无前缀的 fork 端即根目录直存)
        set.add(new File(root, Variable.world_prefix + key));
        // 4. 1.16.5 等经典布局: world/<家>
        set.add(new File(new File(root, "world"), key));

        List<File> result = new ArrayList<>();
        for (File f : set) {
            if (f == null) {
                continue;
            }
            if (!f.getName().equalsIgnoreCase(key)) {
                continue;
            }
            if (container != null && container.getAbsolutePath().equalsIgnoreCase(f.getAbsolutePath())) {
                continue;
            }
            if (mainFolder != null && mainFolder.getAbsolutePath().equalsIgnoreCase(f.getAbsolutePath())) {
                continue;
            }
            result.add(f);
        }
        return result;
    }

    // 解析"即将创建/加载"的家园世界目标目录 (统一新版/旧版布局推导, 替代散布在命令层的分支判断):
    // - Paper 1.21.2+/26.x 新版存档布局(world_prefix 为 SelfHomeWorld/ 且非 1.20.1/Arclight 系):
    //   世界目录 = <主世界>\dimensions\minecraft\<world_prefix><家>, 与删除候选第 2 项一致;
    // - 无前缀经典旧端(如 1.16.5): <单端生成目录>\world\<家>;
    // - Arclight / 1.20.1 / 带前缀旧端: <单端生成目录>\<world_prefix><家> 平铺.
    public static File getHomeWorldTargetFolder(String name) {
        String key = String.valueOf(name).replace(Variable.world_prefix, "");
        File mainFolder = null;
        if (!Bukkit.getWorlds().isEmpty()) {
            try {
                mainFolder = Bukkit.getWorlds().get(0).getWorldFolder();
            } catch (Throwable ignored) {
            }
        }
        String ver = Bukkit.getVersion().toString().toUpperCase();
        boolean arclightOr1201 = ver.contains("ARCLIGHT") || ver.contains("1.20.1");
        if (mainFolder != null && !Variable.world_prefix.isEmpty() && !arclightOr1201) {
            return new File(new File(mainFolder, "dimensions" + File.separator + "minecraft"), Variable.world_prefix + key);
        }
        if (Variable.world_prefix.isEmpty() && !arclightOr1201) {
            return new File(new File(new File(Variable.single_server_gen), "world"), key);
        }
        return new File(new File(Variable.single_server_gen), Variable.world_prefix + key);
    }

    // 卸载后兜底清理: 定时重试删除所有候选目录, 全部消失才结束 (沿用原有 30 次失败告警逻辑)
    public static void scheduleDeleteHomeWorld(String name, World capturedWorld) {
        scheduleDeleteHomeWorld(name, capturedWorld, null);
    }

    // 带完成回调的版本(reset 重建世界使用): 无论删除成功/超时/世界被重新加载都会触发,
    // 由调用方自行校验世界状态后再继续
    public static void scheduleDeleteHomeWorld(String name, World capturedWorld, final Runnable onDeleted) {
        final List<File> candidates = getHomeWorldFolderCandidates(name, capturedWorld);
        final String worldName = String.valueOf(Variable.world_prefix) + String.valueOf(name).replace(Variable.world_prefix, "");
        (new BukkitRunnable() {
            int delete_try = 0;
            public void run() {
                if (Bukkit.getWorld(worldName) != null) {
                    cancel();
                    if (onDeleted != null) {
                        onDeleted.run();
                    }
                    return;
                }
                boolean remain = false;
                for (File f : candidates) {
                    if (f.exists()) {
                        deleteFile(f);
                        if (f.exists()) {
                            remain = true;
                        }
                    }
                }
                if (remain) {
                    delete_try++;
                    if (delete_try > 30) {
                        String remainPath = "";
                        for (File f : candidates) {
                            if (f.exists()) {
                                remainPath = remainPath + (remainPath.isEmpty() ? "" : " ; ") + f.getAbsolutePath();
                            }
                        }
                        Bukkit.getLogger().warning("[SelfHomeMain] 家园世界文件夹删除失败,请手动删除: " + remainPath);
                        cancel();
                        if (onDeleted != null) {
                            onDeleted.run();
                        }
                    }
                } else {
                    cancel();
                    if (onDeleted != null) {
                        onDeleted.run();
                    }
                }
            }
        }).runTaskTimer(Main.JavaPlugin, 10L, 20L);
    }

    // 创建前同步清理旧残留 (世界未加载, 纯推导路径); 返回是否全部删除成功
    public static boolean deleteHomeWorldFolderSync(String name) {
        boolean remain = false;
        for (File f : getHomeWorldFolderCandidates(name, null)) {
            if (f.exists()) {
                deleteFile(f);
                if (f.exists()) {
                    remain = true;
                }
            }
        }
        return !remain;
    }

    public static void copyDir(String oldDir, String newDir) {
        File srcDir = new File(oldDir);
        if (srcDir.exists() && srcDir.isDirectory()) {
            File destDir = new File(newDir);
            if (!destDir.exists() && destDir.mkdirs()) {
                File[] files = srcDir.listFiles();
                File[] arrayOfFile = files;
                int i = files.length;

                for (int b = 0; b < i; b++) {
                    File f = arrayOfFile[b];
                    if (f.isFile()) {
                        copyFile(f, new File(newDir, f.getName()));
                    } else if (f.isDirectory()) {
                        copyDir(String.valueOf(oldDir) + File.separator + f.getName(), String.valueOf(newDir) + File.separator + f.getName());
                    }
                }
            }
        }
    }

    public static void copyFile(File oldDir, File newDir) {
        BufferedInputStream bufferedInputStream = null;
        BufferedOutputStream bufferedOutputStream = null;
        byte[] b = new byte[1024];

        try {
            bufferedInputStream = new BufferedInputStream(new FileInputStream(oldDir));
            bufferedOutputStream = new BufferedOutputStream(new FileOutputStream(newDir));

            int len;
            while ((len = bufferedInputStream.read(b)) > -1) {
                bufferedOutputStream.write(b, 0, len);
            }

            bufferedOutputStream.flush();
        } catch (IOException var19) {
        } finally {
            if (bufferedInputStream != null) {
                try {
                    bufferedInputStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }

            if (bufferedOutputStream != null) {
                try {
                    bufferedOutputStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    public static Boolean CheckOwnerAndManagerAndOP(Player p, String name) {
        boolean return_boolean = false;
        if (p.getName().equalsIgnoreCase(name)) {
            return_boolean = true;
        }

        if (p.isOp()) {
            return_boolean = true;
        }

        if (Variable.bungee) {
            List<String> ops = MySQL.getOP(name);

            for (int e = 0; e < ops.size(); e++) {
                if (ops.get(e).equalsIgnoreCase(p.getName())) {
                    return_boolean = true;
                    break;
                }
            }
        } else {
            File f = new File(Variable.Tempf, String.valueOf(name) + ".yml");
            if (f.exists()) {
                YamlConfiguration yml = YamlConfiguration.loadConfiguration(f);
                List<String> OP = yml.getStringList("OP");
                Boolean CheckOP = false;
                if (OP == null) {
                    OP = new ArrayList<>();
                }

                for (int i = 0; i < OP.size(); i++) {
                    if (OP.get(i).equalsIgnoreCase(p.getName())) {
                        CheckOP = true;
                    }
                }

                if (CheckOP) {
                    return_boolean = true;
                }
            } else {
                return_boolean = false;
            }
        }

        return return_boolean;
    }

    public static Boolean Check(Player p, String name) {
        name = name.replace(Variable.world_prefix, "");
        boolean result = false;
        File f = new File(Variable.Tempf, String.valueOf(name) + ".yml");
        if (CheckOwnerAndManagerAndOP(p, name)) {
            return true;
        }

        if (Variable.bungee) {
            List<String> ops = MySQL.getMembers(name);

            for (int e = 0; e < ops.size(); e++) {
                if (ops.get(e).equalsIgnoreCase(p.getName()) || ops.get(e).equals("*")) {
                    result = true;
                    break;
                }
            }
        } else if (f.exists()) {
            YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration(f);
            List<String> Members = yamlConfiguration.getStringList("Members");
            Boolean CheckMembers = false;
            if (Members == null) {
                Members = new ArrayList<>();
            }

            for (int i = 0; i < Members.size(); i++) {
                if (Members.get(i).equalsIgnoreCase(p.getName()) || Members.get(i).equals("*")) {
                    result = true;
                    break;
                }
            }
        } else {
            result = false;
        }

        return result;
    }

    public static Boolean CheckBlack(Player p, String name) {
        boolean check = false;
        if (Variable.bungee) {
            List<String> ops = MySQL.getDenys(name);

            for (int e = 0; e < ops.size(); e++) {
                if (ops.get(e).equalsIgnoreCase(p.getName())) {
                    check = true;
                    break;
                }
            }
        } else {
            File f = new File(Variable.Tempf, String.valueOf(name) + ".yml");
            if (f.exists()) {
                YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration(f);
                List<String> Members = yamlConfiguration.getStringList("Denys");
                Boolean CheckMembers = false;
                if (Members == null) {
                    Members = new ArrayList<>();
                }

                for (int i = 0; i < Members.size(); i++) {
                    if (Members.get(i).equalsIgnoreCase(p.getName())) {
                        check = true;
                        break;
                    }
                }
            } else {
                check = false;
            }
        }

        return check;
    }

    public static Boolean CheckIllegalName(Player p) {
        String name = p.getName();
        if (!name.contains("|")
            && !name.contains("&")
            && !name.contains("!")
            && !name.contains("@")
            && !name.contains("^")
            && !name.contains("*")
            && !name.toUpperCase().contains("DIM")) {
            for (int i = 0; i < Main.JavaPlugin.getConfig().getStringList("IlleagalName").size(); i++) {
                String temp = (String)Main.JavaPlugin.getConfig().getStringList("IlleagalName").get(i);
                if (p.getName().equalsIgnoreCase(temp)) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    public static void refreshBorder(final World world) {
        (new BukkitRunnable() {
            public void run() {
                if (Util.CheckIsHome(world.getName().replace(Variable.world_prefix, ""))) {
                        // HolographicDisplays disabled for Paper 1.21
                        return;

                }
            }
        }).runTask(Main.JavaPlugin);
    }

    // ===== #9 / reset: 家园级刷怪(doMobSpawning)与天气(雨/雷) 状态的读写与应用 =====
    // 字段存储: bungee 模式在 MySQL 表行, 单服模式在家园 <name>.yml 的键
    // 空值("" / 键缺失) = 未自定义, 回退 config 默认

    private static String readHomeField(String homeName, String field) {
        if (Variable.bungee) {
            if (field.equalsIgnoreCase("MobSpawn")) {
                return MySQL.getMobSpawn(homeName);
            } else if (field.equalsIgnoreCase("storm")) {
                return MySQL.getStorm(homeName);
            } else if (field.equalsIgnoreCase("thundering")) {
                return MySQL.getThundering(homeName);
            }

            return "";
        }

        File f2 = new File(Variable.Tempf, String.valueOf(homeName) + ".yml");
        if (!f2.exists()) {
            return "";
        }

        YamlConfiguration yml = YamlConfiguration.loadConfiguration(f2);
        return yml.isSet(field) ? String.valueOf(yml.get(field)) : "";
    }

    private static void writeHomeField(String homeName, String field, String value) {
        if (Variable.bungee) {
            if (field.equalsIgnoreCase("MobSpawn")) {
                MySQL.setMobSpawn(homeName, value);
            } else if (field.equalsIgnoreCase("storm")) {
                MySQL.setStorm(homeName, value);
            } else if (field.equalsIgnoreCase("thundering")) {
                MySQL.setThundering(homeName, value);
            }

            return;
        }

        File f2 = new File(Variable.Tempf, String.valueOf(homeName) + ".yml");
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(f2);
        yml.set(field, value);

        try {
            yml.save(f2);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void applyHomeMobSpawn(World world, String homeName) {
        if (world == null || homeName == null) {
            return;
        }

        boolean enable;
        String stored = readHomeField(homeName, "MobSpawn");
        if (stored == null || stored.isEmpty()) {
            enable = Main.JavaPlugin.getConfig().getBoolean("doMobSpawning");
        } else {
            enable = Boolean.parseBoolean(stored);
        }

        world.setGameRuleValue("doMobSpawning", enable ? "true" : "false");
    }

    public static void setHomeMobSpawn(String homeName, Boolean value) {
        writeHomeField(homeName, "MobSpawn", value == null ? "" : String.valueOf(value));
    }

    public static void applyHomeWeather(World world, String homeName) {
        if (world == null || homeName == null) {
            return;
        }

        String storm = readHomeField(homeName, "storm");
        String thundering = readHomeField(homeName, "thundering");
        if (!storm.isEmpty()) {
            world.setStorm(Boolean.parseBoolean(storm));
        }

        if (!thundering.isEmpty()) {
            world.setThundering(Boolean.parseBoolean(thundering));
        }
    }

    public static void snapshotHomeWeather(String homeName, World world) {
        if (world == null) {
            return;
        }

        writeHomeField(homeName, "storm", String.valueOf(world.hasStorm()));
        writeHomeField(homeName, "thundering", String.valueOf(world.isThundering()));
    }

    // ===== #7: 家园等级初始档(建家/进家自动抬级) 与 per-player 升级上限 =====
    // 无 SelfHome.Level.<i> 权限时: 初始 1 级(向后兼容), 升级上限沿用 config MaxLevel(向后兼容)

    public static int getHomeStartLevel(Player p) {
        int maxLevel = Main.JavaPlugin.getConfig().getInt("MaxLevel", 1);
        if (maxLevel <= 0) {
            maxLevel = 1;
        }

        for (int i = maxLevel; i > 0; i--) {
            if (p.hasPermission("SelfHome.Level." + i) && !p.isOp()) {
                return i;
            }
        }

        return 1;
    }

    public static int getPlayerMaxLevel(Player p) {
        int maxLevel = Main.JavaPlugin.getConfig().getInt("MaxLevel", 1);
        if (maxLevel <= 0) {
            maxLevel = 1;
        }

        if (p.isOp()) {
            return maxLevel;
        }

        for (int i = maxLevel; i > 0; i--) {
            if (p.hasPermission("SelfHome.Level." + i)) {
                return i;
            }
        }

        return maxLevel;
    }
}
