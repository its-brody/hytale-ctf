package brody;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.*;
import java.nio.file.*;
import java.util.*;
import org.bson.*;

public class VaultTest {
  static class Sample extends ItemStack {
    Sample(String key){this();itemId=key;quantity=1;}
    Sample() {
      super();
      itemId = "Food_Bread";
      quantity = 7;
      durability = 12;
      maxDurability = 31;
      metadata =
          new BsonDocument("Custom", new BsonString("special"))
              .append("counter", new BsonInt64(9007199254740993L));
    }
  }

  public static void main(String[] args) throws Exception {
    var log = System.err;
    try {
      var dir = Files.createTempDirectory("ctf-test");
      var path = dir.resolve("original.inv");
      var inv = new LinkedHashMap<String, ItemContainer>();
      var hot = new SimpleItemContainer((short) 9);
      inv.put("hotbar", hot);
      inv.put("storage", new SimpleItemContainer((short) 12));
      var sample = new Sample();
      hot.setItemStackForSlot((short) 4, sample, false);
      hot.setItemStackForSlot((short)0,new Sample("Bobe_PlantRed"),false);
      inv.get("storage").setItemStackForSlot((short)2,new Sample("Bobe_PlantBlue"),false);
      assert Bobe.Game.stripStandards(inv.values());
      assert ItemStack.isEmpty(hot.getItemStack((short)0))&&ItemStack.isEmpty(inv.get("storage").getItemStack((short)2))&&!ItemStack.isEmpty(hot.getItemStack((short)4));
      log.println("Temporary flag cleanup in hotbar and storage passed");
      var doc = Vault.capture(inv);
      var game = new Bobe.Game();
      game.useKit("Practice", doc);
      assert game.kit.get("Food_Bread") == 7;
      assert game.kitName.equals("Practice");
      game.adjust("Food_Bread",4);assert game.kit.get("Food_Bread")==11;
      game.adjust("Food_Bread",-4096);assert game.kit.get("Food_Bread")==7;
      var armour=new SimpleItemContainer((short)4);
      for(short slot=0;slot<4;slot++){
        assert Bobe.Game.equip(armour,slot,new Sample("Armor_Iron_Head"));
        assert !Bobe.Game.equip(armour,slot,new Sample("Armor_Copper_Head"));
      }
      assert !Bobe.Game.equip(armour,(short)-1,sample);
      var bow=game.kitStack(new Sample("Weapon_Shortbow_Iron"));
      assert !bow.getMetadata().containsKey("BobeCTF")&&!bow.getMetadata().containsKey("BobeRound");
      assert Bobe.Game.grantOrder("Weapon_Shortbow_Iron").get(0).equals("hotbar")&&Bobe.Game.grantOrder("Weapon_Arrow_Crude").get(0).equals("storage");
      assert Bobe.Game.beaconHeight(true)==3.5&&Bobe.Game.beaconHeight(false)==.5;
      var arrows=game.kitStack(new Sample("Weapon_Arrow_Crude"));
      assert !arrows.getMetadata().containsKey("BobeCTF")&&!arrows.getMetadata().containsKey("BobeRound");
      log.println("Saved kit floor, armour slots and untagged arrows passed");
      game.change("Guard", 1);
      game.change("Decoys", 1);
      game.change("Beacon", 1);
      game.change("Ranger", 1);
      var file = dir.resolve("Practice.kit");
      Vault.write(file, game.kitRecord(doc));
      game.clearKit();
      assert game.startingItems().isEmpty();
      game.loadRecord("Practice", Vault.read(file));
      assert game.amount("Guard") == 1 && game.amount("Decoys") == 1 && game.specials.size() == 3;
      game.kit.put("Weapon_Arrow_Crude", 24);
      game.kit.merge("Food_Bread", 4, Integer::sum);
      var preview = new Bobe.Game();
      preview.readSettings(game.settings());
      assert preview.extras().equals(Map.of("Weapon_Arrow_Crude", 24, "Food_Bread", 4));
      assert Bobe.Menu.gear(preview).contains("24")
          && Bobe.Menu.summons(preview).contains("Archer");
      var chosen=new Bobe.Game();
      Vault.write(file,game.selectedRecord());chosen.loadRecord("Mixed",Vault.read(file));
      assert chosen.kit.equals(game.kit)&&chosen.extras().equals(game.extras())&&chosen.startingItems().equals(game.startingItems());
      var simple=new Bobe.Game();simple.adjust("Armor_Iron_Head",1);simple.adjust("Food_Bread",4);simple.change("Decoys",1);
      Vault.write(file,simple.selectedRecord());chosen.loadRecord("Simple",Vault.read(file));
      assert chosen.template==null&&chosen.startingItems().equals(simple.startingItems());
      simple.clearKit();simple.change("Ranger",1);chosen.loadRecord("Summon",simple.selectedRecord());
      assert chosen.kit.isEmpty()&&chosen.amount("Ranger")==1;
      simple.clearKit();boolean refused=false;try{simple.selectedRecord();}catch(IllegalArgumentException ex){refused=true;}assert refused;
      log.println("Selected gear, legacy plus extras, summons-only and empty kit checks passed");
      game.loadRecord("Practice", doc);
      assert game.specials.isEmpty() && !game.decoys;
      log.println(
          "Kit previews, summons, clear, additive items, setup roundtrip and legacy kits passed");
      var id = UUID.randomUUID();
      game.round = UUID.randomUUID().toString();
      game.team.put(id, 0);
      game.f[0].home = new org.joml.Vector3d(1, 70, 2);
      game.f[1].home = new org.joml.Vector3d(71, 69, 3);
      game.begin();
      game.f[1].carrier = id;
      game.score[1] = 1;
      var ally = UUID.randomUUID();
      var rival = UUID.randomUUID();
      game.team.put(ally, 0);
      game.team.put(rival, 1);
      game.stats.put(ally, new int[]{0,3,0,0});
      game.stats.put(rival, new int[4]);
      game.chests.put(0, hot);
      game.chests.put(
          1,
          new com.hypixel.hytale.server.core.inventory.container.SimpleItemContainer((short) 54));
      game.winDelay=3.5f;game.priorDeaths.put(ally,java.util.Set.of("death-marker-before"));
      game.checkpointFile(dir.resolve("active.properties"));
      Properties saved = new Properties();
      try (var input = Files.newInputStream(dir.resolve("active.properties"))) {
        saved.load(input);
      }
      var loaded = new Bobe.Game();
      loaded.resume(saved);
      assert loaded.winDelay==3.5f && loaded.priorDeaths.equals(game.priorDeaths);
      loaded.tick(1f,null);assert loaded.live && loaded.winDelay==2.5f;
      assert loaded.stats.get(ally)[1]==3;
      assert loaded.live
          && id.equals(loaded.f[1].carrier)
          && loaded.score[1] == 1
          && loaded.teamChest(id).getItemStack((short) 4).getQuantity() == 7
          && loaded.kit.get("Food_Bread") == 7;
      assert loaded.teamChest(id) == loaded.teamChest(ally)
          && loaded.teamChest(rival) != null
          && loaded.teamChest(rival) != loaded.teamChest(id)
          && loaded.teamChest(UUID.randomUUID()) == null;
      loaded.teamChest(ally).clear();
      assert loaded.teamChest(id).getItemStack((short) 4) == null;
      log.println("Shared teammate mutations, enemy isolation and spectator denial passed");
      log.println("Active round disk roundtrip with carrier, named kit and chest passed");
      var tagged = doc.clone();
      tagged.put("_mode", new org.bson.BsonString("Creative"));
      Vault.write(path, tagged);
      var pending = Vault.read(path);
      assert pending.remove("_mode").asString().getValue().equals("Creative");
      assert pending.equals(doc);
      Vault.decode(pending);
      log.println("Mode journal roundtrip passed");
      Vault.write(path, doc);
      Vault.decode(Vault.read(path));
      Vault.clear(inv);
      assert ItemStack.isEmpty(hot.getItemStack((short) 4));
      inv.get("storage").setItemStackForSlot((short) 1, new Sample(), false);
      Vault.restore(inv, Vault.read(path));
      assert Vault.capture(inv).equals(doc);
      assert hot.getItemStack((short) 4).getQuantity() == 7;
      assert ItemStack.isEmpty(inv.get("storage").getItemStack((short) 1));
      log.println("Inventory roundtrip passed");
      var bans = new Bobe.Game();
      bans.team.put(id, 0);
      bans.bans.add("Food_Bread");
      bans.stripBanned(id, inv.values());
      assert hot.getItemStack((short) 4) != null;
      bans.live = true;
      bans.stripBanned(UUID.randomUUID(), inv.values());
      assert hot.getItemStack((short) 4) != null;
      bans.stripBanned(id, inv.values());
      assert ItemStack.isEmpty(hot.getItemStack((short) 4));
      bans.live = false;
      Vault.restore(inv, Vault.read(path));
      bans.stripBanned(id, inv.values());
      assert Vault.capture(inv).equals(doc);
      log.println("Live roster-only ban removal and original stack restore passed");
      var smaller = new LinkedHashMap<String, ItemContainer>();
      var mini = new SimpleItemContainer((short) 2);
      smaller.put("hotbar", mini);
      smaller.put("storage", new SimpleItemContainer((short) 2));
      mini.setItemStackForSlot((short) 0, new Sample(), false);
      try {
        Vault.restore(smaller, doc);
        throw new AssertionError();
      } catch (IllegalStateException expected) {
        assert !ItemStack.isEmpty(mini.getItemStack((short) 0));
        log.println("Missing-slot guard passed");
      }
      Files.writeString(path, "corrupted");
      try {
        Vault.read(path);
        throw new AssertionError();
      } catch (java.io.IOException expected) {
        log.println("Corruption rejected");
      }
    } catch (Throwable ex) {
      ex.printStackTrace(log);
      System.exit(1);
    }
  }
}
