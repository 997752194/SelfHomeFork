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
import org.bukkit.block.Block;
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

    /** 兼容 1.16: 除普通 AIR 外, 1.13+ 的 CAVE_AIR / VOID_AIR 同样视为空 */
    public static boolean isAirMaterial(Material material) {
        if (material == null || material == Material.AIR) {
            return true;
        }

        String name = material.name();
        return "CAVE_AIR".equals(name) || "VOID_AIR".equals(name);
    }

    public static boolean isAirBlock(Block block) {
        return block == null || isAirMaterial(block.getType());
    }

    public static boolean isPassableBlock(Block block) {
        if (block == null) {
            return true;
        }

        try {
            return block.isPassable();
        } catch (Throwable ignored) {
            return !block.getType().isSolid();
        }
    }

    /** 世界最低可建造高度: 1.17+ 反射兼容, 1.16 及以下无 getMinHeight 时返回 0 */
    public static int getWorldMinYCompat(World world) {
        if (world == null) {
            return 0;
        }

        try {
            return world.getMinHeight();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 世界最高高度(不含): 1.17+ 反射兼容, 1.16 及以下无 getMaxHeight 时返回 256 */
    public static int getWorldMaxYCompat(World world) {
        if (world == null) {
            return 256;
        }

        try {
            return world.getMaxHeight();
        } catch (Throwable ignored) {
            return 256;
        }
    }

    private static boolean isSolidAt(World world, int x, int y, int z) {
        try {
            Block block = world.getBlockAt(x, y, z);
            return !isAirMaterial(block.getType()) && block.getType().isSolid();
        } catch (Throwable ignored) {
            return false;
        }
    }

    // ===== 出生点危险方块名单: 配置文件为准, 缺失/非法时用内置默认兜底 =====
    private static final java.util.List<String> DEFAULT_SPAWN_HAZARD_BLOCKS = java.util.Arrays.asList(
        "LAVA", "MAGMA_BLOCK", "FIRE", "SOUL_FIRE", "CACTUS", "WATER"
    );
    private static final int SAFE_SEARCH_RADIUS = 3;
    private static volatile java.util.Set<String> spawnHazardCache = null;

    private static void addNormalizedHazard(java.util.Set<String> set, String raw) {
        if (raw == null) {
            return;
        }

        String s = raw.trim();
        int idx = s.indexOf(':');
        if (idx >= 0) {
            s = s.substring(idx + 1);
        }

        s = s.trim().toUpperCase(java.util.Locale.ROOT);
        if (!s.isEmpty()) {
            set.add(s);
        }
    }

    /** 重新读取 config.SpawnHazardBlocks: 键缺失/填 default/格式非法 -> 默认名单; 显式空列表 -> 不拦任何方块 */
    public static void refreshSpawnHazardCache() {
        java.util.Set<String> set = new java.util.HashSet<>();
        try {
            org.bukkit.configuration.file.FileConfiguration cfg = Main.JavaPlugin != null ? Main.JavaPlugin.getConfig() : null;
            if (cfg == null || !cfg.contains("SpawnHazardBlocks")) {
                set.addAll(DEFAULT_SPAWN_HAZARD_BLOCKS);
            } else {
                Object raw = cfg.get("SpawnHazardBlocks");
                if (raw instanceof String) {
                    String s = ((String)raw).trim();
                    if (s.isEmpty() || "default".equalsIgnoreCase(s)) {
                        set.addAll(DEFAULT_SPAWN_HAZARD_BLOCKS);
                    } else {
                        for (String part : s.split(",")) {
                            addNormalizedHazard(set, part);
                        }
                    }
                } else if (raw instanceof java.util.List) {
                    java.util.List<?> list = (java.util.List<?>) raw;
                    if (!list.isEmpty()) {
                        boolean useDefault = false;
                        for (Object o : list) {
                            if (o != null && "default".equalsIgnoreCase(String.valueOf(o).trim())) {
                                useDefault = true;
                                break;
                            }
                        }

                        if (useDefault) {
                            set.addAll(DEFAULT_SPAWN_HAZARD_BLOCKS);
                        } else {
                            for (Object o : list) {
                                addNormalizedHazard(set, o == null ? null : String.valueOf(o));
                            }
                        }
                    }
                } else {
                    set.addAll(DEFAULT_SPAWN_HAZARD_BLOCKS);
                }
            }
        } catch (Throwable ignored) {
            set.addAll(DEFAULT_SPAWN_HAZARD_BLOCKS);
        }

        spawnHazardCache = set;
    }

    public static java.util.Set<String> getSpawnHazardBlocks() {
        java.util.Set<String> cache = spawnHazardCache;
        if (cache == null) {
            refreshSpawnHazardCache();
            cache = spawnHazardCache;
        }

        return cache == null ? java.util.Collections.emptySet() : cache;
    }

    public static boolean isHazardMaterial(Material material) {
        if (material == null) {
            return false;
        }

        String name = material.name();
        int idx = name.indexOf(':');
        if (idx >= 0) {
            name = name.substring(idx + 1);
        }

        return getSpawnHazardBlocks().contains(name.trim().toUpperCase(java.util.Locale.ROOT));
    }

    private static boolean isHazardAt(World world, int x, int y, int z) {
        try {
            return isHazardMaterial(world.getBlockAt(x, y, z).getType());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 最终验收闸门: 高度合法 + 脚/头顶非实心非危险 + 脚下是实心且非危险地板 */
    public static boolean isSafeStandLocation(World world, int x, int y, int z) {
        if (world == null) {
            return false;
        }

        int minY = getWorldMinYCompat(world);
        int maxY = getWorldMaxYCompat(world);
        if (y < minY + 1 || y > maxY - 2) {
            return false;
        }

        if (isSolidAt(world, x, y, z) || isHazardAt(world, x, y, z)) {
            return false;
        }

        if (isSolidAt(world, x, y + 1, z) || isHazardAt(world, x, y + 1, z)) {
            return false;
        }

        if (!isSolidAt(world, x, y - 1, z) || isHazardAt(world, x, y - 1, z)) {
            return false;
        }

        return true;
    }

    private static void ensureHomeChunk(World world, int x, int z) {
        try {
            world.getChunkAt(x >> 4, z >> 4);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 在某根柱子按"目标高度优先(目标本身 → 向上 → 向下)"寻找通过最终验收的落脚 Y。
     * 找不到返回 Integer.MIN_VALUE。
     */
    private static int findSafeStandY(World world, int x, int z, int preferredY) {
        int minY = getWorldMinYCompat(world);
        int maxY = getWorldMaxYCompat(world);
        int safeMin = minY + 1;
        int safeMax = maxY - 2;
        if (safeMax < safeMin) {
            return Integer.MIN_VALUE;
        }

        int startY = preferredY;
        if (startY < safeMin) {
            startY = safeMin;
        }

        if (startY > safeMax) {
            startY = safeMax;
        }

        if (isSafeStandLocation(world, x, startY, z)) {
            return startY;
        }

        for (int y = startY + 1; y <= safeMax; y++) {
            if (isSafeStandLocation(world, x, y, z)) {
                return y;
            }
        }

        for (int y = startY - 1; y >= safeMin; y--) {
            if (isSafeStandLocation(world, x, y, z)) {
                return y;
            }
        }

        return Integer.MIN_VALUE;
    }

    private static int choosePlatformY(World world, int targetY, int minY, int maxY) {
        int safeY = targetY;
        if (safeY < minY + 2 || safeY > maxY - 2) {
            try {
                safeY = (int)Math.floor(world.getSpawnLocation().getY());
            } catch (Throwable ignored) {
            }
        }

        if (safeY < minY + 2) {
            safeY = 64;
        }

        if (safeY < minY + 2) {
            safeY = minY + 2;
        }

        if (safeY > maxY - 2) {
            safeY = maxY - 2;
        }

        return safeY;
    }

    /** 在 (x,z) 的 safeY 处垫玻璃并清理脚/头顶危险或实心方块; 返回最终验收是否通过 */
    private static boolean placePlatformAt(World world, int x, int z, int safeY) {
        try {
            ensureHomeChunk(world, x, z);
            int floorY = safeY - 1;
            if (!isSolidAt(world, x, floorY, z) || isHazardAt(world, x, floorY, z)) {
                world.getBlockAt(x, floorY, z).setType(Material.GLASS);
            }

            if (isSolidAt(world, x, safeY, z) || isHazardAt(world, x, safeY, z)) {
                world.getBlockAt(x, safeY, z).setType(Material.AIR);
            }

            if (isSolidAt(world, x, safeY + 1, z) || isHazardAt(world, x, safeY + 1, z)) {
                world.getBlockAt(x, safeY + 1, z).setType(Material.AIR);
            }
        } catch (Throwable ignored) {
        }

        return isSafeStandLocation(world, x, safeY, z);
    }

    /**
     * 从世界最高处向下扫描 (x,z) 所在方块柱, 返回最高的实心方块 Y; 整列没有实心方块(虚空)返回 Integer.MIN_VALUE。
     * 扫描前主动加载/生成区块, 避免 1.16 首次建家时出生区块未就绪、高度图返回 0 的问题。
     */
    public static int findTopSolidY(World world, int x, int z) {
        if (world == null) {
            return Integer.MIN_VALUE;
        }

        try {
            world.getChunkAt(x >> 4, z >> 4);
        } catch (Throwable ignored) {
        }

        int maxY = getWorldMaxYCompat(world);
        int minY = getWorldMinYCompat(world);
        for (int y = maxY - 1; y >= minY; y--) {
            if (isSolidAt(world, x, y, z)) {
                return y;
            }
        }

        return Integer.MIN_VALUE;
    }

    public static class HomeSafeLocation {
        public final Location location;
        public final boolean placedPlatform;
        public final boolean corrected;

        public HomeSafeLocation(Location location, boolean placedPlatform, boolean corrected) {
            this.location = location;
            this.placedPlatform = placedPlatform;
            this.corrected = corrected;
        }
    }

    /**
     * 把落点修正为安全可站立位置(传入 Location 不会被修改, 保留朝向):
     * 候选顺序: 本柱就近(目标→向上→向下) → 近邻柱(半径 1~3 圈) → 世界出生点 → 垫玻璃。
     * 每个候选都必须通过 isSafeStandLocation 最终验收; 危险方块(岩浆/水/火/仙人掌等)按配置文件为准、默认兜底。
     * 高度范围按版本兼容: 1.16 为 0~255(y < 0 自动收回有效范围), 1.18+ 为 -64~319。
     */
    public static HomeSafeLocation ensureSafeHomeLocation(World world, Location requested, boolean placePlatform) {
        if (world == null) {
            return new HomeSafeLocation(requested, false, false);
        }

        Location source = requested == null ? world.getSpawnLocation() : requested;
        if (source == null) {
            return new HomeSafeLocation(null, false, false);
        }

        Location loc = source.clone();
        if (loc.getWorld() == null) {
            loc.setWorld(world);
        }

        int x = (int)Math.floor(loc.getX());
        int z = (int)Math.floor(loc.getZ());
        int minY = getWorldMinYCompat(world);
        int maxY = getWorldMaxYCompat(world);
        int targetY = (int)Math.floor(loc.getY());

        int safeMin = minY + 1;
        int safeMax = maxY - 2;
        if (safeMax < safeMin) {
            safeMax = safeMin;
        }

        int startY = targetY;
        if (startY < safeMin) {
            startY = safeMin;
        }

        if (startY > safeMax) {
            startY = safeMax;
        }

        ensureHomeChunk(world, x, z);

        // 1. 本柱就近寻找
        int sameY = findSafeStandY(world, x, z, startY);
        if (sameY != Integer.MIN_VALUE) {
            loc.setY(sameY);
            return new HomeSafeLocation(loc, false, sameY != targetY);
        }

        // 2. 近邻柱: 以目标为中心一圈一圈向外找(避免整列实心顶到世界顶时无处可放)
        for (int radius = 1; radius <= SAFE_SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }

                    int cx = x + dx;
                    int cz = z + dz;
                    ensureHomeChunk(world, cx, cz);
                    int cy = findSafeStandY(world, cx, cz, startY);
                    if (cy != Integer.MIN_VALUE) {
                        loc.setX(cx + 0.5);
                        loc.setZ(cz + 0.5);
                        loc.setY(cy);
                        return new HomeSafeLocation(loc, false, true);
                    }
                }
            }
        }

        // 3. 退回世界出生点所在柱
        Location spawn = world.getSpawnLocation();
        if (spawn != null) {
            int sx = (int)Math.floor(spawn.getX());
            int sz = (int)Math.floor(spawn.getZ());
            ensureHomeChunk(world, sx, sz);
            int sy = findSafeStandY(world, sx, sz, (int)Math.floor(spawn.getY()));
            if (sy != Integer.MIN_VALUE) {
                loc.setX(sx + 0.5);
                loc.setZ(sz + 0.5);
                loc.setY(sy);
                return new HomeSafeLocation(loc, false, true);
            }
        }

        // 4. 实在找不到安全站位: 开启保护时在原位置垫玻璃并清理危险/实心方块
        if (placePlatform) {
            int safeY = choosePlatformY(world, targetY, minY, maxY);
            if (placePlatformAt(world, x, z, safeY)) {
                loc.setY(safeY);
                return new HomeSafeLocation(loc, true, true);
            }
        }

        // 5. 保护关闭且无安全点: 至少把高度收回当前版本合法范围
        loc.setY(startY);
        return new HomeSafeLocation(loc, false, startY != targetY);
    }

    public static Location getNotAir(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return loc;
        }

        HomeSafeLocation safe = ensureSafeHomeLocation(loc.getWorld(), loc, true);
        return safe != null && safe.location != null ? safe.location : loc;
    }

    /** 出生点检查通过后再传送玩家进家园世界(保留朝向); 垫平台时发送提示 */
    public static boolean teleportHomeSafely(Player player, Location target, boolean notify) {
        if (player == null || target == null || target.getWorld() == null) {
            return false;
        }

        boolean protect = Main.JavaPlugin.getConfig().getBoolean("EnableSpawnProtection");
        HomeSafeLocation safe = ensureSafeHomeLocation(target.getWorld(), target, protect);
        if (safe == null || safe.location == null) {
            return false;
        }

        if (notify && safe.placedPlatform) {
            String message = Variable.Lang_YML.getString("SpawnProtection");
            if (message != null) {
                player.sendMessage(message);
            }
        }

        return player.teleport(safe.location);
    }

    /** 按版本兼容写入世界出生点(1.7.10/1.7.2 用 int 重载) */
    public static void setWorldSpawnCompat(World world, Location loc) {
        if (world == null || loc == null) {
            return;
        }

        if (!Bukkit.getVersion().contains("1.7.10") && !Bukkit.getVersion().contains("1.7.2")) {
            world.setSpawnLocation(loc);
        } else {
            world.setSpawnLocation((int)loc.getX(), (int)loc.getY(), (int)loc.getZ());
        }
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

    /**
     * 不区分大小写地剥掉家园世界前缀, 返回小写的家园名。
     * Paper 26.x 会把自定义维度路径强制小写(磁盘为 selfhomeworld/aiermin),
     * 而配置里的前缀是 SelfHomeWorld/, 直接用 String.replace 剥不掉, 会导致
     * "站在自己家园里也被判定成不是家园"。
     */
    public static String stripHomePrefix(String worldName) {
        if (worldName == null) {
            return "";
        }

        String n = worldName.trim();
        int idx = n.indexOf(':');
        if (idx >= 0) {
            n = n.substring(idx + 1);                       // 去掉 minecraft: 命名空间
        }

        String prefix = Variable.world_prefix == null ? "" : Variable.world_prefix;
        if (!prefix.isEmpty() && n.length() >= prefix.length()
            && n.regionMatches(true, 0, prefix, 0, prefix.length())) {
            n = n.substring(prefix.length());
        }

        return n.toLowerCase();
    }

    /** 取某个世界对应的家园名(小写); 非家园世界会返回世界名本身的小写 */
    public static String homeNameOf(World world) {
        return world == null ? "" : stripHomePrefix(world.getName());
    }

    /** 是否为已存在的家园(不区分大小写) */
    public static boolean CheckIsHome(String name) {
        String key = stripHomePrefix(name);
        if (key.isEmpty()) {
            return false;
        }

        for (String home : Variable.list_home) {
            if (home != null && stripHomePrefix(home).equals(key)) {
                return true;
            }
        }

        return false;
    }

    /** 立即把家园登记进缓存名单(不等 5 秒定时刷新), 解决首次进家时判定不到新家的问题 */
    public static void registerHome(String homeName) {
        String key = stripHomePrefix(homeName);
        if (key.isEmpty()) {
            return;
        }

        if (!CheckIsHome(key)) {
            Variable.list_home.add(key);
        }
    }

    /** 事件热路径使用: 先查缓存名单; 单服下兜底看 playerdata 有无该家园存档(有则顺手登记) */
    public static boolean isHomeWorld(World world) {
        if (world == null) {
            return false;
        }

        String worldName = world.getName();
        if (CheckIsHome(worldName)) {
            return true;
        }

        if (!Variable.bungee && findHomeDataFile(stripHomePrefix(worldName)) != null) {
            registerHome(worldName);
            return true;
        }

        return false;
    }

    /** 按家园名找 playerdata 下的记录文件(忽略大小写), 找不到返回 null */
    public static File findHomeDataFile(String name) {
        String key = stripHomePrefix(name);
        File folder = new File(Variable.Tempf);
        if (!folder.isDirectory()) {
            return null;
        }

        File[] files = folder.listFiles();
        if (files == null) {
            return null;
        }

        for (File f : files) {
            String fn = f.getName();
            if (fn.toLowerCase().endsWith(".yml")
                && fn.substring(0, fn.length() - 4).equalsIgnoreCase(key)) {
                return f;
            }
        }

        return null;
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
                return MySQL.getThundering(homeName);            } else if (field.equalsIgnoreCase("GameRules")) {
                return MySQL.getGameRules(homeName);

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
                MySQL.setThundering(homeName, value);            } else if (field.equalsIgnoreCase("GameRules")) {
                MySQL.setGameRules(homeName, value);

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

        String v = enable ? "true" : "false";
        setGameRuleCompat(world, "spawn_mobs", "doMobSpawning", v);
        setGameRuleCompat(world, "spawn_monsters", "doMobSpawning", v);
    }

    public static void setHomeMobSpawn(String homeName, Boolean value) {
        writeHomeField(homeName, "MobSpawn", value == null ? "" : String.valueOf(value));
    }

    // ===== 家园级 gamerule: 白名单 + 新旧 ID 兼容 + 持久化 =====
    // 结构: {26.2 新 ID, 旧版本名, 类型(bool/int), config 默认键}
    // 新增规则只需在这里加一行, 命令/应用/持久化会自动生效。

    public static final String[][] HOME_GAMERULES = new String[][] {
        {"keep_inventory", "keepInventory", "bool", "KeepInventory"},
        {"mob_griefing", "mobGriefing", "bool", "mobGriefing"},
        {"spawn_mobs", "doMobSpawning", "bool", "doMobSpawning"},
        {"spawn_monsters", "doMobSpawning", "bool", "doMobSpawning"},
        {"fire_spread_radius_around_player", "doFireTick", "int", "doFireTick"},
    };

    /** 按 id 找白名单定义, 找不到返回 null */
    public static String[] findHomeGameRule(String id) {
        if (id == null) {
            return null;
        }

        String key = id.trim().toLowerCase().replace('-', '_');
        for (String[] def : HOME_GAMERULES) {
            if (def[0].equalsIgnoreCase(key) || def[1].equalsIgnoreCase(key)) {
                return def;
            }
        }

        return null;
    }

    /** 兼容读取: 新 ID 有值则用, 否则退回旧名 */
    public static String getGameRuleCompat(World world, String newId, String legacyId) {
        if (world == null) {
            return "";
        }

        try {
            String v = world.getGameRuleValue(newId);
            if (v != null && !v.isEmpty()) {
                return v;
            }
        } catch (Throwable ignored) {
        }

        if (legacyId != null) {
            try {
                String v = world.getGameRuleValue(legacyId);
                if (v != null) {
                    return v;
                }
            } catch (Throwable ignored) {
            }
        }

        return "";
    }

    /** 兼容写入: 先试 26.2 新 ID, 失败再试旧名; 都失败返回 false */
    public static boolean setGameRuleCompat(World world, String newId, String legacyId, String value) {
        if (world == null || value == null) {
            return false;
        }

        try {
            if (world.setGameRuleValue(newId, value)) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        if (legacyId != null) {
            try {
                return world.setGameRuleValue(legacyId, value);
            } catch (Throwable ignored) {
            }
        }

        return false;
    }

    /** 白名单规则的全局默认值(来自 config) */
    public static String defaultHomeGameRule(String[] def) {
        if (def == null) {
            return null;
        }

        String key = def[3];
        if ("int".equalsIgnoreCase(def[2])) {
            if ("doFireTick".equalsIgnoreCase(key)) {
                return Main.JavaPlugin.getConfig().getBoolean(key, true) ? "128" : "0";
            }

            return "0";
        }

        return Main.JavaPlugin.getConfig().getBoolean(key, true) ? "true" : "false";
    }

    /** 序列化: id=value;id=value */
    public static String serializeHomeRules(java.util.Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) {
                continue;
            }

            if (sb.length() > 0) {
                sb.append(';');
            }

            sb.append(e.getKey()).append('=').append(e.getValue());
        }

        return sb.toString();
    }

    public static java.util.Map<String, String> parseHomeRules(String raw) {
        java.util.Map<String, String> map = new java.util.LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }

        for (String part : raw.split(";")) {
            String p = part.trim();
            int idx = p.indexOf('=');
            if (idx <= 0) {
                continue;
            }

            String id = p.substring(0, idx).trim().toLowerCase();
            String val = p.substring(idx + 1).trim();
            if (!id.isEmpty() && !val.isEmpty()) {
                map.put(id, val);
            }
        }

        return map;
    }

    /** 读取该家园对某条规则的自定义值; 未自定义返回 "" */
    public static String getHomeGameRule(String homeName, String id) {
        java.util.Map<String, String> map = parseHomeRules(readHomeField(homeName, "GameRules"));
        String v = map.get(id == null ? "" : id.toLowerCase());
        return v == null ? "" : v;
    }

    /** 写入(或清除, value 传空)某条规则的自定义值 */
    public static void setHomeGameRule(String homeName, String id, String value) {
        java.util.Map<String, String> map = parseHomeRules(readHomeField(homeName, "GameRules"));
        if (value == null || value.isEmpty()) {
            map.remove(id == null ? "" : id.toLowerCase());
        } else {
            map.put(id.toLowerCase(), value);
        }

        writeHomeField(homeName, "GameRules", serializeHomeRules(map));
    }

    /** 把家园的规则应用到世界(未自定义的走 config 默认) */
    public static void applyHomeGameRules(World world, String homeName) {
        if (world == null || homeName == null) {
            return;
        }

        java.util.Map<String, String> custom = parseHomeRules(readHomeField(homeName, "GameRules"));
        for (String[] def : HOME_GAMERULES) {
            String val = custom.get(def[0]);
            if ((val == null || val.isEmpty()) && def[0].startsWith("spawn_")) {
                String mob = readHomeField(homeName, "MobSpawn");   // 兼容 /sh mobspawn
                if (mob != null && !mob.isEmpty()) {
                    val = mob;
                }
            }

            if (val == null || val.isEmpty()) {
                val = defaultHomeGameRule(def);
            }

            setGameRuleCompat(world, def[0], def[1], val);
        }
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
