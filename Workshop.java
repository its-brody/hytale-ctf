package brody;

import static brody.Forts.*;

import com.hypixel.hytale.codec.*;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.dependency.*;
import com.hypixel.hytale.component.system.*;
import com.hypixel.hytale.protocol.packets.interface_.*;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.command.system.*;
import com.hypixel.hytale.server.core.event.events.ecs.*;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.io.adapter.*;
import com.hypixel.hytale.server.core.modules.entity.component.*;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.*;
import com.hypixel.hytale.server.core.plugin.*;
import com.hypixel.hytale.server.core.ui.builder.*;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.zip.*;
import org.joml.Vector3d;

/** Library is shared; all block access and plot jobs run on their owning world thread. */
final class Workshop {
  static final int[] sizes = {15,20,25,30,35,40,50};
  static final ConcurrentSkipListMap<Integer, Book> books = new ConcurrentSkipListMap<>();
  static Path dir;
  static int serial = 4;

  static void check(boolean ok, String msg) {
    if (!ok) throw new IllegalArgumentException(msg);
  }

  static Book book(int n) {
    var b = books.get(n);
    check(b != null, "Base unavailable. Please reselect.");
    return b;
  }

  static int valid(int n) {
    return books.containsKey(n) ? n : 0;
  }

  static String name(int n) {
    var b = books.get(n);
    return n == 0 ? "None" : b == null ? "Unavailable" : b.title;
  }

  static int next(int n) {
    var id = books.higherKey(n);
    return id == null ? 0 : id;
  }

  static String map(String id, List<String> pairs, int side) {
    int i = pairs.indexOf(id);
    return i < 0 ? id : pairs.get(i - i % 2 + side);
  }

  record Book(
      int id,
      String title,
      String author,
      long created,
      long updated,
      List<String> pairs,
      Plan plan,
      int size,
      int offsetX,
      int offsetZ) {
    Book(
        int id,
        String title,
        String author,
        long created,
        long updated,
        List<String> pairs,
        Plan plan) {
      this(id, title, author, created, updated, pairs, plan, 0, 0, 0);
    }

    int dimension() {
      int min =
          Math.max(
              plan.sx(), Math.max(plan.sz(), Math.max(plan.lift() + 3, plan.sy() - plan.oy())));
      if (size > 0) return Math.max(size, min);
      for (int n : sizes) if (n >= min) return n;
      return min;
    }

    Tile[] tiles(int side) throws IOException {
      Tile[] types = new Tile[plan.states().length];
      int i = 0;
      for (String state : plan.states()) {
        int sep = state.lastIndexOf('|');
        String raw = state.substring(0, sep);
        int rot = Integer.parseInt(state.substring(sep + 1));
        int id = resolve(side < 0 ? raw : map(raw, pairs, side));
        if (id > 0)
          check(
              BlockType.getAssetMap().getAsset(id).getBlockEntity() == null,
              "Unsupported block data: " + raw);
        types[i++] =
            new Tile(id, rot, id != 0 && !BlockType.getAssetMap().getAsset(id).isCubeDrawType());
      }
      return types;
    }

    void encode(DataOutputStream o) throws IOException {
      o.writeUTF("CTF67");
      o.writeInt(size);
      o.writeInt(offsetX);
      o.writeInt(offsetZ);
      o.writeInt(id);
      o.writeUTF(title);
      o.writeUTF(author);
      o.writeLong(created);
      o.writeLong(updated);
      o.writeInt(pairs.size());
      for (var p : pairs) o.writeUTF(p);
      for (int d :
          new int[] {
            plan.sx(),
            plan.sy(),
            plan.sz(),
            plan.ox(),
            plan.oy(),
            plan.oz(),
            plan.lift(),
            plan.states().length
          }) o.writeInt(d);
      for (var st : plan.states()) o.writeUTF(st);
      o.writeInt(plan.blocks().size());
      for (var c : plan.blocks()) {
        o.writeByte(c.x());
        o.writeByte(c.y());
        o.writeByte(c.z());
        o.writeInt(c.state());
      }
    }

    static Book decode(DataInputStream in) throws IOException {
      String format = in.readUTF();
      boolean current = format.equals("CTF67");
      check(current || format.equals("CTF66"), "Unknown base format");
      int size = current ? in.readInt() : 0,
          dx = current ? in.readInt() : 0,
          dz = current ? in.readInt() : 0;
      check(
          size == 0 || size >= 15 && size <= 80 && dx >= 0 && dz >= 0 && dx < size && dz < size,
          "Invalid plot size");
      int id = in.readInt();
      String title = in.readUTF(), author = in.readUTF();
      long created = in.readLong(), updated = in.readLong();
      int count = in.readInt();
      check(count >= 0 && count <= 256 && count % 2 == 0, "Invalid pairs");
      var pairs = new ArrayList<String>();
      while (count-- > 0) pairs.add(in.readUTF());
      int x = in.readInt(),
          y = in.readInt(),
          z = in.readInt(),
          a = in.readInt(),
          b = in.readInt(),
          c = in.readInt(),
          h = in.readInt(),
          n = in.readInt();
      check(
          id > 4
              && x > 0
              && x <= 80
              && y > 0
              && y <= 80
              && z > 0
              && z <= 80
              && n > 0
              && n <= 512001,
          "Invalid dimensions");
      String[] states = new String[n];
      for (int i = 0; i < n; i++) states[i] = in.readUTF();
      n = in.readInt();
      check(n == x * y * z, "Invalid volume");
      var parts = new ArrayList<Part>(n);
      while (n-- > 0) {
        var part = new Part(in.readByte(), in.readByte(), in.readByte(), in.readInt());
        check(
            part.state() >= 0
                && part.state() < states.length
                && Math.abs(part.x()) < 80
                && Math.abs(part.z()) < 80
                && part.y() >= 0
                && part.y() < 80,
            "Invalid cell");
        parts.add(part);
      }
      check(in.read() == -1, "Unexpected data");
      return new Book(
          id,
          title,
          author,
          created,
          updated,
          List.copyOf(pairs),
          new Plan(x, y, z, a, b, c, h, states, parts),
          size,
          dx,
          dz);
    }
  }

