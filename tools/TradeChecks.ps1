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
 static class Bukkit{
 static Player owner;
 static boolean isOwnedByCurrentRegion(Player p){return owner==null || owner==p;}
 }
 static final String heldXp="xp",heldItems="items";
 static class PersistentDataType {static final int INTEGER=1,BYTE_ARRAY=2;}
 static class Data {
 byte[] bytes;int amount;
 void set(String key,int type,int value){amount=value;}
 void set(String key,int type,byte[] value){bytes=value;}
 byte[] get(String key,int type){return bytes;}
 void remove(String key){bytes=null;}
 }
 static class Player {
 UUID id=UUID.randomUUID(); int xp=20; boolean online=true; Offer owner;
 ItemStack[] items=new ItemStack[2];
 Data data=new Data();
 Data getPersistentDataContainer(){assert Bukkit.isOwnedByCurrentRegion(this);return data;}
 Player getInventory(){assert Bukkit.isOwnedByCurrentRegion(this);return this;} ItemStack getItem(int i){return items[i];}
 ItemStack[] getStorageContents(){return items.clone();}
 void setStorageContents(ItemStack[] array){items=array;}
 boolean isOnline(){return online;} boolean isConnected(){return online;} boolean isDead(){return false;}
 Player getOpenInventory(){return this;} Player getTopInventory(){return this;}
 Offer getHolder(){return owner;} UUID getUniqueId(){return id;}
 int calculateTotalExperiencePoints(){assert Bukkit.isOwnedByCurrentRegion(this);return xp;} void setExperienceLevelAndProgress(int n){xp=n;}
 String getName(){return "Test";}
 }
 static class Offer {
 Player player=new Player(); int money,xp; boolean editing,ready=true,opened=true,prepared;byte[] outgoing;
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
 boolean done, success, remote=true;
 void end(String reason){done=true; success=reason==null;}
 void refund(Player p){
    p.xp+=p.data.amount;p.data.amount=0;
    if(p.data.bytes!=null)p.items[0]=new ItemStack(1,p.data.bytes[0]);
    p.data.bytes=null;
 }
 $(Get-TradeSection 'synchronized void prepare' 'synchronized void end')
 $(Get-TradeSection 'synchronized void settle' "\n   }".Replace("\n",[string][char]10))
 void regions(boolean disconnect){
 for(Offer o:sides){active.put(o.player,this);o.player.owner=o;bank.balances.put(o.player.id,100.0);}
 a.money=25;a.xp=7;b.xp=2;
 a.items.put(0,new ItemStack(1,10));a.player.data.bytes=new byte[]{10};
 Bukkit.owner=a.player;
 assert valid();
 prepare(a);assert !done && a.player.xp==13;
 Bukkit.owner=b.player;
 b.player.online=!disconnect;
 prepare(b);assert done && success!=disconnect;
 settle(b);
 Bukkit.owner=a.player;
 settle(a);settle(a);
 assert a.player.xp==(disconnect?20:15) && b.player.xp==(disconnect?20:25);
 assert bank.balances.get(a.player.id)==(disconnect?100:75);
 assert bank.balances.get(b.player.id)==(disconnect?100:125);
 assert (disconnect?a:b).player.items[0].count==10 && (disconnect?b:a).player.items[0]==null;
 Bukkit.owner=null;
 }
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
 public static void main(String[] args){new TradeCheck().regions(true);new TradeCheck().regions(false);new TradeCheck().run();}
}
"@ | Set-Content -LiteralPath $file -Encoding ascii
   & $Java -ea $file
   if ($LASTEXITCODE) { throw "Trade simulation failed" }
} finally {
   Remove-Item -LiteralPath $file
}
