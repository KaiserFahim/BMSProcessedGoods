/*
 * Decompiled with CFR 0.152.
 */
package bms.processed;

import java.lang.invoke.CallSite;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.illustro.pixelprofile.items.ItemKey;
import org.illustro.pixelprofile.shop.ShopManager;

public final class BMSProcessedGoods
extends JavaPlugin
implements CommandExecutor,
Listener {
    private final Map<Material, List<String>> byType = new EnumMap<Material, List<String>>(Material.class);
    private ShopManager shop;
    private Object mythic;
    private Method factory;
    private final Map<Material, List<Candidate>> saleIndex = new EnumMap<Material, List<Candidate>>(Material.class);
    private Object indexedRoot;

    public void onEnable() {
        this.saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getCommand("bmsgoodsadmin").setExecutor((CommandExecutor)this);
        Bukkit.getScheduler().runTaskLater((Plugin)this, () -> {
            try {
                this.setup();
                this.sync();
            }
            catch (Exception exception) {
                this.getLogger().log(Level.SEVERE, "Processed goods registration failed", exception);
            }
        }, 200L);
    }

    private void setup() throws Exception {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("PixelProfiler");
        Field field = plugin.getClass().getDeclaredField("shopManager");
        field.setAccessible(true);
        this.shop = (ShopManager)field.get(plugin);
        Plugin plugin2 = Bukkit.getPluginManager().getPlugin("MythicMobs");
        this.mythic = plugin2.getClass().getMethod("getItemManager", new Class[0]).invoke((Object)plugin2, new Object[0]);
        this.factory = this.mythic.getClass().getMethod("getItemStack", String.class);
    }

    private ItemStack item(String string) throws Exception {
        return (ItemStack)this.factory.invoke(this.mythic, string);
    }

    private void sync() throws Exception {
        this.reloadConfig();
        ConfigurationSection configurationSection = this.getConfig().getConfigurationSection("products");
        int n = 0;
        this.byType.clear();
        for (String string : configurationSection.getKeys(false)) {
            ItemStack itemStack = this.item(string);
            if (itemStack == null || itemStack.getType().isAir()) {
                throw new IllegalStateException("Missing Mythic product " + string);
            }
            itemStack.setAmount(1);
            this.byType.computeIfAbsent(itemStack.getType(), material -> new ArrayList()).add(string);
            this.shop.customItems().saveItem(configurationSection.getString(string + ".custom-id"), itemStack);
            ++n;
        }
        this.shop.reload();
        this.getLogger().info("SYNC PASS: " + n + " exact Mythic product templates registered; shop reloaded.");
    }

    private Object field(Object object, String string) throws Exception {
        Field field = object.getClass().getDeclaredField(string);
        field.setAccessible(true);
        return field.get(object);
    }

    private void index() throws Exception {
        ShopManager.Menu menu = this.shop.menu("market");
        if (menu == this.indexedRoot && !this.saleIndex.isEmpty()) {
            return;
        }
        this.saleIndex.clear();
        for (String string : this.shop.menuNames()) {
            if (string.toLowerCase(Locale.ROOT).contains("premium")) continue;
            for (Object e : (List)this.field(this.shop.menu(string), "entries")) {
                double d;
                Object object = this.field(e, "trade");
                if (object == null || "BUY".equalsIgnoreCase((String)this.field(object, "mode"))) continue;
                String string2 = (String)this.field(e, "customId");
                ItemStack itemStack = string2 == null ? (ItemStack)this.field(e, "customStack") : this.shop.customItems().getItem(string2);
                ItemKey itemKey = null;
                if (itemStack == null && string2 != null) continue;
                if (itemStack == null && (itemKey = (ItemKey)this.field(e, "item")) != null) {
                    itemStack = itemKey.create();
                }
                if (itemStack == null || itemStack.getType().isAir() || (d = this.entryPrice(e)) <= 0.0 || !Double.isFinite(d)) continue;
                this.saleIndex.computeIfAbsent(itemStack.getType(), material -> new ArrayList()).add(new Candidate(itemStack, e, Math.max(1, (Integer)this.field(e, "amount")), itemKey));
            }
        }
        this.indexedRoot = menu;
    }

    private double entryPrice(Object object) throws Exception {
        Method method = ShopManager.class.getDeclaredMethod("effectiveSellMoney", object.getClass());
        method.setAccessible(true);
        return ((Number)method.invoke((Object)this.shop, object)).doubleValue();
    }

    public double unitPrice(ItemStack itemStack) {
        if (itemStack == null || this.shop == null) {
            return 0.0;
        }
        try {
            this.index();
            double d = 0.0;
            for (Candidate candidate : this.saleIndex.getOrDefault(itemStack.getType(), List.of())) {
                if (!(candidate.key() != null ? candidate.key().matches(itemStack) : ShopManager.matchesCustom((ItemStack)itemStack, (ItemStack)candidate.template()))) continue;
                d = Math.max(d, this.entryPrice(candidate.entry()) / (double)candidate.amount());
            }
            return d;
        }
        catch (Exception exception) {
            throw new IllegalStateException("Regular shop custom-item price lookup failed", exception);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void sellAllAlias(PlayerCommandPreprocessEvent playerCommandPreprocessEvent) {
        String string = playerCommandPreprocessEvent.getMessage().trim();
        if (string.equalsIgnoreCase("/sell all") || string.toLowerCase(Locale.ROOT).startsWith("/sell all ")) {
            playerCommandPreprocessEvent.setCancelled(true);
            String string2 = string.length() > 9 ? string.substring(9).trim() : "";
            playerCommandPreprocessEvent.getPlayer().performCommand("sellgui:sellall" + (String)(string2.isEmpty() ? "" : " " + string2));
        }
    }

    private void diagnose() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("SellGUI");
        if (plugin == null) {
            this.getLogger().warning("SellGUI missing");
            return;
        }
        this.getLogger().info("SELLGUI SOURCE " + String.valueOf(plugin.getClass().getProtectionDomain().getCodeSource().getLocation()));
        this.getLogger().info("SELLGUI CLASS " + plugin.getClass().getName());
        for (Field field : plugin.getClass().getDeclaredFields()) {
            try {
                field.setAccessible(true);
                Object object = field.get(plugin);
                if (object == null) continue;
                this.getLogger().info("SELLGUI FIELD " + field.getName() + " " + object.getClass().getName());
            }
            catch (Exception exception) {
                // empty catch block
            }
        }
    }

    private void audit(CommandSender commandSender) throws Exception {
        ItemStack itemStack;
        Object object2;
        Object object3;
        Object object4;
        Object object52;
        Object object6;
        this.setup();
        ConfigurationSection configurationSection = this.getConfig().getConfigurationSection("products");
        int n = 0;
        ArrayList<CallSite> arrayList = new ArrayList<CallSite>();
        Method method2 = ShopManager.class.getDeclaredMethod("countEntry", Player.class, Class.forName("org.illustro.pixelprofile.shop.ShopManager$Entry"));
        method2.setAccessible(true);
        Method method3 = ShopManager.class.getDeclaredMethod("effectiveSellMoney", Class.forName("org.illustro.pixelprofile.shop.ShopManager$Entry"));
        method3.setAccessible(true);
        HashMap hashMap = new HashMap();
        for (String string : this.shop.menuNames()) {
            object6 = this.shop.menu(string);
            for (Object object52 : (List)this.field(object6, "entries")) {
                object4 = (String)this.field(object52, "customId");
                if (object4 == null) continue;
                hashMap.put((String)object4, object52);
            }
        }
        for (String string : configurationSection.getKeys(false)) {
            try {
                object6 = configurationSection.getString(string + ".custom-id");
                object3 = this.item(string);
                object52 = this.shop.customItems().getItem((String)object6);
                if (!ShopManager.matchesCustom((ItemStack)object3, object52)) {
                    throw new IllegalStateException("factory identity mismatch");
                }
                if (ShopManager.matchesCustom((ItemStack)new ItemStack(object3.getType()), object52)) {
                    throw new IllegalStateException("vanilla identity accepted");
                }
                object4 = hashMap.get(object6);
                if (object4 == null) {
                    throw new IllegalStateException("sell menu missing");
                }
                double d = configurationSection.getDouble(string + ".sell-price");
                Object[] objectArray2 = new Object[]{object4};
                double d2 = ((Number)method3.invoke((Object)this.shop, objectArray2)).doubleValue();
                if (Math.abs(d - d2) > 0.001) {
                    throw new IllegalStateException("price mismatch " + d2 + "/" + d);
                }
                object2 = object3.clone();
                object2.setAmount(3);
                itemStack = new ItemStack[]{object2, new ItemStack(object3.getType(), 5)};
                PlayerInventory playerInventory = (PlayerInventory)Proxy.newProxyInstance(this.getClassLoader(), new Class[]{PlayerInventory.class}, (arg_0, arg_1, arg_2) -> this.lambda$audit$0((ItemStack[])itemStack, arg_0, arg_1, arg_2));
                Player player = (Player)Proxy.newProxyInstance(this.getClassLoader(), new Class[]{Player.class}, (object, method, objectArray) -> method.getName().equals("getInventory") ? playerInventory : this.defaults(method.getReturnType()));
                if (((Number)method2.invoke((Object)this.shop, player, object4)).intValue() != 3) {
                    throw new IllegalStateException("native sale quantity did not exclude vanilla");
                }
                Plugin plugin = Bukkit.getPluginManager().getPlugin("SellGUI");
                Object object7 = plugin.getClass().getMethod("getPriceManager", new Class[0]).invoke((Object)plugin, new Object[0]);
                Method method4 = object7.getClass().getMethod("getItemPrice", ItemStack.class);
                Object[] objectArray3 = new Object[]{object3};
                double d3 = ((Number)method4.invoke(object7, objectArray3)).doubleValue();
                if (Math.abs(d3 - d) > 0.001) {
                    throw new IllegalStateException("SellGUI mismatch " + d3 + "/" + d);
                }
                Object[] objectArray4 = new Object[]{object2};
                double d4 = ((Number)method4.invoke(object7, objectArray4)).doubleValue();
                if (Math.abs(d4 - d) > 0.001) {
                    throw new IllegalStateException("SellGUI stack-unit mismatch");
                }
                ++n;
            }
            catch (Exception exception) {
                arrayList.add((CallSite)((Object)(string + ": " + String.valueOf(exception))));
            }
        }
        int n2 = 0;
        int n3 = 0;
        object6 = Bukkit.getPluginManager().getPlugin("SellGUI");
        object3 = object6.getClass().getMethod("getPriceManager", new Class[0]).invoke(object6, new Object[0]);
        object52 = object3.getClass().getMethod("getItemPrice", ItemStack.class);
        for (String string : this.shop.menuNames()) {
            for (Object e : (List)this.field(this.shop.menu(string), "entries")) {
                double d;
                Object object8;
                Object object9 = this.field(e, "trade");
                if (object9 == null) continue;
                object2 = (String)this.field(e, "customId");
                ItemStack itemStack2 = itemStack = object2 == null ? (ItemStack)this.field(e, "customStack") : this.shop.customItems().getItem((String)object2);
                if (itemStack == null && (object8 = this.field(e, "item")) != null) {
                    itemStack = (ItemStack)object8.getClass().getMethod("create", new Class[0]).invoke(object8, new Object[0]);
                }
                if (itemStack == null || itemStack.getType().isAir()) continue;
                if (string.toLowerCase(Locale.ROOT).contains("premium")) {
                    if (this.unitPrice(itemStack) > 0.0) {
                        arrayList.add((CallSite)((Object)("premium custom item unexpectedly in regular-sale index: " + string)));
                    }
                    ++n3;
                    continue;
                }
                if ("BUY".equalsIgnoreCase((String)this.field(object9, "mode")) || (d = this.entryPrice(e)) <= 0.0 || !Double.isFinite(d)) continue;
                double d5 = ((Number)((Method)object52).invoke(object3, itemStack)).doubleValue();
                if (d5 <= 0.0 || !Double.isFinite(d5)) {
                    arrayList.add((CallSite)((Object)("regular shop sale unavailable in SellGUI: " + string + "/" + String.valueOf(this.field(e, "key")))));
                }
                ++n2;
            }
        }
        object4 = "AUDIT " + (arrayList.isEmpty() ? "PASS" : "FAIL") + ": " + n + "/" + configurationSection.getKeys(false).size() + " products; " + n2 + " regular sale entries; " + n3 + " premium entries checked; exact identities, plain-item rejection, native shop AND SellGUI prices, per-item quantities and plain-item rejection. " + String.valueOf(arrayList);
        this.getLogger().info((String)object4);
        commandSender.sendMessage((String)object4);
        Files.writeString(this.getDataFolder().toPath().resolve("audit.txt"), (CharSequence)object4, new OpenOption[0]);
    }

    private Object defaults(Class<?> clazz) {
        if (clazz == Boolean.TYPE) {
            return false;
        }
        if (clazz == Integer.TYPE) {
            return 0;
        }
        if (clazz == Long.TYPE) {
            return 0L;
        }
        if (clazz == Double.TYPE) {
            return 0.0;
        }
        if (clazz == Float.TYPE) {
            return Float.valueOf(0.0f);
        }
        return null;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        try {
            this.setup();
            if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("sync")) {
                this.sync();
            } else if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("diagnose")) {
                this.diagnose();
            } else {
                this.audit(commandSender);
            }
        }
        catch (Exception exception) {
            commandSender.sendMessage("Processed goods error: " + String.valueOf(exception));
            this.getLogger().log(Level.SEVERE, "Goods command failed", exception);
        }
        return true;
    }

    private /* synthetic */ Object lambda$audit$0(ItemStack[] itemStackArray, Object object, Method method, Object[] objectArray) throws Throwable {
        return method.getName().equals("getStorageContents") ? itemStackArray : this.defaults(method.getReturnType());
    }

    private record Candidate(ItemStack template, Object entry, int amount, ItemKey key) {
    }
}

