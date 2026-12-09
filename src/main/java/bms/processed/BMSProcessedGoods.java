package bms.processed;

import java.util.*;

import java.lang.reflect.*;

import java.nio.file.*;

import org.bukkit.*;

import org.bukkit.command.*;

import org.bukkit.inventory.*;

import org.bukkit.configuration.ConfigurationSection;

import org.bukkit.plugin.*;

import org.bukkit.event.*;

import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import org.bukkit.plugin.java.JavaPlugin;







public final class BMSProcessedGoods extends JavaPlugin implements CommandExecutor,Listener {

 private final Map<Material,List<String>> byType=new EnumMap<>(Material.class);

 private Object shop;private Object mythic;private Method factory;

 public void onEnable(){saveDefaultConfig();Bukkit.getPluginManager().registerEvents(this,this);getCommand("bmsgoodsadmin").setExecutor(this);Bukkit.getScheduler().runTaskLater(this,()->{try{setup();sync();}catch(Exception e){getLogger().log(java.util.logging.Level.SEVERE,"Processed goods registration failed",e);}},200L);}

 private void setup() throws Exception{Plugin p=Bukkit.getPluginManager().getPlugin("PixelProfiler");Field f=p.getClass().getDeclaredField("shopManager");f.setAccessible(true);shop=f.get(p);Object mm=Bukkit.getPluginManager().getPlugin("MythicMobs");mythic=mm.getClass().getMethod("getItemManager").invoke(mm);factory=mythic.getClass().getMethod("getItemStack",String.class);}

 private ItemStack item(String id)throws Exception{return (ItemStack)factory.invoke(mythic,id);}

 private void sync()throws Exception{reloadConfig();ConfigurationSection root=getConfig().getConfigurationSection("products");int n=0;byType.clear();for(String id:root.getKeys(false)){ItemStack s=item(id);if(s==null||s.getType().isAir())throw new IllegalStateException("Missing Mythic product "+id);s.setAmount(1);byType.computeIfAbsent(s.getType(),t->new ArrayList<>()).add(id);saveCustomItem(root.getString(id+".custom-id"),s);n++;}shop.getClass().getMethod("reload").invoke(shop);getLogger().info("SYNC PASS: "+n+" exact Mythic product templates registered; shop reloaded.");}

