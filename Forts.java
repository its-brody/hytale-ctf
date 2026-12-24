package brody;

import com.hypixel.hytale.codec.ExtraInfo;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.bson.BsonDocument;
import org.joml.Vector3d;

final class Forts {
  record Part(int x, int y, int z, int state) {}

  record Plan(
      int sx,
      int sy,
      int sz,
      int ox,
      int oy,
      int oz,
      int lift,
      String[] states,
      List<Part> blocks) {
    int margin() {
      return Math.max(7, Math.max(Math.max(ox, sx - 1 - ox), Math.max(oz, sz - 1 - oz)) + 2);
    }
  }

  static Plan plan(int side, int n) {
    return n == 0 ? null : Workshop.book(n).plan();
  }

  static int margin(int n) {
    var b = Workshop.books.get(n);
    return b == null ? 7 : b.plan().margin();
  }

  static int separation(int a, int b) {
    return a + b == 0 ? 15 : Math.max(37, margin(a) + margin(b));
  }

  static boolean separate(int a, int b, Vector3d p, Vector3d q) {
    if (Math.hypot(p.x - q.x, p.z - q.z) < separation(a, b)) return false;
    if (a == 0 || b == 0) return true;
    int d = margin(a) + margin(b) - 2;
    return Math.max(
            Math.abs(Math.floor(p.x) - Math.floor(q.x)),
            Math.abs(Math.floor(p.z) - Math.floor(q.z)))
        >= d;
  }

  record Tile(int type, int rot, boolean trim) {}

  record Edit(
      int x, int y, int z, int before, int oldRot, int after, int rot, int filler, String state) {
    Edit(int x, int y, int z, int before, int oldRot, int after, int rot) {
      this(x, y, z, before, oldRot, after, rot, 0, null);
    }
  }

  static boolean replaceable(String name) {
    String k = name.toLowerCase(Locale.ROOT);
    return !k.contains("bedrock")
        && !k.contains("chest")
        && !k.contains("container")
        && !k.contains("portal");
  }

  static String snapshot(World w, int x, int y, int z) {
    var ref = w.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
    var data = ref.getStore().getComponent(ref, BlockComponentSection.getComponentType());
    if (data == null) return null;
    var holder = data.copyBlockHolder(com.hypixel.hytale.math.util.ChunkUtil.indexBlock(x, y, z));
    if (holder == null) return null;
    var codec = ChunkStore.REGISTRY.getEntityCodec();
    var doc = codec.encode(holder, new ExtraInfo()).asDocument();
    String text =
        doc.toJson(
            org.bson.json.JsonWriterSettings.builder()
                .outputMode(org.bson.json.JsonMode.EXTENDED)
                .build());
    var copy = codec.decode(BsonDocument.parse(text), new ExtraInfo());
    if (copy == null || !doc.equals(codec.encode(copy, new ExtraInfo())))
      throw new IllegalStateException("Failed data round trip");
    return text;
  }

  static void extra(DataOutputStream out, Edit e) throws IOException {
    out.writeInt(e.filler);
    byte[] bytes =
        e.state == null ? new byte[0] : e.state.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    if (bytes.length > 16777216) throw new IOException("Block data too large for safe backup");
    out.writeInt(bytes.length);
    out.write(bytes);
  }

