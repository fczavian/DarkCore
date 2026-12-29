# Run with Java 25. Exercise production matchmaking and match transitions without a live server.
param([string]$Java = 'java')
$ErrorActionPreference = 'Stop'
$source = Get-Content "$PSScriptRoot/../src/main/java/me/better/darkcore/duel/DuelModule.java" -Raw
function Get-DuelMethod($signature, $next) {
   $i = $source.IndexOf($signature)
   return $source.Substring($i, $source.IndexOf($next, $i) - $i)
}
$file = Join-Path ([IO.Path]::GetTempPath()) ("DuelCheck-" + [guid]::NewGuid() + ".java")
try {
@"
import java.util.*;
class DuelCheck {
 static final String TAG="";
 enum NamedTextColor { GOLD, AQUA }
 record Component(String text) {
   static Component empty(){return new Component("");}
   static Component text(String text, NamedTextColor color){return new Component(text);}
   Component append(Component c){return new Component(text+c.text);}
 }
 static class Player {
   int updates;String bar;
   void sendActionBar(Component c){updates++;bar=c.text();}
   final UUID id=UUID.randomUUID(); boolean online=true,admin;
   UUID getUniqueId(){return id;} String getName(){return id.toString();}
   void sendMessage(String s){} boolean isOnline(){return online;}
   Location pos=new Location(0);
   boolean blocked,ground=true;
   boolean isOnGround(){return ground;} boolean isFlying(){return false;}
   Location getLocation(){return pos;}
   void closeInventory(){}
   boolean isDead(){return false;}
   boolean isInsideVehicle(){return false;}
   GameMode getGameMode(){return GameMode.SURVIVAL;}
   java.util.concurrent.CompletableFuture<Boolean> teleportAsync(Location l,Object... cause){
      if(!blocked)pos=l;
      return java.util.concurrent.CompletableFuture.completedFuture(!blocked);
   }
 }
 enum GameMode {SURVIVAL}
 static class PlayerTeleportEvent { enum TeleportCause {PLUGIN} }
 record Location(int x){
    public Location clone(){return this;}
    Object getWorld(){return Location.class;}
    double distanceSquared(Location b){return (x-b.x)*(x-b.x);}
 }
 static class Bukkit {
   static final Map<UUID,Player> players=new HashMap<>();
   static Player getPlayer(UUID id){return players.get(id);}
 }
 static class Arena {
   String name="test"; Location[] spawns={new Location(13),new Location(59)};
   boolean ready(){return true;} boolean contains(Object l,int i){return true;} boolean inFlightBounds(Object l,int i){return contains(l,i);}
 }
 static class Match {
   enum Phase{STARTING,FIGHT,LOOT,RESETTING}
   Match(Arena arena,Player a,Player b){this.arena=arena;players=new Player[]{a,b};}
   Map<UUID,Location> origins=new HashMap<>();Set<UUID> landed=new HashSet<>();
   int arrived;boolean captured,teleporting;
   Snapshot snapshot=new Snapshot();
   Phase phase=Phase.STARTING; UUID draw; int seconds; Player winner; Player[] players; Arena arena;
   Player other(UUID id){return players[0].id.equals(id)?players[1]:players[0];}
 }
 static class FoliaTasks {
   static Queue<Runnable> tasks=new ArrayDeque<>();
   static void globalLater(Object plugin,Runnable r,long delay){assert delay==20;tasks.add(r);}
   static void advance(int n){while(n-->0)tasks.remove().run();}
   static void entity(Object plugin,Player p,Runnable task){task.run();} }
 static class Snapshot {
   java.util.concurrent.CompletableFuture<Void> capture(DuelCheck module,Match m){
      return java.util.concurrent.CompletableFuture.completedFuture(null);
   }
   void reset(Match m){}
 }
 enum Sound{BLOCK_NOTE_BLOCK_HAT,UI_TOAST_CHALLENGE_COMPLETE,BLOCK_NOTE_BLOCK_BELL}
 final DuelCheck plugin=this;
 Snapshot guard=new Snapshot();
 boolean isEnabled(){return true;}
 java.util.logging.Logger getLogger(){return java.util.logging.Logger.getGlobal();}
 boolean running=true;
 Map<UUID,Long> combatUntil=new HashMap<>();
 $(Get-DuelMethod 'private boolean tagged' '@EventHandler')
 Map<String,Arena> arenas=new HashMap<>();
 Map<UUID,Match> playing=new HashMap<>();
 Map<Arena,Match> occupied=new HashMap<>();
 LinkedHashSet<UUID> queue=new LinkedHashSet<>(),returning=new LinkedHashSet<>();
 $(Get-DuelMethod 'private void showQueue' 'private void clear')
 void clear(UUID id){dequeue(id);}
 boolean bypass(Player p){return p.admin;}
 void sound(Player p,Sound s){} void sendHome(Player p){p.pos=new Location(-100);}
 $(Get-DuelMethod 'private void start' 'private synchronized void tick')
 $(Get-DuelMethod 'private synchronized void finish' 'synchronized void admin')
 $(Get-DuelMethod 'private Arena free' 'private void start')
 $(Get-DuelMethod 'private synchronized void tick' '@EventHandler')
 $(Get-DuelMethod 'private synchronized void lost' '@EventHandler')
 void run(){
    Player a=new Player(),b=new Player(),c=new Player(),d=new Player();
    for(Player p:List.of(a,b,c,d)){Bukkit.players.put(p.id,p);queue.add(p.id);}
    refreshQueue();refreshQueue();assert a.updates==2 && a.bar.contains("Searching");
    leaveQueue(a);assert !queue.contains(a.id) && a.bar.isEmpty();
    leaveQueue(a);assert !queue.contains(a.id);
    var arena=new Arena();arenas.put("test",arena);
    combatUntil.put(a.id,System.currentTimeMillis()+15000);assert tagged(a.id);
    queue.clear();queue.add(a.id);queue.add(b.id);pair();assert occupied.isEmpty() && !queue.contains(a.id);
    combatUntil.clear();queue.clear();for(Player p:List.of(a,b,c,d))queue.add(p.id);pair();
    assert a.pos.x()==0 && a.bar.contains("5s");
    FoliaTasks.advance(4);assert a.pos.x()==0 && a.bar.contains("1s");
    FoliaTasks.advance(1);
    assert a.pos.x()==13 && b.pos.x()==59 && occupied.get(arena).phase==Match.Phase.FIGHT;
    leaveQueue(a);assert playing.get(a.id).phase==Match.Phase.FIGHT && playing.get(a.id).draw==null;
    assert a.bar.contains("FIGHT") && b.bar.contains("FIGHT");
    Match first=occupied.get(arena);assert first.players[0]==a && first.players[1]==b && queue.size()==2;
    a.admin=true;leave(first,a.id);leave(first,a.id);assert first.phase==Match.Phase.FIGHT;
    leave(first,b.id);assert first.phase==Match.Phase.RESETTING && a.pos.x()==-100 && b.pos.x()==-100 : "draw must return both players to spawn";
    pair();assert queue.size()==2;
    occupied.remove(arena);pair();FoliaTasks.advance(5);Match second=occupied.get(arena);
    lost(c);assert second.winner==d && second.seconds==300;
    for(int i=0;i<299;i++)tick();
    assert second.seconds==1 && second.phase==Match.Phase.LOOT;
    tick();assert second.phase==Match.Phase.RESETTING;
    start(arena,a,b);FoliaTasks.advance(5);Match last=occupied.get(arena);b.online=false;tick();assert last.winner==a;
    leave(last,a.id);assert last.phase==Match.Phase.RESETTING && a.pos.x()==-100 : "winner must return to spawn";
    Player x=new Player(), y=new Player();y.blocked=true;
    start(arena,x,y);FoliaTasks.advance(5);assert x.pos.x()==0 && y.pos.x()==0 && !occupied.containsKey(arena);
    y.blocked=false;start(arena,x,y);moved(occupied.get(arena),x);FoliaTasks.advance(1);
    assert !occupied.containsKey(arena) && x.pos.x()==0 && y.pos.x()==0;
    y.ground=false;start(arena,x,y);assert !occupied.containsKey(arena) && x.pos.x()==0;
    y.ground=true;start(arena,x,y);FoliaTasks.advance(5);assert x.pos.x()==13 && y.pos.x()==59;
    System.out.println("Spawn assignment, rollback, queue action bar, draw, arena lock, timeout, disconnect and early leave passed");
 }
 public static void main(String[] args){new DuelCheck().run();}
}
"@ | Set-Content -LiteralPath $file -Encoding utf8
   & $Java -ea $file
   if ($LASTEXITCODE) { throw "Duel simulation failed" }
} finally {
   Remove-Item -LiteralPath $file
}
