param([string]$Java = "java")
$source = Get-Content "$PSScriptRoot/../src/main/java/me/better/darkcore/invrestore/InventoryRestoreModule.java" -Raw
$start = $source.IndexOf('   private void restore(')
$method = $source.Substring($start, $source.IndexOf('   @Override public List<String>', $start) - $start)
$file = Join-Path $env:TEMP ("RestoreCheck-" + [guid]::NewGuid() + ".java")
try {
@"
import java.util.*;
class RestoreCheck {
   enum InventoryType {CRAFTING,CREATIVE,CHEST}
   enum Sound {ENTITY_PLAYER_LEVELUP}
   enum PersistentDataType {BYTE_ARRAY}
   record ItemStack(int value){}
   static class Data extends HashMap<String,byte[]> {
      boolean fail;
      byte[] get(String key, PersistentDataType ignored){return get(key);}
      void set(String key,PersistentDataType ignored,byte[] bytes){
         if(fail) throw new IllegalStateException();
         put(key,bytes);
      }
   }
   static class Player {
      Data data=new Data();
      ItemStack[] items={new ItemStack(1)};
      InventoryType view=InventoryType.CRAFTING;
      boolean busy;
      Player getOpenInventory(){return this;}
      InventoryType getType(){return view;}
      boolean isOnline(){return true;}
      Data getPersistentDataContainer(){return data;}
      Player getInventory(){return this;}
      ItemStack[] getContents(){return items;}
      void setContents(ItemStack[] value){items=value;}
      String getUniqueId(){return "id";}
      String getName(){return "name";}
      void playSound(Object l,Sound s,float a,float b){}
      Object getLocation(){return null;}
      void sendMessage(String m){}
   }
   final String TAG="";
   RestoreCheck plugin=this;
   RestoreCheck getLogger(){return this;}
   void info(String s){} void severe(String s){}
   void tell(Player p,String msg){}
   boolean busy(Player p){return p.busy;}
   byte[] capture(Player p){return new byte[]{(byte)p.items[0].value()};}
   String key(String type){return type;}
$method
   void run(){
      Player p=new Player(), staff=new Player();
      byte[] saved={2};
      ItemStack[] replacement={new ItemStack(2)};
      var previous=p.items;
      p.data.put("death",saved);
      p.busy=true;
      restore(staff,p,"death",saved,replacement);
      assert p.items==previous;
      p.busy=false;
      p.view=InventoryType.CHEST;
      restore(staff,p,"death",saved,replacement);
      assert p.items==previous;
      p.view=InventoryType.CRAFTING;
      restore(staff,p,"death",new byte[]{3},replacement);
      assert p.items==previous;
      p.data.fail=true;
      restore(staff,p,"death",saved,replacement);
      assert p.items==previous && p.data.containsKey("death");
      p.data.fail=false;
      restore(staff,p,"death",saved,replacement);
      assert p.items==replacement && !p.data.containsKey("death") && p.data.get("undo")[0]==1;
      restore(staff,p,"undo",new byte[]{1},previous);
      assert p.items==previous && p.data.get("undo")[0]==2;
      restore(staff,p,"death",saved,replacement);
      assert p.items==previous;
      System.out.println("Restore, undo, stale/repeated confirmation, busy player, menu and rollback checks passed");
   }
   public static void main(String[] args){new RestoreCheck().run();}
}
"@ | Set-Content -LiteralPath $file -Encoding utf8
   & $Java -ea $file
   if ($LASTEXITCODE) { throw "Restore simulation failed" }
} finally {
   Remove-Item -LiteralPath $file
}