  static Edit extra(DataInputStream in, Edit e) throws IOException {
    int filler = in.readInt(), n = in.readInt();
    if (n < 0 || n > 16777216) throw new IOException("Invalid snapshot length");
    byte[] bytes = new byte[n];
    in.readFully(bytes);
    return new Edit(
        e.x,
        e.y,
        e.z,
        e.before,
        e.oldRot,
        e.after,
        e.rot,
        filler,
        n == 0 ? null : new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
  }

  static void testJournal() throws IOException {
    Path path=Files.createTempDirectory("ctf-refresh").resolve("structure.gz");
    var test=new Forts();test.origins[0]=new Vector3d();test.origins[1]=new Vector3d();
    test.edits.add(new Edit(-231,139,278,0,0,0,0,0,"first"));test.persistAt(path,"round",false);
    test.edits.set(0,new Edit(-231,139,278,0,0,0,0,0,"latest"));
    try{test.persistAt(path,"wrong",true);throw new AssertionError();}catch(IOException expected){}
    assert readAt(path,"round").edits.get(0).state.equals("first");
    test.persistAt(path,"round",true);assert readAt(path,"round").edits.equals(test.edits);
    Files.delete(path);Files.delete(path.getParent());
    var buf = new ByteArrayOutputStream();
    var e = new Edit(-231, 139, 278, 9, 2, 0, 0, 12, "data".repeat(20000));
    extra(new DataOutputStream(buf), e);
    assert e.equals(
        extra(
            new DataInputStream(new ByteArrayInputStream(buf.toByteArray())),
            new Edit(-231, 139, 278, 9, 2, 0, 0)));
  }

  final ArrayList<Edit> edits = new ArrayList<>();
  final Vector3d[] origins = new Vector3d[2];
  int cursor;
  boolean building;
  float blocked;
  final Set<UUID> stagingPlayers = new HashSet<>();

  static Path file(World w) {
    return Bobe.Game.active(w).resolveSibling("structure-v1.gz");
  }

  static String name(int i) {
    return i == 0 ? "" : BlockType.getAssetMap().getAsset(i).getId();
  }

  static int resolve(String id) throws IOException {
    if (id.isEmpty()) return 0;
    int i = BlockType.getAssetMap().getIndexOrDefault(id, -1);
    if (i <= 0) throw new IOException("Missing terrain block: " + id);
    return i;
  }

  void persist(World w, String round) throws IOException {
    persistAt(file(w),round,false);
  }
  void persistAt(Path path,String round,boolean refresh)throws IOException {
    Path tmp=path.resolveSibling("structure.tmp");
    Files.createDirectories(path.getParent());
    if(refresh){
      try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))){
        if(!round.equals(in.readUTF()))throw new IOException("Cannot refresh another round’s terrain journal.");
      }
    }else if (Files.exists(path)) throw new IOException("Previous structure cleanup pending");
    try (var out =
        new DataOutputStream(
            new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
      out.writeUTF(round);
      for (var v : origins) {
        out.writeDouble(v.x);
        out.writeDouble(v.y);
        out.writeDouble(v.z);
      }
      out.writeInt(~edits.size());
      for (var e : edits) {
        out.writeInt(e.x);
        out.writeInt(e.y);
        out.writeInt(e.z);
        out.writeUTF(name(e.before));
        out.writeByte(e.oldRot);
        out.writeUTF(name(e.after));
        out.writeByte(e.rot);
        extra(out, e);
      }
    }
    if(refresh)Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    else Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE);
  }

  static Forts read(World w, String round) throws IOException {
    return readAt(file(w),round);
  }
  static Forts readAt(Path path,String round)throws IOException {
    try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))) {
      if (!in.readUTF().equals(round) && round != null)
        throw new IOException("Mismatched structure journal");
      var f = new Forts();
      for (int i = 0; i < 2; i++)
        f.origins[i] = new Vector3d(in.readDouble(), in.readDouble(), in.readDouble());
      int size = in.readInt();
      boolean extended = size < 0;
      if (extended) size = ~size;
      if (size < 0 || size > 1600000) throw new IOException("Invalid edit count");
      for (int i = 0; i < size; i++) {
        f.edits.add(
            new Edit(
                in.readInt(),
                in.readInt(),
                in.readInt(),
                resolve(in.readUTF()),
                in.readUnsignedByte(),
                resolve(in.readUTF()),
                in.readUnsignedByte()));
        if (extended) f.edits.set(i, extra(in, f.edits.get(i)));
      }
      if (in.read() != -1) throw new IOException("Unexpected terrain journal data");
      return f;
    }
  }

  static BlockSection section(World w, int x, int y, int z) {
    var ref = w.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
    return ref == null || !ref.isValid()
        ? null
        : ref.getStore().getComponent(ref, BlockSection.getComponentType());
  }

  static boolean write(World w, Edit e, boolean undo) {
    var grid = w.getChunkStore();
    var ref = grid.getChunkSectionReferenceAtBlock(e.x, e.y, e.z);
    if (ref == null || !ref.isValid()) return false;
    int type = undo ? e.before : e.after;
    var saved =
        undo && e.state != null
            ? ChunkStore.REGISTRY
                .getEntityCodec()
                .decode(BsonDocument.parse(e.state), new ExtraInfo())
            : null;
    var components =
        saved == null
            ? null
            : ref.getStore().getComponent(ref, BlockComponentSection.getComponentType());
    if (undo && e.state != null && (saved == null || components == null)) return false;
    boolean changed =
        BlockOperations.setBlock(
            grid,
            ref,
            e.x,
            e.y,
            e.z,
            type,
            type == 0 ? BlockType.EMPTY : BlockType.getAssetMap().getAsset(type),
            undo ? e.oldRot : e.rot,
            undo ? e.filler : 0,
            4 | 8 | 16 | (saved != null ? 2 : 0));
    if (saved != null) {
      var sec = section(w, e.x, e.y, e.z);
      if (sec == null || sec.get(e.x & 31, e.y & 31, e.z & 31) != type) return false;
      BlockEntity.setBlockEntity(
          ref.getStore(),
          ref,
          components,
          e.x,
          e.y,
          e.z,
          BlockType.getAssetMap().getAsset(type),
          e.oldRot,
          saved);
      return true;
    }
    return changed;
  }

  static int floor(double v) {
    return (int) Math.floor(v);
  }

  static boolean hasData(World w, int x, int y, int z) {
    var ref = w.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
    var data =
        ref.getStore()
            .getComponent(
                ref,
                com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection
                    .getComponentType());
    int ix = com.hypixel.hytale.math.util.ChunkUtil.indexBlock(x, y, z);
    return data != null && (data.getBlockReference(ix) != null || data.getBlockHolder(ix) != null);
  }

  static boolean plant(String id) {
    String k = id.toLowerCase(Locale.ROOT);
    return k.startsWith("plant_") || k.startsWith("*plant_") && k.contains("_state_definitions_");
  }

  static String terrainFamily(String raw) {
    String id = raw.toLowerCase(Locale.ROOT);
    int sep = id.indexOf("_state_definitions_");
    return id.startsWith("*") && sep > 1 ? id.substring(1, sep) : id;
  }

  static boolean safeTerrain(BlockType b) {
    if (b == null || b.getBlockEntity() != null) return false;
    String k = terrainFamily(b.getId());
    return (k.startsWith("rock_")
            || k.startsWith("soil_")
            || k.startsWith("wood_")
            || plant(k)
            || k.startsWith("ore_")
            || k.startsWith("deco_")
            || k.startsWith("rubble_")
            || k.startsWith("snow_")
            || k.startsWith("ice_")
            || k.startsWith("cloth_"))
        && !k.contains("bedrock")
        && !k.contains("chest");
  }

  final int[] lifts = new int[2];

  static Forts prepare(Bobe.Game g, World w) throws IOException {
    var result = new Forts();
    var trim = new ArrayList<Edit>();
    for (int side = 0; side < 2; side++) {
      var home = g.f[side].home;
      result.origins[side] = new Vector3d(home);
      int selected = side == 0 ? g.fort : g.blueFort;
      if (selected == 0) continue;
      var book = Workshop.book(selected);
      Plan plan = book.plan();
      result.lifts[side] = plan.lift();
      String label = Bobe.names[side] + " " + Workshop.name(side == 0 ? g.fort : g.blueFort) + ": ";
      if (floor(home.y) <= plan.oy || floor(home.y) + plan.sy - plan.oy > 320)
        throw new IllegalStateException(
            label
                + "place flag at Y "
                + (plan.oy + 1)
                + " to "
                + (320 - plan.sy + plan.oy)
                + " (now "
                + floor(home.y)
                + ").");
      var types = book.tiles(side);
      if (g.shop.intersects(floor(home.x) - plan.ox, floor(home.z) - plan.oz, plan.sx, plan.sz))
        throw new IOException(label + "Move the base away from building plots.");
      for (var c : plan.blocks) {
        int px=c.x(),pz=c.z(),blockRot=types[c.state()].rot();
        if(side==1){
          px=2*plan.ox()-c.x();pz=2*plan.oz()-c.z();
          blockRot=com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple.get(blockRot)
              .composeOnAxis(com.hypixel.hytale.math.Axis.Y,com.hypixel.hytale.server.core.asset.type.blocktype.config.Rotation.OneEighty).index();
        }
        int x = floor(home.x) + px, y = floor(home.y) + c.y(), z = floor(home.z) + pz;
        if (y <= 0 || y >= 320 || !g.inside(x + .5, z + .5, 0))
          throw new IllegalStateException("Base exceeds the world or arena limits.");
        var sec = section(w, x, y, z);
        if (sec == null)
          throw new IllegalStateException(label + "unloaded at " + x + ", " + y + ", " + z);
        int old = sec.get(x & 31, y & 31, z & 31), r = sec.getRotationIndex(x & 31, y & 31, z & 31);
        Tile tile = types[c.state];
        if (c.y == 0
            && tile.type > 0
            && BlockType.getAssetMap().getAsset(tile.type).isCubeDrawType()) {
          for (int h = 1; ; h++) {
            var below = y - h < 1 ? null : section(w, x, y - h, z);
            if (below == null)
              throw new IOException(
                  label
                      + "Cannot check support at "
                      + x
                      + ", "
                      + (y - h)
                      + ", "
                      + z
                      + ". Load the site or move to level ground.");
            int under = below.get(x & 31, (y - h) & 31, z & 31);
            if (under != 0) {
              var bt = BlockType.getAssetMap().getAsset(under);
              // An optional support ends here. Never overwrite a fixture to extend it.
              if (bt == null
                  || bt.isCubeDrawType()
                  || !plant(bt.getId())
                  || !safeTerrain(bt)
                  || hasData(w, x, y - h, z)
                  || below.getFiller(x & 31, (y - h) & 31, z & 31) != 0) break;
            }
            if (h > 40)
              throw new IOException(
                  label
                      + "Drop below "
                      + x
                      + ", "
                      + y
                      + ", "
                      + z
                      + " exceeds the 40 m support limit. Move away from the cliff.");
            result.edits.add(
                new Edit(
                    x,
                    y - h,
                    z,
                    under,
                    below.getRotationIndex(x & 31, (y - h) & 31, z & 31),
                    tile.type,
                    tile.rot));
          }
        }
        if (old == tile.type && (old == 0 || r == tile.rot)) continue;
        int filler = sec.getFiller(x & 31, y & 31, z & 31);
        String state = null;
        if (old != 0) {
          String where = label + name(old) + " at " + x + ", " + y + ", " + z;
          if (!replaceable(name(old)))
            throw new IllegalStateException(
                where + " is protected storage or infrastructure. Move the flag.");
          if (hasData(w, x, y, z))
            try {
              state = snapshot(w, x, y, z);
              if (state == null) throw new IllegalArgumentException();
            } catch (RuntimeException failure) {
              throw new IllegalStateException(
                  where + " has data that could not be backed up. Move the flag.", failure);
            }
        }
        var edit = new Edit(x, y, z, old, r, tile.type, tile.rot, filler, state);
        (tile.trim ? trim : result.edits).add(edit);
      }
    }
    // Clear the capture/flag volume after both bases are built, and make sure its center has a floor.
    for(int side=0;side<2;side++){
      int selected=side==0?g.fort:g.blueFort;if(selected==0)continue;
      var home=g.f[side].home;var book=Workshop.book(selected);Plan plan=book.plan();
      int fx=floor(home.x),fz=floor(home.z),fy=floor(home.y)+plan.lift();
      for(int y=fy;y<fy+3;y++)for(int z=fz-2;z<=fz+2;z++)for(int x=fx-2;x<=fx+2;x++){
        var sec=section(w,x,y,z);if(sec==null)throw new IOException(Bobe.names[side]+" flag clearance is in an unloaded chunk.");
        int old=sec.get(x&31,y&31,z&31);if(old==0)continue;
        String oldName=name(old);if(!replaceable(oldName))throw new IllegalStateException(Bobe.names[side]+" flag clearance overlaps protected block "+oldName+" at "+x+", "+y+", "+z);
        String state=hasData(w,x,y,z)?snapshot(w,x,y,z):null;
        trim.add(new Edit(x,y,z,old,sec.getRotationIndex(x&31,y&31,z&31),0,0,sec.getFiller(x&31,y&31,z&31),state));
      }
      if(!g.floor(w,fx+.5,fy-1,fz+.5)){
        String item=g.material(side,"stone");if(item==null)item="Rock_Stone_Cobble";
        var asset=com.hypixel.hytale.server.core.asset.type.item.config.Item.getAssetMap().getAsset(item);
        if(asset==null||asset.getBlockId()==null)throw new IOException(Bobe.names[side]+" flag platform needs a solid floor.");
        int floorType=resolve(asset.getBlockId()),x=fx,y=fy-1,z=fz;var sec=section(w,x,y,z);
        if(sec==null)throw new IOException(Bobe.names[side]+" flag platform is in an unloaded chunk.");
        int old=sec.get(x&31,y&31,z&31);String state=old!=0&&hasData(w,x,y,z)?snapshot(w,x,y,z):null;
        trim.add(new Edit(x,y,z,old,sec.getRotationIndex(x&31,y&31,z&31),floorType,0,sec.getFiller(x&31,y&31,z&31),state));
      }
    }
    result.edits.sort(Comparator.comparingInt(e -> e.after == 0 ? -e.y : e.y));
    result.edits.addAll(trim);
    return result;
  }

  static boolean touches(Edit e, Vector3d p) {
    return Math.abs(p.x - e.x - .5) < .88
        && Math.abs(p.z - e.z - .5) < .88
        && p.y < e.y + 1
        && p.y + 2 > e.y;
  }

  boolean inFootprint(Bobe.Game g, Vector3d p) {
    for (int i = 0; i < 2; i++) {
      int n = i == 0 ? g.fort : g.blueFort;
      if (n > 0
          && Math.max(Math.abs(p.x - origins[i].x), Math.abs(p.z - origins[i].z)) <= margin(n))
        return true;
    }
    return false;
  }

  Vector3d staging(Bobe.Game g, World w, Vector3d p) {
    for (int i = 0; i < 2; i++) {
      var o = origins[i];
      int m = margin(i == 0 ? g.fort : g.blueFort);
      if (Math.max(Math.abs(p.x - o.x), Math.abs(p.z - o.z)) > m + 1) continue;
      for (int r = m; r <= m + 4; r++)
        for (int a = -r; a <= r; a++)
          for (int dir = 0; dir < 4; dir++) {
            double x = floor(o.x) + .5 + (dir < 2 ? dir == 0 ? r : -r : a),
                z = floor(o.z) + .5 + (dir >= 2 ? dir == 2 ? r : -r : a);
            var other = origins[1 - i];
            if (!g.inside(x, z, .5)
                || Math.max(Math.abs(x - other.x), Math.abs(z - other.z))
                    < margin(i == 0 ? g.blueFort : g.fort)) continue;
            double y = g.surface(w, x, z, o.y);
            if (Double.isFinite(y) && g.standingRoom(w, x, y, z)) return new Vector3d(x, y, z);
          }
    }
    return null;
  }

  boolean step(Bobe.Game g, World w, float dt) throws IOException {
    var people = new HashMap<com.hypixel.hytale.server.core.universe.PlayerRef, Vector3d>();
    for (var p : w.getPlayerRefs()) {
      var r = p.getReference();
      if (r == null || !r.isValid()) continue;
      var t = r.getStore().getComponent(r, TransformComponent.getComponentType());
      if (t != null) people.put(p, new Vector3d(t.getPosition()));
    }
    for (int n = 0; n < 512 && cursor < edits.size(); n++) {
      var e = edits.get(cursor);
      var sec = section(w, e.x, e.y, e.z);
      if (sec == null) throw new IllegalStateException("Base area unloaded during placement.");
      int current = sec.get(e.x & 31, e.y & 31, e.z & 31),
          rot = sec.getRotationIndex(e.x & 31, e.y & 31, e.z & 31);
      if (current == e.after && rot == e.rot) {
        cursor++;
        continue;
      }
      if (current != e.before || rot != e.oldRot)
        throw new IllegalStateException(
            "Terrain changed at "
                + e.x
                + ", "
                + e.y
                + ", "
                + e.z
                + " ("
                + name(e.before)
                + " to "
                + name(current)
                + ").");
      if (e.after != 0)
        for (var entry : people.entrySet())
          if (touches(e, entry.getValue())) {
            var p = entry.getKey();
            if (!g.team.containsKey(p.getUuid()))
              throw new IllegalStateException("A visitor is in the build area.");
            if (stagingPlayers.add(p.getUuid())) {
              var pos = staging(g, w, entry.getValue());
              if (pos == null) throw new IllegalStateException("No clear staging area.");
              g.warpScout(p.getReference().getStore(), p, pos);
            }
            blocked += dt;
            if (blocked > 4) throw new IllegalStateException("Move clear of the build area.");
            return false;
          }
      if(current!=0){
        if(e.filler!=sec.getFiller(e.x&31,e.y&31,e.z&31))throw new IOException("Block shape changed at "+e.x+", "+e.y+", "+e.z+". Retry placement.");
        String latest=snapshot(w,e.x,e.y,e.z);
        if(!Objects.equals(latest,e.state)){
          if(latest==null)throw new IOException(name(current)+" lost its saved data at "+e.x+", "+e.y+", "+e.z+". Retry placement.");
          var updated=new Edit(e.x,e.y,e.z,e.before,e.oldRot,e.after,e.rot,e.filler,latest);
          edits.set(cursor,updated);
          try{persistAt(file(w),g.round,true);}catch(IOException|RuntimeException failure){edits.set(cursor,e);throw failure;}
          e=updated;
        }
      }
      if (!write(w, e, false))
        throw new IllegalStateException(
            "Block placement failed at " + e.x + ", " + e.y + ", " + e.z);
      blocked = 0;
      stagingPlayers.clear();
      cursor++;
    }
    return cursor == edits.size();
  }

  int cleanup = -1;
  boolean retry;

  boolean archived;

  void archiveConflict(World w, Edit e) {
    if (archived || e.state == null) return;
    try {
      var path = file(w);
      var backup = path.resolveSibling("conflict-" + UUID.randomUUID() + ".gz");
      Files.copy(path, backup);
      archived = true;
      System.err.println(
          "[CTF] Block changed during match. State backup kept at "
              + backup
              + " near "
              + e.x
              + ", "
              + e.y
              + ", "
              + e.z);
    } catch (IOException err) {
      throw new UncheckedIOException(err);
    }
  }

  boolean restore(World w) {
    if (cleanup < 0) {
      cleanup = edits.size() - 1;
      retry = false;
    }
    int budget = 1024;
    for (; cleanup >= 0 && budget-- > 0; cleanup--) {
      int i = cleanup;
      var e = edits.get(i);
      if (e == null) continue;
      var sec = section(w, e.x, e.y, e.z);
      if (sec == null) {
        retry = true;
        continue;
      }
      int current = sec.get(e.x & 31, e.y & 31, e.z & 31);
      if (current == e.before
          && sec.getRotationIndex(e.x & 31, e.y & 31, e.z & 31) == e.oldRot
          && (e.state == null || hasData(w, e.x, e.y, e.z))) {
        edits.set(i, null);
        continue;
      }
      if (e.state != null && current == e.before && !hasData(w, e.x, e.y, e.z)) {
        if (write(w, e, true)) edits.set(i, null);
        else retry = true;
        continue;
      }
      if (!(current == 0 && e.before != 0)
          && (current != e.after || sec.getRotationIndex(e.x & 31, e.y & 31, e.z & 31) != e.rot)) {
        archiveConflict(w, e);
        edits.set(i, null);
        continue;
      }
      if (current != 0 && hasData(w, e.x, e.y, e.z)) {
        archiveConflict(w, e);
        edits.set(i, null);
        continue;
      }
      if (write(w, e, true)) edits.set(i, null);
      else retry = true;
    }
    return cleanup < 0 && !retry;
  }
}
