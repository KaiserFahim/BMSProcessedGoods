package bms.processed;
import java.lang.reflect.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.logging.Logger;
public final class FixedPriceVerification {
 static Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static Object call(Object o,String name,Class<?>[] types,Object...args)throws Exception{return o.getClass().getMethod(name,types).invoke(o,args);}
 static double number(Object o){return ((Number)o).doubleValue();}
 public static boolean exactMatches(Object key,Object item){try{
  boolean matches=(boolean)call(key,"matches",new Class[]{item.getClass().getSuperclass()==Object.class?item.getClass():Class.forName("org.bukkit.inventory.ItemStack",true,key.getClass().getClassLoader())},item);
  if(!matches)return false;
  if((boolean)call(key,"isMmo",new Class[]{})||(boolean)call(key,"isEco",new Class[]{}))return true;
  Object meta=call(item,"getItemMeta",new Class[]{});
  if(meta!=null&&(boolean)Class.forName("org.bukkit.inventory.meta.ItemMeta",true,key.getClass().getClassLoader()).getMethod("hasItemModel").invoke(meta))return false;
  return (boolean)key.getClass().getMethod("isPlainVanilla",Class.forName("org.bukkit.inventory.ItemStack",true,key.getClass().getClassLoader())).invoke(null,item);
 }catch(Exception e){throw new IllegalStateException("Exact sale identity check failed",e);}}
 public static void verify(Object plugin,Object sender){
  List<String> errors=new ArrayList<>(),details=new ArrayList<>();int entries=0,sales=0,premium=0,keyStocks=0,premiumStocks=0;
  try{
   Method setup=plugin.getClass().getDeclaredMethod("setup");setup.setAccessible(true);setup.invoke(plugin);
   Object shop=field(plugin,"shop");ClassLoader loader=shop.getClass().getClassLoader();Class<?> bukkit=loader.loadClass("org.bukkit.Bukkit"),stack=loader.loadClass("org.bukkit.inventory.ItemStack");
   Object sg=bukkit.getMethod("getPluginManager").invoke(null);sg=sg.getClass().getMethod("getPlugin",String.class).invoke(sg,"SellGUI");
   Object pm=call(sg,"getPriceManager",new Class[]{});Method sgPrice=pm.getClass().getMethod("getItemPrice",stack);
   Object custom=call(shop,"customItems",new Class[]{});
   if((boolean)call(shop,"isGlobalBuyRatioEnabled",new Class[]{}))errors.add("Global buy ratio is enabled");
   for(String name:(Collection<String>)call(shop,"menuNames",new Class[]{})){
    Object menu=call(shop,"menu",new Class[]{String.class},name);
    for(Object e:(List<?>)field(menu,"entries")){
     Object trade=field(e,"trade");String key=(String)field(e,"key");String tag=name+"/"+key;
     String stock=(String)field(e,"stockVar");
     if(stock!=null&&!stock.isBlank()){
      Method read=shop.getClass().getDeclaredMethod("primalStock",String.class);read.setAccessible(true);int remaining=((Number)read.invoke(null,stock)).intValue();
      if(name.equals("market/premiums/keys")){if(remaining<0||remaining>1000)errors.add("Invalid key stock "+stock+"="+remaining);keyStocks++;details.add("KEY STOCK "+key+"="+remaining+" / 1000");}
      else if(name.startsWith("market/premiums/")){premiumStocks++;if(remaining<0||remaining>100)errors.add("Invalid premium item stock "+stock+"="+remaining);}
      else errors.add("Unexpected stock limit: "+tag);
     }
     if(trade==null)continue;entries++;
     Method buy=shop.getClass().getDeclaredMethod("effectiveBuyMoney",e.getClass()),sell=shop.getClass().getDeclaredMethod("effectiveSellMoney",e.getClass());buy.setAccessible(true);sell.setAccessible(true);
     double actualBuy=number(buy.invoke(shop,e)),actualSell=number(sell.invoke(shop,e));
     Map<String,Double> buys=(Map<String,Double>)field(trade,"buy"),sells=(Map<String,Double>)field(trade,"sell");
     double expectedBuy=buys.getOrDefault("money",0d),expectedSell=sells.getOrDefault("money",0d);
     if(Math.abs(actualBuy-expectedBuy)>.000001)errors.add(tag+" buy "+actualBuy+" != "+expectedBuy);
     if(Math.abs(actualSell-expectedSell)>.000001)errors.add(tag+" sell "+actualSell+" != "+expectedSell);
     if((boolean)field(trade,"dynamic"))errors.add(tag+" dynamic prices enabled");
     String mode=(String)field(trade,"mode");Object template=null;
     String cid=(String)field(e,"customId");if(cid!=null)template=call(custom,"getItem",new Class[]{String.class},cid);
     if(template==null)template=field(e,"customStack");if(template==null)template=field(e,"stack");
     Object item=field(e,"item");if(template==null&&item!=null)template=call(item,"create",new Class[]{});
     if(template==null)continue;
     if(name.contains("/premiums/")){premium++;if(name.equals("market/premiums/keys")&&number(sgPrice.invoke(pm,template))>0)errors.add("Premium key is sellable as a vanilla item: "+tag);continue;}
     if(expectedSell<=0||!Set.of("BOTH","SELL").contains(mode))continue;
     double unit=actualSell/Math.max(1,((Number)field(e,"amount")).intValue());double sale=number(sgPrice.invoke(pm,template));sales++;
     if(Math.abs(unit-sale)>.000001)errors.add(tag+" SellGUI/sellall "+sale+" != shop "+unit);
     if(key.equals("paper")||key.equals("wooden_pickaxe"))details.add(tag+" BUY="+actualBuy+" SELL="+actualSell+" SELLGUI/SELLALL="+sale);
    }
   }
   if(keyStocks!=5)errors.add("Expected 5 key stock limits, got "+keyStocks);
  }catch(Throwable t){errors.add(t.toString());if(t.getCause()!=null)errors.add("Cause: "+t.getCause());}
  try{
   String report="FIXED PRICE AUDIT "+(errors.isEmpty()?"PASS":"FAIL")+": "+entries+" trades; "+sales+" regular sell prices compared exactly; "+premium+" premium trade items; "+premiumStocks+" premium item stocks (100 each); "+keyStocks+" key stocks (1000 each). No player inventory or balance changed.\n"+String.join("\n",details)+"\n"+String.join("\n",errors);
   File folder=(File)call(plugin,"getDataFolder",new Class[]{});Files.writeString(folder.toPath().resolve("fixed-price-verification.txt"),report);
   ((Logger)call(plugin,"getLogger",new Class[]{})).info(report);
   Class.forName("org.bukkit.command.CommandSender",true,plugin.getClass().getClassLoader()).getMethod("sendMessage",String.class).invoke(sender,report);
  }catch(Exception e){throw new IllegalStateException(e);}
 }
}
