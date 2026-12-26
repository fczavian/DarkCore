import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.spawner.model.SpawnerData;
import java.util.UUID;
class ProtectionChecks {
 public static void main(String[] args) {
   UUID owner=UUID.randomUUID(),other=UUID.randomUUID();
   assert LandAccess.spawnerPolicy(false,null,owner,false);
   assert LandAccess.spawnerPolicy(false,null,other,false);
   assert LandAccess.spawnerPolicy(true,owner,owner,false);
   assert !LandAccess.spawnerPolicy(true,owner,other,false);
   assert LandAccess.spawnerPolicy(true,other,other,false);
   assert !LandAccess.spawnerPolicy(true,other,owner,false);
   assert !LandAccess.spawnerPolicy(true,null,other,false);
   assert !LandAccess.spawnerPolicy(false,null,null,false);
   assert LandAccess.spawnerPolicy(true,owner,other,true);
   assert !LandAccess.spawnerPolicy(true,owner,other,false); // revoked before completion
   assert !LandAccess.spawnerPolicy(true,null,other,true);
   assert !LandAccess.spawnerPolicy(true,owner,null,true);
   assert !LandAccess.transfer(null,null);
   assert !LandAccess.allows(null,null,LandAccess.Action.STORAGE);
   var data=new SpawnerData("world;-2;3;4","pig",1,owner);
   assert data.getCenterX()==-1.5;
   assert data.getCenterY()==3.5;
   data.changed();
   assert data.revision()==1;
   data.setPending("abc");
   assert "abc".equals(data.getPending());
   System.out.println("18 assertions passed");
 }
}