 private Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}

 private Object customItems()throws Exception{return shop.getClass().getMethod("customItems").invoke(shop);}
 private ItemStack customItem(String id)throws Exception{Object manager=customItems();return (ItemStack)manager.getClass().getMethod("getItem",String.class).invoke(manager,id);}
 private void saveCustomItem(String id,ItemStack item)throws Exception{Object manager=customItems();manager.getClass().getMethod("saveItem",String.class,ItemStack.class).invoke(manager,id,item);}
 @SuppressWarnings("unchecked") private Collection<String> menuNames()throws Exception{return (Collection<String>)shop.getClass().getMethod("menuNames").invoke(shop);}
 private Object menu(String name)throws Exception{return shop.getClass().getMethod("menu",String.class).invoke(shop,name);}
 private boolean matchesCustom(ItemStack actual,ItemStack template)throws Exception{return (boolean)shop.getClass().getMethod("matchesCustom",ItemStack.class,ItemStack.class).invoke(null,actual,template);}

 private record Candidate(ItemStack template,Object entry,int amount,Object key){}

 private final Map<Material,List<Candidate>> saleIndex=new EnumMap<>(Material.class);private Object indexedRoot;

 private void index()throws Exception{Object root=menu("market");if(root==indexedRoot&&!saleIndex.isEmpty())return;saleIndex.clear();for(String name:menuNames()){if(name.toLowerCase(Locale.ROOT).contains("premium"))continue;for(Object e:(List<?>)field(menu(name),"entries")){Object trade=field(e,"trade");if(trade==null||"BUY".equalsIgnoreCase((String)field(trade,"mode")))continue;String cid=(String)field(e,"customId");ItemStack t=cid==null?(ItemStack)field(e,"customStack"):customItem(cid);Object key=null;if(t==null&&cid!=null)continue;if(t==null){key=field(e,"item");if(key!=null)t=(ItemStack)key.getClass().getMethod("create").invoke(key);}if(t==null||t.getType().isAir())continue;double v=entryPrice(e);if(v<=0||!Double.isFinite(v))continue;saleIndex.computeIfAbsent(t.getType(),k->new ArrayList<>()).add(new Candidate(t,e,Math.max(1,(int)field(e,"amount")),key));}}indexedRoot=root;}

 private double entryPrice(Object e)throws Exception{Method p=shop.getClass().getDeclaredMethod("effectiveSellMoney",e.getClass());p.setAccessible(true);return ((Number)p.invoke(shop,e)).doubleValue();}

 public double unitPrice(ItemStack stack){if(stack==null||shop==null)return 0;try{index();double best=0;for(Candidate c:saleIndex.getOrDefault(stack.getType(),List.of()))if(c.key()!=null?FixedPriceVerification.exactMatches(c.key(),stack):matchesCustom(stack,c.template()))best=Math.max(best,entryPrice(c.entry())/c.amount());return best;}catch(Exception e){throw new IllegalStateException("Regular shop custom-item price lookup failed",e);}}

 @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void sellAllAlias(PlayerCommandPreprocessEvent e){String text=e.getMessage().trim();if(text.equalsIgnoreCase("/sell all")||text.toLowerCase(Locale.ROOT).startsWith("/sell all ")){e.setCancelled(true);String tail=text.length()>9?text.substring(9).trim():"";e.getPlayer().performCommand("sellgui:sellall"+(tail.isEmpty()?"":" "+tail));}}

 private void diagnose(){Plugin sg=Bukkit.getPluginManager().getPlugin("SellGUI");if(sg==null){getLogger().warning("SellGUI missing");return;}getLogger().info("SELLGUI SOURCE "+sg.getClass().getProtectionDomain().getCodeSource().getLocation());getLogger().info("SELLGUI CLASS "+sg.getClass().getName());for(Field f:sg.getClass().getDeclaredFields()){try{f.setAccessible(true);Object v=f.get(sg);if(v!=null)getLogger().info("SELLGUI FIELD "+f.getName()+" "+v.getClass().getName());}catch(Exception ignored){}}}

 private void audit(CommandSender sender)throws Exception{

  setup();ConfigurationSection root=getConfig().getConfigurationSection("products");int n=0;List<String> errors=new ArrayList<>();Method count=shop.getClass().getDeclaredMethod("countEntry",org.bukkit.entity.Player.class,shop.getClass().getClassLoader().loadClass("org.illustro.pixelprofile.shop.ShopManager$Entry"));count.setAccessible(true);Method price=shop.getClass().getDeclaredMethod("effectiveSellMoney",shop.getClass().getClassLoader().loadClass("org.illustro.pixelprofile.shop.ShopManager$Entry"));price.setAccessible(true);

  Map<String,Object> entries=new HashMap<>();for(String menu:menuNames()){Object m=menu(menu);for(Object e:(List<?>)field(m,"entries")){String custom=(String)field(e,"customId");if(custom!=null)entries.put(custom,e);}}

  for(String id:root.getKeys(false)){try{String cid=root.getString(id+".custom-id");ItemStack actual=item(id),template=customItem(cid);if(!matchesCustom(actual,template))throw new IllegalStateException("factory identity mismatch");if(matchesCustom(new ItemStack(actual.getType()),template))throw new IllegalStateException("vanilla identity accepted");Object e=entries.get(cid);if(e==null)throw new IllegalStateException("sell menu missing");double expected=root.getDouble(id+".sell-price"),got=((Number)price.invoke(shop,e)).doubleValue();if(Math.abs(expected-got)>.001)throw new IllegalStateException("price mismatch "+got+"/"+expected);

    ItemStack stack=actual.clone();stack.setAmount(3);ItemStack[] contents={stack,new ItemStack(actual.getType(),5)};

    PlayerInventory inv=(PlayerInventory)Proxy.newProxyInstance(getClassLoader(),new Class[]{PlayerInventory.class},(o,m,a)->m.getName().equals("getStorageContents")?contents:defaults(m.getReturnType()));

    org.bukkit.entity.Player player=(org.bukkit.entity.Player)Proxy.newProxyInstance(getClassLoader(),new Class[]{org.bukkit.entity.Player.class},(o,m,a)->m.getName().equals("getInventory")?inv:defaults(m.getReturnType()));

    if(((Number)count.invoke(shop,player,e)).intValue()!=3)throw new IllegalStateException("native sale quantity did not exclude vanilla");Object sg=Bukkit.getPluginManager().getPlugin("SellGUI");Object pm=sg.getClass().getMethod("getPriceManager").invoke(sg);Method sgPrice=pm.getClass().getMethod("getItemPrice",ItemStack.class);double actualPrice=((Number)sgPrice.invoke(pm,actual)).doubleValue();if(Math.abs(actualPrice-expected)>.001)throw new IllegalStateException("SellGUI mismatch "+actualPrice+"/"+expected);double stackedPrice=((Number)sgPrice.invoke(pm,stack)).doubleValue();if(Math.abs(stackedPrice-expected)>.001)throw new IllegalStateException("SellGUI stack-unit mismatch");n++;

   }catch(Exception ex){errors.add(id+": "+ex);}}

  int regular=0,premium=0;Object sg=Bukkit.getPluginManager().getPlugin("SellGUI");Object pm=sg.getClass().getMethod("getPriceManager").invoke(sg);Method sgPrice=pm.getClass().getMethod("getItemPrice",ItemStack.class);

  for(String name:menuNames()){for(Object e:(List<?>)field(menu(name),"entries")){Object trade=field(e,"trade");if(trade==null)continue;String cid=(String)field(e,"customId");ItemStack t=cid==null?(ItemStack)field(e,"customStack"):customItem(cid);if(t==null){Object key=field(e,"item");if(key!=null)t=(ItemStack)key.getClass().getMethod("create").invoke(key);}if(t==null||t.getType().isAir())continue;

   if(name.toLowerCase(Locale.ROOT).contains("premium")){if(unitPrice(t)>0)errors.add("premium custom item unexpectedly in regular-sale index: "+name);premium++;continue;}

   if("BUY".equalsIgnoreCase((String)field(trade,"mode")))continue;double expected=entryPrice(e);if(expected<=0||!Double.isFinite(expected))continue;double actual=((Number)sgPrice.invoke(pm,t)).doubleValue();if(actual<=0||!Double.isFinite(actual))errors.add("regular shop sale unavailable in SellGUI: "+name+"/"+field(e,"key"));regular++;

  }}

  String report="AUDIT "+(errors.isEmpty()?"PASS":"FAIL")+": "+n+"/"+root.getKeys(false).size()+" products; "+regular+" regular sale entries; "+premium+" premium entries checked; exact identities, plain-item rejection, native shop AND SellGUI prices, per-item quantities and plain-item rejection. "+errors;getLogger().info(report);sender.sendMessage(report);Files.writeString(getDataFolder().toPath().resolve("audit.txt"),report);

 }

 private Object defaults(Class<?> c){if(c==boolean.class)return false;if(c==int.class)return 0;if(c==long.class)return 0L;if(c==double.class)return 0D;if(c==float.class)return 0F;return null;}

 public boolean onCommand(CommandSender s,Command c,String l,String[] a){try{setup();if(a.length>0&&a[0].equalsIgnoreCase("sync"))sync();else if(a.length>0&&a[0].equalsIgnoreCase("diagnose"))diagnose();else audit(s);}catch(Exception ex){s.sendMessage("Processed goods error: "+ex);getLogger().log(java.util.logging.Level.SEVERE,"Goods command failed",ex);}return true;}

}
