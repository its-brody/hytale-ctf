package brody;

import com.hypixel.hytale.codec.ExtraInfo;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.*;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.bson.*;
import org.bson.json.*;

/** Inventory journals are committed and read back before any participant's inventory is changed. */
final class Vault {
  static final String[] sections = {
    "hotbar", "storage", "armor", "utility", "backpack", "tools", "abilities", "runes"
  };
  static final JsonWriterSettings json =
      JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).build();

  static Map<String, ItemContainer> boxes(Store<EntityStore> s, PlayerRef player) {
    var r = player.getReference();
    if (r == null || !r.isValid()) throw new IllegalStateException("Player is not loaded");
    var out = new LinkedHashMap<String, ItemContainer>();
    int j = 0;
    for (var t :
        List.of(
            InventoryComponent.Hotbar.getComponentType(),
            InventoryComponent.Storage.getComponentType(),
            InventoryComponent.Armor.getComponentType(),
            InventoryComponent.Utility.getComponentType(),
            InventoryComponent.Backpack.getComponentType(),
            InventoryComponent.Tool.getComponentType(),
            InventoryComponent.AbilitySlots.getComponentType(),
            InventoryComponent.RuneBag.getComponentType())) {
      InventoryComponent part = s.getComponent(r, t);
      String key = sections[j++];
      if (part != null && part.getInventory() != null) out.put(key, part.getInventory());
    }
    if (!out.containsKey("hotbar") || !out.containsKey("storage"))
      throw new IllegalStateException("Inventory not ready");
    return out;
  }

  static BsonDocument capture(Map<String, ItemContainer> boxes) {
    var doc = new BsonDocument();
    for (var part : boxes.entrySet()) {
      var box = part.getValue();
      var slots = new BsonDocument();
      for (short i = 0; i < box.getCapacity(); i++) {
        var v = box.getItemStack(i);
        if (!ItemStack.isEmpty(v))
          slots.put(Short.toString(i), ItemStack.CODEC.encode(v, new ExtraInfo()));
      }
      doc.put(part.getKey(), slots);
    }
    return doc;
  }

  static Map<String, Map<Short, ItemStack>> decode(BsonDocument doc) {
    var all = new LinkedHashMap<String, Map<Short, ItemStack>>();
    if (!doc.containsKey("hotbar") || !doc.containsKey("storage"))
      throw new IllegalArgumentException("Incomplete backup");
    for (String key : doc.keySet()) {
      if (!Arrays.asList(sections).contains(key)) throw new IllegalArgumentException(key);
      var slots = doc.getDocument(key);
      var data = new TreeMap<Short, ItemStack>();
      for (String ix : slots.keySet()) {
        var raw = slots.get(ix);
        var v = ItemStack.CODEC.decode(raw, new ExtraInfo());
        if (ItemStack.isEmpty(v) || !ItemStack.CODEC.encode(v, new ExtraInfo()).equals(raw))
          throw new IllegalStateException("Cannot round-trip an item");
        data.put(Short.parseShort(ix), v);
      }
      all.put(key, data);
    }
    return all;
  }

  static String digest(String value) throws Exception {
    return HexFormat.of()
        .formatHex(
            MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  }

  static void write(Path target, BsonDocument data) throws Exception {
    Files.createDirectories(target.getParent());
    String payload = data.toJson(json);
    var bytes =
        ByteBuffer.wrap(
            (digest(payload) + "\n" + payload).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    Path tmp = Files.createTempFile(target.getParent(), "stage-", ".tmp");
    try {
      try (var ch = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
        while (bytes.hasRemaining()) ch.write(bytes);
        ch.force(true);
      }
      if (!read(tmp).equals(data)) throw new IOException("Inventory data changed during save");
      Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    } finally {
      Files.deleteIfExists(tmp);
    }
  }

  static BsonDocument read(Path file) throws Exception {
    String x = Files.readString(file);
    int i = x.indexOf('\n');
    if (i != 64 || !digest(x.substring(i + 1)).equals(x.substring(0, i)))
      throw new IOException("Corrupt backup");
    return BsonDocument.parse(x.substring(i + 1));
  }

  static void clear(Map<String, ItemContainer> boxes) {
    for (var box : boxes.values()) {
      box.clear();
      for (short i = 0; i < box.getCapacity(); i++)
        if (!ItemStack.isEmpty(box.getItemStack(i)))
          throw new IllegalStateException("A slot could not be cleared");
    }
  }

  static void restore(Map<String, ItemContainer> boxes, BsonDocument copy) {
    var decoded = decode(copy);
    for (var part : decoded.entrySet())
      for (short slot : part.getValue().keySet())
        if (slot < 0
            || !boxes.containsKey(part.getKey())
            || slot >= boxes.get(part.getKey()).getCapacity())
          throw new IllegalStateException("Slot unavailable: " + part.getKey());
    clear(boxes);
    for (var part : decoded.entrySet())
      for (var entry : part.getValue().entrySet()) {
        var box = boxes.get(part.getKey());
        box.setItemStackForSlot(entry.getKey(), entry.getValue(), false);
        if (!entry.getValue().equals(box.getItemStack(entry.getKey())))
          throw new IllegalStateException("Restore failed: " + part.getKey());
      }
  }

  static Path root(Store<EntityStore> s) {
    return s.getExternalData().getWorld().getSavePath().resolve("BobeCTF");
  }

  static Path journal(Store<EntityStore> s, UUID id) {
    return root(s).resolve("pending").resolve(id + ".inv");
  }

  static boolean recover(Store<EntityStore> s, PlayerRef p) {
    Path file = journal(s, p.getUuid());
    if (!Files.exists(file)) return true;
    try {
      var copy = read(file);
      if (copy.containsKey("_mode"))
        mode(s, p, GameMode.valueOf(copy.remove("_mode").asString().getValue()));
      var boxes = boxes(s, p);
      restore(boxes, copy);
      Path archive = root(s).resolve("last");
      Files.createDirectories(archive);
      Files.move(file, archive.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
      return true;
    } catch (Exception ex) {
      java.lang.System.err.println("[BobeCTF] Retained inventory journal " + file + ": " + ex);
      return false;
    }
  }

  static void mode(Store<EntityStore> s, PlayerRef p, GameMode m) {
    var r = p.getReference();
    var pl = s.getComponent(r, Player.getComponentType());
    if (pl.getGameMode() != m) Player.setGameMode(r, m, s);
    if (pl.getGameMode() != m) throw new IllegalStateException("Mode switch denied");
  }

  static void enter(Store<EntityStore> s, Set<UUID> roster) throws Exception {
    var staged = new LinkedHashMap<PlayerRef, Map<String, ItemContainer>>();
    var committed = new ArrayList<PlayerRef>();
    try {
      for (var p : s.getExternalData().getWorld().getPlayerRefs())
        if (roster.contains(p.getUuid())) {
          var file = journal(s, p.getUuid());
          if (Files.exists(file)) throw new IOException("Previous restore pending");
          var boxes = boxes(s, p);
          var copy = capture(boxes);
          decode(copy);
          copy.put(
              "_mode",
              new org.bson.BsonString(
                  s.getComponent(p.getReference(), Player.getComponentType())
                      .getGameMode()
                      .name()));
          write(file, copy);
          committed.add(p);
          if (!read(file).equals(copy)) throw new IOException("Snapshot mismatch");
          staged.put(p, boxes);
        }
      if (staged.size() != roster.size()) throw new IOException("Roster changed");
      for (var p : staged.keySet()) {
        mode(s, p, GameMode.Adventure);
        clear(boxes(s, p));
      }
    } catch (Exception failure) {
      for (var p : committed)
        if (staged.size() == roster.size()) recover(s, p);
        else Files.deleteIfExists(journal(s, p.getUuid()));
      throw failure;
    }
  }
}
