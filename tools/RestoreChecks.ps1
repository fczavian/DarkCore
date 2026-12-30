param([string]$Java = "java")
$root = "$PSScriptRoot/../src/main/java/me/better/darkcore"
$source = Get-Content "$root/invrestore/InventoryRestoreModule.java" -Raw
$store = Get-Content "$root/invrestore/BackupStore.java" -Raw
$crate = Get-Content "$root/crates/gui/CratePreviewGui.java" -Raw
$normalize = [regex]::Match($source,'(?s)static ItemStack\[\] normalize\(.*?\n   }').Value
$replace = [regex]::Match($source,'(?s)static void replaceSlots\(.*?\n   }').Value
$empty = [regex]::Match($source,'(?s)static boolean empty\(.*?\n   }').Value
$fit = [regex]::Match($source,'(?s)static boolean fit\(.*?\n   }').Value
$pages = [regex]::Match($crate,'(?s)static int pageCount\(.*?\n   }').Value
$start = $source.IndexOf('record Experience(')
$experience = $source.Substring($start, $source.IndexOf('private byte[] capture(') - $start)
$file = Join-Path $env:TEMP ("RestoreCheck-" + [guid]::NewGuid() + ".java")
try {
@"
import java.util.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.io.IOException;
import java.util.stream.Stream;
class RestoreCheck {
   record ItemStack(boolean isEmpty){}
   static class PlayerInventory {
      ItemStack[] slots = new ItemStack[41];
      void clear(){Arrays.fill(slots,null);}
      void setStorageContents(ItemStack[] storage){System.arraycopy(storage,0,slots,0,36);}
      void setArmorContents(ItemStack[] armor){System.arraycopy(armor,0,slots,36,4);}
      void setItemInOffHand(ItemStack item){slots[40]=item;}
   }
   $normalize
   $replace
   $empty
   static class Player {
      int level, total; float exp;
      int getLevel(){return level;} int getTotalExperience(){return total;} float getExp(){return exp;}
      void setLevel(int value){level=value;} void setTotalExperience(int value){total=value;} void setExp(float value){exp=value;}
   }
   $experience
   $fit
   $pages
   public static void main(String[] args) throws Exception {
      var xp = new Experience(32,0.625f,1800);
      var modern = ByteBuffer.wrap(encode(123,xp,new byte[]{1,2,3,4}));
      var player = new Player();
      readExperience(modern).apply(player);
      assert Experience.of(player).equals(xp) && modern.position()==24 && modern.getInt()==0x01020304;
      var old = ByteBuffer.allocate(12).putLong(123).putInt(0x01020304).flip();
      assert readExperience(old)==null && old.position()==8;
      try { new Experience(1, Float.NaN, 1); throw new AssertionError(); }
      catch (IllegalArgumentException expected) {}
      Path root=Files.createTempDirectory("restore-check");
      try {
         BackupStore store = new BackupStore(root);
         UUID id=UUID.randomUUID();
         byte[] data={1,2,3};
         for(int i=1;i<=92;i++)store.write(id,"death",i,data,false);
         store.write(id,"quit",93,data,false);
         store.write(id,"world",94,data,false);
         store.write(id,"undo",95,data,true);
         store.write(id,"undo",95,data,true);
         var deaths=store.list(id,"death");
         assert deaths.size()==92 && deaths.get(45).time()==47 && deaths.get(90).time()==2;
         assert store.list(id,"last").getFirst().type().equals("undo");
         assert store.list(id,"all").size()==95;
         assert store.list(UUID.randomUUID(),"all").isEmpty();
         assert store.list(id,"quit").size()==1 && store.list(id,"world").size()==1;
         for(int i=0;i<2;i++)assert Arrays.equals(data, Files.readAllBytes(deaths.getFirst().path()));
         store.markWorldDeath(id,92);
         assert store.list(id,"death").size()==92;
         assert store.list(id,"world").size()==2;
         var linked=store.list(id,"world").get(1);
         assert linked.type().equals("worlddeath") && linked.equals(store.list(id,"death").getFirst());
         assert store.list(id,"all").size()==95 && Arrays.equals(data,Files.readAllBytes(linked.path()));
         ItemStack full=new ItemStack(false), empty=new ItemStack(true);
         assert empty(new ItemStack[]{null,empty});
         assert !empty(new ItemStack[]{null,full});
         Path unrelated=Files.write(root.resolve(id.toString()).resolve("1-test-old.inv"),data);
         assert store.owners(94).equals(List.of(id)) && store.owners(95).isEmpty();
         store.write(id,"clear",91,data,false);
         assert store.list(id,"clear").size()==1 && store.list(id,"all").size()==96;
         store.prune(92);
         assert store.list(id,"all").size()==3 && store.list(id,"death").isEmpty();
         assert Files.exists(unrelated);
         var inventory=new PlayerInventory();
         Arrays.fill(inventory.slots,full);
         ItemStack[] saved=new ItemStack[41];
         for(int i:new int[]{0,8,9,35,36,37,38,39,40}) saved[i]=new ItemStack(false);
         for(int count : new int[]{36,40,41,42,43}) {
            var resized=normalize(Arrays.copyOf(saved,count));
            assert resized.length==41;
            for(int i=0;i<Math.min(count,41);i++)assert resized[i]==saved[i];
         }
         var extended=Arrays.copyOf(saved,43);
         extended[42]=full;
         assert normalize(extended)[1]==full;
         replaceSlots(inventory,saved);
         for(int i=0;i<41;i++) assert inventory.slots[i]==saved[i] : i;
         replaceSlots(inventory,new ItemStack[41]);
         assert Arrays.stream(inventory.slots).allMatch(Objects::isNull);
         ItemStack[] slots={full,null,empty};
         assert !fit(slots,List.of(full,full,full)) && slots[1]==null && slots[2]==empty;
         assert fit(slots,List.of(full,full)) && slots[0]==full && slots[1]==full && slots[2]==full;
         assert pageCount(14,14,14)==1 && pageCount(15,14,14)==2;
         assert pageCount(28,13,14)==3 && pageCount(1,0,14)==2 && pageCount(103,51,51)==3;
         System.out.println("History, migration, isolation, shulker capacity and crate page checks passed");
      } finally {
         try(var files=Files.walk(root)){
            for(Path path:files.sorted(Comparator.reverseOrder()).toList())Files.delete(path);
         }
      }
   }
}
$($store.Substring($store.IndexOf("final class BackupStore")))
"@ | Set-Content -LiteralPath $file -Encoding utf8
   & $Java -ea $file
   if ($LASTEXITCODE) { throw "History simulation failed" }
} finally {
   Remove-Item -LiteralPath $file
}
