# Run with Java 25. Use the production methods with in-memory player and economy doubles.
param([string]$Java = "java")
$ErrorActionPreference = 'Stop'
$source = Get-Content "$PSScriptRoot/../src/main/java/me/better/darkcore/trade/TradeModule.java" -Raw
function Get-TradeSection($start, $end) {
   $i = $source.IndexOf($start)
   $j = $source.IndexOf($end, $i)
   return $source.Substring($i, $j - $i)
}
$file = Join-Path ([IO.Path]::GetTempPath()) ("TradeCheck-" + [guid]::NewGuid() + ".java")
try {
@"
import java.util.*;
class TradeCheck {
 record ItemStack(int type,int count){
 int getAmount(){return count;} int getMaxStackSize(){return 64;}
 boolean isSimilar(ItemStack other){return other.type==type;}
 ItemStack asQuantity(int n){return new ItemStack(type,n);}
 boolean isEmpty(){return count==0;}
 }
 static class Bukkit{static boolean isOwnedByCurrentRegion(Player p){return true;}}
 static class Player {
 UUID id=UUID.randomUUID(); int xp=20; boolean online=true; Offer owner;
 ItemStack[] items=new ItemStack[2];
 Player getInventory(){return this;} ItemStack getItem(int i){return items[i];}
 ItemStack[] getStorageContents(){return items.clone();}
 void setStorageContents(ItemStack[] array){items=array;}
 boolean isOnline(){return online;} boolean isConnected(){return online;} boolean isDead(){return false;}
 Player getOpenInventory(){return this;} Player getTopInventory(){return this;}
 Offer getHolder(){return owner;} UUID getUniqueId(){return id;}
 int calculateTotalExperiencePoints(){return xp;} void setExperienceLevelAndProgress(int n){xp=n;}
 String getName(){return "Test";}
 }
 static class Offer {
 Player player=new Player(); int money,xp; boolean editing,ready=true;
 Map<Integer,ItemStack> items=new LinkedHashMap<>();
 $(Get-TradeSection 'static ItemStack[] pack' 'private final class Session')
 static class EconomyModule {
 Map<UUID,Double> balances=new HashMap<>(); boolean fail;
 EconomyModule getService(){return this;} EconomyModule getCurrencies(){return this;}
 EconomyModule getCache(){return this;} Optional<EconomyModule> get(String s){return Optional.of(this);}
 String getId(){return "money";} double clamp(double d){return Math.min(1000,d);}
 double getBalance(UUID u,Object c){return balances.get(u);}
 void put(UUID u,String c,double d,boolean dirty){balances.put(u,d);}
 boolean transfer(UUID a,UUID b,Object c,double n,String actor){
 balances.put(a,balances.get(a)-n);if(fail)throw new IllegalStateException();
 balances.put(b,balances.get(b)+n);return true;}
 }
 EconomyModule bank=new EconomyModule();
 TradeCheck plugin=this; EconomyModule getModuleManager(){return bank;}
 java.util.logging.Logger getLogger(){return java.util.logging.Logger.getGlobal();}
 Map<Player,TradeCheck> active=new HashMap<>();
 Offer a=new Offer(),b=new Offer(); Offer[] sides={a,b};
 int seconds=5,revision=1;
 String issue;
 $(Get-TradeSection 'static int parseAmount' 'private static ItemStack icon')
 $(Get-TradeSection 'String fundsIssue()' 'void draw()')
 $(Get-TradeSection 'void reset()' 'synchronized void click')
 $(Get-TradeSection 'boolean valid()' 'void monitor')
 $(Get-TradeSection 'String exchange' 'synchronized void end')
 void run(){
 for(Offer o:sides){active.put(o.player,this);o.player.owner=o;bank.balances.put(o.player.id,100.0);}
 a.money=15;a.xp=5;
 assert parseAmount("24k",true)==24000 && parseAmount("1.5K",true)==1500;
 assert parseAmount("2.25m",true)==2250000 && parseAmount("24k",false)==-1;
 assert parseAmount("0.0001k",true)==-1 && parseAmount("999999999m",true)==-1;
 a.items.put(0,new ItemStack(1,10));
 b.player.online=false;assert !valid();b.player.online=true;assert valid();
 var refund=Offer.pack(a.player,a.items.values());
 assert refund[0].count==10 && a.player.items[0]==null;
 a.player.items[0]=new ItemStack(3,64);
 a.player.items[1]=new ItemStack(4,64);
 assert Offer.pack(a.player,a.items.values())==null && a.items.get(0).count==10;
 a.player.items[1]=null;
 refund=Offer.pack(a.player,a.items.values());
 assert refund[0].type==3 && refund[1].count==10;
 b.player.items[0]=new ItemStack(1,60);b.player.items[1]=new ItemStack(2,64);
 assert exchange(a,b)!=null; assert b.player.items[0].count==60;
 b.player.items[1]=null; a.money=101;assert fundsIssue().contains("money");assert exchange(a,b)!=null;
 a.money=15;a.xp=21;assert fundsIssue().contains("XP");assert exchange(a,b)!=null;
 a.xp=5;bank.fail=true;assert exchange(a,b)!=null;
 assert a.player.items[0].type==3 && a.items.get(0).count==10 && b.player.items[0].count==60 && b.player.items[1]==null;
 assert a.player.xp==20 && b.player.xp==20 && bank.balances.get(a.player.id)==100;
 bank.fail=false;assert exchange(a,b)==null;
 assert a.player.items[0].type==3 && b.player.items[0].count==64 && b.player.items[1].count==6;
 assert a.player.xp==15 && b.player.xp==25 && bank.balances.get(a.player.id)==85 && bank.balances.get(b.player.id)==115;
 reset();assert seconds==0 && revision==2 && !a.ready && !b.ready;
 System.out.println("Trade simulation passed");
 }
 public static void main(String[] args){new TradeCheck().run();}
}
"@ | Set-Content -LiteralPath $file -Encoding ascii
   & $Java -ea $file
   if ($LASTEXITCODE) { throw "Trade simulation failed" }
} finally {
   Remove-Item -LiteralPath $file
}
