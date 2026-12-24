package brody;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.joml.Vector3d;

public class WorkshopTest {
  public static void main(String[] args) {
    try {
      assert Forts.plant("*Plant_Crop_Berry_Block_State_Definitions_StageFinal");
      assert Forts.plant("Plant_Grass") && !Forts.plant("*Furniture_Chest_State_Definitions_Open");
      assert Workshop.visualAsset("Bobe_Preview") && !Workshop.visualAsset("Bobe_Red");
      for (int n : Workshop.sizes) {
        Set<String> seen = new HashSet<>();
        Set<Double> heights = new HashSet<>();
        Workshop.marks(
            n,
            (x, y, z, guide) -> {
              assert seen.add(x + ":" + y + ":" + z);
              assert x == 0 || x == n || z == 0 || z == n;
              if (guide) {
                assert y % 10 == 0 && y > 0 && y < n;
                heights.add(y);
              }
            });
        assert heights.size() == (n - 1) / 10;
      }
      System.out.println(
          "Fixed plot guide heights, unique edge markers and generated berry state checks passed");
      assert Forts.replaceable("Bench_Campfire")
          && !Forts.replaceable("Rock_Bedrock")
          && !Forts.replaceable("Furniture_Chest");
      assert Workshop.marker(15, 5, 15, 0, false).equals("Bobe_PlotRimX");
      assert Workshop.marker(15, 0, 15, 5, false).equals("Bobe_PlotRimZ");
      assert Workshop.marker(15, 0, 5, 0, false).equals("Bobe_PlotEdge");
      assert Workshop.marker(15, 0, 10, 5, true).equals("Bobe_PlotGuideZ");
      Forts.testJournal();
      assert Forts.terrainFamily("*Cloth_Roof_Hide_State_Definitions_CornerRight")
          .equals("cloth_roof_hide");
      assert Forts.terrainFamily("*Furniture_Chest_State_Definitions_Open")
          .equals("furniture_chest");
      var game = new Bobe.Game();
      game.width = 250;
      game.range = 25;
      var centre = new Vector3d(.2, 70, .5);
      assert game.withinSearch(centre, 25.2, .5)
          && !game.withinSearch(centre, 25.5, .5)
          && !game.withinSearch(centre, 20.5, 20.5);
      assert game.withinSearch(centre, -24.5, .5) && game.withinSearch(centre, 24.5, .5);
      var root = Files.createTempDirectory("Workshop-test");
      Workshop.init(root);
      assert Workshop.books.isEmpty();
      var l = Workshop.layout(new Vector3d(0, 70, 0), 80, null);
      l.fy += 9;
      var cap = new Workshop.Capture(l);
      int k = (8 * 80 + 40) * 80 + 40;
      cap.add(k, "Gold", 23);
      cap.add(k + 5, "Blue", 4);
      var p = cap.finish();
      assert p.sx() == 6
          && p.sz() == 1
          && p.oy() == -8
          && p.lift() == 9
          && p.blocks().get(0).y() == 8
          && p.blocks().get(1).state() == 0;
      var pairs = List.of("Red", "Blue");
      assert Workshop.map("Blue", pairs, 0).equals("Red")
          && Workshop.map("Red", pairs, 1).equals("Blue")
          && Workshop.map("Gold", pairs, 0).equals("Gold");
      var book = Workshop.save(null, "Sky Keep", "Builder", pairs, p);
      Workshop.books.clear();
      Workshop.init(root);
      var b = Workshop.book(book.id());
      assert b.plan().blocks().equals(p.blocks()) && Arrays.equals(b.plan().states(), p.states());
      assert Workshop.layout(new Vector3d(), 15, b).fy == 15;
      var shop = new Workshop();
      shop.plots.add(l);
      assert shop.intersects(-2, 0, 2, 4) && !shop.intersects(40, 40, 2, 2);
      assert !Forts.separate(b.id(), b.id(), new Vector3d(), new Vector3d(15, 0, 0));
      cap.add(k + 6400, "blocked", 0);
      try {
        cap.finish();
        throw new AssertionError();
      } catch (IllegalArgumentException good) {
      }
      var updated = Workshop.save(b, "Tower", "Builder", pairs, p);
      assert Workshop.name(b.id()).equals("Tower");
      Workshop.delete(updated);
      assert Workshop.next(0) == 0;
      var small = Workshop.layout(new Vector3d(), 15, null);
      small.fx++;
      small.fz--;
      var tiny = new Workshop.Capture(small);
      tiny.add(0, "Stone", 0);
      var sample = Workshop.save(null, "Test 15", "Op", pairs, tiny.finish(), small);
      Workshop.books.clear();
      Workshop.init(root);
      var restored = Workshop.layout(new Vector3d(), 25, Workshop.book(sample.id()));
      assert restored.n == 15 && restored.fx == small.fx && restored.fz == small.fz;
      assert Workshop.layout(
                  new Vector3d(), 25, new Workshop.Book(8, "Old", "Op", 0, 0, pairs, tiny.finish()))
              .n
          == 15;
      int protectedCount = 0;
      for (int x = -3; x <= 3; x++)
        for (int z = -3; z <= 3; z++)
          for (int y = -1; y <= 3; y++) if (Workshop.zone(x, y, z)) protectedCount++;
      assert protectedCount == 75 && !Workshop.zone(0, -1, 0) && Workshop.zone(2, 2, -2);
      tiny.add(((2 * 15 + small.fz - small.z + 2) * 15 + small.fx - small.x + 2), "Stone", 0);
      try {
        tiny.finish();
        throw new AssertionError();
      } catch (IllegalArgumentException expected) {
      }
      var options = new Bobe.Game();
      assert !options.shouldRestore(false) && options.shouldRestore(true);
      options.structure = new Forts();
      options.structure.building = true;
      assert options.shouldRestore(false);
      options.removeBases = true;
      var reloaded = new Bobe.Game();
      reloaded.readSettings(options.settings());
      assert reloaded.shouldRestore(false);
      System.out.println(
          "Plot size/offset roundtrip, legacy 15m, 75 clear cells, cleanup preference and abort"
              + " rollback passed");
      var ground = Workshop.layout(new Vector3d(), 15, null);
      var bridge = new Workshop.Capture(ground);
      bridge.add(0, "Stone", 0);
      bridge.add(2, "Stone", 0);
      bridge.add(226, "Wood", 7);
      assert bridge.finish().blocks().stream().filter(c -> c.y() == 0 && c.state() != 0).count()
          == 2;
      System.out.println(
          "Workshop: 80m floating lift, trim, interior air, contact mask, headroom, colour pairs,"
              + " overlap, persistence, rotation, rename and delete passed");
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