  static void init(Path root) {
    dir = root.resolve("Bases");
    try {
      Files.createDirectories(dir);
      try (var fs = Files.newDirectoryStream(dir, "*.ctf.gz")) {
        for (Path file : fs)
          try (var in =
              new DataInputStream(
                  new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            var b = Book.decode(in);
            books.put(b.id, b);
            serial = Math.max(serial, b.id);
          } catch (Exception ex) {
            ex.printStackTrace();
          }
      }
      if (Files.exists(dir.resolve("sequence")))
        serial = Math.max(serial, Integer.parseInt(Files.readString(dir.resolve("sequence"))));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  static synchronized Book save(
      Book old, String title, String player, List<String> pairs, Plan plan, Plot... source)
      throws IOException {
    Plot origin = source.length == 0 ? null : source[0];
    check(
        title.matches("[\\p{L}\\p{N} _'-]{1,22}")
            && !title.isBlank()
            && !title.equalsIgnoreCase("None"),
        "Use 1–22 letters, spaces, numbers, - or _.");
    check(old == null || books.get(old.id) == old, "Base changed. Reopen the library.");
    for (var b : books.values())
      check(
          b == old || !b.title.equalsIgnoreCase(title),
          "That name already exists. Choose another name.");
    long now = java.lang.System.currentTimeMillis();
    int id = old == null ? ++serial : old.id;
    if (old == null) {
      var seq = dir.resolve("seq.tmp");
      Files.writeString(seq, "" + id);
      move(seq, dir.resolve("sequence"));
    }
    var b =
        new Book(
            id,
            title,
            old == null ? player : old.author,
            old == null ? now : old.created,
            now,
            List.copyOf(pairs),
            plan,
            origin != null ? origin.n : old == null ? 0 : old.size,
            origin != null ? origin.fx - origin.x : old == null ? 0 : old.offsetX,
            origin != null ? origin.fz - origin.z : old == null ? 0 : old.offsetZ);
    var tmp = dir.resolve(id + ".tmp");
    try (var out =
        new DataOutputStream(
            new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
      b.encode(out);
    }
    move(tmp, dir.resolve(id + ".ctf.gz"));
    books.put(id, b);
    return b;
  }

  static synchronized void delete(Book b) throws IOException {
    check(books.get(b.id) == b, "Library changed.");
    Files.delete(dir.resolve(b.id + ".ctf.gz"));
    books.remove(b.id);
  }

  static void move(Path from, Path to) throws IOException {
    Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }

  static class Plot {
    String id = UUID.randomUUID().toString(), label = "New plot";
    int x, y, z, n, fx, fy, fz, source;
    boolean pub;
    ArrayList<String> pairs = new ArrayList<>();
    Ref<EntityStore> ghost;

    boolean inside(int a, int b, int c) {
      return a >= x && a < x + n && b >= y && b < y + n && c >= z && c < z + n;
    }

    Vector3d flag() {
      return new Vector3d(fx + .5, fy, fz + .5);
    }

    Path path(World w) {
      return w.getSavePath().resolve("BobeCTF/Plots/" + id + ".plot");
    }

    void store(World w) throws IOException {
      Path path = path(w), tmp = path.resolveSibling(id + ".tmp");
      Files.createDirectories(path.getParent());
      try (var o = new DataOutputStream(Files.newOutputStream(tmp))) {
        o.writeUTF(label);
        for (int d : new int[] {x, y, z, n, fx, fy, fz, source}) o.writeInt(d);
        o.writeBoolean(pub);
        o.writeUTF(String.join("\n", pairs));
      }
      move(tmp, path);
    }

    static Plot load(Path path) throws IOException {
      var l = new Plot();
      l.id = path.getFileName().toString().replace(".plot", "");
      try (var in = new DataInputStream(Files.newInputStream(path))) {
        l.label = in.readUTF();
        l.x = in.readInt();
        l.y = in.readInt();
        l.z = in.readInt();
        l.n = in.readInt();
        l.fx = in.readInt();
        l.fy = in.readInt();
        l.fz = in.readInt();
        l.source = in.readInt();
        l.pub = in.readBoolean();
        String p = in.readUTF();
        if (!p.isEmpty()) l.pairs.addAll(List.of(p.split("\n")));
        check(l.n >= 15 && l.n <= 80 && l.inside(l.fx, l.fy, l.fz), "Invalid plot");
      }
      return l;
    }
  }

  final List<Plot> plots = new ArrayList<>();
  boolean loaded;
  float pulse;

  boolean intersects(int x, int z, int a, int b) {
    for (var l : plots)
      if (x < l.x + l.n && x + a > l.x && z < l.z + l.n && z + b > l.z) return true;
    return false;
  }

  boolean hasPublic() {
    return plots.stream().anyMatch(l -> l.pub);
  }

  interface Job {
    boolean step() throws Exception;
  }

  Plot preview;
  int previewLeft;
  Job job;
  PlayerRef owner;

  void tick(Bobe.Game g, Store<EntityStore> s, float dt) {
    World w = s.getExternalData().getWorld();
    if (!loaded) {
      loaded = true;
      Path folder = w.getSavePath().resolve("BobeCTF/Plots");
      if (Files.isDirectory(folder))
        try (var fs = Files.newDirectoryStream(folder, "*.plot")) {
          for (var path : fs)
            try {
              plots.add(Plot.load(path));
            } catch (Exception e) {
              e.printStackTrace();
            }
        } catch (Exception e) {
          e.printStackTrace();
        }
    }
    if (job != null)
      try {
        if (job.step()) {
          job = null;
          var recipient = owner;
          owner = null;
          if (recipient != null)
            recipient.sendMessage(Message.raw("CTF • Workshop operation complete."));
        }
      } catch (Exception ex) {
        job = null;
        ex.printStackTrace();
        var recipient = owner;
        owner = null;
        if (recipient != null)
          recipient.sendMessage(Message.raw("Workshop stopped: " + ex.getMessage()));
      }
    if ((pulse -= dt) > 0) return;
    pulse += 4f;
    if (pulse < 0) pulse = 0;

    if (preview != null) {
      if (previewLeft-- > 0) outline(preview, s, null);
      else clearPreview(g, s);
    }
    for (var l : plots) {
      boolean near = false;
      for (var p : w.getPlayerRefs()) {
        var at = pos(p);
        if (at != null && at.distanceSquared(l.flag()) < 180 * 180) {
          near = true;
          break;
        }
      }
      if (!near) {
        clearVisuals(l, g, s);
        continue;
      }
      if (l.ghost == null || !l.ghost.isValid()) l.ghost = g.visual(s, "Bobe_Preview", l.flag(), 1);
      outline(l, s, g.center);
    }
  }

  static Vector3d pos(PlayerRef p) {
    var r = p.getReference();
    if (r == null || !r.isValid()) return null;
    var t = r.getStore().getComponent(r, TransformComponent.getComponentType());
    return t == null ? null : t.getPosition();
  }

  static boolean visualAsset(String id) {
    return id != null
        && switch (id) {
          case "Bobe_Preview",
              "Bobe_PlotEdgeX",
              "Bobe_PlotEdgeY",
              "Bobe_PlotEdgeZ",
              "Bobe_PlotGuideX",
              "Bobe_PlotGuideZ" ->
              true;
          default -> false;
        };
  }

  boolean owns(Ref<EntityStore> r) {

    for (var l : plots) if (r.equals(l.ghost)) return true;
    return false;
  }

  void clearPreview(Bobe.Game g, Store<EntityStore> s) {
    if (preview != null) clearVisuals(preview, g, s);
    preview = null;
  }

  static void clearVisuals(Plot l, Bobe.Game g, Store<EntityStore> s) {
    var old = l.ghost;
    l.ghost = null;
    g.remove(s, old);
  }

  interface Marks {
    void dot(double x, double y, double z, boolean guide);
  }

  static String marker(int n, double x, double y, double z, boolean guide) {
    if (!guide && y != 0 && y != n) return "Bobe_PlotEdge";
    return (guide ? "Bobe_PlotGuide" : "Bobe_PlotRim") + (z == 0 || z == n ? "X" : "Z");
  }

  static void outline(Plot l, Store<EntityStore> s, Vector3d center) {
    marks(
        l.n,
        (x, y, z, guide) ->
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                marker(l.n, x, y, z, guide), new Vector3d(l.x + x, l.y + y + .06, l.z + z), s));
    double dx=center==null?0:center.x-(l.x+l.n/2.0), dz=center==null?-1:center.z-(l.z+l.n/2.0);
    double ax,az;
    if(Math.abs(dx)>Math.abs(dz)){ax=dx>0?l.n:0;az=l.n/2.0;}
    else{ax=l.n/2.0;az=dz>0?l.n:0;}
    for(int i=-1;i<=1;i++){
      double x=ax,z=az;
      if(ax==0||ax==l.n)z=Math.clamp(az+i*1.25,1,l.n-1);else x=Math.clamp(ax+i*1.25,1,l.n-1);
      com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect("Bobe_PlotGuideX",new Vector3d(l.x+x,l.y+.08,l.z+z),s);
    }
  }

  static void marks(int n, Marks marks) {
    int steps = Math.min(36, n);
    for (int i = 0; i < steps; i++) {
      double d = i * (double) n / steps;
      for (int y : new int[] {0, n}) {
        marks.dot(d, y, 0, false);
        marks.dot(n, y, d, false);
        marks.dot(n - d, y, n, false);
        marks.dot(0, y, n - d, false);
      }
      if (i > 0)
        for (int x : new int[] {0, n}) for (int z : new int[] {0, n}) marks.dot(x, d, z, false);
    }
    int guides = Math.min(16, (n + 2) / 3);
    for (int y = 10; y < n; y += 10)
      for (int i = 1; i < guides; i++) {
        double d = i * (double) n / guides;
        marks.dot(d, y, 0, true);
        marks.dot(n, y, d, true);
        marks.dot(d, y, n, true);
        marks.dot(0, y, d, true);
      }
  }

  static BlockSection sec(World w, int x, int y, int z) {
    var sec = section(w, x, y, z);
    check(sec != null, "Load the plot first: " + x + ", " + y + ", " + z);
    return sec;
  }

  static int read(World w, int x, int y, int z) {
    return sec(w, x, y, z).get(x & 31, y & 31, z & 31);
  }

  static void place(World w, int x, int y, int z, int id, int rot) {
    int old = read(w, x, y, z);
    if (old == id) return;
    check(old == 0 || id == 0, "Obstruction at " + x + ", " + y + ", " + z);
    check(
        write(w, new Edit(x, y, z, old, 0, id, rot), false),
        "Could not change block at " + x + ", " + y + ", " + z);
  }

  static void vacant(World w, Plot l) {
    for (var p : w.getPlayerRefs()) {
      var v = pos(p);
      if (v != null)
        check(
            !l.inside(floor(v.x), Math.max(l.y, floor(v.y)), floor(v.z)) || v.y < l.y - 3,
            "Move everyone outside the plot first.");
    }
  }

  static Plot layout(Vector3d v, int size, Book b) {
    var l = new Plot();
    if (b != null) {
      var p = b.plan;
      int min = Math.max(p.sx(), Math.max(p.sz(), Math.max(p.lift() + 3, p.sy() - p.oy())));
      size = b.dimension();
      l.label = b.title;
      l.source = b.id;
      l.pairs.addAll(b.pairs);
    }
    l.n = size;
    l.x = floor(v.x) - size / 2;
    l.z = floor(v.z) - size / 2;
    l.y = floor(v.y) + 6;
    check(l.y + size <= 320 && l.y > 1, "Move lower to fit the plot.");
    l.fx = l.x + size / 2;
    l.fy = l.y;
    l.fz = l.z + size / 2;
    if (b != null) {
      var p = b.plan;
      l.fx = l.x + (b.size > 0 ? b.offsetX : (size - p.sx()) / 2 + p.ox());
      l.fz = l.z + (b.size > 0 ? b.offsetZ : (size - p.sz()) / 2 + p.oz());
      l.fy += p.lift();
      check(
          l.inside(l.fx - p.ox(), l.y, l.fz - p.oz())
              && l.inside(
                  l.fx - p.ox() + p.sx() - 1,
                  l.y + p.sy() - p.oy() - 1,
                  l.fz - p.oz() + p.sz() - 1),
          "Saved dimensions do not fit this plot.");
    }
    return l;
  }

  void create(Bobe.Game g, World w, Plot l, Book copy) throws IOException {
    check(!intersects(l.x - 1, l.z - 1, l.n + 2, l.n + 2), "Move farther away from another plot.");
    String item = g.material(0, "stone");
    check(item != null, "No platform stone available.");
    int stone = resolve(Item.getAssetMap().getAsset(item).getBlockId());
    Tile[] tiles = copy == null ? null : copy.tiles(-1);
    int n = l.n, area = n * n;
    job =
        new Job() {
          int i, j, k;
          boolean registered;

          public boolean step() throws Exception {
            for (int q = 0; q < 8192 && i < area * (n + 1); q++, i++)
              check(
                  read(w, l.x + i % n, l.y - 1 + i / area, l.z + i / n % n) == 0,
                  "Space occupied. Choose an open area or move higher.");
            if (i < area * (n + 1)) return false;
            if (!registered) {
              vacant(w, l);
              l.store(w);
              plots.add(l);
              registered = true;
            }
            for (int q = 0; q < 384 && j < area; q++, j++)
              place(w, l.x + j % n, l.y - 1, l.z + j / n, stone, 0);
            if (j < area) return false;
            if (copy == null) return true;
            vacant(w, l);
            var parts = copy.plan.blocks();
            for (int q = 0; q < 512 && k < parts.size(); q++, k++) {
              var c = parts.get(k);
              var t = tiles[c.state()];
              if (t.type() != 0)
                place(w, l.fx + c.x(), l.y + c.y(), l.fz + c.z(), t.type(), t.rot());
            }
            return k == parts.size();
          }
        };
  }

  static boolean zone(int dx, int dy, int dz) {
    return Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && dy >= 0 && dy < 3;
  }

  static final String CLEAR =
      "Keep a 5 × 5 area clear around the flag, three blocks high. Floor allowed.";

  boolean blocked(int x, int y, int z) {
    for (var l : plots) if (zone(x - l.fx, y - l.fy, z - l.fz) && l.inside(x, y, z)) return true;
    return false;
  }

  static void clearance(Plot l, int x, int y, int z, java.util.function.IntPredicate empty) {
    check(
        l.inside(x - 2, y, z - 2) && l.inside(x + 2, y + 2, z + 2),
        "Keep flag two blocks inside edges and three blocks below the ceiling.");
    for (int h = y; h < y + 3; h++)
      for (int i = x - 2; i <= x + 2; i++)
        for (int j = z - 2; j <= z + 2; j++)
          check(empty.test(((h - l.y) * l.n + j - l.z) * l.n + i - l.x), CLEAR);
  }

  static class Capture {
    final Plot l;
    final int n;
    final int[] cells;
    final Map<String, Integer> palette = new LinkedHashMap<>();
    int x0, z0, y0, x1, z1, y1 = -1;

    Capture(Plot l) {
      this.l = l;
      n = l.n;
      cells = new int[n * n * n];
      palette.put("|0", 0);
      x0 = x1 = l.fx - l.x;
      z0 = z1 = l.fz - l.z;
      y0 = n;
    }

    void add(int i, String id, int rot) {
      int x = i % n, z = i / n % n, y = i / (n * n);
      cells[i] = palette.computeIfAbsent(id + "|" + rot, k -> palette.size());
      x0 = Math.min(x0, x);
      x1 = Math.max(x1, x);
      z0 = Math.min(z0, z);
      z1 = Math.max(z1, z);
      y0 = Math.min(y0, y);
      y1 = Math.max(y1, y);
    }

    Plan finish() {
      check(y1 >= 0, "Add your own blocks before saving.");
      int lift = l.fy - l.y;
      int dx = l.fx - l.x, dz = l.fz - l.z;
      check(lift == 0 || cells[((lift - 1) * n + dz) * n + dx] != 0, "The flag needs a floor.");
      clearance(l, l.fx, l.fy, l.fz, i -> cells[i] == 0);
      var parts = new ArrayList<Part>();
      for (int y = y0; y <= y1; y++)
        for (int z = z0; z <= z1; z++)
          for (int x = x0; x <= x1; x++)
            parts.add(new Part(x - dx, y, z - dz, cells[(y * n + z) * n + x]));
      return new Plan(
          x1 - x0 + 1,
          y1 - y0 + 1,
          z1 - z0 + 1,
          dx - x0,
          -y0,
          dz - z0,
          lift,
          palette.keySet().toArray(String[]::new),
          parts);
    }
  }

  void scan(
      Bobe.Game g,
      Store<EntityStore> s,
      Plot l,
      boolean remove,
      String title,
      Book old,
      String author) {
    World w = s.getExternalData().getWorld();
    int n = l.n, area = n * n;
    if (!remove)
      check(
          g.standingRoom(w, l.fx + .5, l.fy, l.fz + .5),
          "Flag needs solid ground and three clear blocks.");
    job =
        new Job() {
          int i, j;
          Capture cap = new Capture(l);
          int total = area * (n + (remove ? 1 : 0));

          public boolean step() throws Exception {
            for (int q = 0; q < 8192 && i < total; q++, i++) {
              int x = l.x + i % n, z = l.z + i / n % n, y = l.y + (i >= area * n ? -1 : i / area);
              var sec = sec(w, x, y, z);
              int id = sec.get(x & 31, y & 31, z & 31);
              if (id == 0) continue;
              var blockType=BlockType.getAssetMap().getAsset(id);
              boolean door=blockType!=null&&blockType.getId().toLowerCase(Locale.ROOT).contains("door");
              check(
                  door || !hasData(w, x, y, z)
                      && blockType!=null&&blockType.getBlockEntity() == null
                      && sec.getFiller(x & 31, y & 31, z & 31) == 0,
                  "Remove data or multi-block object at " + x + ", " + y + ", " + z);
              if (!remove) {
                String raw = Forts.name(id);
                check(resolve(raw) == id, "Missing asset at " + x + ", " + y + ", " + z);
                cap.add(i, raw, sec.getRotationIndex(x & 31, y & 31, z & 31));
              }
            }
            if (i < total) return false;
            if (!remove) {
              var plan = cap.finish();
              var candidate = new Book(0, title, author, 0, 0, l.pairs, plan);
              candidate.tiles(0);
              candidate.tiles(1);
              var b = save(old, title, author, l.pairs, plan, l);
              l.label = b.title;
              l.source = b.id;
              l.store(w);
              return true;
            }
            if(!remove)vacant(w, l);
            int writes = 0;
            for (int q = 0; q < 8192 && j < total && writes < 512; q++, j++) {
              int x = l.x + j % n, z = l.z + j / n % n, y = l.y + n - 1 - j / area;
              var sec = sec(w, x, y, z);
              int id = sec.get(x & 31, y & 31, z & 31);
              if (id == 0) continue;
              var blockType=BlockType.getAssetMap().getAsset(id);
              boolean door=blockType!=null&&blockType.getId().toLowerCase(Locale.ROOT).contains("door");
              check(door||!hasData(w,x,y,z)&&blockType!=null&&blockType.getBlockEntity()==null&&sec.getFiller(x&31,y&31,z&31)==0,
                  "Plot changed during removal.");
              place(w, x, y, z, 0, 0);
              writes++;
            }
            if (j < total) return false;
            Files.delete(l.path(w));
            plots.remove(l);
            clearVisuals(l, g, s);
            return true;
          }
        };
  }

  static class Page {
    boolean open;
    String tab = "home", message = "", pending = "", red = "", blue = "", search = "";
    int size = 2, page, rev;
    Plot plot, preview;
    Book selected;
    Map<String, String> actions = new HashMap<>();
    Map<String, String> tips = new HashMap<>(), icons = new HashMap<>();
    String normal = "";

    void icon(UICommandBuilder b, String tag, String block) {
      if (block.isEmpty()) return;
      if (icons.isEmpty())
        for (var entry : Item.getAssetMap().getAssetMap().entrySet()) {
          String key = entry.getValue().getBlockId();
          if (key != null
              && !key.isEmpty()
              && (!icons.containsKey(key) || entry.getKey().equals(key)))
            icons.put(key, entry.getKey());
        }
      String item = icons.get(block);
      if (item != null) {
        b.set(tag + ".ItemId", item);
        b.set(tag + ".Visible", true);
      }
    }

    static String readable(String block) {
      return block.replace('_', ' ');
    }

    void enter(Bobe.Menu m) {
      open = true;
      tab = Bobe.op(m.p) ? "home" : "plots";
      plot = null;
      if (Bobe.op(m.p)) {
        var at = pos(m.p);
        if (at != null)
          for (var candidate : m.g.shop.plots)
            if (candidate.inside(
                (int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z))) {
              plot = candidate;
              tab = "plot";
              break;
            }
      }
      message = "";
      pending = "";
      page = 0;
    }

    void button(UICommandBuilder b, UIEventBuilder e, int slot, String key, String text) {
      String tag = "#W" + slot, token = "ws" + rev + "_" + slot;
      actions.put(token, key);
      String tip = null;
      if (key.startsWith("pick:")) {
        String block = key.substring(5);
        icon(b, tag + "A", block);
        tip = readable(block);
        text = tip.length() > 28 ? tip.substring(0, 26) + "…" : tip;
      } else if (key.startsWith("del:")) {
        int i = Integer.parseInt(key.substring(4));
        String left = plot.pairs.get(i), right = plot.pairs.get(i + 1);
        icon(b, tag + "A", left);
        icon(b, tag + "B", right);
        text = "Red       =       Blue";
        tip = readable(left) + "   =   " + readable(right);
      } else if (key.equals("findR") || key.equals("findB")) {
        boolean isRed = key.endsWith("R");
        String block = isRed ? red : blue;
        icon(b, tag + "A", block);
        text =
            (isRed ? "Red" : "Blue")
                + (block.isEmpty() ? "   + Choose block" : "   •   Change block");
        tip = block.isEmpty() ? "Browse blocks for this team" : readable(block);
      } else if (key.startsWith("held")) tip = "Use the block in your active hotbar slot.";
      if (tip != null) {
        tips.put("tip" + token, tip);
        e.addEventBinding(
            CustomUIEventBindingType.MouseEntered,
            tag,
            EventData.of("Action", "tip" + token),
            false);
        e.addEventBinding(
            CustomUIEventBindingType.MouseExited, tag, EventData.of("Action", "tip"), false);
      }

      b.set(tag + ".Visible", true);
      b.set(tag + "Text.Text", text);
      e.addEventBinding(
          CustomUIEventBindingType.Activating,
          tag,
          EventData.of("Action", token).put("@Label", "#Entry.Value"),
          false);
    }

    void build(Bobe.Menu m, UICommandBuilder b, UIEventBuilder e, Store<EntityStore> s) {
      var shop = m.g.shop;
      boolean op = Bobe.op(m.p);
      if (!op && !tab.equals("plots")) tab = "plots";
      rev++;
      actions.clear();
      actions.put("ws" + rev + "_search", "search");
      tips.clear();
      b.append("Workshop.ui");
      String title = "Base Workshop",
          sub = "Plots are local to this world. Published bases are shared across the server.",
          value = null;
      var list = new LinkedHashMap<String, String>();
      boolean browse = tab.startsWith("find");
      if (!pending.isEmpty()) {
        title = "Confirm action";
        sub =
            switch (pending) {
              case "remove" ->
                  "Erase ALL blocks inside this plot and its platform? Saved bases will remain.";
              case "delete" -> "Delete this server-wide base? Existing physical plots will remain.";
              default -> "Replace the published base with this build? This affects all worlds.";
            };
        list.put("yes", "Confirm " + pending);
        list.put("no", "Cancel");
      } else
        switch (tab) {
          case "home" -> {
            list.put("create", "Create Plot");
            list.put("plots", "Active Plots   /   " + shop.plots.size());
            list.put("books", "Saved Bases   /   " + books.size());
          }
          case "create" -> {
            int n = sizes[size];
            title = "Create Plot    /    " + n + " × " + n + " × " + n;
            sub = "Centred above you, 6 m up. The platform and all space above it must be empty.";
            list.put("smaller", "‹   Smaller");
            list.put("larger", "Larger   ›");
            list.put("preview", "Preview outline");
            list.put("build", "Create here");
          }
          case "plots" -> {
            title = op ? "Active Plots" : "Public Building Plots";
            sub =
                "Select a plot in this world"
                    + (op ? " to manage it." : " to teleport to its flag.");
            for (var l : shop.plots)
              if (op || l.pub) list.put("plot:" + l.id, l.label + "  /  " + l.x + ", " + l.z);
            if (list.isEmpty()) sub = "No available plots in this world.";
          }
          case "books" -> {
            title = "Saved Bases";
            sub =
                books.isEmpty()
                    ? "No bases published. Create a plot and save your build first."
                    : "Choose a server-wide base to manage.";
            for (var a : books.values()) list.put("book:" + a.id, a.title);
          }
          case "saved" -> {
            title = selected.title;
            var pl = selected.plan;
            sub =
                "By "
                    + selected.author
                    + "   /   "
                    + pl.sx()
                    + " × "
                    + pl.sy()
                    + " × "
                    + pl.sz()
                    + "   /   Flag height +"
                    + pl.lift();
            value = selected.title;
            list.put("copy", "Editable copy   /   " + selected.dimension() + " m plot");
            list.put("rename", "Rename");
            list.put("delete", "Delete saved base");
          }
          case "plot" -> {
            title = plot.label + "    /    " + plot.n + " m";
            String front="↑ N  •  temporary north";
            if(m.g.center!=null){double dx=m.g.center.x-(plot.x+plot.n/2.0),dz=m.g.center.z-(plot.z+plot.n/2.0);
              if(Math.abs(dx)>Math.abs(dz))front=dx>0?"→ E":"← W";
              else front=dz>0?"↓ S":"↑ N";}
            sub =
                "FRONT  "+front+(m.g.center==null?"":"   •   toward arena center")+"    •    Flag: "
                    + plot.fx
                    + ", "
                    + plot.fy
                    + ", "
                    + plot.fz
                    + "    •    Enter a name below to publish a new base.";
            value = plot.source == 0 ? "" : plot.label;
            list.put("tp", "Teleport to flag");
            list.put("flag", "Set flag at my feet");
            if (message.isEmpty()) message = CLEAR;
            list.put("pub", "Public teleport: " + (plot.pub ? "On" : "Off"));
            list.put("colors", "Team colours   /   " + plot.pairs.size() / 2);
            list.put("save", "Save as new base");
            if (valid(plot.source) != 0) list.put("update", "Update: " + name(plot.source));
            list.put("remove", "Remove plot");
          }
          case "colors" -> {
            title = "Team colours   /   " + plot.pairs.size() / 2 + " pairs";
            b.set("#Instructions.Visible", true);
            sub = "Choose matching shapes, then add the pair.";
            if (message.isEmpty())
              message = "Save or update your base to use these swaps in matches.";
            list.put("findR", "Red");
            list.put("findB", "Blue");
            list.put("heldR", "Use held for Red");
            list.put("heldB", "Use held for Blue");
            list.put("add", "Add pair");
            list.put("pairs", "View / remove pairs");
          }
          case "pairs" -> {
            title = "Material pairs";
            sub = "Select a pair to remove it. Every instance is swapped, including foundations.";
            for (int i = 0; i < plot.pairs.size(); i += 2)
              list.put("del:" + i, plot.pairs.get(i) + " / " + plot.pairs.get(i + 1));
          }
          default -> {
            title = tab.equals("findR") ? "Choose Red block" : "Choose Blue block";
            sub = "Enter part of a block name and select Search.";
            value = search;
            button(b, e, 11, "search", "Search");
            for (var id :
                Item.getAssetMap().getAssetMap().values().stream()
                    .map(Item::getBlockId)
                    .filter(Objects::nonNull)
                    .filter(
                        k ->
                            !k.isEmpty()
                                && k.toLowerCase(Locale.ROOT)
                                    .replace('_', ' ')
                                    .contains(search.toLowerCase(Locale.ROOT).replace('_', ' ')))
                    .distinct()
                    .sorted()
                    .toList()) list.put("pick:" + id, id);
          }
        }
      int pages = Math.max(1, (list.size() + 7) / 8);
      page = Math.clamp(page, 0, pages - 1);
      int i = 0;
      for (var a : list.entrySet()) {
        int slot = i++ - page * 8;
        if (slot >= 0 && slot < 8) button(b, e, slot, a.getKey(), a.getValue());
      }
      if (browse)
        e.addEventBinding(
            CustomUIEventBindingType.Validating,
            "#Entry",
            EventData.of("Action", "ws" + rev + "_search").put("@Label", "#Entry.Value"),
            false);
      if (pages > 1) {
        title += "    /    " + (page + 1) + " of " + pages;
        button(b, e, 8, "prev", "‹   Previous");
        button(b, e, 9, "next", "Next   ›");
      }
      button(b, e, 10, "back", tab.equals("home") || !op ? "Return to lobby" : "Back");
      b.set("#Heading.Text", title);
      b.set("#Context.Text", sub);
      b.set("#Entry.Visible", value != null);
      if (value != null) b.set("#Entry.Value", value);
      normal = shop.job != null ? "Working… wait for the completion message in chat." : message;
      b.set("#Status.Text", normal);
    }

    boolean act(Bobe.Menu m, String token, String text, Store<EntityStore> s) {
      String k = actions.get(token);
      if (k == null) return false;
      var g = m.g;
      var shop = g.shop;
      var w = s.getExternalData().getWorld();
      var p = m.p;
      String input = text == null ? "" : text.trim();
      boolean op = Bobe.op(p);
      message = "";
      try {
        if (k.equals("search")) {
          search = input;
          page = 0;
          return false;
        }
        if (k.equals("back") || k.equals("no")) {
          if (!pending.isEmpty()) {
            pending = "";
            return false;
          }
          if (!op || tab.equals("home")) open = false;
          else
            tab =
                switch (tab) {
                  case "plot" -> "plots";
                  case "saved" -> "books";
                  case "colors" -> "plot";
                  case "pairs", "findR", "findB" -> "colors";
                  default -> "home";
                };
          page = 0;
          return false;
        }
        if (k.equals("prev") || k.equals("next")) {
          page += k.equals("next") ? 1 : -1;
          return false;
        }
        page = 0;
        check(shop.job == null, "Wait for the current operation.");
        check(op || k.startsWith("plot:"), "OP only.");
        if (k.startsWith("plot:")) {
          String pid = k.substring(5);
          plot = shop.plots.stream().filter(l -> l.id.equals(pid)).findFirst().orElseThrow();
          red = blue = "";
          if (op) {
            tab = "plot";
            return false;
          }
          check(plot.pub, "This plot is no longer public.");
          k = "tp";
        }
        if (k.startsWith("book:")) {
          selected = book(Integer.parseInt(k.substring(5)));
          tab = "saved";
          return false;
        }
        if (k.equals("tp")) {
          check(shop.plots.contains(plot) && (op || plot.pub) && !g.live, "Unavailable.");
          check(
              g.standingRoom(w, plot.fx + .5, plot.fy, plot.fz + .5),
              "Flag obstructed or plot unloaded. Move closer first.");
          g.warpScout(s, p, plot.flag());
          return true;
        }
        check(op, "OP only.");
        check(g.structure == null, "Wait for terrain cleanup before editing plots.");
        if (!Set.of("home", "books", "saved", "plots", "create").contains(tab))
          check(shop.plots.contains(plot), "Plot no longer exists.");
        boolean confirmed = k.equals("yes");
        if (confirmed) {
          k = pending;
          pending = "";
        } else if (Set.of("remove", "delete", "update").contains(k)) {
          pending = k;
          return false;
        }
        var at = pos(p);
        switch (k) {
          case "create", "books", "plots", "colors", "pairs", "findR", "findB" -> {
            tab = k;
            search = "";
          }
          case "smaller" -> size = Math.max(0, size - 1);
          case "larger" -> size = Math.min(sizes.length - 1, size + 1);
          case "preview" -> {
            preview = layout(at, sizes[size], null);
            shop.clearPreview(g, s);
            shop.preview = preview;
            shop.previewLeft = 12;
            outline(preview, s, g.center);
            return true;
          }
          case "build", "copy" -> {
            Book src = k.equals("copy") ? selected : null;
            var l = layout(at, sizes[size], src);
            shop.create(g, w, l, src);
            shop.owner = p;
            shop.clearPreview(g, s);
            tab = "plots";
            return true;
          }
          case "flag" -> {
            int x = floor(at.x), y = floor(at.y + .01), z = floor(at.z);
            check(
                plot.inside(x, y, z)
                    && plot.inside(x, y + 2, z)
                    && g.standingRoom(w, x + .5, y, z + .5),
                "Stand inside the plot with three clear blocks above the floor.");
            clearance(
                plot,
                x,
                y,
                z,
                i ->
                    read(
                            w,
                            plot.x + i % plot.n,
                            plot.y + i / (plot.n * plot.n),
                            plot.z + i / plot.n % plot.n)
                        == 0);
            plot.fx = x;
            plot.fy = y;
            plot.fz = z;
            g.remove(s, plot.ghost);
            plot.ghost = null;
            plot.store(w);
            message = "Preview flag moved.";
          }
          case "pub" -> {
            plot.pub = !plot.pub;
            plot.store(w);
          }
          case "save", "update", "remove" -> {
            Book old = k.equals("update") ? book(plot.source) : null;
            check(!k.equals("save") || !input.isEmpty(), "Enter a base name first.");
            shop.scan(
                g,
                s,
                plot,
                k.equals("remove"),
                old == null ? input : old.title,
                old,
                p.getUsername());
            shop.owner = p;
            return true;
          }
          case "rename" -> {
            selected = save(selected, input, p.getUsername(), selected.pairs, selected.plan);
            message = "Renamed.";
          }
          case "delete" -> {
            delete(selected);
            tab = "books";
            message = "Deleted from the library. Physical plots were not changed.";
          }
          case "search" -> search = input;
          case "heldR", "heldB" -> {
            var hot =
                s.getComponent(p.getReference(), InventoryComponent.Hotbar.getComponentType());
            var it = hot == null ? null : hot.getActiveItem();
            check(!ItemStack.isEmpty(it), "Hold a block first.");
            var id = Item.getAssetMap().getAsset(it.getItemId()).getBlockId();
            check(id != null && !id.isEmpty(), "Hold a placeable block.");
            if (k.endsWith("R")) red = id;
            else blue = id;
          }
          case "add" -> {
            check(
                !red.isEmpty()
                    && !blue.isEmpty()
                    && !red.equals(blue)
                    && !plot.pairs.contains(red)
                    && !plot.pairs.contains(blue)
                    && plot.pairs.size() < 256,
                "Choose two different, unused materials.");
            for (String id : List.of(red, blue))
              check(
                  resolve(id) > 0 && BlockType.getAssetMap().getAsset(id).getBlockEntity() == null,
                  "Cannot use data blocks.");
            plot.pairs.add(red);
            plot.pairs.add(blue);
            plot.store(w);
            red = blue = "";
            message = "Pair added. Publish the plot to apply changes.";
          }
          default -> {
            if (k.startsWith("pick:")) {
              if (tab.equals("findR")) red = k.substring(5);
              else blue = k.substring(5);
              tab = "colors";
            } else if (k.startsWith("del:")) {
              int i = Integer.parseInt(k.substring(4));
              plot.pairs.subList(i, i + 2).clear();
              plot.store(w);
            }
          }
        }
      } catch (Exception ex) {
        message = ex.getMessage() == null ? "Unavailable. Reopen the Workshop." : ex.getMessage();
        if (ex instanceof IOException) ex.printStackTrace();
      }
      return false;
    }
  }
}
