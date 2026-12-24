package brody;

import com.hypixel.hytale.codec.*;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.dependency.*;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.*;
import com.hypixel.hytale.component.system.tick.TickingSystem;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.EquipmentUpdate;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.PlayerSkinUpdate;
import com.hypixel.hytale.protocol.packets.interface_.*;
import com.hypixel.hytale.protocol.packets.worldmap.MapMarker;
import com.hypixel.hytale.protocol.packets.worldmap.UpdateWorldMap;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.attitude.Attitude;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.asset.type.gameplay.DeathConfig.ItemsLossMode;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.command.system.*;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.event.events.ecs.*;
import com.hypixel.hytale.server.core.event.events.player.PlayerChatEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.SimpleItemContainer;
import com.hypixel.hytale.server.core.io.adapter.*;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.modules.entity.component.*;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerSettings;
import com.hypixel.hytale.server.core.modules.voice.PlayerVoiceFrame;
import com.hypixel.hytale.server.core.modules.voice.VoiceModule;
import com.hypixel.hytale.registry.Registration;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerSkinComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.Visible;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.*;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.permissions.PermissionsModule;
import com.hypixel.hytale.server.core.plugin.*;
import com.hypixel.hytale.server.core.ui.builder.*;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.heightmap.HeightmapColumn;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.worldmap.markers.MapMarkerBuilder;
import com.hypixel.hytale.server.core.universe.world.worldmap.markers.worldstore.WorldMarkersResource;
import com.hypixel.hytale.server.core.util.EventTitleUtil;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.role.support.WorldSupport;
import java.nio.file.*;
import java.util.*;
import org.joml.Vector3d;

public class Bobe extends JavaPlugin {
  public Bobe(JavaPluginInit init) {
    super(init);
  }

  final Map<World, Game> games = Collections.synchronizedMap(new WeakHashMap<>());
  Registration voicePolicy;

  class Guard<E extends CancellableEcsEvent> extends EntityEventSystem<EntityStore, E> {
    Guard(Class<E> type) {
      super(type);
    }

    public Query<EntityStore> getQuery() {
      return PlayerRef.getComponentType();
    }

    public void handle(
        int i,
        ArchetypeChunk<EntityStore> chunk,
        Store<EntityStore> s,
        CommandBuffer<EntityStore> cb,
        E e) {
      Game g = games.get(s.getExternalData().getWorld());
      var p = chunk.getComponent(i, PlayerRef.getComponentType());
      if (g == null) return;
      if(e instanceof PlaceBlockEvent place){var at=place.getTargetBlock();if(at!=null&&g.shop.blocked(at.x(),at.y(),at.z())){
        e.setCancelled(true);if(p!=null){long now=java.lang.System.nanoTime();if(now-g.miningNotices.getOrDefault(p.getUuid(),now-3000000000L)>1500000000L){g.miningNotices.put(p.getUuid(),now);g.chat(p,Workshop.CLEAR,"#ffcf77");}}return;}}
      if (!g.live) return;
      if (p == null) return;
      if((g.scouting||g.constructing())&&g.team.containsKey(p.getUuid())){e.setCancelled(true);return;}
      var v =
          e instanceof PlaceBlockEvent a
              ? a.getTargetBlock()
              : e instanceof DamageBlockEvent b
                  ? b.getTargetBlock()
                  : ((BreakBlockEvent) e).getTargetBlock();
      if (v == null) return;
      if(g.protectedMatch()&&!g.team.containsKey(p.getUuid())){
        var actor=s.getComponent(chunk.getReferenceTo(i),TransformComponent.getComponentType());
        if(g.visitorBlock(p.getUuid(),v.x()+.5,v.z()+.5)||g.inArena(actor))e.setCancelled(true);
        return;
      }
      if (e instanceof PlaceBlockEvent) {
        if (g.protect(p.getUuid(), v.x() + .5, v.y() + .5, v.z() + .5)) e.setCancelled(true);
        return;
      }
      String reason = g.miningRestriction(p.getUuid(), v.x(), v.y(), v.z());
      if (reason != null) {
        e.setCancelled(true);
        long tick = java.lang.System.nanoTime();
        if (tick - g.miningNotices.getOrDefault(p.getUuid(), tick - 3000000000L) >= 2000000000L) {
          g.miningNotices.put(p.getUuid(), tick);
          g.chat(p, reason, "#ffcb68");
        }
      }
    }
  }

  final class AssistHits extends com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem {
    public SystemGroup<EntityStore> getGroup(){return com.hypixel.hytale.server.core.modules.entity.damage.DamageModule.get().getInspectDamageGroup();}
    public Query<EntityStore> getQuery(){return PlayerRef.getComponentType();}
    public void handle(int i,ArchetypeChunk<EntityStore> chunk,Store<EntityStore> s,CommandBuffer<EntityStore> cb,Damage d){
      var g=games.get(s.getExternalData().getWorld());
      if(g==null||!g.live||g.scouting||d.isCancelled()||!(d.getAmount()>0)||Boolean.TRUE.equals(d.getIfPresentMetaObject(Damage.BLOCKED))||!(d.getSource() instanceof Damage.EntitySource src)||!src.getRef().isValid())return;
      var attacker=s.getComponent(src.getRef(),PlayerRef.getComponentType());
      if(attacker!=null)g.hit(chunk.getComponent(i,PlayerRef.getComponentType()).getUuid(),attacker.getUuid(),java.lang.System.nanoTime());
    }
  }

  final class MatchDamage
      extends com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem {
    public SystemGroup<EntityStore> getGroup() {
      return com.hypixel.hytale.server.core.modules.entity.damage.DamageModule.get()
          .getFilterDamageGroup();
    }

    public Query<EntityStore> getQuery() {
      return Query.or(
          PlayerRef.getComponentType(),
          com.hypixel.hytale.server.npc.components.NPCComponent.getComponentType());
    }

    public void handle(
        int i,
        ArchetypeChunk<EntityStore> chunk,
        Store<EntityStore> s,
        CommandBuffer<EntityStore> cb,
        Damage d) {
      Game g = games.get(s.getExternalData().getWorld());
      var p = chunk.getComponent(i, PlayerRef.getComponentType());
      if (g == null) return;
      if(g.protectedMatch() && d.getSource() instanceof Damage.EntitySource src && src.getRef().isValid()){
        var source=s.getComponent(src.getRef(),PlayerRef.getComponentType());
        UUID attacker=source==null?null:source.getUuid(), victim=p==null?null:p.getUuid();
        if(g.visitorCombat(attacker,victim,
            g.inArena(s.getComponent(src.getRef(),TransformComponent.getComponentType())),
            g.inArena(s.getComponent(chunk.getReferenceTo(i),TransformComponent.getComponentType())))){
          d.setCancelled(true);return;
        }
      }
      if(g.scouting||g.constructing()||g.winDelay>0){
        if(p!=null&&g.team.containsKey(p.getUuid()))d.setCancelled(true);
        else if(d.getSource() instanceof Damage.EntitySource src&&src.getRef().isValid()){
          var attacker=s.getComponent(src.getRef(),PlayerRef.getComponentType());if(attacker!=null&&g.team.containsKey(attacker.getUuid()))d.setCancelled(true);
        }return;
      }
      if (p != null && g.shielded(p.getUuid())) {
        d.setCancelled(true);
        return;
      }
      if (!g.live) return;
      if (p == null) {
        if (!(d.getSource() instanceof Damage.EntitySource attacker)
            || !attacker.getRef().isValid()) return;
        var hitter = s.getComponent(attacker.getRef(), PlayerRef.getComponentType());
        if (hitter != null && g.waiting.containsKey(hitter.getUuid())) {
          d.setCancelled(true);
          return;
        }
        var target = chunk.getReferenceTo(i);
        for (var unit : g.echoes) {
          if (!unit.skeleton() || !unit.ref.equals(target)) continue;
          var player = s.getComponent(attacker.getRef(), PlayerRef.getComponentType());
          if (player != null && g.protectSummon(unit.side, player.getUuid())) d.setCancelled(true);
          for (var other : g.echoes)
            if (other.skeleton() && other.side == unit.side && other.ref.equals(attacker.getRef()))
              d.setCancelled(true);
          return;
        }
        return;
      }
      if (d.getSource() instanceof Damage.EntitySource source)
        for (var summon : g.echoes)
          if (summon.skeleton() && summon.ref.equals(source.getRef())) {
            if (p == null || !g.eligibleTarget(summon.side, p.getUuid(), false))
              d.setCancelled(true);
            return;
          }
      if (p == null || !g.team.containsKey(p.getUuid())) return;
      if (g.waiting.containsKey(p.getUuid())) {
        d.setCancelled(true);
        return;
      }
      if (d.getSource() instanceof Damage.EntitySource src && src.getRef().isValid()) {
        var a = s.getComponent(src.getRef(), PlayerRef.getComponentType());
        if (a == null || !g.team.containsKey(a.getUuid())) return;
        if (g.waiting.containsKey(a.getUuid())
            || g.bans.contains(g.slot(s, src.getRef()))
            || (!g.friendly
                && !a.getUuid().equals(p.getUuid())
                && g.team.get(a.getUuid()).equals(g.team.get(p.getUuid())))) d.setCancelled(true);
      }
    }
  }

  public class PlaceEcho extends SimpleInstantInteraction {
    protected void firstRun(InteractionType type, InteractionContext ctx, CooldownHandler cd) {
      if (type != InteractionType.Secondary) return;
      var cb = ctx.getCommandBuffer();
      if (cb == null) return;
      var r = ctx.getEntity();
      var box = ctx.getHeldItemContainer();
      short slot = ctx.getHeldItemSlot();
      var target = ctx.getTargetBlock();
      if (box == null) return;
      var pos = target == null ? null : new Vector3d(target.x + .5, target.y + 1, target.z + .5);
      cb.run(
          s -> {
            var g = games.get(s.getExternalData().getWorld());
            if (g == null || !g.live || !r.isValid()) return;
            for (var p : s.getExternalData().getWorld().getPlayerRefs())
              if (r.equals(p.getReference()) && g.team.containsKey(p.getUuid())) {
                if(g.scouting)g.plant(s,p,pos,box.getItemStack(slot));else if(!Game.standard(box.getItemStack(slot)))g.place(s, p, pos, box, slot);
                break;
              }
          });
    }
  }

  final class MatchLoss extends DeathSystems.OnDeathSystem {
    public Query<EntityStore> getQuery() {
      return PlayerRef.getComponentType();
    }

    public Set<Dependency<EntityStore>> getDependencies() {
      return Set.of(
          new SystemDependency<>(Order.AFTER, DeathSystems.PlayerDropItemsConfig.class),
          new SystemDependency<>(Order.BEFORE, DeathSystems.DropPlayerDeathItems.class));
    }

    public void onComponentAdded(
        Ref<EntityStore> ref,
        DeathComponent d,
        Store<EntityStore> s,
        CommandBuffer<EntityStore> cb) {
      var g = games.get(s.getExternalData().getWorld());
      var p = s.getComponent(ref, PlayerRef.getComponentType());
      if (g == null || !g.live || p == null || !g.team.containsKey(p.getUuid())) return;
      d.setItemsLossMode(ItemsLossMode.NONE);
      d.setItemsAmountLossPercentage(0);
      d.setItemsDurabilityLossPercentage(0);
      if (g.loss == 0) return;
      var transform = s.getComponent(ref, TransformComponent.getComponentType());
      if (transform == null) return;
      var box = InventoryComponent.getCombined(cb, ref, InventoryComponent.EVERYTHING);
      var lost = new ArrayList<ItemStack>();
      int total = 0;
      var pos = new Vector3d(transform.getPosition()).add(0, 1, 0);
      for (short slot = 0; slot < box.getCapacity(); slot++) {
        var v = box.getItemStack(slot);
        if (ItemStack.isEmpty(v)
            || !v.isValid()
            || g.bans.contains(v.getItemId())
            || v.getItemId().equals("Bobe_BuilderChest")) continue;
        int count = Game.dropCount(v.getQuantity(), g.loss);
        if (count <= 0) continue;
        var part = v.withQuantity(count).withMetadata("BobeRound", Codec.STRING, g.round);
        double angle = slot * 2.39996;
        var entity =
            ItemComponent.generateItemDrop(
                s,
                part,
                new Vector3d(pos),
                transform.getRotation(),
                (float) Math.sin(angle) * 2,
                3.25f,
                (float) Math.cos(angle) * 2);
        if (entity == null) continue;
        entity.getComponent(ItemComponent.getComponentType()).setPickupDelay(1.5f);
        if (!box.removeItemStackFromSlot(slot, count).succeeded()) continue;
        cb.addEntity(entity, AddReason.SPAWN);
        lost.add(part);
        total += count;
      }
      if (!lost.isEmpty()) d.setItemsLostOnDeath(lost);
      g.chat(
          p,
          "Death drops (" + g.loss + "%): " + total + " items from " + lost.size() + " stacks.",
          "#ffc778");
    }
  }

  static final Map<UUID, World> viewers = new java.util.concurrent.ConcurrentHashMap<>();
  PacketFilter clicks, mapFilter;
  static final Map<PlayerRef, Set<String>> masked = new java.util.concurrent.ConcurrentHashMap<>();

  static boolean matchIcon(String id, Set<String> before) {
    return id != null
        && (id.startsWith("BobeEdge")
            || id.startsWith("BobeRing")
            || id.startsWith("BobeFlag")
            || ((id.startsWith("user_personal_") || id.startsWith("user_shared_"))
                && !before.contains(id)));
  }

  static void restoreMap(PlayerRef p) {
    Set<String> prior = masked.remove(p);
    if (prior == null) return;
    var sent = p.getWorldMapTracker().getSentMarkers();
    sent.keySet().removeIf(k -> !matchIcon(k, prior));
  }

  protected void shutdown() {
    if (voicePolicy != null && voicePolicy.isRegistered()) voicePolicy.unregister();
    if (clicks != null) PacketAdapters.deregisterInbound(clicks);
    if (mapFilter != null) PacketAdapters.deregisterOutbound(mapFilter);
    synchronized(games){for(var g:games.values())if(g.scouting)g.unmask();}
    for (var p : List.copyOf(masked.keySet())) restoreMap(p);
    viewers.clear();
  }

  protected void setup() {
    Workshop.init(getDataDirectory());
    VoiceModule voice = VoiceModule.get();
    if (voice != null) {
      voicePolicy = voice.addPlayerVoiceInterceptor(frame -> {
        UUID speaker = frame.speaker().getUuid();
        synchronized (games) {
          for (Game game : games.values()) {
            if (!game.voiceRestricted()) continue;
            Integer side = game.team.get(speaker);
            if (side != null) {
              if ("OFF".equals(game.voiceMode)) {
                frame.drop();
                return;
              }
              Set<UUID> teammates = new HashSet<>();
              game.team.forEach((id, team) -> { if (Objects.equals(team, side)) teammates.add(id); });
              frame.restrictProximityTo(teammates);
              return;
            }
            for (UUID participant : game.team.keySet()) frame.excludeListener(participant);
          }
        }
      });
    }
    getEntityStoreRegistry().registerSystem(new MatchLoss());
    getEntityStoreRegistry().registerSystem(new TeamPlates());
    mapFilter =
        PacketAdapters.registerOutbound(
            (PlayerPacketFilter)
                (p, packet) -> {
                  if (packet instanceof UpdateWorldMap update && update.addedMarkers != null) {
                    var before = masked.get(p);
                    if (before != null) {
                      var keep =
                          Arrays.stream(update.addedMarkers)
                              .filter(m -> m != null && matchIcon(m.id, before))
                              .toArray(MapMarker[]::new);
                      if (keep.length != update.addedMarkers.length)
                        update.addedMarkers = keep.length == 0 ? null : keep;
                    }
                  }
                  return false;
                });
    clicks =
        PacketAdapters.registerInbound(
            (PlayerPacketFilter)
                (p, packet) -> {
                  if (!(packet
                      instanceof
                      com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains batch))
                    return false;
                  var id = p.getUuid();
                  World w = viewers.get(id);
                  if (w == null) return false;
                  for (var c : batch.updates)
                    if (c != null
                        && c.initial
                        && (c.interactionType == InteractionType.Primary
                            || c.interactionType == InteractionType.Secondary)) {
                      int delta = c.interactionType == InteractionType.Primary ? 1 : -1;
                      w.execute(
                          () -> {
                            var g = games.get(w);
                            var ref = p.getReference();
                            if (g != null
                                && g.live
                                && g.watching.contains(id)
                                && ref != null
                                && ref.isValid()
                                && ref.getStore().getExternalData().getWorld() == w) {
                              g.camera.merge(id, delta, Integer::sum);
                              g.watch(ref.getStore(), p);
                            }
                          });
                      return true;
                    }
                  return false;
                });
    getCodecRegistry(Interaction.CODEC)
        .register(
            "BobeEcho",
            PlaceEcho.class,
            BuilderCodec.builder(PlaceEcho.class, PlaceEcho::new, SimpleInstantInteraction.CODEC)
                .build());
    getEntityStoreRegistry().registerSystem(new MarkDrops());
    getEntityStoreRegistry().registerSystem(new Sweep());
    getEntityStoreRegistry().registerSystem(new FlagSweep());
    getEntityStoreRegistry().registerSystem(new MatchDamage());
    getEntityStoreRegistry().registerSystem(new AssistHits());
    getEntityStoreRegistry().registerSystem(new Guard<>(PlaceBlockEvent.class) {});
    getEntityStoreRegistry().registerSystem(new Guard<>(BreakBlockEvent.class) {});
    getEntityStoreRegistry().registerSystem(new Guard<>(DamageBlockEvent.class) {});
    ((com.hypixel.hytale.event.EventRegistry) getEventRegistry()).registerAsync((Class)PlayerChatEvent.class, rawFuture -> ((java.util.concurrent.CompletableFuture)rawFuture).thenApply(raw -> {
      var event = (PlayerChatEvent)(Object)raw;
      if (event.isCancelled()) return raw;
      var sender = event.getSender();
      var senderRef=sender.getReference();
      var world=senderRef!=null&&senderRef.isValid()?senderRef.getStore().getExternalData().getWorld():null;
      var game=world==null?null:games.get(world);
      if(game!=null&&game.live&&game.team.containsKey(sender.getUuid())){
        event.setCancelled(true);
        Integer side=game.team.get(sender.getUuid());
        if(side!=null){
          boolean teamOnly=game.teamChat.contains(sender.getUuid());
          Message msg=teamOnly
            ? Message.raw("[TEAM] ").color(side==0?"#ff7777":"#7fbaff").insert(Message.raw(sender.getUsername()).color("#ff4040")).insert(Message.raw(": "+event.getContent()).color(side==0?"#ffaaaa":"#aad4ff"))
            : Message.raw("[CTF] ").color("#f6c765").insert(Message.raw(sender.getUsername()).color("#ff4040")).insert(Message.raw(": "+event.getContent()));
          for(var recipient:world.getPlayerRefs())if(!teamOnly||java.util.Objects.equals(game.team.get(recipient.getUuid()),side))recipient.sendMessage(msg);
          String preview=(teamOnly?"[TEAM] ":"[CTF] ")+sender.getUsername()+": "+event.getContent();
          if(preview.length()>180)preview=preview.substring(0,179)+"…";
          for(var recipient:world.getPlayerRefs()){
            var rr=recipient.getReference();if(rr==null||!rr.isValid())continue;
            var rp=rr.getStore().getComponent(rr,Player.getComponentType());
            if(rp!=null&&rp.getPageManager().getCustomPage() instanceof Menu menu&&( !teamOnly||java.util.Objects.equals(game.team.get(recipient.getUuid()),side)))menu.showIncomingChat(preview);
          }
        }
        return raw;
      }
      String line = sender.getUsername() + ": " + event.getContent();
      if (line.length() > 180) line = line.substring(0, 179) + "…";
      for (var target : event.getTargets()) {
        var ref = target.getReference();
        if (ref == null || !ref.isValid()) continue;
        var player = ref.getStore().getComponent(ref, Player.getComponentType());
        if (player == null || !(player.getPageManager().getCustomPage() instanceof Menu)) continue;
        var page = player.getPageManager().getCustomPage();
        if (page instanceof Menu menu) menu.showIncomingChat(line);
      }
      return raw;
    }));
    java.lang.System.out.println("[BobeCTF 0.2.3] Starting setup");
    getCommandRegistry()
        .registerCommand(
            new AbstractPlayerCommand("ctf", "Open capture the flag") {
              {
                requireNoPermission();
                addSubCommand(new Grant());
                addSubCommand(new DropFlag());

              }

              protected void execute(
                  CommandContext c,
                  Store<EntityStore> s,
                  Ref<EntityStore> r,
                  PlayerRef p,
                  World w) {
                try {
                  var owner = s.getComponent(r, Player.getComponentType());
                  owner.getPageManager().openCustomPage(r, s, new Menu(p, games.computeIfAbsent(w, Game::open)));
                } catch (RuntimeException ex) {
                  p.sendMessage(
                      Message.raw("[BobeCTF] Lobby failed: " + ex.getClass().getSimpleName()));
                  ex.printStackTrace();
                }
              }
            });
    java.lang.System.out.println("[BobeCTF 0.2.3] Registered /ctf");
    getEntityStoreRegistry()
        .registerSystem(
            new TickingSystem<EntityStore>() {
              public void tick(float dt, int i, Store<EntityStore> s) {
                Game g = games.computeIfAbsent(s.getExternalData().getWorld(), Game::open);
                if (g != null) {
                  try{g.shop.tick(g,s,dt);}catch(RuntimeException err){g.shop.pulse=5;err.printStackTrace();}
                  g.upkeep(s, dt);
                  g.advanceRandomPlacement(s,dt);
                  g.check(s.getExternalData().getWorld(), dt);
                  g.victory(s, dt);
                  if(g.live)g.cleanDeaths(s);
                  if((g.menuClock-=dt)<=0){
                    g.menuClock=.25f;
                    for(var player:s.getExternalData().getWorld().getPlayerRefs()){
                      var ref=player.getReference();if(ref==null||!ref.isValid())continue;
                      var pl=s.getComponent(ref,Player.getComponentType());
                      if(pl!=null&&pl.getPageManager().getCustomPage() instanceof Menu m&&m.g==g)m.syncMenu(s);
                    }
                  }
                  if (g.live
                      && (g.winDelay>0||g.scouting||s.getExternalData().getWorld().getPlayerRefs().stream()
                          .anyMatch(
                              p ->
                                  g.team.containsKey(p.getUuid())
                                      && p.getReference() != null
                                      && p.getReference().isValid()))) {
                    g.tick(dt, s);
                    g.checkpoint(s.getExternalData().getWorld(), dt);
                  }
                  g.markers(s, dt);
                }
              }
            });
  }

  static String[] names = {"Red", "Blue"};

  static class Board extends CustomUIHud {
    Board(PlayerRef p) {
      super(p, "BobeCTF");
    }

    protected void build(UICommandBuilder b) {
      b.append("BobeHud.ui");
    }
  }


  static class Flag {
    Vector3d home, drop;
    UUID carrier;
    float age, cool, ground;

    long revision;

    void reset() {
      revision++;
      carrier = null;
      drop = null;
      cool = age = 0;
    }
  }

  static int points(int[] t){return 10*t[0]+2*t[2]+t[1];}

  static List<UUID> ranked(Game g) {
    var order = new ArrayList<>(g.stats.keySet());
    order.sort(
        Comparator.<UUID>comparingInt(x -> points(g.stats.get(x)))
            .reversed()
            .thenComparingInt(x -> -g.stats.get(x)[0])
            .thenComparingInt(x -> -g.stats.get(x)[2])
            .thenComparing(x -> g.roster.getOrDefault(x, "Offline"), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Comparator.naturalOrder()));
    return order;
  }

  static List<String[]> standings(Game g) {
    List<String[]> rows = new ArrayList<>();
    for (var id : ranked(g)) {
      var t = g.stats.get(id);
      String name = g.roster.getOrDefault(id, "Offline");
      rows.add(
          new String[] {
            "" + (rows.size() + 1),
            name.length() > 18 ? name.substring(0, 17) + "…" : name,
            "" + t[2],
            "" + t[1],
            "" + t[3],
            "" + t[0],
            "" + points(t)
          });
    }
    return rows;
  }

  record RoundView(List<String[]> rows, List<Integer> sides, int red, int blue, String[] details) {}

  static RoundView roundView(Game g) {
    var rows = standings(g);
    var sides = new ArrayList<Integer>();
    for (var id : ranked(g)) sides.add(g.team.getOrDefault(id, 0));
    int sec = Math.round(g.elapsed + (g.grace == 0 ? 0 : g.grace - Math.max(0, g.delay)));
    String length = String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
    return new RoundView(
        rows,
        sides,
        g.score[0],
        g.score[1],
        new String[] {
          "Duration  "
              + length
              + "    •    "
              + (g.adventure ? "Locked Terrain" : "Editable Terrain")
              + "    •    First to "
              + g.target
              + "    •    "
              + (g.width == 6000000 ? "No Boundary" : g.width + " m arena"),
          "Grace: "
              + (g.grace == 0 ? "Off" : g.grace / 60 + " min / " + (g.explore ? "Explore" : "Stay"))
              + "    •    Flag reset: "
              + g.resetTime[g.speed]
              + " s    •    Death drops: "
              + g.loss
              + "%",
          (g.choice ? "Choose sides" : "Balanced joins")
              + "    •    Friendly fire: "
              + (g.friendly ? "On" : "Off")
              + "    •    Compass: "
              + (g.tracking ? "Both flags" : "Own flag")
              + "    •    Team colours: "
              + (g.bands ? "On" : "Off"),
          "Starting item types: "
              + g.startingItems().size()
              + "    •    Banned: "
              + g.bans.size()
              + "    •    Forts: "
              + (g.bare() ? "Off" : "On")
              + "    •    Return after match: "
              + (g.autoReturn ? "On" : "Off")
        });
  }

  static void table(UICommandBuilder b, List<String[]> rows, int start, int count, int slots) {
    for (int i = 0; i < slots; i++) {
      boolean show = i < count && start + i < rows.size();
      b.set("#Row" + i + ".Visible", show);
      if (show)
        for (int j = 0; j < 7; j++) b.set("#Cell" + i + "x" + j + ".Text", rows.get(start + i)[j]);
    }
  }

  static void scores(UICommandBuilder b, String heading, int red, int blue) {
    b.set("#Won.Text", heading);
    b.set("#RedScore.Text", "RED    " + red);
    b.set("#BlueScore.Text", blue + "    BLUE");
  }

  static class Podium
      extends com.hypixel.hytale.server.core.entity.entities.player.pages.BasicCustomUIPage {
    final int red, blue;
    final List<Integer> sides;
    final List<String[]> rows;
    int visible = 1;

    // Ignore late hover events from the menu replaced by this read-only page.
    @Override
    public void handleDataEvent(Ref<EntityStore> r, Store<EntityStore> s, String data) {}

    Podium(PlayerRef p, Game g) {
      super(p, CustomPageLifetime.CanDismiss);
      var view = g.lastRound != null ? g.lastRound : roundView(g);
      red = view.red();
      blue = view.blue();
      rows = view.rows();
      sides = view.sides();
    }

    public void build(UICommandBuilder u) {
      u.append("Podium.ui");
      scores(
          u, red == blue ? "ROUND ENDED" : red > blue ? "RED VICTORY" : "BLUE VICTORY", red, blue);
      for (int i = 0; i < Math.min(3, rows.size()); i++) {
        String name = "#Cell" + i + "x1";
        boolean blueSide = sides.get(i) == 1;
        u.set(name + ".Visible", !blueSide);
        u.set(name + "Blue.Visible", blueSide);
        u.set(name + "Blue.Text", rows.get(i)[1]);
      }
      table(u, rows, 0, visible, 3);
    }

    void reveal(int n) {
      if (n <= visible) return;
      visible = n;
      var u = new UICommandBuilder();
      table(u, rows, 0, n, 3);
      sendUpdate(u);
    }
  }

  // Queue per-viewer labels after the native label system. Never alter the saved nameplate.
  final class TeamPlates extends com.hypixel.hytale.component.system.tick.EntityTickingSystem<EntityStore> {
    public Query<EntityStore> getQuery(){return Query.and(PlayerRef.getComponentType(),Visible.getComponentType(),com.hypixel.hytale.server.core.entity.nameplate.Nameplate.getComponentType());}
    public SystemGroup<EntityStore> getGroup(){return com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.QUEUE_UPDATE_GROUP;}
    public Set<Dependency<EntityStore>> getDependencies(){return Set.of(new SystemDependency<>(Order.AFTER,com.hypixel.hytale.server.core.entity.nameplate.NameplateSystems.EntityTrackerUpdate.class));}
    public boolean isParallel(int count,int tasks){return false;}
    public void tick(float dt,int index,ArchetypeChunk<EntityStore> chunk,Store<EntityStore> s,CommandBuffer<EntityStore> cb){
      var g=games.get(s.getExternalData().getWorld());if(g==null)return;
      var player=chunk.getComponent(index,PlayerRef.getComponentType());var id=player.getUuid();
      Integer side=g.live?g.team.get(id):null;
      boolean restore=side==null;
      if(restore&&!g.plateTimers.containsKey(id))return;
      var vis=chunk.getComponent(index,Visible.getComponentType());
      float remaining=g.plateTimers.getOrDefault(id,0f)-dt;
      boolean all=restore||remaining<=0;
      if(restore)g.plateTimers.remove(id);else g.plateTimers.put(id,all?.75f:remaining);
      var recipients=all?vis.visibleTo:vis.newlyVisibleTo;
      if(recipients.isEmpty())return;
      var ref=chunk.getReferenceTo(index);
      var nativePlate=chunk.getComponent(index,com.hypixel.hytale.server.core.entity.nameplate.Nameplate.getComponentType());
      for(var entry:recipients.entrySet()){
        var viewer=entry.getKey();if(!viewer.isValid()||viewer.equals(ref)||!entry.getValue().visible.contains(ref))continue;
        var q=s.getComponent(viewer,PlayerRef.getComponentType());if(q==null)continue;
        var label=restore?new com.hypixel.hytale.protocol.NameplateUpdate(nativePlate.getText(),nativePlate.getColor()):g.teamPlate(q.getUuid(),side,player.getUsername());
        entry.getValue().queueUpdate(ref,label);
      }
    }
  }

  final class DropFlag extends AbstractPlayerCommand {
    DropFlag() {
      super("drop", "Drop the enemy flag at your feet");
      requireNoPermission();
    }

    protected void execute(
        CommandContext c, Store<EntityStore> s, Ref<EntityStore> r, PlayerRef p, World w) {
      var g = games.get(w);
      if (g != null && g.live)
        for (int i = 0; i < 2; i++)
          if (p.getUuid().equals(g.f[i].carrier)) {
            var t = s.getComponent(r, TransformComponent.getComponentType());
            if (t != null) {
              g.drop(s, i, new Vector3d(t.getPosition()));
              return;
            }
          }
      p.sendMessage(Message.raw("You aren't carrying a flag."));
    }
  }

  final class MarkDrops extends EntityEventSystem<EntityStore, DropItemEvent.Drop> {
    MarkDrops() {
      super(DropItemEvent.Drop.class);
    }

    public Query<EntityStore> getQuery() {
      return PlayerRef.getComponentType();
    }

    public void handle(
        int i,
        ArchetypeChunk<EntityStore> chunk,
        Store<EntityStore> s,
        CommandBuffer<EntityStore> cb,
        DropItemEvent.Drop e) {
      var g = games.get(s.getExternalData().getWorld());
      if (g != null
          && g.live
          && g.team.containsKey(chunk.getComponent(i, PlayerRef.getComponentType()).getUuid())
          && !ItemStack.isEmpty(e.getItemStack()))
        e.setItemStack(e.getItemStack().withMetadata("BobeRound", Codec.STRING, g.round));
    }
  }

  static boolean flagProp(String asset) {
    return asset != null
        && switch (asset) {
          case "Bobe_Red",
              "Bobe_Blue",
              "Bobe_FallenRed",
              "Bobe_FallenBlue",
              "Bobe_FootRed",
              "Bobe_FootBlue" ->
              true;
          default -> false;
        };
  }

  final class FlagSweep extends com.hypixel.hytale.component.system.tick.EntityTickingSystem<EntityStore> {
    public Query<EntityStore> getQuery() {
      return Query.and(PropComponent.getComponentType(), ModelComponent.getComponentType());
    }
    public void tick(float dt, int i, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> s, CommandBuffer<EntityStore> cb) {
      var model = chunk.getComponent(i, ModelComponent.getComponentType()).getModel();
      if(model==null)return;
      if(Workshop.visualAsset(model.getModelAssetId())){
        var room=games.get(s.getExternalData().getWorld());var entity=chunk.getReferenceTo(i);
        if(room!=null&&!room.shop.owns(entity))cb.removeEntity(entity,RemoveReason.REMOVE);
        return;
      }
      if(!flagProp(model.getModelAssetId()))return;
      var g = games.get(s.getExternalData().getWorld());
      if (g == null) return;
      var ref = chunk.getReferenceTo(i);
      if (!g.standards.contains(ref) && !g.feet.contains(ref)) cb.removeEntity(ref, RemoveReason.REMOVE);
    }
  }

  final class Sweep
      extends com.hypixel.hytale.component.system.tick.EntityTickingSystem<EntityStore> {
    public Query<EntityStore> getQuery() {
      return ItemComponent.getComponentType();
    }

    public void tick(
        float dt,
        int i,
        ArchetypeChunk<EntityStore> chunk,
        Store<EntityStore> s,
        CommandBuffer<EntityStore> cb) {
      var v = chunk.getComponent(i, ItemComponent.getComponentType()).getItemStack();
      if (ItemStack.isEmpty(v) || v.getMetadata() == null) return;
      String tag = v.getFromMetadataOrNull("BobeRound", Codec.STRING);
      if (tag == null) return;
      var g = games.get(s.getExternalData().getWorld());
      if (g == null) return;
      if (Game.standard(v)||!g.live || !tag.equals(g.round))
        cb.removeEntity(chunk.getReferenceTo(i), RemoveReason.REMOVE);
    }
  }

  static void splash(PlayerRef p, String headline, String sub, String color, float seconds) {
    EventTitleUtil.showEventTitleToPlayer(
        p, Message.raw(headline).color(color), Message.raw(sub), true, null, seconds, .12f, .3f);
  }

  static boolean op(PlayerRef p) {
    return PermissionsModule.get().getGroupsForUser(p.getUuid()).contains("hytale:Admin");
  }

  final class Grant extends AbstractPlayerCommand {
    final com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg<String> user =
        withRequiredArg(
            "username",
            "Online player",
            com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes.STRING);

    Grant() {
      super("can_host", "Toggle CTF hosting for an online player");
      requirePermission("bobe.delegate");
    }

    protected void execute(
        CommandContext c, Store<EntityStore> s, Ref<EntityStore> r, PlayerRef p, World w) {
      if (!op(p)) {
        p.sendMessage(Message.raw("Only OPs can delegate hosting."));
        return;
      }
      String target = c.get(user);
      for (var q : w.getPlayerRefs())
        if (q.getUsername().equalsIgnoreCase(target)) {
          if (op(q)) {
            p.sendMessage(Message.raw("OPs already have hosting access."));
            return;
          }
          boolean revoke = q.hasPermission("bobe.host");
          var perms = PermissionsModule.get();
          if (revoke) perms.removeUserPermission(q.getUuid(), Set.of("bobe.host"));
          else perms.addUserPermission(q.getUuid(), Set.of("bobe.host"));
          boolean now = q.hasPermission("bobe.host");
          var g = games.get(w);
          if (!now && g != null && q.getUuid().equals(g.host)) g.release();
          String text = q.getUsername() + " • CTF hosting: " + (now ? "enabled" : "disabled");
          q.sendMessage(Message.raw(text));
          p.sendMessage(Message.raw(text));
          return;
        }
      p.sendMessage(Message.raw("No player with that username in this world."));
    }
  }

  static class Game {
    Set<UUID> ready = new HashSet<>();
    String presetName = "";
    float lobbyCheck;
    float markerPulse, barrierPulse, celebration;
    int reveal;
    boolean modelFailed;
    List<Ref<EntityStore>> standards = new ArrayList<>(Arrays.asList(null, null));

    boolean bands = true;

    String presetLabel(World w, int index) {
      var path = w.getSavePath().resolve("BobeCTF-" + index + ".properties");
      if (!Files.exists(path)) return "";
      var props = new Properties();
      try (var in = Files.newInputStream(path)) {
        props.load(in);
        String label = props.getProperty("label", "").strip();
        return label.isEmpty() ? "Arena " + (index + 1) : label;
      } catch (Exception ex) {
        return "Unreadable setup";
      }
    }

    String rosterLine(Store<EntityStore> s) {
      var list = new ArrayList<String>();
      for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
        var id = p.getUuid();
        if (team.containsKey(id))
          list.add((ready.contains(id) ? "Ready: " : "Waiting: ") + p.getUsername());
      }
      return list.isEmpty()
          ? "Waiting for players"
          : String.join("    /    ", list.subList(0, Math.min(3, list.size())))
              + (list.size() > 3 ? "   +" + (list.size() - 3) : "");
    }

    boolean snapshot(Store<EntityStore> s, Ref<EntityStore> r) {
      Map<String, Integer> copy = new LinkedHashMap<>();
      for (var type :
          List.of(
              InventoryComponent.Hotbar.getComponentType(),
              InventoryComponent.Storage.getComponentType(),
              InventoryComponent.Armor.getComponentType(),
              InventoryComponent.Utility.getComponentType(),
              InventoryComponent.Backpack.getComponentType())) {
        InventoryComponent part = s.getComponent(r, type);
        if (part == null || part.getInventory() == null) continue;
        var box = part.getInventory();
        for (short j = 0; j < box.getCapacity(); j++) {
          var stack = box.getItemStack(j);
          if (!ItemStack.isEmpty(stack))
            copy.merge(stack.getItemId(), stack.getQuantity(), (a, b) -> Math.min(4096, a + b));
        }
      }
      if (copy.isEmpty()) return false;
      template = null;
      kitName = "";
      kit = copy;
      return true;
    }

    static boolean bow(String id){return id.toLowerCase(Locale.ROOT).matches("weapon_.*bow(_.*)?");}
    static String setName(String id){return id.toLowerCase(Locale.ROOT).replaceAll("_(head|chest|hands|legs|helmet|chestplate|gauntlets|gloves|leggings|greaves|boots)(?=_|$)","");}
    static short armourSlot(String id){var a=Item.getAssetMap().getAsset(id);return a==null||a.getArmor()==null||a.getArmor().getArmorSlot()==null?-1:(short)a.getArmor().getArmorSlot().getValue();}
    boolean canBundle(String id){return !bans.contains(id)&&!bans.contains("Weapon_Arrow_Crude")&&Item.getAssetMap().getAsset("Weapon_Arrow_Crude")!=null&&kit.getOrDefault(id,0)<4096&&kit.getOrDefault("Weapon_Arrow_Crude",0)<=4072;}
    void adjust(String id,int delta){
      if(delta>0&&bans.contains(id))return;
      int old=kit.getOrDefault(id,0),floor=old-extras().getOrDefault(id,0);
      int amount=Math.max(floor,Math.min(4096,old+delta));
      if(amount<=0)kit.remove(id);else kit.put(id,amount);
    }
    static List<String> grantOrder(String key){
      return key.equals("Weapon_Arrow_Crude")?List.of("storage","hotbar","backpack"):List.of("hotbar","storage","backpack");
    }
    ItemStack kitStack(ItemStack v){
      if(bow(v.getItemId())||v.getItemId().equals("Weapon_Arrow_Crude"))return v.withMetadata("BobeRound",Codec.STRING,null).withMetadata("BobeCTF",Codec.STRING,null);
      return v.withMetadata("BobeCTF",Codec.STRING,"loan").withMetadata("BobeRound",Codec.STRING,round);
    }
    static boolean equip(com.hypixel.hytale.server.core.inventory.container.ItemContainer armour,short slot,ItemStack v){
      if(armour==null||slot<0||slot>=armour.getCapacity()||!ItemStack.isEmpty(armour.getItemStack(slot)))return false;
      armour.setItemStackForSlot(slot,v,false);return v.equals(armour.getItemStack(slot));
    }

    String quick(String id) {
      String[] variants =
          switch (id) {
            case "Blade" ->
                new String[] {"Weapon_Sword_Iron", "Weapon_Sword_Copper", "Weapon_Sword_Crude"};
            case "Shield" ->
                new String[] {"Weapon_Shield_Iron", "Weapon_Shield_Wood", "Weapon_Shield_Wooden"};
            case "Bow" ->
                new String[] {"Weapon_Shortbow_Iron", "Weapon_Shortbow_Crude", "Weapon_Bow_Iron"};
            case "Arrows" ->
                new String[] {"Weapon_Arrow_Crude"};
            case "Meal" ->
                new String[] {"Food_Bread", "Food_Fish_Grilled", "Food_Apple", "Food_Meat_Cooked"};
            case "Pick" -> new String[] {"Tool_Pickaxe_Iron", "Tool_Pickaxe_Crude"};
            default -> new String[] {"Tool_Hatchet_Iron", "Tool_Hatchet_Crude", "Tool_Axe_Iron"};
          };
      for (String name : variants) if (Item.getAssetMap().getAsset(name) != null) return name;
      return null;
    }

    String addPack(String key) {
      String[] items =
          switch (key) {
            case "GuardKit" -> new String[] {"Blade", "Shield", "Meal"};
            case "ScoutKit" -> new String[] {"Bow", "Arrows", "Meal"};
            case "BuilderKit" -> new String[] {"Pick", "Axe", "Meal"};
            default -> new String[] {key};
          };
      List<String> skipped = new ArrayList<>();
      for (var k : items) {
        String name = quick(k);
        if (name == null || bans.contains(name)) {
          skipped.add(k);
          continue;
        }
        kit.merge(
            name,
            k.equals("Meal") ? 4 : k.equals("Arrows") ? 24 : 1,
            (a, b) -> Math.min(4096, a + b));
      }
      return skipped.isEmpty()
          ? key.equals("Arrows") ? "Added 24 arrows per player." : "Added to the shared kit."
          : "Unavailable or banned: " + String.join(", ", skipped);
    }

    static boolean deployable(boolean skeleton, int grace, float delay) {
      return delay <= 0 || skeleton && grace > 0;
    }

    boolean centreMarked;

    boolean protectedArena=true;
    boolean protectedMatch(){return live&&protectedArena&&bounded();}
    boolean inArena(TransformComponent t){
      return t!=null&&inside(t.getPosition().x,t.getPosition().z,0);
    }
    boolean visitorBlock(UUID id,double x,double z){
      return protectedMatch()&&!team.containsKey(id)&&inside(x,z,0);
    }
    boolean visitorCombat(UUID attacker,UUID victim,boolean sourceInside,boolean targetInside){
      if(!protectedMatch()||(!sourceInside&&!targetInside))return false;
      return (attacker!=null&&!team.containsKey(attacker))||(victim!=null&&!team.containsKey(victim));
    }
    boolean bounded() {
      return center != null && width > 0 && width != 6000000;
    }

    Vector3d constrain(Vector3d p) {
      if (!bounded()) return new Vector3d(p);
      double limit = width * .5 - 1.6;
      return new Vector3d(
          Math.clamp(p.x, center.x - limit, center.x + limit),
          p.y,
          Math.clamp(p.z, center.z - limit, center.z + limit));
    }

    Vector3d push(Vector3d pos) {
      if (!bounded()) return new Vector3d();
      double dx = pos.x - center.x, dz = pos.z - center.z, edge = width * .5 - 1.25;
      return new Vector3d(
          Math.abs(dx) > edge ? -Math.copySign(17, dx) : 0,
          0,
          Math.abs(dz) > edge ? -Math.copySign(17, dz) : 0);
    }

    Map<UUID, Float> bump = new HashMap<>();

    double surface(World w, double x, double z, double near) {
      int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
      var grid = w.getChunkStore();
      var column = grid.getChunkReference(ChunkUtil.indexChunk(bx >> 5, bz >> 5));
      if (column == null || !column.isValid()) return Double.NaN;
      var height = grid.getStore().getComponent(column, HeightmapColumn.getComponentType());
      int top = height == null ? Integer.MIN_VALUE : height.getCollisionHeight(bx & 31, bz & 31);
      if (top >= 0 && top < 320) {
        for (int y = Math.min(319, top + 1); y >= Math.max(0, top - 16); y--)
          if (floor(w, x, y, z) && pass(w, x, y + 1, z)) return y + 1;
      }
      int mid = (int) Math.floor(near);
      for (int d = 0; d <= 96; d++) {
        int y = mid - d;
        if (floor(w, x, y, z) && pass(w, x, y + 1, z)) return y + 1;
        y = mid + d;
        if (d > 0 && floor(w, x, y, z) && pass(w, x, y + 1, z)) return y + 1;
      }
      return Double.NaN;
    }

final List<Ref<EntityStore>> feet=new ArrayList<>(Arrays.asList(null,null));
    final boolean[] tilted=new boolean[2];
    boolean canDrop(UUID id){Integer side=team.get(id);return live&&side!=null&&!waiting.containsKey(id)&&id.equals(f[1-side].carrier);}
    boolean canRecall(UUID id){return live&&team.containsKey(id)&&!waiting.containsKey(id)&&!adventure&&grace>0&&delay<=0&&elapsed>=0&&elapsed<60&&!recalled.contains(id);}
    boolean away(int side){return f[side].drop!=null||f[side].carrier!=null;}
    boolean captureAt(int side,Map<UUID,Vector3d> now){var carrier=f[1-side].carrier;return carrier!=null&&Objects.equals(team.get(carrier),side)&&!away(side)&&now.get(carrier)!=null&&f[side].home!=null&&now.get(carrier).distance(f[side].home)<=1;}
    Ref<EntityStore> visual(Store<EntityStore>s,String key,Vector3d point,float scale){var asset=ModelAsset.getAssetMap().getAsset(key);if(asset==null)return null;return prop(s,new TransformComponent(new Vector3d(point),new Rotation3f()),Model.createScaledModel(asset,scale));}
    record Flash(DynamicLight light,com.hypixel.hytale.protocol.ColorLight previous,
        com.hypixel.hytale.protocol.ColorLight applied,int side,boolean added){}
    final Map<Ref<EntityStore>,Flash> flashes=new HashMap<>();

    static com.hypixel.hytale.protocol.ColorLight teamLight(int side){
      return new com.hypixel.hytale.protocol.ColorLight((byte)9,(byte)(side==0?15:2),(byte)(side==0?2:6),(byte)(side==0?2:15));
    }
    void restoreFlash(Store<EntityStore> s,Ref<EntityStore> r,Flash flash){
      if(flash==null||!r.isValid())return;
      var type=DynamicLight.getComponentType();var light=s.getComponent(r,type);
      if(light!=flash.light()||light.getColorLight()!=flash.applied())return;
      if(flash.added())s.tryRemoveComponent(r,type);else light.setColorLight(flash.previous());
    }
    void flash(Store<EntityStore> s,Ref<EntityStore> r,int side){
      restoreFlash(s,r,flashes.remove(r));
      var type=DynamicLight.getComponentType();var light=s.getComponent(r,type);boolean added=light==null;
      var previous=added?null:light.getColorLight();var color=teamLight(side);
      if(added){light=new DynamicLight(color);s.putComponent(r,type,light);}else light.setColorLight(color);
      flashes.put(r,new Flash(light,previous,color,side,added));
    }
    int glowSide(UUID id){
      if(live&&!scouting&&team.containsKey(id))for(int side=0;side<2;side++)if(id.equals(f[side].carrier))return side;
      return -1;
    }
    void lightTick(Store<EntityStore> s){
      if(flashes.isEmpty()&&f[0].carrier==null&&f[1].carrier==null)return;
      var active=new HashSet<Ref<EntityStore>>();
      for(var p:s.getExternalData().getWorld().getPlayerRefs()){
        int side=glowSide(p.getUuid());if(side<0)continue;
        var r=p.getReference();if(r==null||!r.isValid())continue;
        active.add(r);var old=flashes.get(r);
        if(old!=null&&old.side()==side&&s.getComponent(r,DynamicLight.getComponentType())==old.light()&&old.light().getColorLight()==old.applied())continue;
        flash(s,r,side);
      }
      flashes.entrySet().removeIf(e->{
        if(active.contains(e.getKey()))return false;
        restoreFlash(s,e.getKey(),e.getValue());return true;
      });
    }
    boolean flagBeams=true, enemyNames=false;
    final Map<UUID,Float> plateTimers=new HashMap<>();
    com.hypixel.hytale.protocol.NameplateUpdate teamPlate(UUID viewer,int side,String username){
      Integer other=team.get(viewer);
      if(other!=null&&other!=side&&(!enemyNames||scouting))return new com.hypixel.hytale.protocol.NameplateUpdate("",null);
      var color=side==0?new com.hypixel.hytale.protocol.Color((byte)255,(byte)110,(byte)110):new com.hypixel.hytale.protocol.Color((byte)103,(byte)187,(byte)255);
      return new com.hypixel.hytale.protocol.NameplateUpdate(username,color);
    }

    final float[] beamPulse=new float[2];
    static final int SIGNAL_RANGE=320;
    static double beaconHeight(boolean carried){return carried?3.5:.5;}
    boolean beaconActive(int flag){return live&&!scouting&&flagBeams&&away(flag);}
    boolean pulseDue(int flag,float dt){
      if(!beaconActive(flag)){beamPulse[flag]=0;return false;}
      if((beamPulse[flag]-=dt)>0)return false;
      beamPulse[flag]=5;return true;
    }
    void flagLights(Store<EntityStore> s,float dt){
      for(int i=0;i<2;i++){
        if(!pulseDue(i,dt))continue;
        var at=location(f[i]);if(at==null)continue;
        var viewers=new ArrayList<Ref<EntityStore>>();
        for(var p:s.getExternalData().getWorld().getPlayerRefs()){
          var r=p.getReference();if(r==null||!r.isValid())continue;

          var t=s.getComponent(r,TransformComponent.getComponentType());
          if(t!=null&&t.getPosition().distanceSquared(at)<=SIGNAL_RANGE*SIGNAL_RANGE)viewers.add(r);
        }
        if(!viewers.isEmpty())for(String effect:List.of("Bobe_FlagBeam_","Bobe_flare_"))
          com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(effect+names[i],new Vector3d(at).add(0,beaconHeight(f[i].carrier!=null),0),viewers,s);
      }
    }
    void markers(Store<EntityStore> s, float dt) {
      if(constructing())return;
      lightTick(s);
      flagLights(s,dt);
      markerPulse -= dt;
      barrierPulse -= dt;
      World w = s.getExternalData().getWorld();
      boolean setupWall=!live&&host!=null&&step==10&&terrainStep;
      boolean placing=setupWall||scouting;
      if ((live||setupWall) && bounded() && (wallPulse -= dt) <= 0) {
        wallPulse = .55f;
        for (var p : w.getPlayerRefs()) {
          var ref = p.getReference();
          if (ref == null || !ref.isValid() || !(team.containsKey(p.getUuid())||setupWall&&p.getUuid().equals(host))) continue;
          var t = s.getComponent(ref, TransformComponent.getComponentType());
          if (t == null) continue;
          var pos = t.getPosition();
          for (int sign : new int[] {-1, 1})
            for (int axis = 0; axis < 2; axis++) {
              double edge = (axis == 0 ? center.x : center.z) + sign * width * .5;
              if (Math.abs((axis == 0 ? pos.x : pos.z) - edge) > (placing?96:12)) continue;
              var angle = new Rotation3f();

              int span=placing?36:12;
              for (int j = -span; j <= span; j++) {
                double along = Math.floor(axis == 0 ? pos.z : pos.x) + j + .5;
                if (Math.abs(along - (axis == 0 ? center.z : center.x)) > width * .5) continue;
                com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                    axis == 0 ? "Bobe_PerimeterX" : "Bobe_Perimeter",
                    new Vector3d(
                        axis == 0 ? edge : along,
                        Math.floor(pos.y) + 2.1,
                        axis == 0 ? along : edge),
                    angle,
                    List.of(ref),
                    s);
              }
            }
        }
      }
      if (!scouting && live && grace > 0 && delay > 0 && barrierPulse <= 0) {
        barrierPulse = .52f;
        double dist = flat(f[0].home, f[1].home);
        double rad = radius(dist);
        for (int i = 0; i < 2; i++) {

          int count = (int) Math.max(64, Math.min(256, rad * 3));
          for (int j = 0; j < count; j++) {
            double theta = j * 2 * Math.PI / count;
            var pos = new Vector3d(f[i].home).add(Math.cos(theta) * rad, 0, Math.sin(theta) * rad);
            double y = surface(w, pos.x, pos.z, pos.y);
            if (!Double.isFinite(y)) continue;
            pos.y = y + .75 + .15 * Math.sin(5 * theta + delay * 3);
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                "Bobe_Ward_" + names[i], pos, s);
          }
        }
      }

      if (live&&!scouting) syncBack(s, true);
      if (markerPulse > 0) return;
      markerPulse = .12f;
      for (int i = 0; i < 2; i++) {
        Flag a = f[i];
var foot=feet.get(i);
        if(live&&away(i)&&a.home!=null){
          if (foot == null || !foot.isValid())
            feet.set(i, visual(s, "Bobe_Foot" + names[i], a.home, 1.75f));
        }else if(foot!=null){remove(s,foot);feet.set(i,null);}
        var ref = standards.get(i);
        boolean fallen=live&&a.drop!=null;
        if(tilted[i]!=fallen){remove(s,ref);ref=null;standards.set(i,null);tilted[i]=fallen;}
        if ((live && a.carrier != null)
            || !live && (playerBases||host == null || (step < 10 || step == 12))
            || a.home == null) {
          if (ref != null && ref.isValid()) s.removeEntity(ref, RemoveReason.REMOVE);
          standards.set(i, null);
          continue;
        }
        var pos = new Vector3d(live ? location(a) : a.home);

        if (ref != null && ref.isValid()) {
          var transform = s.getComponent(ref, TransformComponent.getComponentType());
          if (transform != null && transform.getPosition().distanceSquared(pos) > .001)
            transform.setPosition(pos);
          continue;
        }
        if (modelFailed) continue;
        try {
          var asset = ModelAsset.getAssetMap().getAsset((fallen?"Bobe_Fallen":"Bobe_") + names[i]);
          if (asset == null) continue;
          var holder = EntityStore.REGISTRY.newHolder();
          holder.addComponent(
              TransformComponent.getComponentType(), new TransformComponent(pos, new Rotation3f()));
          holder.addComponent(
              ModelComponent.getComponentType(),
              new ModelComponent(Model.createScaledModel(asset, 1.75f)));
          holder.addComponent(
              NetworkId.getComponentType(), new NetworkId(s.getExternalData().takeNextNetworkId()));
          holder.addComponent(Intangible.getComponentType(), Intangible.INSTANCE);
          holder.addComponent(PropComponent.getComponentType(), PropComponent.get());
          holder.addComponent(
              EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
          holder.ensureComponent(UUIDComponent.getComponentType());
          var flag = s.addEntity(holder, AddReason.SPAWN);
          standards.set(i, flag);
          if (flag != null && flag.isValid())
            AnimationUtils.playAnimation(flag, AnimationSlot.Movement, "Idle", s);
        } catch (RuntimeException ex) {
          modelFailed = true;
          ex.printStackTrace();
        }
      }
    }

    String round = "";
    float restoreDelay, spotPulse;
    boolean registered;
    org.bson.BsonDocument template;
    String kitName = "";

    Map<UUID, PlayerRef> mapPlayers = new HashMap<>();
    Map<UUID, Set<String>> mapBefore = new HashMap<>();

    void maps(Store<EntityStore> s) {
      var w = s.getExternalData().getWorld();
      var online = new HashSet<PlayerRef>(w.getPlayerRefs());
      mapPlayers
          .entrySet()
          .removeIf(
              e -> {
                if (live && team.containsKey(e.getKey()) && online.contains(e.getValue()))
                  return false;
                restoreMap(e.getValue());
                return true;
              });
      if (!live) return;
      for (var p : online) {
        var id = p.getUuid();
        if (!team.containsKey(id) || mapPlayers.containsKey(id)) continue;
        var ref = p.getReference();
        if (ref == null || !ref.isValid()) continue;
        var player = s.getComponent(ref, Player.getComponentType());
        if (player == null) continue;
        var sent = p.getWorldMapTracker().getSentMarkers();
        var prior =
            mapBefore.computeIfAbsent(
                id,
                k -> {
                  var ids = new HashSet<String>();
                  var personal =
                      player.getPlayerConfigData().getPerWorldData(w.getName()).getUserMapMarkers();
                  if (personal != null) for (var m : personal) ids.add(m.getId());
                  var shared =
                      w.getChunkStore()
                          .getStore()
                          .getResource(WorldMarkersResource.getResourceType());
                  if (shared != null) for (var m : shared.getUserMapMarkers()) ids.add(m.getId());
                  for (String name : sent.keySet()) if (name.startsWith("user_")) ids.add(name);
                  return Set.copyOf(ids);
                });
        masked.put(p, prior);
        mapPlayers.put(id, p);
        var hide =
            sent.keySet().stream().filter(key -> !matchIcon(key, prior)).toArray(String[]::new);
        if (hide.length > 0)
          p.getPacketHandler().writeNoCache(new UpdateWorldMap(null, null, hide));
      }
    }

    void upkeep(Store<EntityStore> s, float dt) {
      var w = s.getExternalData().getWorld();
      if(!live&&structure!=null&&(retryCleanup-=dt)<=0)undoForts(w);
      if (!registered && live) {
        registered = true;
        w.getWorldMapManager()
            .addMarkerProvider(
                "BOBE:CTF",
                (world, player, collector) -> {
                  var p = player.getPlayerRef();
                  if (p == null || !live) return;
                  Integer side = team.get(p.getUuid());
                  if (side == null) return;
                  if (bounded()) {
                    int count = 32;
                    double half = width * .5;
                    for (int n = 0; n < count * 4; n++) {
                      double along = width * (n % count) / (double) count - half;
                      var dot = new Vector3d(center);
                      switch (n / count) {
                        case 0 -> dot.add(along, 0, -half);
                        case 1 -> dot.add(half, 0, along);
                        case 2 -> dot.add(-along, 0, half);
                        default -> dot.add(-half, 0, -along);
                      }
                      collector.addIgnoreViewDistance(
                          new MapMarkerBuilder(
                                  "BobeEdge" + round + "_" + n,
                                  "BobeEdge.png",
                                  new com.hypixel.hytale.math.vector.Transform(dot))
                              .withCompassImage("BobeInvisible.png")
                              .build());
                    }
                  }
                  if(scouting)return;
                  if (grace > 0 && delay > 0 && f[0].home != null && f[1].home != null) {
                    double rad = radius(flat(f[0].home, f[1].home));
                    for (int j = 0; j < 2; j++) {
                      if (j != side && !tracking) continue;
                      for (int n = 0; n < 48; n++) {
                        double angle = n * Math.PI / 24;
                        var dot =
                            new Vector3d(f[j].home)
                                .add(rad * Math.cos(angle), 0, rad * Math.sin(angle));
                        collector.addIgnoreViewDistance(
                            new MapMarkerBuilder(
                                    "BobeRing" + round + "_" + j + "_" + n,
                                    "BobeRing" + names[j] + ".png",
                                    new com.hypixel.hytale.math.vector.Transform(dot))
                                .withCompassImage("BobeInvisible.png")
                                .build());
                      }
                    }
                  }
                  for (int i = 0; i < 2; i++) {
                    if (i != side && !tracking) continue;
                    var a = f[i];
                    if (a.home == null) continue;
                    String icon = "Bobe" + names[i] + ".png";
                    collector.addIgnoreViewDistance(
                        new MapMarkerBuilder(
                                "BobeFlag" + round + "_" + i + "_" + a.revision,
                                icon,
                                new com.hypixel.hytale.math.vector.Transform(
                                    new Vector3d(location(a))))
                            .withName(Message.raw(names[i] + " flag"))
                            .withCompassImage(icon)
                            .build());
                  }
                });
      }
      restoreDelay -= dt;
      if (restoreDelay <= 0) {
        restoreDelay = 2;
        if (live || !mapPlayers.isEmpty()) maps(s);
        for (var p : w.getPlayerRefs()) {
          var id = p.getUuid();
          if (live && team.containsKey(id)) continue;
          var ref = p.getReference();
          if (ref == null
              || !ref.isValid()
              || s.getComponent(ref, DeathComponent.getComponentType()) != null) continue;
          syncBands(s, ref, -1);
          for (int i = 0; i < 2; i++) back(s, ref, i, -1);
          if (healedLater.contains(id)) recoverHealth(s, p);
          if (Files.exists(Vault.journal(s, id))) {

            pace(s, p, false);
            if (Vault.recover(s, p)) chat(p, "Your original inventory was restored.", "#6fe4b0");
            else
              p.sendMessage(
                  Message.raw("CTF • Inventory recovery pending. Do not start a new round."));
          }
        }
      }
      spotPulse -= dt;
      if (!live && host != null && spotPulse <= 0) {
        spotPulse = .36f;
        if (centreMarked && center != null) {
          for (int n = 0; n < 16; n++) {
            double a = n * Math.PI / 8;
            var at = new Vector3d(center).add(.9 * Math.cos(a), .18, .9 * Math.sin(a));
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                "Bobe_Centre", at, s);
          }
          for (int n = 0; n < 4; n++)
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                "Bobe_Centre", new Vector3d(center).add(0, .4 + n * .7, 0), s);
        }
        for (int i = 0; i < 2; i++)
          if (spawnAt[i] != null)
            for (int n = 0; n < 9; n++) {
              double a = n * Math.PI * 2 / 9;
              var at = new Vector3d(spawnAt[i]).add(.63 * Math.cos(a), .3, .63 * Math.sin(a));
              com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                  "Bobe_Ward_" + names[i], at, s);
            }
      }
    }

    // Summons keep their own effect even when players opt out of team cosmetics.
    void skeletonBands(Store<EntityStore> s, Ref<EntityStore> ref, int side) {
      if(s.getComponent(ref,EffectControllerComponent.getComponentType())==null)
        s.putComponent(ref,EffectControllerComponent.getComponentType(),new EffectControllerComponent());
      syncBands(s,ref,side,"Bobe_SkeletonBands");
    }

    void syncBands(Store<EntityStore> s, Ref<EntityStore> ref, int side) {
      syncBands(s, ref, side, "Bobe_Bands");
    }

    void syncBands(Store<EntityStore> s, Ref<EntityStore> ref, int side, String prefix) {
      var c = s.getComponent(ref, EffectControllerComponent.getComponentType());
      if (c == null) return;
      var map = EntityEffect.getAssetMap();
      for (int n = 0; n < 2; n++) {
        int key = map.getIndexOrDefault(prefix + names[n], -1);
        if (key < 0) continue;
        var effect = c.getActiveEffects().get(key);
        if (n == side) {
          if (effect == null || effect.getRemainingDuration() < 1)
            c.addEffect(ref, map.getAsset(key), s);
        } else if (effect != null) c.removeEffect(ref, key, s);
      }
    }

    void syncBack(Store<EntityStore> s, boolean playing) {
      for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
        var ref = p.getReference();
        if (ref == null || !ref.isValid() || !team.containsKey(p.getUuid())) continue;
        syncBands(
            s,
            ref,
            playing && bands && !waiting.containsKey(p.getUuid()) ? team.get(p.getUuid()) : -1);
        for (int i = 0; i < 2; i++)
          back(s, ref, i, playing && p.getUuid().equals(f[i].carrier) ? 0 : -1);
      }
    }

    static final String[] poses = {"Back", "Copy"};

    void back(Store<EntityStore> s, Ref<EntityStore> ref, int side, int pose) {
      var controller = s.getComponent(ref, EffectControllerComponent.getComponentType());
      if (controller == null) return;
      var map = EntityEffect.getAssetMap();
      int wanted = -1;
      for (int n = 0; n < poses.length; n++) {
        int key = map.getIndexOrDefault("Bobe_" + poses[n] + names[side], -1);
        if (key < 0) continue;
        if (n == pose) wanted = key;
        else if (controller.getActiveEffects().containsKey(key))
          controller.removeEffect(ref, key, s);
      }
      if (wanted >= 0) {
        var current = controller.getActiveEffects().get(wanted);
        if (current == null || current.getRemainingDuration() < 1)
          controller.addEffect(ref, map.getAsset(wanted), s);
      }
    }

    void remove(Store<EntityStore> s, Ref<EntityStore> r) {
      if (r != null && r.isValid()) s.removeEntity(r, RemoveReason.REMOVE);
    }

    Ref<EntityStore> prop(Store<EntityStore> s, TransformComponent t, Model model) {
      var holder = EntityStore.REGISTRY.newHolder();
      holder.addComponent(TransformComponent.getComponentType(), t);
      holder.addComponent(ModelComponent.getComponentType(), new ModelComponent(model));
      holder.addComponent(
          NetworkId.getComponentType(), new NetworkId(s.getExternalData().takeNextNetworkId()));
      holder.addComponent(Intangible.getComponentType(), Intangible.INSTANCE);
      holder.addComponent(PropComponent.getComponentType(), PropComponent.get());
      holder.addComponent(
          EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
      holder.ensureComponent(UUIDComponent.getComponentType());
      return s.addEntity(holder, AddReason.SPAWN);
    }

    int spread = 24;

    double flat(Vector3d a, Vector3d b) {
      return Math.hypot(a.x - b.x, a.z - b.z);
    }

    double radius(double d) {
      return d * .47;
    }

    boolean allReady() {
      return !team.isEmpty() && ready.containsAll(team.keySet());
    }

    Vector3d spawnPoint(World w, int side) {
      if (spawnAt[side] != null){var fixed=spawnAt[side];
        if(structure==null||!structure.inFootprint(this,fixed)||standingRoom(w,fixed.x,fixed.y,fixed.z))return fixed;
      }
      var home = f[side].home;
      var random = java.util.concurrent.ThreadLocalRandom.current();
      double max = Math.min(spread, radius(flat(home, f[1 - side].home)) - 1);
      if (max <= 2) return home;
      for (int n = 0; n < 80; n++) {
        double angle = random.nextDouble(Math.PI * 2), radius = random.nextDouble(2, max);

        double x = Math.floor(home.x + Math.sin(angle) * radius) + .5,
            z = Math.floor(home.z + Math.cos(angle) * radius) + .5;
        for (int offset : new int[] {0, 1, -1, 2, -2}) {
          double y = Math.floor(home.y) + offset;
          if (inside(x, z, 1) && standingRoom(w, x, y, z)) return new Vector3d(x, y, z);
        }
      }
      return home;
    }

    void victory(Store<EntityStore> s, float dt) {
      if (celebration <= 0) return;
      celebration -= dt;
      int n = Math.min(3, 1 + (int) ((2 - celebration) / .65));
      if (n == reveal) return;
      reveal = n;
      for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
        var r = p.getReference();
        if (r == null || !r.isValid() || !stats.containsKey(p.getUuid())) continue;
        var pl = s.getComponent(r, Player.getComponentType());
        if (pl == null) continue;
        var page = pl.getPageManager();
        if (n == 1) page.openCustomPage(r, s, new Podium(p, this));
        else if (page.getCustomPage() instanceof Podium pod) pod.reveal(n);
      }
    }

    Path kitDir(Store<EntityStore> s) {
      return Vault.root(s).resolve("kits");
    }

    List<String> kits(Store<EntityStore> s) {
      try (var files = Files.list(kitDir(s))) {
        return files
            .map(x -> x.getFileName().toString())
            .filter(x -> x.endsWith(".kit"))
            .map(x -> x.substring(0, x.length() - 4))
            .sorted()
            .toList();
      } catch (Exception ex) {
        return List.of();
      }
    }

    void useKit(String name, org.bson.BsonDocument data) {
      useKit(name, data, !specials.isEmpty() || decoyCount > 0);
    }

    void useKit(String name, org.bson.BsonDocument data, boolean allowEmpty) {
      var decoded = Vault.decode(data);
      var totals = new LinkedHashMap<String, Integer>();
      for (var section : decoded.values())
        for (var stack : section.values())
          totals.merge(stack.getItemId(), stack.getQuantity(), Integer::sum);
      if (totals.isEmpty() && !allowEmpty) throw new IllegalArgumentException("No items to save");
      template = totals.isEmpty() ? null : data;
      kitName = name;
      kit = totals;
    }

    void clearKit() {
      kit.clear();
      template = null;
      kitName = "";
      specials.clear();
      decoys = false;
      decoyCount = 0;
    }

    org.bson.BsonDocument kitRecord(org.bson.BsonDocument inventory) {
      return new org.bson.BsonDocument("inventory", inventory)
          .append("summons", new org.bson.BsonString(String.join(",", specials)))
          .append("decoys", new org.bson.BsonInt32(decoyCount));
    }

    org.bson.BsonDocument selectedRecord(){
      if(kit.isEmpty()&&specials.isEmpty()&&decoyCount==0)throw new IllegalArgumentException("Select items or summons first.");
      var base=template!=null?template:new org.bson.BsonDocument("hotbar",new org.bson.BsonDocument()).append("storage",new org.bson.BsonDocument());
      var additions=new org.bson.BsonDocument();
      extras().forEach((id,n)->additions.put(id,new org.bson.BsonInt32(n)));
      return kitRecord(base).append("additions",additions);
    }
    void loadRecord(String name, org.bson.BsonDocument data) {
      boolean modern = data.containsKey("inventory");
      int count = modern ? Math.clamp(data.getInt32("decoys").getValue(), 0, 64) : 0;
      String list = modern ? data.getString("summons").getValue() : "";
      var added=new LinkedHashMap<String,Integer>();
      if(modern&&data.containsKey("additions")){
        var items=data.getDocument("additions");
        for(String id:items.keySet()){
          int n=items.getInt32(id).getValue();
          if(id.isBlank()||n<1||n>4096)throw new IllegalArgumentException("Invalid kit quantity");
          added.put(id,n);
        }
      }
      useKit(name, modern ? data.getDocument("inventory") : data, !list.isEmpty() || count > 0||!added.isEmpty());
      added.forEach((id,n)->kit.merge(id,n,Integer::sum));
      specials.clear();
      for (String k : list.split(","))
        if (Set.of("Bobe_Guard", "Bobe_Ranger", "Bobe_Beacon", "Bobe_BridgeEgg")
                .contains(k)
            && Collections.frequency(specials, k) < 64) specials.add(k);
      decoyCount = count;
      decoys = count > 0;
    }

    Map<String, Integer> extras() {
      if (template == null) return kit;
      var remaining = new LinkedHashMap<>(kit);
      for (var slots : Vault.decode(template).values())
        for (var stack : slots.values())
          remaining.merge(stack.getItemId(), -stack.getQuantity(), Integer::sum);
      remaining.values().removeIf(n -> n <= 0);
      return remaining;
    }

    void kitFile(Store<EntityStore> s, PlayerRef p, String name, boolean save) throws Exception {
      if (!name.matches("[a-zA-Z0-9 _-]{1,26}"))
        throw new IllegalArgumentException("Use letters, numbers, dashes or spaces.");
      var file = kitDir(s).resolve(name + ".kit");
      if (save) {
        var record = selectedRecord();
        new Game().loadRecord(name, record);
        Vault.write(file, record);
        loadRecord(name, record);
      } else loadRecord(name, Vault.read(file));
    }

    void grantTemplate(Store<EntityStore> s, PlayerRef p) {
      var boxes = Vault.boxes(s, p);
      for (var part : Vault.decode(template).entrySet()) {
        var box = boxes.get(part.getKey());
        for (var pair : part.getValue().entrySet()) {
          if (bans.contains(pair.getValue().getItemId())) continue;
          var v = kitStack(pair.getValue());
          short slot = pair.getKey();
          if (box != null
              && slot < box.getCapacity()
              && ItemStack.isEmpty(box.getItemStack(slot))) {
            box.setItemStackForSlot(slot, v, false);
            if (v.equals(box.getItemStack(slot))) continue;
          }
          var left = boxes.get("storage").addItemStack(v).getRemainder();
          if (!ItemStack.isEmpty(left))
            p.sendMessage(Message.raw("CTF • Not enough space for " + v.getItemId()));
        }
      }
    }

    boolean decoys;
    String supply;
    Set<UUID> builders = new HashSet<>();
    Map<UUID, Integer> charges = new HashMap<>();
    List<Echo> echoes = new ArrayList<>();

    static class Echo {
      int copy = -1;
      Ref<EntityStore> ref;
      EquipmentUpdate gear;
      PlayerSkinUpdate skin;
      Vector3d pos, delta;
      int side;
      float sync, life = 30, cool, ping, deathAge;
      String kind = "Decoy",ownerName="";
      float platePulse;
      Vector3d launch, landing;
      float jump;
      double edgeFraction;

      boolean skeleton() {
        return kind.equals("Ranger") || kind.equals("Guard");
      }

      Ref<EntityStore> owner;
      boolean carrying;

      Echo(Vector3d x, Vector3d target, int team, boolean flag) {
        pos = new Vector3d(x);
        side = team;
        carrying = flag;
        delta = new Vector3d(target).sub(pos);
        delta.y = 0;
        if (delta.length() < 1) delta.set(1, 0, 0);
        delta.normalize();
      }
    }

    int block(World w, double dx, double dy, double dz) {
      int x = (int) Math.floor(dx), y = (int) Math.floor(dy), z = (int) Math.floor(dz);
      if (y < 0 || y >= 320) return -1;
      var store=w.getChunkStore();
      var ref = store.getChunkSectionReferenceAtBlock(x, y, z);
      if (ref == null || !ref.isValid()) {
        var chunk=store.getChunkReference(ChunkUtil.indexChunk(x >> 5,z >> 5));
        return chunk!=null&&chunk.isValid()?0:-1; // Missing section in a loaded chunk is air.
      }
      var sec =
          ref.getStore()
              .getComponent(
                  ref,
                  com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection
                      .getComponentType());
      return sec == null ? -1 : sec.get(x & 31, y & 31, z & 31);
    }

    static double jumpHeight(double u) {
      return u + 3 * u * (1 - u);
    }

    boolean pass(World w, double x, double y, double z) {
      int n = block(w, x, y, z);
      if (n <= 0) return n == 0;
      var b = BlockType.getAssetMap().getAsset(n);
      if (b == null) return false;
      if (b.getMaterial() == com.hypixel.hytale.protocol.BlockMaterial.Empty) return true;
      return vegetation(b.getId(), b.isCubeDrawType());
    }

    static boolean vegetation(String id, boolean cube) {
      if (id == null || cube) return false;
      String name = id.toLowerCase(Locale.ROOT);
      return name.startsWith("plant_")
          || name.contains("_plant_")
          || name.contains("shrub")
          || name.contains("bush")
          || name.contains("flower")
          || name.contains("fern")
          || name.contains("tall_grass")
          || name.contains("grass_tall")
          || name.contains("weed")
          || name.contains("sapling");
    }

    boolean standingRoom(World w, double x, double y, double z) {
      return floor(w, x, y - 1, z)
          && pass(w, x, y, z)
          && pass(w, x, y + 1, z)
          && pass(w, x, y + 2, z);
    }

    static double descent(double u) {
      return fallProgress(u,.18);
    }

    static double stepProgress(double u) {
      return Math.clamp((u - .4) / .6, 0, 1);
    }

    record Ledge(Vector3d end, double edgeFraction) {}

    static boolean fallingPose(double start, double current, double end) {
      return start - current > 1.0 && current > end;
    }

    static double fallProgress(double u, double edge) {
      double f = Math.clamp((u-edge)/(1-edge), 0, 1);
      return f*f*(3-2*f);
    }

    Ledge downhill(World w, Vector3d pos, Vector3d dir, double feet) {
      for (double angle : new double[] {0, .16, -.16, .32, -.32, .55, -.55}) {
        var travel = new Vector3d(dir).rotateY(angle);
        Vector3d landing = null;
        int first = 0, last = 0, depth = 0;
        for (int i = 1; i <= 19; i++) {
          var test = new Vector3d(pos).fma(i * .1, travel);
          if (!inside(test.x, test.z, 1) || !bodyClear(w, test, feet)) break;
          if (floor(w,test.x,feet-1,test.z)) {
            if (first != 0) break;
            continue;
          }
          int drop = 1;
          while (drop <= 4 && !floor(w,test.x,feet-drop-1,test.z)) drop++;
          if (drop > 4 || (first != 0 && depth != drop)) break;
          boolean clear=true;
          for (int y=1;y<=drop;y++) if (!bodyClear(w,test,feet-y)) {clear=false; break;}
          if (!clear) {
            if(first!=0)break;
            continue;
          }
          if (first==0) {first=i;depth=drop;}
          if (i>=7) {test.y=feet-drop;landing=test;last=i;}
        }
        if (landing != null) {
          dir.set(travel);
          return new Ledge(landing,Math.max(.18,first/(double)(last+1)));
        }
      }
      return null;
    }

    boolean bodyClear(World w, Vector3d p, double y) {
      for (double dx : new double[] {-.31, .31})
        for (double dz : new double[] {-.31, .31})
          if (!pass(w, p.x + dx, y, p.z + dz) || !pass(w, p.x + dx, y + 1, p.z + dz)) return false;
      return true;
    }

    boolean floor(World w, double x, double y, double z) {
      return block(w, x, y, z) > 0 && !pass(w, x, y, z);
    }

    Ref<EntityStore> skeleton(Store<EntityStore> s, Echo e, TransformComponent t) {
      var plugin = NPCPlugin.get();
      if (plugin == null) return null;
      boolean archer = e.kind.equals("Ranger");
      var roles =
          new ArrayList<String>(
              archer
                  ? List.of("Skeleton_Archer", "Skeleton_Archer_Patrol", "Skeleton_Archer_Trork")
                  : List.of(
                      "Skeleton_Soldier",
                      "Skeleton_Fighter",
                      "Skeleton_Warrior",
                      "Skeleton_Knight",
                      "Skeleton"));
      for (String name : plugin.getRoleTemplateNames(false)) {
        String id = name.toLowerCase(Locale.ROOT);
        if (id.startsWith("skeleton_")
            && (archer
                ? id.contains("archer")
                : id.matches(".*(soldier|warrior|fighter|swordsman|knight).*"))) roles.add(name);
      }
      for (String name : roles) {
        if (!plugin.hasRoleName(name)) continue;
        Ref<EntityStore> ref = null;
        try {
          plugin.validateSpawnableRole(name);
          var pair =
              plugin.spawnNPC(s, name, null, new Vector3d(e.pos), new Rotation3f(t.getRotation()));
          if (pair == null) continue;
          ref = pair.left();
          if (ref == null || !ref.isValid()) continue;
          skeletonBands(s,ref,e.side);
          if (!align(s, ref, e.side)) {
            remove(s, ref);
            return null;
          }
          s.putComponent(
              ref, EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
          return ref;
        } catch (RuntimeException ex) {
          remove(s, ref);
        }
      }
      return null;
    }

    void effects(Store<EntityStore> s, float dt) {
      var w = s.getExternalData().getWorld();
      for (Flag a : f)
        if (a.drop != null && a.ground < 3) {
          if (pass(w, a.drop.x, a.drop.y - .01, a.drop.z)) {
            a.drop.y -= Math.min(.1, 2 * dt);
            a.ground = 0;
          } else if (floor(w, a.drop.x, a.drop.y - .01, a.drop.z)) a.ground += dt;
        }
      for (var e : echoes) {
        if (!e.skeleton()) e.life -= dt;
        if (!e.ref.isValid()
            || e.life <= 0
            || e.skeleton() && e.deathAge>=3f) {
          remove(s, e.ref);
          e.life = 0;
          continue;
        }
        var t = s.getComponent(e.ref, TransformComponent.getComponentType());
        if (e.skeleton()) {
          // Leave the dead entity to Hytale's DeathAnimation and native despawn first.
          if(e.deathAge>0||s.getComponent(e.ref,DeathComponent.getComponentType())!=null){e.deathAge+=dt;continue;}
          e.cool -= dt;
          e.ping -= dt;
          if (e.cool <= 0) {
            e.cool = .5f;
            skeletonBands(s,e.ref,e.side);
            align(s, e.ref, e.side);
          }
          if (e.ping <= 0 && t != null) {
            e.ping = 2;
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                "Bobe_Ward_" + names[e.side], new Vector3d(t.getPosition()).add(0, .15, 0), s);
          }
          continue;
        }
        if (bands && e.kind.equals("Decoy") && e.sync > 0)
          syncBands(s, e.ref, e.side, "Bobe_DecoyBands");
        if (e.copy >= 0) back(s, e.ref, e.copy, 1);
        boolean stop = e.kind.equals("Beacon");
        if (stop) beacon(s, e, dt);
        int rise = 0;
        boolean hopping = e.landing != null;
        if (!hopping && !stop) {
          var next = new Vector3d(e.pos).fma(Math.min(.12, dt) * 5.3, e.delta);
          e.delta.rotateY(dt * Math.sin(e.life * 2) * .4);
          double feet = Math.floor(e.pos.y);
          boolean blocked = !bodyClear(w, next, feet);
          if (blocked) {
            var ahead = new Vector3d(e.pos).fma(.85, e.delta);
            if (floor(w, ahead.x, feet, ahead.z)) next = ahead;
          }
          rise = 99;
          for (int dy : blocked ? new int[] {1} : new int[] {0, -1}) {
            double y = Math.floor(e.pos.y) + dy;
            if ((dy == -1 ? bodyClear(w, next, feet) : bodyClear(w, next, y))
                && floor(w, next.x, y - 1, next.z)
                && pass(w, next.x, y, next.z)
                && pass(w, next.x, y + 1, next.z)
                && inside(next.x, next.z, 1)
                && (dy != 1
                    || bodyClear(w, e.pos, feet + 2)
                        && bodyClear(w, next, feet + 2)
                        && pass(w, e.pos.x, e.pos.y + 2, e.pos.z)
                        && pass(w, e.pos.x, e.pos.y + 3, e.pos.z)
                        && pass(w, next.x, y + 2, next.z))) {
              rise = dy;
              next.y = y;
              break;
            }
          }
          if (rise == 99) {
            var lower = blocked ? null : downhill(w, e.pos, e.delta, feet);
            if (lower != null) {
              rise = -1;
              e.launch = new Vector3d(e.pos);
              e.landing = lower.end();
              e.edgeFraction = lower.edgeFraction();
              e.jump = 0;
              hopping = true;
            } else e.delta.rotateY(.6);
          } else if (rise == 1) {
            e.launch = new Vector3d(e.pos);
            e.landing = next;
            e.jump = 0;
            hopping = true;
          } else if (rise == -1) {
            var landing = downhill(w, e.pos, e.delta, feet);
            if (landing != null) {
              e.launch = new Vector3d(e.pos);
              e.landing = landing.end();
              e.edgeFraction = landing.edgeFraction();
              e.jump = 0;
              hopping = true;
            } else e.delta.rotateY(.45);
          } else e.pos = next;
        }
        if (hopping) {
          boolean descending = e.landing.y < e.launch.y;
          e.jump =
              (float)
                  Math.min(
                      1,
                      e.jump
                          + dt
                              / (descending
                                  ? Math.max(.36 * Math.sqrt(e.launch.y-e.landing.y), flat(e.launch, e.landing) / 5.3)
                                  : .32));
          double u = e.jump;
          e.pos = new Vector3d(e.launch).lerp(e.landing, descending ? u : stepProgress(u));
          e.pos.y = e.launch.y + (descending ? (e.landing.y-e.launch.y)*fallProgress(u,e.edgeFraction) : jumpHeight(u));
          if (u >= 1) {
            e.pos = e.landing;
            e.landing = null;
          }
        }
        var face = new Rotation3f();
        face.setYaw((float) Math.atan2(-e.delta.x, -e.delta.z));
        t.setRotation(face);
        var head = s.getComponent(e.ref, HeadRotation.getComponentType());
        if (head != null) {
          var look = new Rotation3f(face);
          look.addYaw((float) (.17 * Math.sin(e.life * 2.6)));
          look.setPitch((float) (.065 * Math.sin(e.life * 4)));
          head.setRotation(look);
        }
        var visual = new Vector3d(e.pos);
        if (!hopping)
          visual.y = t.getPosition().y + Math.clamp(e.pos.y - t.getPosition().y, -dt * 6, dt * 6);
        t.setPosition(visual);
        var state = new com.hypixel.hytale.protocol.MovementStates();
        state.running = rise != 99 && !stop;
        state.idle = rise == 99 || stop;
        boolean airborne = hopping && e.landing != null;
        boolean descending = airborne && e.launch.y > e.landing.y;
        state.jumping = hopping ? airborne && !descending && e.jump < .67f : visual.y < e.pos.y;
        state.falling = hopping
            ? airborne && (descending ? fallingPose(e.launch.y, e.pos.y, e.landing.y) : e.jump >= .67f)
            : visual.y - e.pos.y > 1.0;
        state.onGround = !state.jumping && !state.falling;
        var vis = s.getComponent(e.ref, Visible.getComponentType());
        if (vis != null)
          for (var entry : vis.visibleTo.entrySet()) {
            var v=entry.getValue();var viewer=entry.getKey();
            if(!viewer.isValid()||!v.visible.contains(e.ref))continue;
            v.queueUpdate(e.ref, new com.hypixel.hytale.protocol.MovementStatesUpdate(state));
            if (e.kind.equals("Decoy") && (e.sync <= 0 || vis.newlyVisibleTo.containsValue(v))) {
              v.queueUpdate(e.ref, e.skin);
              v.queueUpdate(e.ref, e.gear);
            }
            if(e.kind.equals("Decoy")&&(e.platePulse<=0||e.sync<=0||vis.newlyVisibleTo.containsKey(viewer))){
              var watching=s.getComponent(viewer,PlayerRef.getComponentType());
              if(watching!=null)v.queueUpdate(e.ref,teamPlate(watching.getUuid(),e.side,e.ownerName));
            }
          }
        if(e.platePulse<=0)e.platePulse=.75f;
        e.platePulse-=dt;
        if (e.sync <= 0 && vis != null && !vis.visibleTo.isEmpty()) e.sync = 60;
        e.sync -= dt;
      }
      echoes.removeIf(e -> e.life <= 0);
    }

    void bridge(Store<EntityStore> s,PlayerRef p,com.hypixel.hytale.server.core.inventory.container.ItemContainer box,short slot,HeadRotation head){
      var r=p.getReference();if(r==null||!r.isValid()||!team.containsKey(p.getUuid()))return;
      if(adventure||scouting){chat(p,"Bridge Eggs require Editable Terrain and cannot be thrown during flag scouting.","#ffcb68");return;}
      int side=team.get(p.getUuid());String glass=material(side,"glass");
      if(glass==null){chat(p,"Team-colored glass block asset unavailable; egg kept.","#ff7979");return;}
      var itemAsset=Item.getAssetMap().getAsset(glass);
      int blockId=itemAsset==null||itemAsset.getBlockId()==null?-1:BlockType.getAssetMap().getIndexOrDefault(itemAsset.getBlockId(),-1);
      if(blockId<=0){chat(p,"Team glass block unavailable; egg kept.","#ff7979");return;}
      var model=ModelAsset.getAssetMap().getAsset("Bobe_BridgeEgg");
      if(model==null){chat(p,"Bridge Egg projectile model unavailable; egg kept.","#ff7979");return;}
      var w=s.getExternalData().getWorld();var tr=s.getComponent(r,TransformComponent.getComponentType());if(tr==null)return;
      float yaw=head==null?tr.getRotation().yaw():head.getRotation().yaw(),pitch=head==null?0:head.getRotation().pitch();
      double horizontal=Math.cos(pitch),vx=-Math.sin(yaw)*horizontal*34,vz=-Math.cos(yaw)*horizontal*34,vy=-Math.sin(pitch)*34+13;
      double x=tr.getPosition().x-Math.sin(yaw)*1.15,y=tr.getPosition().y+1.45,z=tr.getPosition().z-Math.cos(yaw)*1.15;
      var visual=visual(s,"Bobe_BridgeEgg",new Vector3d(x,y,z),.45f);
      if(visual==null||!visual.isValid()){chat(p,"Could not launch the Bridge Egg; egg kept.","#ff7979");return;}
      if(!box.removeItemStackFromSlot(slot,1).succeeded()){remove(s,visual);return;}
      bridgeFlights.add(new BridgeFlight(visual,x,y,z,vx,vy,vz,side,blockId));
      sound(p,"Echo");chat(p,"Bridge Egg thrown! Team glass will follow its flight.",tint(side));
    }

    void bridgeTick(Store<EntityStore> s,float dt){
      if(bridgeFlights.isEmpty())return;
      World w=s.getExternalData().getWorld();var it=bridgeFlights.iterator();
      while(it.hasNext()){
        var f=it.next();boolean done=false;int steps=Math.max(1,(int)Math.ceil(dt/.02));double step=dt/steps;
        for(int q=0;q<steps&&!done;q++){
          f.x+=f.vx*step;f.y+=f.vy*step;f.z+=f.vz*step;f.vy-=9.8*step;f.age+=step;
          f.distance+=Math.sqrt(f.vx*f.vx+f.vy*f.vy+f.vz*f.vz)*step;
          if(f.age>4.0||f.y<1||f.y>318||!inside(f.x,f.z,0)){done=true;break;}
          var ent=s.getComponent(f.ref,TransformComponent.getComponentType());
          if(ent!=null){ent.setPosition(new Vector3d(f.x,f.y,f.z));var rot=new Rotation3f();rot.setYaw((float)Math.atan2(-f.vx,-f.vz));ent.setRotation(rot);}
          if(f.distance<2.4)continue;
          int bx=(int)Math.floor(f.x),by=(int)Math.floor(f.y),bz=(int)Math.floor(f.z);
          long key=(((long)bx&0x1fffff)<<42)|(((long)by&0x3fffff)<<21)|((long)bz&0x1fffff);
          if(f.laid.contains(key))continue;
          if(block(w,bx,by,bz)!=0){done=true;break;}
          int dx=f.hasCell?bx-f.lastX:0,dy=f.hasCell?by-f.lastY:0,dz=f.hasCell?bz-f.lastZ:0;
          int pieces=Math.max(1,Math.max(Math.abs(dx),Math.max(Math.abs(dy),Math.abs(dz))));
          for(int n=1;n<=pieces;n++){
            int cx=f.hasCell?f.lastX+(int)Math.round(dx*(n/(double)pieces)):bx;
            int cy=f.hasCell?f.lastY+(int)Math.round(dy*(n/(double)pieces)):by;
            int cz=f.hasCell?f.lastZ+(int)Math.round(dz*(n/(double)pieces)):bz;
            long ck=(((long)cx&0x1fffff)<<42)|(((long)cy&0x3fffff)<<21)|((long)cz&0x1fffff);
            if(!f.laid.add(ck))continue;
            if(block(w,cx,cy,cz)!=0||!put(w,new Cell(cx,cy,cz,f.blockId),f.blockId)){done=true;break;}
          }
          f.lastX=bx;f.lastY=by;f.lastZ=bz;f.hasCell=true;
        }
        if(done||!f.ref.isValid()){remove(s,f.ref);it.remove();}
      }
    }

    void place(
        Store<EntityStore> s,
        PlayerRef p,
        Vector3d pos,
        com.hypixel.hytale.server.core.inventory.container.ItemContainer box,
        short slot) {
      var r = p.getReference();
      var id = p.getUuid();
      var head = r==null||!r.isValid()?null:s.getComponent(r,HeadRotation.getComponentType());
      var w = s.getExternalData().getWorld();
      if (waiting.containsKey(id)) return;
      var item = box.getItemStack(slot);
      if (!ItemStack.isEmpty(item)
          && item.getItemId().equals("Bobe_BuilderChest")
          && round.equals(item.getFromMetadataOrNull("BobeRound", Codec.STRING))) {
        openChest(s, p);
        return;
      }
      if(!ItemStack.isEmpty(item)&&item.getItemId().equals("Bobe_BridgeEgg")&&round.equals(item.getFromMetadataOrNull("BobeRound",Codec.STRING))){
        bridge(s,p,box,slot,head);
        return;
      }
      if (ItemStack.isEmpty(item)
          || !Set.of(
                  "Bobe_Decoy",
                  "Bobe_Guard",
                  "Bobe_Ranger",
                  "Bobe_Beacon")
              .contains(item.getItemId())
          || bans.contains(item.getItemId())
          || !round.equals(item.getFromMetadataOrNull("BobeRound", Codec.STRING))) return;
      var t = s.getComponent(r, TransformComponent.getComponentType());
      float facing =
          head != null ? head.getRotation().yaw() : t == null ? 0 : t.getRotation().yaw();
      if (pos == null || block(w, pos.x, pos.y - 1, pos.z) <= 0) {
        chat(p, "Look at a solid block to place this item.", "#ffcb68");
        return;
      }
      pos = new Vector3d(pos);
      for (int j = 0; j < 4; j++) {
        int below = block(w, pos.x, pos.y - 1, pos.z);
        if (below <= 0 || !pass(w, pos.x, pos.y - 1, pos.z)) break;
        pos.y--;
      }
      boolean skeletal =
          item.getItemId().equals("Bobe_Guard") || item.getItemId().equals("Bobe_Ranger");
      if (!deployable(skeletal, grace, delay)
          || t == null
          || waiting.containsKey(id)
          || !inside(pos.x, pos.z, 1)
          || t.getPosition().distance(pos) > 6
          || !floor(w, pos.x, pos.y - 1, pos.z)
          || !pass(w, pos.x, pos.y, pos.z)
          || !pass(w, pos.x, pos.y + 1, pos.z)) {
        p.sendMessage(
            Message.raw(
                skeletal
                    ? "Right-click clear ground."
                    : "Once the game starts, right-click clear ground."));
        return;
      }
      var skin = s.getComponent(r, PlayerSkinComponent.getComponentType());
      var model = s.getComponent(r, ModelComponent.getComponentType());
      if (skin == null || model == null) return;
      int side = team.get(id);
      boolean flag = id.equals(f[1 - side].carrier);
      var e = new Echo(pos, f[flag ? side : 1 - side].home, side, flag);
      e.kind = item.getItemId().substring(5);
      e.owner = r;
      e.ownerName=p.getUsername();
      if (e.kind.equals("Beacon")) e.life = 12;
      e.skin = new PlayerSkinUpdate(skin.getPlayerSkin());
      e.gear =
          com.hypixel.hytale.server.core.inventory.InventoryUtils.createEquipmentUpdate(
              r,
              s,
              s.getComponent(r, PlayerSettings.getComponentType()),
              s.getComponent(r, InventoryComponent.Armor.getComponentType()),
              s.getComponent(r, InventoryComponent.Utility.getComponentType()));

      var rotation = new Rotation3f(t.getRotation());
      if (e.kind.equals("Decoy")) {
        e.delta = direction(facing);
        rotation.setYaw(facing);
        e.gear.rightHandItemId = showWeapon(s, p);
      }
      var display = model.getModel();
      if (e.kind.equals("Beacon")) {
        var asset = ModelAsset.getAssetMap().getAsset("Bobe_" + e.kind + names[side]);
        if (asset == null) {
          chat(p, "Summon model unavailable.", "#ff7979");
          return;
        }
        display = Model.createScaledModel(asset, 1f);
      }
      e.ref =
          e.skeleton()
              ? skeleton(s, e, t)
              : prop(s, new TransformComponent(pos, rotation), display);
      if (e.skeleton() && (e.ref == null || !e.ref.isValid())) {
        chat(p, "Skeleton or team AI unavailable. Your token was kept.", "#ffc776");
        return;
      }
      if (e.ref == null || !e.ref.isValid()) return;
      if (e.kind.equals("Decoy") && (bands || id.equals(f[1 - side].carrier))) {
        if (id.equals(f[1 - side].carrier)) e.copy = 1 - side;
        s.putComponent(
            e.ref, EffectControllerComponent.getComponentType(), new EffectControllerComponent());
      }
      if (!box.removeItemStackFromSlot(slot, 1).succeeded()) {
        remove(s, e.ref);
        return;
      }
      if (e.kind.equals("Decoy"))
        s.putComponent(e.ref, HeadRotation.getComponentType(), new HeadRotation(rotation));
      else if (!e.skeleton())
        AnimationUtils.playAnimation(e.ref, AnimationSlot.Movement, "Idle", s);
      var motions = model.getModel().getAnimationSetMap();
      if (motions != null && e.kind.equals("Decoy"))
        for (String walk : List.of("Run", "RunForward", "Running", "Sprint"))
          if (motions.containsKey(walk)) {
            AnimationUtils.playAnimation(e.ref, AnimationSlot.Movement, walk, s);
            break;
          }
      echoes.add(e);
      sound(p, "Echo");
    }

    static Vector3d direction(double yaw) {
      return new Vector3d(-Math.sin(yaw), 0, -Math.cos(yaw));
    }

    String showWeapon(Store<EntityStore> s, PlayerRef p) {
      var boxes = Vault.boxes(s, p);
      for (String key : List.of("hotbar", "storage", "backpack", "utility")) {
        var inv = boxes.get(key);
        if (inv == null) continue;
        for (short i = 0; i < inv.getCapacity(); i++) {
          var v = inv.getItemStack(i);
          if (ItemStack.isEmpty(v)
              || v.getItemId().startsWith("Bobe_")
              || bans.contains(v.getItemId())) continue;
          var asset = Item.getAssetMap().getAsset(v.getItemId());
          if (asset != null && asset.getWeapon() != null) return v.getItemId();
        }
      }
      return null;
    }

    Map<String, Integer> startingItems() {
      var all = new LinkedHashMap<>(kit);
      for (String key : specials) if(!key.equals("Bobe_BridgeEgg")) all.merge(key, 1, Integer::sum);
      if (decoys && decoyCount > 0) all.merge("Bobe_Decoy", decoyCount, Integer::sum);
      all.keySet().removeAll(bans);
      return all;
    }

    void stripBanned(
        UUID id,
        Collection<com.hypixel.hytale.server.core.inventory.container.ItemContainer> boxes) {
      if (!live || !team.containsKey(id) || bans.isEmpty()) return;
      for (var box : boxes)
        for (short slot = 0; slot < box.getCapacity(); slot++) {
          var v = box.getItemStack(slot);
          if (!ItemStack.isEmpty(v) && bans.contains(v.getItemId()))
            box.removeItemStackFromSlot(slot, false);
        }
    }

    void giveEcho(Store<EntityStore> s, PlayerRef p) {
      if (bans.contains("Bobe_Decoy")) return;
      var id = p.getUuid();
      if (charges.getOrDefault(id, 0) <= 0 || Item.getAssetMap().getAsset("Bobe_Decoy") == null)
        return;
      var v =
          new ItemStack("Bobe_Decoy", 1)
              .withMetadata("BobeRound", Codec.STRING, round)
              .withMetadata("BobeCTF", Codec.STRING, "loan");
      var boxes = Vault.boxes(s, p);
      for (var key : List.of("hotbar", "storage")) {
        var b = boxes.get(key);
        if (b != null && ItemStack.isEmpty(b.addItemStack(v).getRemainder())) {
          charges.merge(id, -1, Integer::sum);
          break;
        }
      }
    }

    float wallPulse;
    int width = 6000000, range = 7500, fort = 0, blueFort = 0;
    final Set<Long> requestedFlagChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
    final Set<Long> pendingFlagChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
    final Set<Long> readyFlagChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
    final Map<Long,int[]> requestedFlagChunkCoords = new java.util.concurrent.ConcurrentHashMap<>();
    final Map<Long,int[]> surfaceCandidates = new java.util.concurrent.ConcurrentHashMap<>();
    final Set<Long> pendingSurfaceSections = java.util.concurrent.ConcurrentHashMap.newKeySet();
    final Set<Long> readySurfaceSections = java.util.concurrent.ConcurrentHashMap.newKeySet();
    final Map<Long,Ref<com.hypixel.hytale.server.core.universe.world.storage.ChunkStore>> heldFlagChunks = new java.util.concurrent.ConcurrentHashMap<>();
    boolean randomPlacementPending, randomPlacementError;
    UUID randomPlacementHost;
    Vector3d randomPlacementCenter;
    float randomPlacementTimer;
    int randomPlacementDots, randomPlacementRevision;
    String randomPlacementNotice;
    void beginRandomPlacement(UUID host,Vector3d c){
      randomPlacementPending=true;randomPlacementHost=host;randomPlacementCenter=new Vector3d(c);
      randomPlacementTimer=0;randomPlacementDots=0;randomPlacementNotice="Generating flag sites.";
    }
    void advanceRandomPlacement(Store<EntityStore> s,float dt){
      if(!randomPlacementPending)return;
      randomPlacementTimer-=dt;
      if(randomPlacementTimer>0)return;
      randomPlacementTimer=.5f;
      try{
        var w=s.getExternalData().getWorld();
        var pool=search(w,randomPlacementCenter);
        if(roll(w,randomPlacementCenter,pool)){
          randomPlacementPending=false;randomPlacementError=false;randomPlacementRevision++;
          randomPlacementNotice=String.format(Locale.ROOT,"Flags placed: Red %.0f m / Blue %.0f m from centre.",flat(randomPlacementCenter,f[0].home),flat(randomPlacementCenter,f[1].home));
          for(var player:w.getPlayerRefs())if(player.getUuid().equals(randomPlacementHost)){sound(player,"Next");break;}
          return;
        }
        int requests=requestSearchChunks(w,randomPlacementCenter);
        if(requests==0&&pendingFlagChunks.isEmpty()&&pendingSurfaceSections.isEmpty()){
          randomPlacementPending=false;randomPlacementError=true;randomPlacementRevision++;
          randomPlacementNotice="No safe pair found. Try another centre or radius.";
          for(var player:w.getPlayerRefs())if(player.getUuid().equals(randomPlacementHost)){sound(player,"Error");break;}
        }
      }catch(RuntimeException ex){
        randomPlacementPending=false;randomPlacementError=true;randomPlacementRevision++;
        randomPlacementNotice="Flag placement failed. Try again.";
        ex.printStackTrace();
      }
    }
    final Workshop shop=new Workshop();
    void holdFlagChunk(long index,Ref<com.hypixel.hytale.server.core.universe.world.storage.ChunkStore> ref){
      if(ref==null||!ref.isValid())return;
      var wc=ref.getStore().getComponent(ref,com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk.getComponentType());
      if(wc!=null){wc.addKeepLoaded();heldFlagChunks.put(index,ref);}
    }
    void releaseFlagChunks(){
      for(var ref:heldFlagChunks.values())if(ref!=null&&ref.isValid()){
        var wc=ref.getStore().getComponent(ref,com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk.getComponentType());
        if(wc!=null)wc.removeKeepLoaded();
      }
      heldFlagChunks.clear();
    }
    void clearFlagSearchCache(){
      releaseFlagChunks();
      requestedFlagChunks.clear();
      readyFlagChunks.clear();
      requestedFlagChunkCoords.clear();
      surfaceCandidates.clear();
      pendingSurfaceSections.clear();
      readySurfaceSections.clear();
    }
    void resetFlagSearch(){
      if(randomPlacementPending){
        randomPlacementPending=false;randomPlacementError=false;randomPlacementRevision++;
        randomPlacementNotice="Flag search reset. Click Randomly Place Flags to start again.";
      }
      clearFlagSearchCache();
    }
    boolean bare() {
      return fort == 0 && blueFort == 0;
    }
    void clearBaseSelection(){fort=0;blueFort=0;}

    Vector3d center;
    boolean terrainStep;
    boolean baseStep;
    List<String> specials = new ArrayList<>();
    int decoyCount;

    int amount(String k) {
      return k.equals("Decoys") ? decoyCount : Collections.frequency(specials, "Bobe_" + k);
    }

    void change(String k, int delta) {
      int n = amount(k);
      if (n + delta < 0 || n + delta > 64) return;
      if (k.equals("Decoys")) {
        decoyCount += delta;
        decoys = decoyCount > 0;
      } else if (delta > 0) specials.add("Bobe_" + k);
      else specials.remove("Bobe_" + k);
    }

    Map<UUID, List<String>> pendingTools = new HashMap<>();
    Set<UUID> teamChat = new HashSet<>();

    SimpleItemContainer teamChest(UUID id) {
      Integer side = team.get(id);
      return side == null ? null : chests.get(side);
    }

    Map<Integer, SimpleItemContainer> chests = new HashMap<>();

    static final int[] widths = {100, 250, 500, 1000, 2500, 5000, 10000, 6000000};

    static int maxRadius(int w) {
      return switch (w) {
        case 100 -> 50;
        case 250 -> 120;
        case 500 -> 240;
        case 1000, 2500, 5000, 10000 -> w / 2 - 10;
        default -> 7500;
      };
    }

    int segment(int n) {
      if (width == 6000000)
        return new int[] {50, 100, 250, 400, 750, 1200, 1800, 2500, 4000, 5750, 7500}[n];
      return 25 + (maxRadius(width) - 25) * n / 10;
    }

    int reach() {
      return Math.clamp(range, segment(0), maxRadius(width));
    }

    boolean inside(double x, double z, double margin) {
      return !bounded()
          || Math.max(Math.abs(x - center.x), Math.abs(z - center.z)) <= width * .5 - margin;
    }

    String flagProblem(){
      var red=f[0].home;var blue=f[1].home;
      if(red==null&&blue==null)return "Set the Red and Blue flags before continuing.";
      if (red == null || blue == null)
        return "Set the " + (red == null ? "Red" : "Blue") + " flag before continuing.";
      int min=minimumGap();
      double gap=flat(red,blue);
      if(gap==0)return "Flags overlap. Move one flag at least "+min+" m away horizontally.";
      if (gap < min)
        return String.format(
            Locale.ROOT,
            "Flags are %.1f m apart. Move them at least %d m apart horizontally.",
            Math.floor(gap * 10) / 10,
            min);
      if(!Forts.separate(fort,blueFort,red,blue))return "The base footprints overlap. Move one farther along X or Z.";
      for(int i=0;i<2;i++)if(!fits(i,f[i].home))return "Move "+names[i]+" at least "+Forts.margin(i==0?fort:blueFort)+" m inside the boundary.";
      return null;
    }
    int minimumGap(){return Forts.separation(fort,blueFort);}
    int loadedStep(){return playerBases||flagProblem()==null?11:10;}
    boolean fits(int side,Vector3d v){return v!=null&&inside(v.x,v.z,Forts.margin(side==0?fort:blueFort));}
    boolean fits(Vector3d v){return fits(0,v)||fits(1,v);}

    String tint(int side) {
      return side == 0 ? "#ff747e" : "#6abaff";
    }

    void chat(PlayerRef p, String text, String color) {
      p.sendMessage(Message.raw("[CTF] ").color("#f6c765").insert(Message.raw(text).color(color)));
    }

    String material(int side, String kind) {
      String color = names[side].toLowerCase(Locale.ROOT);
      String[] terms =
          switch (kind) {
            case "glass" -> new String[] {"glass.*"+color,".*"+color+".*glass"};
            case "team" ->
                new String[] {
                  "soil_clay_.*" + color,
                  "clay.*" + color,
                  "wool.*" + color,
                  "brick.*" + color,
                  "plank.*" + color,
                  "rock.*" + color + ".*brick",
                  "clay.*" + color,
                  "wood.*" + (side == 0 ? "redwood" : "azure") + ".*plank"
                };
            case "wood" -> new String[] {"wood.*oak.*plank", "wood.*plank"};
            case "log" -> new String[] {"wood.*oak.*trunk", "wood.*trunk"};
            case "dirt" -> new String[] {"soil_dirt$"};
            case "torch" -> new String[] {"furniture.*torch", "torch"};
            case "stone" -> new String[] {"rock_stone_cobble$", "rock_cobble_stone$", "rock.*cobble", "rock.*brick", "rock_stone$"};
            default -> new String[] {"rock_stone_cobble$", "rock_cobble_stone$", "rock.*cobble", "rock.*brick", "rock_stone$"};
          };
      var all = Item.getAssetMap().getAssetMap();
      for (String term : terms) {
        var re = java.util.regex.Pattern.compile(term, 2);
        String best = null;
        for (var ent : all.entrySet()) {
          String key = ent.getKey();
          if (bans.contains(key)
              || kind.equals("stone") && key.toLowerCase(Locale.ROOT).contains("limestone")
              || !re.matcher(key).find()
              || ent.getValue().getBlockId() == null
              || key.toLowerCase(Locale.ROOT)
                  .matches(
                      ".*(slab|stair|wall|fence|door|roof|beam|rubble|carpet|pile|decor|half|platform).*"))
            continue;
          var type = BlockType.getAssetMap().getAsset(ent.getValue().getBlockId());
          if (type == null || !kind.equals("torch") && !type.isCubeDrawType()) continue;
          if (best == null || key.length() < best.length()) best = key;
        }
        if (best != null) return best;
      }
      return null;
    }

    void openChest(Store<EntityStore> s, PlayerRef p) {
      var ref = p.getReference();
      var chest = teamChest(p.getUuid());
      if (!live
          || waiting.containsKey(p.getUuid())
          || chest == null
          || ref == null
          || !ref.isValid()) {
        chat(p, "Team storage is only available to active teammates.", "#ffcb68");
        return;
      }
      var pl = s.getComponent(ref, Player.getComponentType());
      if (pl == null) return;
      boolean opened = pl.getPageManager().setPageWithWindows(
          ref, s, Page.Inventory, true,
          new com.hypixel.hytale.server.core.entity.entities.player.windows.ContainerWindow(chest));
      if (opened) chestSound(p);
      else chat(p, "Close other windows and try Team chest again.", "#ffcb68");
    }

    Set<UUID> pendingChest = new HashSet<>();

    void deliverChest(Store<EntityStore> s, PlayerRef p) {
      var id = p.getUuid();
      if (!pendingChest.contains(id) || teamChest(id) == null) return;
      var boxes = Vault.boxes(s, p);
      if (bans.contains("Bobe_BuilderChest")
          || Item.getAssetMap().getAsset("Bobe_BuilderChest") == null) {
        pendingChest.remove(id);
        chat(p, "Open your team chest through /ctf.", "#ffcb68");
        return;
      }
      for (String key : List.of("hotbar", "storage")) {
        var inv = boxes.get(key);
        if (inv == null) continue;
        for (short i = 0; i < inv.getCapacity(); i++) {
          var v = inv.getItemStack(i);
          if (!ItemStack.isEmpty(v) && v.getItemId().equals("Bobe_BuilderChest")) {
            pendingChest.remove(id);
            return;
          }
        }
      }
      for (String key : List.of("hotbar", "storage")) {
        var inv = boxes.get(key);
        if (inv != null
            && ItemStack.isEmpty(inv.addItemStack(loan("Bobe_BuilderChest", 1)).getRemainder())) {
          pendingChest.remove(id);
          chat(p, "Use your Team Chest item to open the team supplies.", tint(team.get(id)));
          return;
        }
      }
    }

    void supplies(Store<EntityStore> s, PlayerRef p) {
      var id = p.getUuid();
      if (!builders.remove(id)) return;
      int side = team.get(id);
      pendingChest.add(id);
      if (chests.containsKey(side)) return;
      var box = new SimpleItemContainer((short) 54);
      short n = 0;
      String fallback = material(side, "stone");
      String wood = material(side, "wood");
      String teamBlock = material(side, "team");
      if (fallback == null) fallback = wood;
      if (fallback == null) fallback = teamBlock;
      if (fallback == null)
        for (String k :
            List.of("Rock_Stone_Cobble", "Rock_Cobble_Stone", "Rock_Stone", "Soil_Dirt", "Wood_Oak_Planks")) {
          if (!bans.contains(k) && Item.getAssetMap().getAsset(k) != null) {
            fallback = k;
            break;
          }
        }
      if (fallback == null) {
        chat(p, "No compatible building blocks found.", "#ff7979");
        return;
      }
      int j = 0;
      for (String kind : List.of("team", "stone", "wood", "dirt", "log", "torch")) {
        String key = kind.equals("team") ? teamBlock : material(side, kind);
        if (key == null) key = kind.equals("team") && side == 1 && wood != null ? wood : fallback;
        int count = new int[] {24, 14, 5, 4, 3, 4}[j++];
        for (int i = 0; i < count; i++)
          box.setItemStackForSlot(
              n++,
              loan(key, Math.min(64, Math.max(1, Item.getAssetMap().getAsset(key).getMaxStack()))),
              false);
      }
      chests.put(side, box);
      for (var q : s.getExternalData().getWorld().getPlayerRefs())
        if (Objects.equals(team.get(q.getUuid()), side))
          chat(
              q,
              names[side] + " shares one chest. Right-click or use /ctf → Team chest.",
              tint(side));
    }

    ItemStack loan(String key, int qty) {
      return new ItemStack(key, qty)
          .withMetadata("BobeCTF", Codec.STRING, "loan")
          .withMetadata("BobeRound", Codec.STRING, round);
    }

    void tools(Store<EntityStore> s, PlayerRef p) {
      var todo = pendingTools.get(p.getUuid());
      if (todo == null || todo.isEmpty()) return;
      var boxes = Vault.boxes(s, p);
      todo.removeIf(
          key -> {
            if (bans.contains(key) || Item.getAssetMap().getAsset(key) == null) return true;
            for (String slot : List.of("hotbar", "storage"))
              if (ItemStack.isEmpty(boxes.get(slot).addItemStack(loan(key, 1)).getRemainder()))
                return true;
            return false;
          });
    }

    record Cell(int x, int y, int z, int type) {}
    static final class BridgeFlight {
      Ref<EntityStore> ref; double x,y,z,vx,vy,vz,age,distance; int side,blockId,lastX,lastY,lastZ; boolean hasCell;
      final Set<Long> laid=new HashSet<>();
      BridgeFlight(Ref<EntityStore> r,double x,double y,double z,double vx,double vy,double vz,int side,int blockId){this.ref=r;this.x=x;this.y=y;this.z=z;this.vx=vx;this.vy=vy;this.vz=vz;this.side=side;this.blockId=blockId;}
    }
    final List<BridgeFlight> bridgeFlights=new ArrayList<>();

    List<Cell> placed = new ArrayList<>();
    Map<Cell, Integer> plants = new HashMap<>();


    boolean put(World w, Cell c, int value) {
      var grid = w.getChunkStore();
      var ref = grid.getChunkSectionReferenceAtBlock(c.x, c.y, c.z);
      if (ref == null || !ref.isValid()) return false;
      var type = value == 0 ? BlockType.EMPTY : BlockType.getAssetMap().getAsset(value);
      return type != null
          && com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations.setBlock(
              grid, ref, c.x, c.y, c.z, value, type, 0, 0, 0);
    }

    Forts structure;
    boolean removeBases;
    boolean shouldRestore(boolean aborted){return aborted||removeBases||constructing();}
    void keepForts(World w){
      if(structure==null)return;
      try{Files.deleteIfExists(Forts.file(w));}catch(Exception e){e.printStackTrace();undoForts(w);return;}
      for(int i=0;i<2;i++)if(structure.origins[i]!=null)f[i].home=new Vector3d(structure.origins[i]);
      structure=null;
    }
    boolean constructing(){return structure!=null&&structure.building;}
    float retryCleanup;
    void undoForts(World w){
      if(structure==null)return;
      structure.building=false;
      if(structure.origins[0]!=null){for(int i=0;i<2;i++)f[i].home=new Vector3d(structure.origins[i]);Arrays.fill(structure.origins,null);}
      try{
        if(!structure.restore(w)){retryCleanup=structure.cleanup>=0?0:5;return;}
        Files.deleteIfExists(Forts.file(w));structure=null;
      }catch(Exception ex){retryCleanup=10;ex.printStackTrace();}
    }
    static String startReason(Exception e){
      String why=e.getMessage();return why==null||why.isBlank()?e.getClass().getSimpleName():why;
    }
    void startForts(Store<EntityStore> s,Forts checked){
      var w=s.getExternalData().getWorld();
      if(bare()){announceStart(s);return;}
      try{
        for(var p:w.getPlayerRefs())if(team.containsKey(p.getUuid())){
          var r=p.getReference();if(r==null||!r.isValid())continue;
          var tr=s.getComponent(r,TransformComponent.getComponentType());if(tr!=null)origin.putIfAbsent(p.getUuid(),new Vector3d(tr.getPosition()));
        }
        var plan=checked==null?Forts.prepare(this,w):checked;
        plan.persist(w,round);plan.building=true;structure=plan;clearFlagProps(s);
        for(int i=0;i<2;i++){
          if((i==0?fort:blueFort)==0)continue;
          var v=structure.origins[i];f[i].home=new Vector3d(Math.floor(v.x)+.5,Math.floor(v.y)+plan.lifts[i],Math.floor(v.z)+.5);f[i].revision++;
        }
        checkpointFile(active(w));
        say(s,"Building full-size bases. Match timer paused.");
      }catch(Exception ex){cancelForts(s,ex);}
    }
    void cancelForts(Store<EntityStore> s,Exception ex){
      ex.printStackTrace();abortStart(s,"Base placement: "+startReason(ex));
    }
    void abortStart(Store<EntityStore> s,String reason){
      live=false;status="Start cancelled: "+reason;
      for(var player:s.getExternalData().getWorld().getPlayerRefs())
        if(team.containsKey(player.getUuid())||player.getUuid().equals(host))chat(player,status,"#ff8989");
      finish(s,true);
    }
    void announceStart(Store<EntityStore> s){
      if(playerBases){say(s,grace>0?"Both flags placed! Preparation begins.":"Both flags placed! Get ready!");if(grace>0)broadcast(s,"Prepare");}
      else if(grace>0)say(s,"Capture the flag! First to "+target);else status="Get ready!";
    }
    void buildTick(Store<EntityStore> s,float dt){
      try{
        var w=s.getExternalData().getWorld();int previous=structure.cursor;
        if(!structure.step(this,w,dt)){
          if(structure.cursor/4096!=previous/4096)status="Building bases: "+(100*structure.cursor/Math.max(1,structure.edits.size()))+"%";
          return;
        }
        for(int i=0;i<2;i++){
          if((i==0?fort:blueFort)==0)continue;
          var h=f[i].home;
          if(!standingRoom(w,h.x,h.y,h.z))throw new IllegalStateException(names[i]+" flag platform obstructed.");
        }
        spawn.addAll(team.keySet());structure.building=false;markerPulse=0;saveIn=0;
        checkpointFile(active(w));announceStart(s);
      }catch(Exception ex){cancelForts(s,ex);}
    }
    void clearForts(World w) {
      undoForts(w);
      for (var c : placed)
        if (block(w, c.x, c.y, c.z) == c.type) put(w, c, plants.getOrDefault(c, 0));
      plants.clear();
      placed.clear();
    }

    boolean eligibleTarget(int side, UUID id, boolean healing) {
      return team.containsKey(id) && ally(side, id) == healing && !waiting.containsKey(id);
    }

    boolean protectSummon(int side, UUID attacker) {
      return !eligibleTarget(side, attacker, false);
    }

    boolean ally(int side, UUID id) {
      return Objects.equals(team.get(id), side);
    }

    // 0.8.3 only allocates override memory for roles that declare that action.
    boolean align(Store<EntityStore> s, Ref<EntityStore> ref, int side) {
      try {
        var ai = s.getComponent(ref, WorldSupport.getComponentType());
        if (ai == null) return false;
        var mem = WorldSupport.class.getDeclaredField("attitudeOverrideMemory");
        mem.setAccessible(true);
        if (mem.get(ai) == null)
          mem.set(ai, new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>());
        for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
          var r = p.getReference();
          if (r == null || !r.isValid()) continue;
          var id = p.getUuid();
          ai.overrideAttitude(
              r,
              ally(side, id)
                  ? Attitude.FRIENDLY
                  : eligibleTarget(side, id, false) ? Attitude.HOSTILE : Attitude.IGNORE,
              2.0);
        }
        var here = s.getComponent(ref, TransformComponent.getComponentType());
        if (here != null) {
          var near = new ArrayList<Ref<EntityStore>>();
          s.getResource(EntityModule.get().getEntitySpatialResourceType())
              .getSpatialStructure()
              .collect(here.getPosition(), 28, near);
          for (var mob : near) {
            if (!mob.isValid()
                || mob.equals(ref)
                || s.getComponent(mob, DeathComponent.getComponentType()) != null) continue;
            var npc = s.getComponent(mob, NPCComponent.getComponentType());
            if (npc == null) continue;
            var brain = s.getComponent(mob, WorldSupport.getComponentType());
            String role = npc.getRoleName();
            if ((brain != null && brain.getDefaultPlayerAttitude() == Attitude.HOSTILE)
                || (role != null && role.toLowerCase(Locale.ROOT).contains("bear")))
              ai.overrideAttitude(mob, Attitude.HOSTILE, 2);
          }
        }
        for (var e : echoes)
          if (e.skeleton() && e.deathAge==0 && e.ref.isValid() && !ref.equals(e.ref))
            ai.overrideAttitude(e.ref, side == e.side ? Attitude.FRIENDLY : Attitude.HOSTILE, 2.0);
        return true;
      } catch (ReflectiveOperationException | RuntimeException ex) {
        java.lang.System.err.println("[BobeCTF] Cannot set skeleton allegiance: " + ex);
        return false;
      }
    }

    void beacon(Store<EntityStore> s, Echo e, float dt) {
      var w = s.getExternalData().getWorld();
      e.ping -= dt;
      e.cool -= dt;
      if (e.ping <= 0) {
        e.ping = .22f;
        for (int i = 0; i < 5; i++) {
          double a = i * Math.PI * .4 + e.life;
          com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
              "Bobe_Ward_" + names[e.side],
              new Vector3d(e.pos).add(.42 * Math.cos(a), .4, .42 * Math.sin(a)),
              s);
        }
      }
      if (e.cool > 0) return;
      e.cool = .8f;
      for (var p : w.getPlayerRefs()) {
        if (!eligibleTarget(e.side, p.getUuid(), true)) continue;
        var r = p.getReference();
        if (r == null
            || !r.isValid()
            || s.getComponent(r, DeathComponent.getComponentType()) != null) continue;
        var t = s.getComponent(r, TransformComponent.getComponentType());
        if (t == null || t.getPosition().distance(e.pos) > 5) continue;
        var stats = s.getComponent(r, EntityStatMap.getComponentType());
        int hp =
            com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
                .getHealth();
        if (stats != null && stats.get(hp) != null)
          stats.addStatValue(hp, stats.get(hp).getMax() * .04f);
      }
    }

    UUID host;
    String hostName = "";
    int step;
    static final int[] route = {0,1,2,12,3,4,5,6,7,8,9,10,14,13,11};
    static final String[] sections = {
      "Terrain rules",
      "Teams",
      "Match rules",
      "Flag tracking",
      "Team chest",
      "Banned items",
      "Starting kit",
      "Grace period",
      "Capture goal",
      "Flag reset",
      "Arena Boundary",
      "Ready Check",
      "Death drops", "Place Flags", "Prebuilt Bases"
    };
    final Map<Integer, Object> checksDone = new HashMap<>();

    boolean skipSection(int n) {
      return adventure && n == 4;
    }

    Object choiceStamp(int n) {
      return switch (n) {
        case 0 -> adventure;
        case 1 -> List.of(choice, bands, enemyNames, voiceMode);
        case 2 -> List.of(friendly, autoReturn, protectedArena);
        case 3 -> List.of(tracking,flagBeams);
        case 4 -> supply != null;
        case 5 -> Set.copyOf(bans);
        case 6 ->
            List.of(
                Map.copyOf(kit),
                List.copyOf(specials),
                decoyCount,
                kitName,
                template == null ? "" : template,
                Map.copyOf(startingItems()));
        case 7 -> List.of(grace, explore);
        case 8 -> target;
        case 9 -> speed;
        case 10 -> Arrays.asList(width,center);
        case 14 -> Arrays.asList(fort,blueFort,removeBases);
        case 13 -> playerBases?List.of(true,scoutSeconds,fromCenter()):Arrays.asList(range, f[0].home, f[1].home, spawnAt[0], spawnAt[1]);
        case 12 -> loss;
        default -> throw new IllegalArgumentException();
      };
    }

    void reviewChanges() {
      checksDone
          .entrySet()
          .removeIf(
              e ->
                  skipSection(e.getKey())
                      || e.getKey()==13 && loadedStep()!=11 || !Objects.equals(e.getValue(), choiceStamp(e.getKey())));
    }

    void confirmSection(int n) {
      if (n != 11 && !skipSection(n) && (n != 13 || loadedStep() == 11))
        checksDone.put(n, choiceStamp(n));
    }

    void confirmSaved() {
      checksDone.clear();
      for (int n : route) confirmSection(n);
    }

    int unfinished() {
      reviewChanges();
      for (int n : route) if (n != 11 && !skipSection(n) && !checksDone.containsKey(n)) return n;
      return -1;
    }

    float menuClock;
    float absent;
    long epoch;

    boolean joinsOpen(){return !live&&host!=null&&absent==0;}
    boolean claim(UUID id, String name) {
      if (host != null) return false;
      host = id;
      hostName = name;
      absent = 0;
      epoch++;
      return true;
    }

    void release() {
      centreMarked = false;
      host = null;
      hostName = "";
      absent = 0;
      epoch++;
    }

    void check(World w, float dt) {
      if (!live && !team.isEmpty()) {
        lobbyCheck -= dt;
        if (lobbyCheck <= 0) {
          lobbyCheck = 1;
          var online = new HashSet<UUID>();
          for (var q : w.getPlayerRefs()) online.add(q.getUuid());
          ready.retainAll(online);
          team.keySet().retainAll(online);
        }
      }
      if (host == null) return;
      for (var q : w.getPlayerRefs())
        if (host.equals(q.getUuid())) {
          if (!op(q) && !q.hasPermission("bobe.host")) {
            release();
            return;
          }
          absent = 0;
          return;
        }
      absent += dt;
      if (absent >= 15) release();
    }

    void sound(PlayerRef p, String key) {
      var assets =
          com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap();
      int index = assets.getIndexOrDefault("SFX_Bobe_" + key, -1);
      if (index < 0) index = assets.getIndexOrDefault("SFX_UI_Button_Click", -1);
      if (index >= 0)
        com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent2dToPlayer(
            p,
            index,
            com.hypixel.hytale.protocol.SoundCategory.UI,
            key.equals("Click") ? .48f : .83f,
            1f);
    }

    void chestSound(PlayerRef p) {
      var assets = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap();
      int index = assets.getIndexOrDefault("SFX_Chest_Wooden_Open_Player", -1);
      if (index < 0) index = assets.getIndexOrDefault("SFX_Chest_Wooden_Open", -1);
      if (index >= 0)
        com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent2dToPlayer(
            p, index, com.hypixel.hytale.protocol.SoundCategory.UI, .9f, 1f);
    }

    void broadcast(Store<EntityStore> s, String key) {
      for (var p : s.getExternalData().getWorld().getPlayerRefs())
        if (team.containsKey(p.getUuid())) sound(p, key);
    }

    boolean friendly;
    Map<UUID, Float> waiting = new HashMap<>();
    Vector3d[] spawnAt = new Vector3d[2];

    boolean adventure = true, tracking = true, choice = true, playerBases, autoReturn;
    int preset;

    static boolean treeBlock(String id) {
      if (id == null) return true;
      String key = id.toLowerCase(Locale.ROOT);
      return key.contains("leaves")
          || key.contains("leaf")
          || key.contains("foliage")
          || key.contains("branch")
          || key.contains("trunk")
          || key.contains("canopy")
          || key.contains("wood_")
          || key.contains("_wood")
          || key.contains("tree_")
          || key.contains("_tree")
          || key.contains("_log")
          || key.startsWith("log_")
          || key.contains("roots")
          || key.contains("bark")
          || key.contains("sapling");
    }

    boolean openFlagSite(World w, double x, double y, double z) {
      if (!standingRoom(w, x, y, z)) return false;
      for (int dx = -1; dx <= 1; dx++)
        for (int dz = -1; dz <= 1; dz++)
          for (int dy = -1; dy <= 6; dy++) {
            int n = block(w, x + dx, y + dy, z + dz);
            if (n < 0) return false;
            if (n == 0) continue;
            var type = BlockType.getAssetMap().getAsset(n);
            if (type == null || treeBlock(type.getId())) return false;
            if (dx == 0 && dz == 0 && (dy == -1 ? !type.isCubeDrawType() : !pass(w, x, y + dy, z)))
              return false;
          }
      return true;
    }

    boolean withinSearch(Vector3d c,double x,double z){return Math.hypot(x-c.x,z-c.z)<=reach();}
    int randomSeparation(){return Math.max(minimumGap(),reach()/2);}
    boolean roll(World w,Vector3d c,List<Vector3d> pool){
      var red=f[0].home;var blue=f[1].home;var spawns=spawnAt;
      boolean accepted=false;
      try{
        int tries=bare()?1:6;
        for(int i=0;i<tries;i++){
          int required=randomSeparation();
          if(!(draw(pool,Math.max(required,(int)(reach()*.9)))||draw(pool,required)))return false;
          if(!bare())try{Forts.prepare(this,w);}catch(java.io.IOException|IllegalArgumentException|IllegalStateException ex){
            pool.remove(ex.getMessage()!=null&&ex.getMessage().startsWith("Blue ")?f[1].home:f[0].home);
            f[0].home=red;f[1].home=blue;continue;
          }
          accepted=true;clearFlagSearchCache();return true;
        }return false;
      }finally{if(!accepted){f[0].home=red;f[1].home=blue;spawnAt=spawns;}}
    }
    int requestSearchChunks(World w, Vector3d c) {
      int pendingCount=pendingFlagChunks.size()+pendingSurfaceSections.size();
      if (pendingCount>0) return -pendingCount;
      if (requestedFlagChunks.size() >= 64) return 0;
      var store = w.getChunkStore();
      var requested = new HashSet<Long>();
      var rng = java.util.concurrent.ThreadLocalRandom.current();
      int max = reach();
      for (int i = 0; i < 64 && requested.size() < 4; i++) {
        double a = rng.nextDouble(Math.PI * 2);
        double d = max * Math.sqrt(rng.nextDouble());
        int cx = (int) Math.floor((c.x + Math.sin(a) * d) / 32.0);
        int cz = (int) Math.floor((c.z + Math.cos(a) * d) / 32.0);
        long index = ChunkUtil.indexChunk(cx, cz);
        if (!requestedFlagChunks.contains(index)) {
          requested.add(index);
          requestedFlagChunkCoords.put(index,new int[]{cx,cz});
        }
      }
      for (long index : requested) {
        requestedFlagChunks.add(index);
        pendingFlagChunks.add(index);
        store.getChunkReferenceAsync(index, 36).whenCompleteAsync((ref, error) -> {
          pendingFlagChunks.remove(index);
          if (error == null && ref != null && ref.isValid() && requestedFlagChunkCoords.containsKey(index)) {
            holdFlagChunk(index,ref);
            readyFlagChunks.add(index);
          }
          else {
            requestedFlagChunks.remove(index);
            requestedFlagChunkCoords.remove(index);
          }
        }, w);
      }
      return requested.size();
    }

    boolean hasFluidAt(World w,int x,int y,int z){
      if(y<0||y>=320)return false;
      var ref=w.getChunkStore().getChunkSectionReferenceAtBlock(x,y,z);
      if(ref==null||!ref.isValid())return false;
      var fluid=ref.getStore().getComponent(ref,com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection.getComponentType());
      return fluid!=null&&fluid.getFluidId(x&31,y&31,z&31)!=0;
    }

    Vector3d surfaceFlagSite(World w,double x,double z){

      int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
      var grid=w.getChunkStore();
      var chunk=grid.getChunkReference(ChunkUtil.indexChunk(bx>>5,bz>>5));
      if(chunk==null||!chunk.isValid())return null;
      var column=grid.getStore().getComponent(chunk,HeightmapColumn.getComponentType());
      if(column==null)return null;
      int top=column.getCollisionHeight(bx&31,bz&31);
      if(top<0||top>=320)return null;
      for(int y=Math.min(319,top+1);y>=Math.max(0,top-16);y--)
        if(floor(w,bx+.5,y,bz+.5)&&pass(w,bx+.5,y+1,bz+.5)){
          var site=new Vector3d(bx+.5,y+1,bz+.5);
          for(int fy=(int)site.y;fy<Math.min(320,(int)site.y+7);fy++)
            if(hasFluidAt(w,bx,fy,bz))return null;
          return openFlagSite(w,site.x,site.y,site.z)?site:null;
        }
      return null;
    }

    void requestSurfaceSections(World w,int bx,int bz,int top,long key){
      if(surfaceCandidates.size()>=256||readySurfaceSections.contains(key)||!pendingSurfaceSections.add(key))return;
      surfaceCandidates.put(key,new int[]{bx,bz});
      var grid=w.getChunkStore();
      int low=Math.max(0,top-16)>>5, high=Math.min(319,top+7)>>5;
      var futures=new ArrayList<java.util.concurrent.CompletableFuture<Ref<com.hypixel.hytale.server.core.universe.world.storage.ChunkStore>>>();
      for(int section=low;section<=high;section++)
        futures.add(grid.getChunkSectionReferenceAtBlockAsync(bx,(section<<5)+16,bz,36));
      java.util.concurrent.CompletableFuture.allOf(futures.toArray(java.util.concurrent.CompletableFuture[]::new))
          .whenCompleteAsync((ignored,error)->{
            pendingSurfaceSections.remove(key);
            if(error==null&&surfaceCandidates.containsKey(key)&&futures.stream().allMatch(f->{var ref=f.getNow(null);return ref!=null&&ref.isValid();}))
              readySurfaceSections.add(key);
          },w);
    }

    List<Vector3d> search(World w, Vector3d c) {
      var out = new ArrayList<Vector3d>();
      var rng = java.util.concurrent.ThreadLocalRandom.current();
      var chunks = new ArrayList<>(readyFlagChunks);
      Collections.shuffle(chunks);
      for (long index : chunks) {
        int[] pos = requestedFlagChunkCoords.get(index);
        if (pos == null) continue;
        var chunk=w.getChunkStore().getChunkReference(index);
        var column=chunk==null||!chunk.isValid()?null:w.getChunkStore().getStore().getComponent(chunk,HeightmapColumn.getComponentType());
        if(column==null)continue;
        for (int sample = 0; sample < 8 && surfaceCandidates.size() < 256; sample++) {
          int bx=(pos[0]<<5)+2+rng.nextInt(28),bz=(pos[1]<<5)+2+rng.nextInt(28);
          double x=bx+.5,z=bz+.5;
          if(!withinSearch(c,x,z)||!inside(x,z,1))continue;
          int top=column.getCollisionHeight(bx&31,bz&31);
          if(top<0||top>=320)continue;
          long key=(((long)bx)<<32)^(bz&0xffffffffL);
          requestSurfaceSections(w,bx,bz,top,key);
        }
        if(surfaceCandidates.size()>=256)break;
      }
      for(var entry:surfaceCandidates.entrySet()){
        if(!readySurfaceSections.contains(entry.getKey()))continue;
        int[] pos=entry.getValue();
        double x=pos[0]+.5,z=pos[1]+.5;
        if(!withinSearch(c,x,z)||!inside(x,z,1))continue;
        var site=surfaceFlagSite(w,x,z);
        if(site!=null&&fits(site))out.add(site);
        if(out.size()>=256)break;
      }
      return out;
    }

    boolean draw(List<Vector3d> pool, double min) {
      var pairs = new ArrayList<Vector3d[]>();
      for (var x : pool)
        for (var y : pool)
          if (fits(0,x)
              && fits(1,y) && Forts.separate(fort,blueFort,x,y)
              && flat(x, y) >= min
              && !(x.equals(f[0].home) && y.equals(f[1].home))) pairs.add(new Vector3d[] {x, y});
      if (pairs.isEmpty()) return false;
      var pair = pairs.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(pairs.size()));
      for (int j = 0; j < 2; j++) f[j].home = new Vector3d(pair[j]);
      spawnAt = new Vector3d[2];
      return true;
    }

    Map<String, Integer> kit = new LinkedHashMap<>();
    Set<String> bans = new HashSet<>();
    Set<UUID> defend = new HashSet<>(), recalled = new HashSet<>(), issue = new HashSet<>();
    Map<UUID, Float> warnings = new HashMap<>(), travel = new HashMap<>(), slow = new HashMap<>();
    Map<UUID, Vector3d> origin = new HashMap<>();
    float drain;
    String result = "No completed rounds";

    final Map<UUID, Long> miningNotices = new HashMap<>();

    String miningRestriction(UUID id, int x, int y, int z) {
      if(visitorBlock(id,x+.5,z+.5))return "Visitor restrictions: spectators cannot mine.";
      if (!live || !team.containsKey(id)) return null;
      if (adventure) return "Mining is disabled on Locked Terrain.";
      if (waiting.containsKey(id)) return "Wait until you respawn to mine.";
      if (!inside(x + .5, z + .5, 0)) return "That block is outside the CTF arena.";
      return flagProtected(x + .5, y + .5, z + .5)
          ? "Within the six-block flag protection area."
          : null;
    }

    boolean flagProtected(double x, double y, double z) {
      for (Flag a : f)
        if (a.home != null && Math.abs(x - a.home.x) <= 6
            && Math.abs(z - a.home.z) <= 6
            && Math.abs(y - a.home.y) <= 2) return true;
      return false;
    }

    boolean protect(UUID id, double x, double y, double z) {
      return visitorBlock(id,x,z) || live && team.containsKey(id) && (!inside(x,z,0) || adventure
          || waiting.containsKey(id) || flagProtected(x,y,z));
    }

    String slot(Store<EntityStore> s, Ref<EntityStore> r) {
      var h = s.getComponent(r, InventoryComponent.Hotbar.getComponentType());
      var v = h == null ? null : h.getActiveItem();
      return ItemStack.isEmpty(v) ? null : v.getItemId();
    }

    void loans(Store<EntityStore> s, PlayerRef p, boolean give) {
      var r = p.getReference();
      var inv = s.getComponent(r, InventoryComponent.Hotbar.getComponentType());
      if (inv == null) return;
      var parts =
          List.of(
              InventoryComponent.Hotbar.getComponentType(),
              InventoryComponent.Storage.getComponentType(),
              InventoryComponent.Utility.getComponentType(),
              InventoryComponent.Armor.getComponentType(),
              InventoryComponent.Backpack.getComponentType(),
              InventoryComponent.Tool.getComponentType(),
              InventoryComponent.AbilitySlots.getComponentType(),
              InventoryComponent.RuneBag.getComponentType());
      for (var part : parts) {
        InventoryComponent component = s.getComponent(r, part);
        if (component == null) continue;
        var box = component.getInventory();
        if (box == null) continue;
        for (short j = 0; j < box.getCapacity(); j++) {
          var v = box.getItemStack(j);
          if (!ItemStack.isEmpty(v)
              && "loan".equals(v.getFromMetadataOrNull("BobeCTF", Codec.STRING)))
            box.removeItemStackFromSlot(j);
        }
      }
      var grantBoxes=Vault.boxes(s,p);
      var armour=grantBoxes.get("armor");
      if (give && template != null) {
        grantTemplate(s, p);
        // Honour saved equipped pieces first, then fill open slots from the saved bags.
        var boxes=Vault.boxes(s,p);
        for(String part:List.of("hotbar","storage","backpack")){
          var box=boxes.get(part);if(box==null)continue;
          for(short j=0;j<box.getCapacity();j++){
            var v=box.getItemStack(j);if(ItemStack.isEmpty(v)||v.getQuantity()!=1)continue;
            if(equip(armour,armourSlot(v.getItemId()),v))box.removeItemStackFromSlot(j,false);
          }
        }
      }
      if (give)
        for (var entry : extras().entrySet().stream().sorted(Comparator.comparingInt(pair->armourSlot(pair.getKey())>=0?0:1)).toList()) {
          var key = entry.getKey();
          if (bans.contains(key) || Item.getAssetMap().getAsset(key) == null) continue;
          int amount = entry.getValue();
          while (amount > 0) {
            int qty = Math.min(amount, Math.max(1, Item.getAssetMap().getAsset(key).getMaxStack()));
            var stack = kitStack(new ItemStack(key,qty));
            if(qty==1&&equip(armour,armourSlot(key),stack)){amount--;continue;}
            var left=stack;
            for(String part:grantOrder(key)){
              var bag=grantBoxes.get(part);
              if(bag!=null)left=bag.addItemStack(left).getRemainder();
              if(ItemStack.isEmpty(left))break;
            }
            if (!ItemStack.isEmpty(left)) {
              p.sendMessage(Message.raw("CTF: inventory full; could not fit all of "+key));
              break;
            }
            amount -= qty;
          }
        }
    }

    void pace(Store<EntityStore> s, PlayerRef p, boolean carry) {
      var id = p.getUuid();
      var r = p.getReference();
      var m = s.getComponent(r, MovementManager.getComponentType());
      if (m == null || m.getSettings() == null) return;
      var cfg = m.getSettings();
      if (carry && !slow.containsKey(id)) {
        slow.put(id, cfg.baseSpeed);
        cfg.baseSpeed *= .85f;
        m.update(p.getPacketHandler());
      } else if (!carry && slow.containsKey(id)) {
        float original = slow.remove(id);
        if (Math.abs(cfg.baseSpeed - original * .85f) < .001) {
          cfg.baseSpeed = original;
          m.update(p.getPacketHandler());
        }
      }
    }

    Properties settings() {
      Properties a = new Properties();
      if (supply != null) a.setProperty("supply", supply);
      a.setProperty("scoutSeconds",""+scoutSeconds);a.setProperty("centerStart",""+centerStart);
      a.setProperty("deathLoss", "" + loss);
      a.setProperty("width", "" + width);
      a.setProperty("range", "" + range);
      a.setProperty("fort", "" + fort);
      a.setProperty("blueFort", "" + blueFort);
      if (center != null) a.setProperty("center", xyz(center));
      a.setProperty("specials", String.join(",", specials));
      a.setProperty("label", presetName);
      a.setProperty("enemyNames",Boolean.toString(enemyNames));
      a.setProperty("voiceMode", voiceMode);
      a.setProperty("removeBases",Boolean.toString(removeBases));
      a.setProperty("flagBeams",Boolean.toString(flagBeams));
      a.setProperty("bands", "" + bands);
      if (template != null) {
        a.setProperty("customName", kitName);
        a.setProperty("customData", template.toJson(Vault.json));
      }
      a.setProperty("echo", String.valueOf(decoys));
      a.setProperty("decoyCount", "" + decoyCount);
      a.setProperty("protectedArena",Boolean.toString(protectedArena));
      a.setProperty("friendly", String.valueOf(friendly));
      a.setProperty("spread", "" + spread);
      for (int j = 0; j < 2; j++)
        if (spawnAt[j] != null) a.setProperty("spawn" + j, xyz(spawnAt[j]));
      a.setProperty(
          "options",
          target
              + ","
              + speed
              + ","
              + grace
              + ","
              + explore
              + ","
              + adventure
              + ","
              + tracking
              + ","
              + choice
              + ","
              + playerBases
              + ","
              + autoReturn);
      for (int i = 0; i < 2; i++) if (f[i].home != null) a.setProperty("base" + i, xyz(f[i].home));
      for (var e : kit.entrySet()) a.setProperty("kit." + e.getKey(), e.getValue().toString());
      for (var key : bans) a.setProperty("ban." + key, "1");
      return a;
    }

    void save(World w) throws Exception {
      var a = settings();
      var path = w.getSavePath().resolve("BobeCTF-" + preset + ".properties");
      var tmp = path.resolveSibling(path.getFileName() + ".tmp");
      try (var out = java.nio.file.Files.newOutputStream(tmp)) {
        a.store(out, "BOBE CTF");
      }
      java.nio.file.Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    String xyz(Vector3d v) {
      return v.x + "," + v.y + "," + v.z;
    }

    Vector3d vec(String text) {
      if (text == null) return null;
      var x = text.split(",");
      var v =
          new Vector3d(
              Double.parseDouble(x[0]), Double.parseDouble(x[1]), Double.parseDouble(x[2]));
      if (!v.isFinite()) throw new IllegalArgumentException();
      return v;
    }

    void load(World w) throws Exception {
      Properties a = new Properties();
      try (var in =
          java.nio.file.Files.newInputStream(
              w.getSavePath().resolve("BobeCTF-" + preset + ".properties"))) {
        a.load(in);
      }
      readSettings(a);
      presetName = presetLabel(w, preset);
    }

    void readSettings(Properties a) {
      var o = a.getProperty("options").split(",");
      Game g = new Game();
      g.target = Integer.parseInt(o[0]);
      g.speed = Integer.parseInt(o[1]);
      g.grace = Integer.parseInt(o[2]);
      if (g.speed < 0
          || g.speed > 4
          || g.target < 1
          || g.target > 20
          || g.grace < 0
          || g.grace > 3600
          || o.length != 9) throw new IllegalArgumentException();
      for (int i = 0; i < 2; i++) g.f[i].home = vec(a.getProperty("base" + i));
      for (var k : a.stringPropertyNames()) {
        if (k.startsWith("kit."))
          g.kit.put(
              k.substring(4), Math.min(4096, Math.max(1, Integer.parseInt(a.getProperty(k)))));
        if (k.startsWith("ban.")) g.bans.add(k.substring(4));
      }
      for (int j = 0; j < 2; j++) g.spawnAt[j] = vec(a.getProperty("spawn" + j));
      spread = 24;
      spawnAt = g.spawnAt;
      loss = Math.clamp(Integer.parseInt(a.getProperty("deathLoss", "0")), 0, 100);
      int savedWidth = Integer.parseInt(a.getProperty("width", "0"));
      width = Arrays.stream(widths).anyMatch(v -> v == savedWidth) ? savedWidth : 6000000;
      range =
          Math.clamp(
              Integer.parseInt(a.getProperty("range", "" + maxRadius(width))),
              segment(0),
              maxRadius(width));
      fort = Workshop.valid(Integer.parseInt(a.getProperty("fort", "0")));
      blueFort = Workshop.valid(Integer.parseInt(a.getProperty("blueFort", "0")));
      center = vec(a.getProperty("center"));
      centreMarked = centreMarked && center != null;
      specials.clear();
      for (String key : a.getProperty("specials", "").split(","))
        if (Set.of("Bobe_Guard", "Bobe_Ranger", "Bobe_Beacon", "Bobe_BridgeEgg")
            .contains(key)) specials.add(key);
      supply = a.getProperty("supply") == null ? null : "Team chest";
      decoyCount =
          Math.clamp(
              Integer.parseInt(
                  a.getProperty(
                      "decoyCount", Boolean.parseBoolean(a.getProperty("echo")) ? "1" : "0")),
              0,
              64);
      decoys = decoyCount > 0;
      protectedArena=Boolean.parseBoolean(a.getProperty("protectedArena","true"));
      friendly = Boolean.parseBoolean(a.getProperty("friendly"));
      target = g.target;
      speed = g.speed;
      grace = g.grace == 0 ? 0 : Math.max(120, g.grace);
      f = g.f;
      kit = g.kit;
      template = null;
      kitName = "";
      if (a.containsKey("customData"))
        useKit(
            a.getProperty("customName"), org.bson.BsonDocument.parse(a.getProperty("customData")));
      if (template != null) g.kit.forEach((id, n) -> kit.merge(id, n, Math::max));
      bans = g.bans;
      enemyNames=Boolean.parseBoolean(a.getProperty("enemyNames","false"));
      voiceMode=validVoiceMode(a.getProperty("voiceMode", "TEAM"));
      removeBases=Boolean.parseBoolean(a.getProperty("removeBases","false"));
      flagBeams=Boolean.parseBoolean(a.getProperty("flagBeams","true"));
      bands = Boolean.parseBoolean(a.getProperty("bands", "true"));
      explore = Boolean.parseBoolean(o[3]);
      adventure = Boolean.parseBoolean(o[4]);
      tracking = Boolean.parseBoolean(o[5]);
      choice = Boolean.parseBoolean(o[6]);
      playerBases = Boolean.parseBoolean(o[7]);
      scoutSeconds=placementTime(Integer.parseInt(a.getProperty("scoutSeconds","120")));
      centerStart=Boolean.parseBoolean(a.getProperty("centerStart","true"));
      autoReturn = Boolean.parseBoolean(o[8]);
    }

    String compass(Vector3d a, Vector3d b) {
      if (a == null) return "";
      double x = b.x - a.x, z = b.z - a.z;
      String[] dirs = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
      return dirs[Math.floorMod((int) Math.round(Math.atan2(z, x) * 4 / Math.PI), 8)]
          + "  "
          + (Math.abs(b.y - a.y) > 3 ? (b.y > a.y ? "up " : "down ") : "");
    }

    boolean explore = true;

    static int dropCount(int quantity, int rate) {
      return quantity <= 0 || rate <= 0
          ? 0
          : Math.max(1, (int) ((long) quantity * Math.min(100, rate) / 100));
    }

    int loss = 0;
    int speed = 1, grace = 120;
    int[] resetTime = {30, 80, 150, 300, 600}, limit = {105, 150, 180, 210, 240};
    float split, best;
    float elapsed, delay, held, pulse, lock;
    boolean duel;
    float[] pool = new float[2];
    Map<UUID, Float> health = new HashMap<>();
    Map<UUID, String> roster = new HashMap<>();
    // Captures, assists, kills, deaths. Only the most recent hit per attacker matters.
    Map<UUID, int[]> stats = new HashMap<>();
    final Map<UUID,Map<UUID,Long>> hits=new HashMap<>();
    void hit(UUID victim,UUID attacker,long now){
      if(!team.containsKey(victim)||!team.containsKey(attacker)||team.get(victim).equals(team.get(attacker))||waiting.containsKey(victim)||waiting.containsKey(attacker))return;
      hits.computeIfAbsent(victim,k->new HashMap<>()).put(attacker,now);
    }
    void elimination(UUID victim,UUID killer,long now){
      var recent=hits.remove(victim);
      if(killer==null||!team.containsKey(killer)||team.get(killer).equals(team.get(victim)))return;
      stats.get(killer)[2]++;
      if(recent==null)return;
      recent.forEach((id,time)->{
        if(!id.equals(killer)&&team.get(killer).equals(team.get(id))&&now-time<=10_000_000_000L)stats.get(id)[1]++;
      });
    }
    Set<UUID> dead = new HashSet<>();

    float saveIn;
    String savedKey = "";
    Map<UUID, Long> protection = new HashMap<>();
    Set<UUID> healedLater = new HashSet<>();

    boolean shielded(UUID id) {
      return protection.getOrDefault(id, 0L) > java.lang.System.currentTimeMillis();
    }

    void recoverHealth(Store<EntityStore> s, PlayerRef p) {
      var ref = p.getReference();
      if (ref == null
          || !ref.isValid()
          || s.getComponent(ref, DeathComponent.getComponentType()) != null) return;
      var map = s.getComponent(ref, EntityStatMap.getComponentType());
      int key =
          com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
              .getHealth();
      if (map != null && map.get(key) != null) {
        map.setStatValue(key, map.get(key).getMax());
        healedLater.remove(p.getUuid());
        protection.put(p.getUuid(), java.lang.System.currentTimeMillis() + 10000);
      }
    }

    Properties snapshotRound() {
      Properties a = settings();
      if(structure!=null)a.setProperty("fullBase",constructing()?"building":"ready");
      if(scouting){a.setProperty("scoutLeft",""+scoutLeft);for(int i=0;i<2;i++){
          a.setProperty("bearer" + i, bearers[i].toString());
          if (validTrail[i] != null) a.setProperty("trail" + i, xyz(validTrail[i]));
          if (fallback[i] != null) a.setProperty("fallback" + i, xyz(fallback[i].at));
      }}
      a.setProperty("round", round);
      a.setProperty("winDelay",Float.toString(winDelay));
      priorDeaths.forEach((id,ids)->a.setProperty("priorDeaths."+id,String.join(",",ids)));
      if (host != null) {
        a.setProperty("host", host.toString());
        a.setProperty("hostName", hostName);
      }
      a.setProperty(
          "timing",
          delay + "," + elapsed + "," + held + "," + lock + "," + split + "," + best + "," + drain);
      a.setProperty("statVersion","assists");
      a.setProperty("duel", "" + duel);
      for (int i = 0; i < 2; i++) {
        var flag = f[i];
        a.setProperty("score" + i, "" + score[i]);
        a.setProperty("pool" + i, "" + pool[i]);
        a.setProperty("age" + i, "" + flag.age);
        a.setProperty("cool" + i, "" + flag.cool);
        if (flag.drop != null) a.setProperty("drop" + i, xyz(flag.drop));
        if (flag.carrier != null) a.setProperty("carrier" + i, flag.carrier.toString());
      }
      for (var id : team.keySet()) {
        var v = stats.get(id);
        a.setProperty(
            "member." + id, team.get(id) + "," + v[0] + "," + v[1] + "," + v[2] + "," + v[3]);
        a.setProperty("name." + id, roster.getOrDefault(id, "Offline"));
        if (origin.containsKey(id)) a.setProperty("origin." + id, xyz(origin.get(id)));
        if (last.containsKey(id)) a.setProperty("last." + id, xyz(last.get(id)));
        if (recalled.contains(id)) a.setProperty("recalled." + id, "1");
        if (waiting.containsKey(id)) a.setProperty("wait." + id, "" + waiting.get(id));
        if (issue.contains(id)) a.setProperty("issue." + id, "1");
        if (spawn.contains(id)) a.setProperty("spawn." + id, "1");
        if (charges.containsKey(id)) a.setProperty("charges." + id, "" + charges.get(id));
        if (pendingTools.containsKey(id))
          a.setProperty("pending." + id, String.join(",", pendingTools.get(id)));
        if (builders.contains(id)) a.setProperty("builder." + id, "1");
      }
      for (var entry : chests.entrySet())
        a.setProperty(
            "teamBox." + entry.getKey(),
            Vault.capture(Map.of("storage", entry.getValue()))
                .append("hotbar", new org.bson.BsonDocument())
                .toJson(Vault.json));
      int j = 0;
      for (var c : placed)
        a.setProperty(
            "built." + j++,
            c.x + "," + c.y + "," + c.z + "," + c.type + "," + plants.getOrDefault(c, 0));
      return a;
    }

    void resume(Properties a) {
      readSettings(a);
      presetName = a.getProperty("label", "");
      round = UUID.fromString(a.getProperty("round")).toString();
      winDelay=Float.parseFloat(a.getProperty("winDelay","0"));
      priorDeaths.clear();
      for(String key:a.stringPropertyNames())if(key.startsWith("priorDeaths."))
        priorDeaths.put(UUID.fromString(key.substring(12)),new HashSet<>(Arrays.asList(a.getProperty(key).split(","))));
      if (a.containsKey("host")) {
        host = UUID.fromString(a.getProperty("host"));
        hostName = a.getProperty("hostName", "");
      }
      for (var k : a.stringPropertyNames())
        if (k.startsWith("member.")) {
          var id = UUID.fromString(k.substring(7));
          var v = a.getProperty(k).split(",");
          int side = Integer.parseInt(v[0]);
          if (side < 0 || side > 1) throw new IllegalArgumentException();
          team.put(id, side);
          stats.put(
              id,
              new int[] {
                Integer.parseInt(v[1]),
                "assists".equals(a.getProperty("statVersion"))?Integer.parseInt(v[2]):0,
                Integer.parseInt(v[3]),
                Integer.parseInt(v[4])
              });
          roster.put(id, a.getProperty("name." + id, "Offline"));
          if (a.containsKey("last." + id)) last.put(id, vec(a.getProperty("last." + id)));
          if (a.containsKey("origin." + id)) origin.put(id, vec(a.getProperty("origin." + id)));
          if (a.containsKey("recalled." + id)) recalled.add(id);
          if (a.containsKey("issue." + id)) {
            issue.add(id);
            fresh.add(id);
          }
          if (a.containsKey("spawn." + id)) spawn.add(id);
          if (a.containsKey("wait." + id)) {
            waiting.put(id, Float.parseFloat(a.getProperty("wait." + id)));
            duration.put(id, 12f);
            spawn.add(id);
          }
          if (a.containsKey("builder." + id)) builders.add(id);
          if (a.containsKey("charges." + id))
            charges.put(id, Integer.parseInt(a.getProperty("charges." + id)));
          if (a.containsKey("pending." + id) && !a.getProperty("pending." + id).isEmpty())
            pendingTools.put(
                id,
                new ArrayList<>(
                    Arrays.stream(a.getProperty("pending." + id).split(","))
                        .filter(specials::contains)
                        .toList()));
          if (a.containsKey("box." + id)) {
            var box = new SimpleItemContainer((short) 54);
            Vault.restore(
                Map.of("storage", box), org.bson.BsonDocument.parse(a.getProperty("box." + id)));
            chests.put(team.get(id), box);
          }
        }
      for (int side = 0; side < 2; side++) {
        String data = a.getProperty("teamBox." + side);
        if (data != null) {
          var box = new SimpleItemContainer((short) 54);
          Vault.restore(Map.of("storage", box), org.bson.BsonDocument.parse(data));
          chests.put(side, box);
        }
      }
      for (var id : team.keySet())
        if (teamChest(id) != null) pendingChest.add(id);
        else if (!adventure && supply != null) builders.add(id);
      if (team.isEmpty()) throw new IllegalArgumentException();
      var t = a.getProperty("timing").split(",");
      delay = Float.parseFloat(t[0]);
      elapsed = Float.parseFloat(t[1]);
      held = Float.parseFloat(t[2]);
      lock = Float.parseFloat(t[3]);
      split = Float.parseFloat(t[4]);
      best = Float.parseFloat(t[5]);
      drain = Float.parseFloat(t[6]);
      duel = Boolean.parseBoolean(a.getProperty("duel"));
      scouting = playerBases && a.containsKey("scoutLeft");
      if(scouting){
        scoutLeft = Float.parseFloat(a.getProperty("scoutLeft"));
        for(int i=0;i<2;i++){
          bearers[i] = UUID.fromString(a.getProperty("bearer" + i));
          validTrail[i] = vec(a.getProperty("trail" + i));
          if (a.containsKey("fallback" + i))
            fallback[i] = new GroundSearch(vec(a.getProperty("fallback" + i)));
      }}
      for (int i = 0; i < 2; i++) {
        var flag = f[i];
        if (!scouting&&flag.home == null) throw new IllegalArgumentException();
        score[i] = Integer.parseInt(a.getProperty("score" + i));
        pool[i] = Float.parseFloat(a.getProperty("pool" + i));
        flag.age = Float.parseFloat(a.getProperty("age" + i));
        flag.cool = Float.parseFloat(a.getProperty("cool" + i));
        flag.drop = vec(a.getProperty("drop" + i));
        if (a.containsKey("carrier" + i))
          flag.carrier = UUID.fromString(a.getProperty("carrier" + i));
        flag.revision = java.lang.System.currentTimeMillis();
      }
      for (int j = 0; a.containsKey("built." + j); j++) {
        int[] b =
            Arrays.stream(a.getProperty("built." + j).split(","))
                .mapToInt(Integer::parseInt)
                .toArray();
        var c = new Cell(b[0], b[1], b[2], b[3]);
        placed.add(c);
        if (b[4] > 0) plants.put(c, b[4]);
      }
      live = true;
      status = "Resumed match";
    }

    static Path active(World w) {
      return w.getSavePath().resolve("BobeCTF/active.properties");
    }

    static Game open(World w) {
      Game game = new Game();
      var file = active(w);
      if (!Files.isRegularFile(file)) {
        if(Files.exists(Forts.file(w)))try{game.structure=Forts.read(w,null);}catch(Exception ex){ex.printStackTrace();}
        return game;
      }
      try (var in = Files.newInputStream(file)) {
        Properties a = new Properties();
        a.load(in);
        game.resume(a);
        if(a.containsKey("fullBase")){
          game.structure=Forts.read(w,game.round);
          game.structure.building="building".equals(a.getProperty("fullBase"));
        }
        for (var id : game.team.keySet())
          Vault.read(file.resolveSibling("pending").resolve(id + ".inv"));
        return game;
      } catch (Exception e) {
        java.lang.System.err.println(
            "[BobeCTF] Cannot resume. Recovering original inventories: " + e);
        try {
          Files.move(
              file, file.resolveSibling("failed.properties"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }
        var fallback=new Game();
        if(Files.exists(Forts.file(w)))try{fallback.structure=Forts.read(w,null);}catch(Exception err){err.printStackTrace();}
        return fallback;
      }
    }

    void checkpoint(World w, float dt) {
      if (!live) return;
      saveIn -= dt;
      String key =
          score[0]
              + ":"
              + score[1]
              + ":"
              + f[0].revision
              + ":"
              + f[1].revision
              + ":"
              + issue.size()
              + ":"
              + spawn.size();
      if (saveIn > 0 && key.equals(savedKey)) return;
      saveIn = 2;
      savedKey = key;
      try {
        checkpointFile(active(w));
      } catch (Exception ex) {
        java.lang.System.err.println("[BobeCTF] Checkpoint failed: " + ex);
      }
    }

    void checkpointFile(Path file) throws Exception {
      Files.createDirectories(file.getParent());
      var tmp = file.resolveSibling("active.tmp");
      try (var out = Files.newOutputStream(tmp)) {
        snapshotRound().store(out, "BOBE live round");
      }
      try {
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ex) {
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
      }
    }

    float winDelay;
    final Map<UUID,Set<String>> priorDeaths=new HashMap<>();
    // Sweep during play too: disconnected players may be unavailable at finish.
    void cleanDeaths(Store<EntityStore> s){
      World w=s.getExternalData().getWorld();
      for(var p:w.getPlayerRefs()){
        var id=p.getUuid();var r=p.getReference();
        if(!team.containsKey(id)||r==null||!r.isValid())continue;
        var pl=s.getComponent(r,Player.getComponentType());if(pl==null)continue;
        var data=pl.getPlayerConfigData().getPerWorldData(w.getName());
        var keep=priorDeaths.get(id);
        if(keep==null){keep=new HashSet<>();priorDeaths.put(id,keep);
          for(var m:data.getDeathPositions())keep.add(m.getMarkerId());
        }else for(var m:List.copyOf(data.getDeathPositions()))
          if(!keep.contains(m.getMarkerId()))data.removeLastDeath(m.getMarkerId());
      }
    }
    void begin() {
      priorDeaths.clear();winDelay=0;
      protection.clear();
      healedLater.clear();
      saveIn = 0;
      centreMarked = false;
      duration.clear();
      waiting.clear();
      echoes.clear();
      charges.clear();
      builders.clear();
      pendingChest.clear();
      chests.clear();
      pendingTools.clear();
      bridgeFlights.clear();
      teamChat.clear();
      for (var id : team.keySet()) pendingTools.put(id, new ArrayList<>(specials.stream().filter(x->!x.equals("Bobe_BridgeEgg")).toList()));
      for(int side=0;side<2;side++){
        int eggs=(int)specials.stream().filter(x->x.equals("Bobe_BridgeEgg")).count();
        var players=new ArrayList<UUID>();for(var id:team.keySet())if(team.get(id)==side)players.add(id);
        for(int i=0;i<eggs&&!players.isEmpty();i++){
          UUID recipient=players.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(players.size()));
          pendingTools.computeIfAbsent(recipient,k->new ArrayList<>()).add("Bobe_BridgeEgg");
        }
      }
      if (decoys && !bans.contains("Bobe_Decoy"))
        for (var id : team.keySet()) charges.put(id, decoyCount);
      if (!adventure && supply != null) {
        builders.addAll(team.keySet());
      }
      drain = 0;
      issue = new HashSet<>(team.keySet());
      fresh = new HashSet<>(team.keySet());
      origin.clear();
      travel.clear();
      warnings.clear();
      miningNotices.clear();
      recalled.clear();
      defend.clear();
      best = split = elapsed = held = pulse = lock = 0;
      delay = grace == 0 ? 5.1f : grace;
      duel = false;
      hits.clear();
      stats.clear();
      health.clear();
      roster.clear();
      dead.clear();
      last.clear();
      for (var id : team.keySet()) stats.put(id, new int[4]);
    }

    void drop(Store<EntityStore> s, int i, Vector3d pos) {
      Flag a = f[i];
      a.ground = 0;
      a.revision++;
      a.drop = new Vector3d(pos == null ? a.home : pos);
      a.carrier = null;
      a.cool = 2;
      say(s, names[i] + " flag dropped!");
    }

    Map<UUID, Integer> camera = new HashMap<>();
    Map<Integer, Ref<EntityStore>> anchors = new HashMap<>();
    Set<UUID> watching = new HashSet<>();
    Map<UUID, Set<PlayerRef>> concealed = new HashMap<>();

    void conceal(Store<EntityStore> s, UUID id) {
      for (var q : s.getExternalData().getWorld().getPlayerRefs())
        if (!id.equals(q.getUuid()) && !q.getHiddenPlayersManager().isPlayerHidden(id)) {
          q.getHiddenPlayersManager().hidePlayer(id);
          concealed.computeIfAbsent(id, k -> new HashSet<>()).add(q);
        }
    }

    void reveal(UUID id) {
      var viewers = concealed.remove(id);
      if (viewers != null) for (var q : viewers) q.getHiddenPlayersManager().showPlayer(id);
    }

    void unwatch(Store<EntityStore> s, PlayerRef p) {
      viewers.remove(p.getUuid());
      reveal(p.getUuid());
      camera.remove(p.getUuid());
      var ref = p.getReference();
      if (watching.remove(p.getUuid()) && ref != null && ref.isValid())
        s.tryRemoveComponent(ref, Spectating.getComponentType());
    }

    static int cycle(int n, int count) {
      return Math.floorMod(n + 1, count + 1) - 1;
    }

    void watch(Store<EntityStore> s, PlayerRef p) {
      var id = p.getUuid();
      var r = p.getReference();
      int side = team.get(id);
      var choices = new ArrayList<PlayerRef>();
      for (var q : s.getExternalData().getWorld().getPlayerRefs()) {
        var v = q.getReference();
        if (v != null
            && v.isValid()
            && !q.getUuid().equals(id)
            && ally(side, q.getUuid())
            && !waiting.containsKey(q.getUuid())
            && s.getComponent(v, DeathComponent.getComponentType()) == null
            && s.getComponent(v, Spectating.getComponentType()) == null) choices.add(q);
      }
      choices.sort(Comparator.comparing(PlayerRef::getUuid));
      int n = cycle(camera.getOrDefault(id, 0), choices.size());
      camera.put(id, n);
      Ref<EntityStore> target = null;
      if (n >= 0 && !choices.isEmpty()) target = choices.get(n % choices.size()).getReference();
      else {
        target = anchors.get(side);
        if (target == null || !target.isValid()) {
          var model = ModelAsset.getAssetMap().getAsset("Bobe_View");
          if (model != null) {
            var look = new Rotation3f();
            look.setPitch(-.55f);
            target =
                prop(
                    s,
                    new TransformComponent(new Vector3d(f[side].home).add(0, 5, 3), look),
                    Model.createScaledModel(model, 1));
            anchors.put(side, target);
          }
        }
      }
      var active = s.getComponent(r, Spectating.getComponentType());
      if (active == null || !Objects.equals(active.getTargetRef(), target))
        s.putComponent(
            r,
            Spectating.getComponentType(),
            target == null ? new Spectating() : new Spectating(target));
      viewers.put(id, s.getExternalData().getWorld());
      watching.add(id);
    }

    void clearFlagProps(Store<EntityStore> s) {
      for (int i = 0; i < 2; i++) {
        remove(s, standards.set(i, null));
        remove(s, feet.set(i, null));
        tilted[i] = false;
      }
      markerPulse = 0;
      modelFailed = false;
    }

    RoundView lastRound;
    void finish(Store<EntityStore> s){finish(s,false);}
    void finish(Store<EntityStore> s,boolean aborted) {
      for(var flight:bridgeFlights)remove(s,flight.ref);bridgeFlights.clear();
      live = false;
      cleanDeaths(s);priorDeaths.clear();winDelay=0;
      flashes.forEach((ref,light)->restoreFlash(s,ref,light));flashes.clear();
      scouting=false;unmask();if(!aborted)lastRound=roundView(this);
      clearFlagProps(s);
      try {
        Files.deleteIfExists(active(s.getExternalData().getWorld()));
      } catch (Exception e) {
        e.printStackTrace();
      }
      healedLater.addAll(team.keySet());
      for (var q : mapPlayers.values()) restoreMap(q);
      mapPlayers.clear();
      mapBefore.clear();
      for (var q : s.getExternalData().getWorld().getPlayerRefs()) unwatch(s, q);
      for (var a : anchors.values()) remove(s, a);
      anchors.clear();
      for (var id : new HashSet<>(concealed.keySet())) reveal(id);
      camera.clear();
      for (var id : watching) viewers.remove(id);
      watching.clear();
      bump.clear();
      duration.clear();
      waiting.clear();
      try {
        if(!shouldRestore(aborted))keepForts(s.getExternalData().getWorld());
        clearForts(s.getExternalData().getWorld());
      } catch (RuntimeException ex) {
        ex.printStackTrace();
        placed.clear();
      }
      for (var box : chests.values()) box.clear();
      chests.clear();
      terrainStep = false;
      for (var e : echoes) remove(s, e.ref);
      echoes.clear();
      syncBack(s, false);
      if(aborted){step=11;epoch++;}
      else{checksDone.clear();step=0;release();result=status;}
      ready.clear();
      {
        celebration = aborted?0:2;
        reveal = 0;
      }
      for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
        var r = p.getReference();
        if (r == null || !r.isValid()) continue;
        var pl = s.getComponent(r, Player.getComponentType());
        if (pl == null) continue;
        if (team.containsKey(p.getUuid())) {
          pace(s, p, false);
          if (s.getComponent(r, DeathComponent.getComponentType()) == null && !Vault.recover(s, p))
            p.sendMessage(
                Message.raw("CTF • Restore pending. Your inventory journal was retained."));
          recoverHealth(s, p);
          if ((aborted||autoReturn) && origin.containsKey(p.getUuid())) {
            var t = s.getComponent(r, TransformComponent.getComponentType());
            if (t != null)
              s.putComponent(
                  r,
                  Teleport.getComponentType(),
                  Teleport.createForPlayer(origin.get(p.getUuid()), t.getRotation()));
          }
        }
        var h = pl.getHudManager();
        if (h.getCustomHud("BobeCTF") != null) h.removeCustomHud(p, "BobeCTF");
      }
      if(aborted){hits.clear();return;}
      say(s,"RESULTS   |   Kills / Assists / Deaths / Captures / Points");
      for (var row : standings(this))
        say(s, row[1] + "   " + String.join(" / ", Arrays.copyOfRange(row, 2, 7)));
      clearRoster();
    }

    void clearRoster() {
      hits.clear();
      team.clear();
      ready.clear();
      epoch++;
    }

    boolean stalemateDue() {
      return held + .0005f >= (limit[speed] * 20 - 1) / 20f;
    }

    int poolMax(){int n=team.size();return n<=6?300:n<=10?450:n<=18?750:n<=25?1050:1500;}
    int opposingHealth(int side){return Math.max(0,(int)Math.ceil(pool[1-side]));}
    void showdown(Store<EntityStore> s, float dt, Map<UUID, Vector3d> now) {
      lock -= dt;
      if (!duel) {
        if (f[0].carrier != null && f[1].carrier != null) held += dt;
        else if (f[0].drop == null && f[1].drop == null) held = 0;
        if (!stalemateDue()) return;
        duel = true;
        drain = 0;
        held = 0;
        if (adventure) spawn.addAll(team.keySet());
        Arrays.fill(pool,poolMax());
        say(s, "STALEMATE! Damage opponents to drain their shared health. At zero, your flag returns.");
      }
      held += dt;
      if (held > 180) {
        if (held - dt <= 180) say(s, "Sudden death: both teams lose one point every 3s.");
        drain += dt;
        if (drain >= 3) {
          drain -= 3;
          pool[0]--;
          pool[1]--;
        }
      }
      if (f[0].carrier == null && f[0].drop == null || f[1].carrier == null && f[1].drop == null) {
        duel = false;
        held = 0;
        lock = 1.5f;
        return;
      }
      if (pool[0] <= 0 || pool[1] <= 0) {
        int win = pool[0] > pool[1] ? 0 : 1;
        boolean tie = pool[0] == pool[1];
        f[win].reset();
        if (tie) f[1 - win].reset();
        duel = false;
        held = 0;
        lock = 1.5f;
        say(
            s,
            tie
                ? "Draw: both flags returned."
                : names[win] + " wins stalemate! Their flag returns.");
      }
    }

    Vector3d location(Flag a) {
      return a.drop != null
          ? a.drop
          : a.carrier != null ? last.getOrDefault(a.carrier, a.home) : a.home;
    }

    String flag(int i) {
      return names[i] + " Flag   /   " + status(i);
    }

    String status(int i) {
      var a = f[i];
      return a.drop != null
          ? "Dropped  " + (int) Math.ceil(resetTime[speed] - a.age) + "s"
          : a.carrier != null ? roster.getOrDefault(a.carrier, "Carrier") : "Home";
    }

    Map<UUID, Float> duration = new HashMap<>();

    void draw(Store<EntityStore> s) {
      World w = s.getExternalData().getWorld();

      for (var p : w.getPlayerRefs()) {
        var id = p.getUuid();
        var r = p.getReference();
        if (r == null || !r.isValid()) continue;
        var pl = s.getComponent(r, Player.getComponentType());
        if (pl == null) continue;
        var h = pl.getHudManager();
        var old = h.getCustomHud("BobeCTF");
        if (!team.containsKey(id)) {
          if (old != null) h.removeCustomHud(p, "BobeCTF");
          continue;
        }
        Board b;
        if (old instanceof Board active) b = active;
        else {
          b = new Board(p);
          h.addCustomHud(p, b);
        }
        int i = team.get(id);
        var pos = last.get(id);
        if(scouting){
          var u=new UICommandBuilder();boolean done=f[i].home!=null;
          u.set(
              "#Match.Text",
              names[i] + " team   /   Place flags   /   " + (int) Math.ceil(scoutLeft) + "s");
          u.set("#R.Text","Red flag   /   "+(f[0].home==null?"Scouting":"Placed"));
          u.set("#B.Text","Blue flag   /   "+(f[1].home==null?"Scouting":"Placed"));
          u.set("#GoalBand.Visible", true);
          u.set(
              "#Goal.Text",
              done
                  ? "Wait near your flag"
                  : fallback[i]!=null?"Finding safe flag ground…": mayCarryStandard(id,i)
                      ? "Right-click ground to plant flag"
                      : "Bearer: " + roster.getOrDefault(bearers[i], "Teammate"));
          u.set("#TrackBand.Visible", true);
          u.set("#Track.Text", done ? "Waiting for both bases" : "/ctf   •   Teleport to teammate");
          b.update(false,u);continue;
        }
        String goal =
            waiting.containsKey(id)
                ? waiting.get(id) <= 0
                    ? "Respawning…"
                    : String.format(
                        Locale.ROOT, "Respawn %.1fs  •  Click to cycle", waiting.get(id))
                : delay > 0
                    ? (grace == 0 ? "Starting   /   " : "Prepare   /   ")
                        + (int) Math.ceil(delay)
                        + "s"
                    : "";
        var u = new UICommandBuilder();
        u.set(
            "#Match.Text",
            names[i]
                + " team   /   "
                + score[0]
                + " : "
                + score[1]
                + "   /   Goal "
                + target
                + String.format("   %02d:%02d", (int) elapsed / 60, (int) elapsed % 60));
        for (int n = 0; n < 2; n++) {
          String tag = n == 0 ? "#R" : "#B";
          var holder = f[n].carrier;
          String colour = n == 0 ? "#ffb2ad" : "#a6ddff";
          Message line = Message.raw(names[n] + " Flag   /   ").color(colour);
          String status = status(n);
          line.insert(
              Message.raw(status)
                  .color(holder == null ? colour : tint(team.getOrDefault(holder, 1 - n))));
          var at = location(f[n]);
          if (pos != null && at != null && (n == i || tracking || id.equals(holder)))
            line.insert(Message.raw("   •   " + Math.round(pos.distance(at)) + " m").color(colour));
          u.set(tag + ".TextSpans", line);
        }
        u.set("#GoalBand.Visible", !goal.isEmpty());
        u.set("#Goal.Text", goal);
        u.set("#Wait.Visible", waiting.containsKey(id));
        if (waiting.containsKey(id))
          for (int j = 0; j < 32; j++)
            u.set(
                "#Wait" + j + ".Visible",
                waiting.get(id) * 32 > j * duration.getOrDefault(id, 12f));
        u.set("#DuelPanel.Visible",duel);
        if(duel){
          int opponent=1-i,hp=opposingHealth(i),max=poolMax();
          u.set("#EnemyPool.TextSpans",Message.raw(names[opponent]+" team health    "+hp+" / "+max).color(tint(opponent)));
          for(int n=0;n<20;n++){
            boolean lit=n*max<hp*20;
            u.set("#DuelRed"+n+".Visible",lit&&opponent==0);
            u.set("#DuelBlue"+n+".Visible",lit&&opponent==1);
          }
          int left=Math.max(0,(int)Math.ceil(180-held));
          u.set("#DrainClock.Text",left==0?"Sudden death: both teams lose 1 HP / 3s":String.format(Locale.ROOT,"Sudden death in %d:%02d",left/60,left%60));
        }
        String track = winDelay>0 ? names[score[0]>=target?0:1]+" wins!" : duel?"":held > 0
                    ? "Stalemate in " + (int) Math.ceil(limit[speed] - held) + "s"
                    : travel.getOrDefault(id, -1f) > elapsed
                        ? "Pickup cooldown: " + (int) Math.ceil(travel.get(id) - elapsed) + "s"
                        : "";
        u.set("#TrackBand.Visible", !track.isEmpty());
        u.set("#Track.Text",track);
        for (int n = 0; n < 2; n++) {
          String tag = "#Timer" + n;
          var flag = f[n];
          u.set(tag + ".Visible", flag.drop != null);
          if (flag.drop != null) {
            float remaining = Math.max(0, resetTime[speed] - flag.age);
            u.set(
                tag + "Title.Text",
                names[n].toUpperCase() + " FLAG RETURNS   /   " + (int) Math.ceil(remaining) + "s");
            for (int j = 0; j < 30; j++)
              u.set(tag + "Fill" + j + ".Visible", remaining * 30 > j * resetTime[speed]);
          }
        }
        b.update(false, u);
      }
    }

    Flag[] f = {new Flag(), new Flag()};
    int[] score = new int[2];
    int target = 3;
    volatile boolean live;
    final Map<UUID, Integer> team = new java.util.concurrent.ConcurrentHashMap<>();
    volatile String voiceMode = "TEAM";

    String voiceLabel() {
      return switch (voiceMode) {
        case "ALL" -> "All";
        case "OFF" -> "Off";
        default -> "Team";
      };
    }

    boolean voiceRestricted() {
      return live && !"ALL".equals(voiceMode);
    }

    void cycleVoiceMode() {
      voiceMode = switch (voiceMode) {
        case "TEAM" -> "ALL";
        case "ALL" -> "OFF";
        default -> "TEAM";
      };
    }

    static String validVoiceMode(String mode) {
      return Set.of("TEAM", "ALL", "OFF").contains(mode) ? mode : "TEAM";
    }
    Map<UUID, Vector3d> last = new HashMap<>();
    Set<UUID> fresh = new HashSet<>();
    Set<UUID> spawn = new HashSet<>();
    String status = "Mark two bases at least 15 blocks apart.";

    static String eventSound(String key,String m,int side){
      boolean ours=m.startsWith(names[side]+" ");
      return switch(key){
        case "Take" -> m.endsWith(names[side]+" flag!")?"Take":"Steal";
        case "Drop" -> ours?"Recoverable":"Drop";
        case "Return" -> ours||m.startsWith("Draw")?"Return":"EnemyReturn";
        case "Score" -> ours?"Score":"Conceded";
        case "Win" -> ours?"Triumph":"Defeat";
        case "Duel" -> "Clash";
        case "Next" -> "Prepare";
        default -> key;
      };
    }
    void say(Store<EntityStore> s, String m) {
      status = m;
      for (var p : s.getExternalData().getWorld().getPlayerRefs())
        if (team.containsKey(p.getUuid())) {
          chat(
              p,
              m,
              m.contains("Red")
                  ? tint(0)
                  : m.contains("Blue")
                      ? tint(1)
                      : m.contains("STALEMATE")
                          ? "#ffac64"
                          : m.startsWith("Game starts!") ? "#77ebbd" : "#b8d6ff");
          String key =
              m.contains(" took the ")
                  ? "Take"
                  : m.contains("flag dropped")
                      ? "Drop"
                      : m.contains("returned")
                          ? "Return"
                          : m.contains(" scores!")
                              ? "Score"
                              : m.contains("wins!")
                                  ? "Win"
                                  : m.startsWith("STALEMATE") || m.startsWith("Sudden death")
                                      ? "Duel"
                                      : m.contains("stalemate!")
                                          ? "Return"
                                          : m.startsWith("Game starts!")
                                              ? "Start"
                                              : m.startsWith("Capture the flag!")
                                                  ? (grace == 0 ? "Start" : "Next")
                                                  : null;
          if (key != null) {
            sound(p, eventSound(key,m,team.get(p.getUuid())));
            splash(
                p,
                switch (key) {
                  case "Take" ->
                      m.endsWith(names[team.get(p.getUuid())] + " flag!")
                          ? "They have our flag!"
                          : "We have their flag!";
                  case "Return" ->
                      m.startsWith("Draw")
                          ? "Both flags returned"
                          : m.startsWith(names[team.get(p.getUuid())])
                              ? "Our flag is home!"
                              : "Their flag is home!";
                  case "Drop" ->
                      m.startsWith(names[team.get(p.getUuid())])
                          ? "They dropped our flag!"
                          : "We dropped their flag!";
                  case "Score" ->
                      m.startsWith(names[team.get(p.getUuid())]) ? "We scored!" : "They scored!";

                  case "Win" ->
                      m.startsWith(names[team.get(p.getUuid())]) ? "We won!" : "They won!";
                  case "Duel" -> "STALEMATE";
                  case "Start" -> "GAME STARTS!";
                  default -> "PREPARE";
                },
                m,
                m.contains("Red") ? "#ff777d" : m.contains("Blue") ? "#70baff" : "#ffda83",
                1.6f);
          }
        }
    }

    static final int[] placementTimes = {60,120,180,240,300,600,1200};
    static int placementTime(int seconds){
      for(int option:placementTimes) if(seconds<=option)return option;
      return 1200;
    }
    int scoutSeconds = 120;
    boolean centerStart = true, scouting;
    float scoutLeft, scoutPulse;
    UUID[] bearers = new UUID[2];
    Vector3d[] validTrail = new Vector3d[2];
    final Set<UUID> arrived = new HashSet<>();
    final Set<UUID> rallied = new HashSet<>();
    final Map<PlayerRef, Set<UUID>> scoutMasked = new HashMap<>();

    boolean fromCenter() {
      return bounded() && centerStart;
    }

    boolean enoughTeams() {
      return team.containsValue(0) && team.containsValue(1);
    }

    boolean canVisit(UUID id, UUID other) {
      return live
          && scouting
          && team.containsKey(id)
          && !id.equals(other)
          && team.get(id).equals(team.get(other))
          && f[team.get(id)].home == null;
    }

    boolean spaced(int side, Vector3d spot) {
      var first = f[1 - side].home;
      return fits(side,spot) && (first==null||Forts.separate(fort,blueFort,first,spot));
    }

    void startScout(Store<EntityStore> s) {
      scouting = true;
      scoutLeft = scoutSeconds;
      scoutPulse = 0;
      arrived.clear();
      rallied.clear();
      spawn.clear();
      for (int side = 0; side < 2; side++) {
        var list = new ArrayList<UUID>();
        for (var id : team.keySet()) if (team.get(id) == side) list.add(id);
        bearers[side] =
            list.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(list.size()));
        f[side].home = null;
        spawnAt[side] = null;
        validTrail[side] = null;
        fallback[side] = null;
      }
      clearFlagProps(s);
      epoch++;
      for (var p : s.getExternalData().getWorld().getPlayerRefs())
        if (team.containsKey(p.getUuid())) {
          var id = p.getUuid();
          roster.put(id, p.getUsername());
          var r = p.getReference();
          if (r == null || !r.isValid()) continue;
          var t = s.getComponent(r, TransformComponent.getComponentType());
          if (t != null) {
            origin.put(id, new Vector3d(t.getPosition()));
            last.put(id, new Vector3d(t.getPosition()));
          }
        }
      scoutTick(s, 0);
    }

    void unmask() {
      for (var e : scoutMasked.entrySet())
        for (var id : e.getValue()) e.getKey().getHiddenPlayersManager().showPlayer(id);
      scoutMasked.clear();
    }

    void warpScout(Store<EntityStore> s, PlayerRef p, Vector3d at) {
      var r = p.getReference();
      if (at == null || r == null || !r.isValid()) return;
      var t = s.getComponent(r, TransformComponent.getComponentType());
      if (t != null)
        s.putComponent(
            r,
            Teleport.getComponentType(),
            Teleport.createForPlayer(new Vector3d(at), t.getRotation()));
    }

    static boolean standard(ItemStack it) {
      return !ItemStack.isEmpty(it) && it.getItemId().startsWith("Bobe_Plant");
    }

    boolean mayCarryStandard(UUID id,int side){
      return live && scouting && scoutLeft>0 && id.equals(bearers[side])
          && f[side].home==null && fallback[side]==null;
    }
    static boolean stripStandards(Collection<com.hypixel.hytale.server.core.inventory.container.ItemContainer> boxes){
      for(var box:boxes)for(short i=0;i<box.getCapacity();i++)if(standard(box.getItemStack(i))){
        box.removeItemStackFromSlot(i);
        if(standard(box.getItemStack(i)))return false;
      }
      return true;
    }
    boolean hand(Store<EntityStore> s, PlayerRef p, boolean give) {
      var id = p.getUuid();
      var r = p.getReference();
      if (r == null || !r.isValid()) return false;
      var h = s.getComponent(r, InventoryComponent.Hotbar.getComponentType());
      if (h == null) return false;
      String key = "Bobe_Plant" + names[team.get(id)];
      var bar = h.getInventory();
      short active = h.getActiveSlot();
      boolean kept = false;
      if (s.getComponent(r, InventoryComponent.Storage.getComponentType()) == null) return false;
      var boxes=Vault.boxes(s,p).values();
      if(!give)return stripStandards(boxes);
      for (var box : boxes)
        for (short n = 0; n < box.getCapacity(); n++) {
          var item = box.getItemStack(n);
          if (!standard(item)) continue;
          if (give
              && box == bar
              && n == active
              && key.equals(item.getItemId())
              && round.equals(item.getFromMetadataOrNull("BobeRound", Codec.STRING))) kept = true;
          else box.removeItemStackFromSlot(n);
        }
      if (give && !kept && active >= 0 && active < bar.getCapacity()) {
        if (!ItemStack.isEmpty(bar.getItemStack(active))) {
          chat(p, "Select an empty hotbar slot to hold your flag.", "#ffce80");
          return false;
        }
        bar.setItemStackForSlot(active, loan(key, 1), false);
      }
      return true;
    }

    void plant(Store<EntityStore> s, PlayerRef p, Vector3d at, ItemStack item) {
      UUID id = p.getUuid();
      int side = team.get(id);
      var w = s.getExternalData().getWorld();
      if (!mayCarryStandard(id,side)
          || !standard(item)
          || !item.getItemId().equals("Bobe_Plant" + names[side])
          || !round.equals(item.getFromMetadataOrNull("BobeRound", Codec.STRING))) return;
      var t = s.getComponent(p.getReference(), TransformComponent.getComponentType());
      String problem = null;
      if (at == null || t == null || t.getPosition().distance(at) > 6)
        problem = "Right-click the ground within 6 m.";
      else if (!fits(side,at)) problem = "Move farther inside the arena boundary.";
      else if (!spaced(side, at))
        problem =
            "Keep bases clear of each other. Leave " + minimumGap() + " m along X or Z.";
      else if (!standingRoom(w, at.x, at.y, at.z))
        problem = "Choose solid ground with three clear blocks above it.";
      if (problem != null) {
        chat(p, problem, "#ff8282");
        sound(p, "Error");
        splash(p, "Cannot place flag", problem, "#ff8282", 2f);
        return;
      }
      settle(s, side, at);
    }

    void settle(Store<EntityStore> s, int side, Vector3d at) {
      if (f[side].home != null || !spaced(side, at)) return;
      f[side].home = new Vector3d(at);
      f[side].revision++;
      epoch++;
      saveIn = 0;
      scoutPulse = 0;
      for (var p : s.getExternalData().getWorld().getPlayerRefs())
        if (Objects.equals(team.get(p.getUuid()), side)) {
          if (p.getReference() == null || !p.getReference().isValid()) continue;
          hand(s, p, false);
          warpScout(s, p, at);
          rallied.add(p.getUuid());
        }
      say(s, names[side] + " flag placed!");
    }

    // Search loaded ground in expanding shells, with a per-tick budget. Keep the closest candidate.
    static class GroundSearch {
      final Vector3d at;
      int ring, index;
      Vector3d best;
      double distance = Double.MAX_VALUE;

      GroundSearch(Vector3d at) {
        this.at = new Vector3d(at);
      }

      boolean scan(Game g, int side, java.util.function.Predicate<Vector3d> clear) {
        if (best != null && !g.spaced(side, best)) {
          best = null;
          distance = Double.MAX_VALUE;
          ring = index = 0;
        }
        for (int budget = 0; budget < 240; budget++) {
          if (ring > 96 || ring > Math.sqrt(distance) + 1) return true;
          int len = Math.max(1, 2 * ring), edge = index / len, k = index % len;
          int dx =
              ring == 0
                  ? 0
                  : switch (edge) {
                    case 0 -> k - ring;
                    case 1 -> ring;
                    case 2 -> ring - k;
                    default -> -ring;
                  };
          int dz =
              ring == 0
                  ? 0
                  : switch (edge) {
                    case 0 -> -ring;
                    case 1 -> k - ring;
                    case 2 -> ring;
                    default -> ring - k;
                  };
          if (++index >= Math.max(1, ring * 8)) {
            ring++;
            index = 0;
          }
          var p =
              new Vector3d(
                  Math.floor(at.x) + .5 + dx, Math.floor(at.y), Math.floor(at.z) + .5 + dz);
          if (!g.spaced(side, p)) continue;
          for (int j = 0; j <= 32; j++) {
            p.y = Math.floor(at.y) + (j % 2 == 0 ? j / 2 : -(j + 1) / 2);
            double d = p.distanceSquared(at);
            if (d >= distance) continue;
            if (clear.test(p)) {
              best = new Vector3d(p);
              distance = d;
            }
          }
        }
        return false;
      }
    }

    GroundSearch[] fallback = new GroundSearch[2];

    void queueAbsentSpawns(Set<UUID> online){for(var id:team.keySet())if(!online.contains(id))spawn.add(id);}

    void scoutTick(Store<EntityStore> s, float dt) {
      World w = s.getExternalData().getWorld();
      scoutLeft = Math.max(0, scoutLeft - dt);
      scoutPulse -= dt;
      var online = new HashSet<UUID>();
      for (var p : w.getPlayerRefs()) {
        var id = p.getUuid();
        var r = p.getReference();
        if (!team.containsKey(id) || r == null || !r.isValid()) continue;
        var t = s.getComponent(r, TransformComponent.getComponentType());
        if (t == null) continue;
        online.add(id);
        int side = team.get(id);
        roster.put(id, p.getUsername());
        var pos = new Vector3d(t.getPosition());
        origin.putIfAbsent(id, new Vector3d(pos));
        boolean first = arrived.add(id);
        if (first || scoutPulse <= 0) {
          for (var other : team.keySet())
            if (team.get(other) != side && !p.getHiddenPlayersManager().isPlayerHidden(other)) {
              p.getHiddenPlayersManager().hidePlayer(other);
              scoutMasked.computeIfAbsent(p, z -> new HashSet<>()).add(other);
            }
          hand(s, p, mayCarryStandard(id,side));
        }
        if (first) {
          chat(p, "Scout before grace. /ctf teleports to teammates.", "#ffdd99");
          if (mayCarryStandard(id,side))
            chat(p, "You carry the flag! Right-click solid ground to place it.", tint(side));
        }
        if (f[side].home != null) {
          if (rallied.add(id)
              || pos.distance(f[side].home) > 6
                  && s.getComponent(r, Teleport.getComponentType()) == null)
            warpScout(s, p, f[side].home);
          continue;
        }
        if (first && fromCenter() && (!last.containsKey(id) || dt == 0)) {
          pos = new Vector3d(center);
          warpScout(s, p, pos);
        } else if (s.getComponent(r, Teleport.getComponentType()) != null && last.containsKey(id))
          continue;
        else if (!inside(pos.x, pos.z, 0)) {
          pos = last.getOrDefault(id, center);
          if (!inside(pos.x, pos.z, 0)) pos = center;
          warpScout(s, p, pos);
        }
        last.put(id, new Vector3d(pos));
        if (id.equals(bearers[side]) && spaced(side, pos) && standingRoom(w, pos.x, pos.y, pos.z))
          validTrail[side] = new Vector3d(pos);
      }
      arrived.retainAll(online);
      rallied.retainAll(online);
      for (int i = 0; i < 2; i++)
        if (f[i].home == null) {
          UUID bearer = bearers[i];
          if (fallback[i] == null && (scoutLeft <= 0 || !online.contains(bearer))) {
            var at =
                !online.contains(bearer) && validTrail[i] != null
                    ? validTrail[i]
                    : last.getOrDefault(bearer, center);
            if (at == null) {
              abortStart(s,"No flag position available.");
              return;
            }
            if (spaced(i, at) && standingRoom(w, at.x, at.y, at.z)) {
              settle(s, i, at);
              continue;
            }
            fallback[i] = new GroundSearch(at);saveIn=0;scoutPulse=0;
          }
          var search = fallback[i];
          if (search != null && search.scan(this, i, v -> standingRoom(w, v.x, v.y, v.z))) {
            if (search.best == null) {
              abortStart(s,"No safe loaded ground for "+names[i]+".");
              return;
            }
            settle(s, i, search.best);
          }
        }
      if (f[0].home != null && f[1].home != null) {
        scouting = false;
        epoch++;
        unmask();
        pulse = 0;
        saveIn = 0;
        markerPulse = 0;
        queueAbsentSpawns(online);
        startForts(s,null);
        return;
      }
      if (scoutPulse <= 0) {
        scoutPulse = .4f;
        draw(s);
      }
    }

    void tick(float dt, Store<EntityStore> s) {
      if(constructing()){buildTick(s,dt);return;}
      if(winDelay>0){
        if((winDelay-=dt)<=0){live=false;finish(s);}
        return;
      }
      if (scouting) {
        try {
          scoutTick(s, dt);
        } catch (RuntimeException ex) {
          ex.printStackTrace();
          abortStart(s,"Placement interrupted: "+startReason(ex));
        }
        return;
      }
      bridgeTick(s,dt);
      effects(s, dt);
      Map<UUID, Vector3d> now = new HashMap<>();
      Map<UUID, String> users = new HashMap<>();
      for (var p : s.getExternalData().getWorld().getPlayerRefs()) {
        var id = p.getUuid();
        var r = p.getReference();
        if (!team.containsKey(id) || r == null || !r.isValid()) continue;
        roster.put(id, p.getUsername());
        var death = s.getComponent(r, DeathComponent.getComponentType());
        var map = s.getComponent(r, EntityStatMap.getComponentType());
        var hp =
            map == null
                ? null
                : map.get(
                    com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
                        .getHealth());
        float value = death != null || hp == null ? 0 : hp.get();
        Float prev = health.put(id, value);
        if (duel && prev != null)
          pool[team.get(id)] -= Math.max(0, prev - value);
        if (death != null) {
          if (dead.add(id)) {
            conceal(s, id);
            duration.put(id, delay > 0 ? 5f : 12f);
            waiting.put(id, duration.get(id));
            var world = s.getExternalData().getWorld();
            world.execute(
                () -> {
                  if (live
                      && waiting.containsKey(id)
                      && r.isValid()
                      && s.getComponent(r, DeathComponent.getComponentType()) != null)
                    DeathComponent.respawn(s, r);
                });
            pace(s, p, false);
            if (teamChest(id) != null && loss > 0) pendingChest.add(id);
            stats.get(id)[3]++;
            var info = death.getDeathInfo();
            UUID finisher=null;
            if(info!=null && info.getSource() instanceof Damage.EntitySource src && src.getRef().isValid()){
              var killer=s.getComponent(src.getRef(),PlayerRef.getComponentType());
              if(killer!=null)finisher=killer.getUuid();
            }
            elimination(id,finisher,java.lang.System.nanoTime());
          }
          waiting.computeIfPresent(id, (k, n) -> Math.max(0f, n - dt));
          spawn.add(id);
          continue;
        }
        dead.remove(id);
        var t = s.getComponent(r, TransformComponent.getComponentType());
        if (t == null) continue;
        int side = team.get(id);
        origin.putIfAbsent(id, new Vector3d(t.getPosition()));
        if (waiting.containsKey(id)) {
          float left = waiting.get(id) - dt;
          if (left > 0) {
            waiting.put(id, left);
            conceal(s, id);
            watch(s, p);
            continue;
          }
          unwatch(s, p);
          waiting.remove(id);
          duration.remove(id);
          pulse = 0;
        }
        if (hp != null) {
          int key =
              com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
                  .getHealth();
          if (fresh.remove(id)) map.setStatValue(key, hp.getMax());
          else if (delay > 0
              && grace > 0
              && hp.get() < hp.getMax()
              && flat(t.getPosition(), f[side].home) <= radius(flat(f[0].home, f[1].home)))
            map.addStatValue(key, Math.min(hp.getMax() - hp.get(), hp.getMax() * .02f * dt));
        }
        if (issue.contains(id)) {
          // Wait for reconnect inventory components before consuming the one-time grant.
          if(playerBases&&!hand(s,p,false))continue;
          if(!kit.isEmpty()&&(s.getComponent(r,InventoryComponent.Armor.getComponentType())==null||s.getComponent(r,InventoryComponent.Hotbar.getComponentType())==null||s.getComponent(r,InventoryComponent.Storage.getComponentType())==null))continue;
          if (!kit.isEmpty()||template!=null) loans(s, p, true);
          issue.remove(id);
          if (teamChest(id) != null) pendingChest.add(id);
        }
        supplies(s, p);
        deliverChest(s, p);
        giveEcho(s, p);
        tools(s, p);
        if (!bans.isEmpty()) stripBanned(id, Vault.boxes(s, p).values());
        if (!adventure && map != null && t.getPosition().distance(f[side].home) <= 10) {
          int stamina =
              com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
                  .getStamina();
          var staminaValue = map.get(stamina);
          if (staminaValue != null && staminaValue.get() < staminaValue.getMax())
            map.addStatValue(stamina, staminaValue.getMax() * dt * .08f);
        }
        if (spawn.remove(id)) {
          var dest = spawnPoint(s.getExternalData().getWorld(), side);
          now.put(id, new Vector3d(dest));
          users.put(id, p.getUsername());
          s.putComponent(
              r, Teleport.getComponentType(), Teleport.createForPlayer(dest, t.getRotation()));
          continue;
        }
        var impulse = push(t.getPosition());
        float cooldown = bump.getOrDefault(id, 0f) - dt;
        if (impulse.lengthSquared() > 0 && cooldown <= 0) {
          var velocity = s.getComponent(r, Velocity.getComponentType());
          if (velocity != null) {
            impulse.y = velocity.getVelocity().y;
            velocity.addInstruction(
                impulse,
                new com.hypixel.hytale.server.core.modules.splitvelocity.VelocityConfig(),
                com.hypixel.hytale.protocol.ChangeVelocityType.Set);
          }
          cooldown = .055f;
        }
        bump.put(id, cooldown);
        if (!inside(t.getPosition().x, t.getPosition().z, .32)) {
          var priorPosition = last.get(id);
          var back = constrain(t.getPosition());
          if (priorPosition != null
              && inside(priorPosition.x, priorPosition.z, .32)
              && priorPosition.distance(t.getPosition()) < 12) {
            back = new Vector3d(priorPosition);
            var inset = constrain(priorPosition);
            if (bodyClear(s.getExternalData().getWorld(), inset, Math.floor(inset.y))) back = inset;
          }
          if (s.getComponent(r, Teleport.getComponentType()) == null)
            s.putComponent(
                r, Teleport.getComponentType(), Teleport.createForPlayer(back, t.getRotation()));
          now.put(id, new Vector3d(back));
          users.put(id, p.getUsername());
          continue;
        }
        boolean has = id.equals(f[1 - side].carrier);
        pace(s, p, has);
        if (last.containsKey(id)
            && t.getPosition().distance(last.get(id)) > Math.max(12, dt * 80)) {
          travel.put(id, elapsed + 10);
          if (has) drop(s, 1 - side, last.get(id));
        }
        if (has
            && t.getPosition().distance(f[side].home) <= .85
            && (f[side].carrier != null || f[side].drop != null)
            && warnings.getOrDefault(id, -1f) <= elapsed) {
          chat(p, "Your flag must return before you can score.", "#ffcb68");
          warnings.put(id, elapsed + 30);
        }
        if (grace > 0
            && delay > 0
            && (explore
                ? flat(t.getPosition(), f[1 - side].home) <= radius(flat(f[0].home, f[1].home))
                : flat(t.getPosition(), f[side].home) >= radius(flat(f[0].home, f[1].home)))) {
          if (spawn.add(id)) sound(p, "Warp");
        }

        now.put(id, new Vector3d(t.getPosition()));
        users.put(id, p.getUsername());
      }
      int before = (int) Math.ceil(delay);
      delay -= dt;
      int after = (int) Math.ceil(delay);
      if (after > 0 && after <= 5 && after < before) {
        broadcast(s, "Count");
        for (var p : s.getExternalData().getWorld().getPlayerRefs())
          if (team.containsKey(p.getUuid()))
            splash(p, "" + after, "CAPTURE THE FLAG", "#ffdc85", .52f);
      }
      if (delay <= 0) {
        if (delay + dt > 0 && (adventure || grace == 0)) {
          say(s, "Game starts! Capture the enemy flag.");
          spawn.addAll(team.keySet());
          last = now;
          return;
        }
        if (delay + dt > 0)
          say(
              s,
              adventure
                  ? "Game starts! Capture the enemy flag."
                  : "Game starts! Open /ctf → TP back to Base. Use once in the next 60 seconds.");
        elapsed += dt;
      }
      for (int i = 0; i < 2; i++) {
        Flag a = f[i];
        a.cool -= dt;
        if (a.carrier != null && !now.containsKey(a.carrier)) {
          if (dead.contains(a.carrier)) {
            float bonus = new float[] {4.5f, 8, 10, 15, 30}[speed];
            if (a.age > bonus) a.age -= bonus;
          }
          drop(s, i, last.get(a.carrier));
        }
        if (a.drop != null) {
          a.age += dt;
          if (a.age >= resetTime[speed]) {
            a.reset();
            say(s, names[i] + " flag returned.");
            continue;
          }
        }
        if (delay <= 0 && a.cool <= 0 && a.carrier == null) {
          a.carrier = near(now, 1 - i, a.drop == null ? a.home : a.drop);
          if (a.carrier != null) {

            a.revision++;
            a.drop = null;
            say(s, users.get(a.carrier) + " took the " + names[i] + " flag!");
          }
        }
      }
      showdown(s, dt, now);
      if (!duel && lock <= 0)
        for (int i = 0; i < 2; i++) {
          Flag enemy = f[1 - i];
          if (captureAt(i,now)) {
            if (team.size() == 1) {
              float lap = elapsed - split;
              split = elapsed;
              best = best == 0 ? lap : Math.min(best, lap);
              say(s, String.format("Capture run: %.2fs   |   Best: %.2fs", lap, best));
            }
            stats.get(enemy.carrier)[0]++;
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(
                "Bobe_firework_"+names[i],new Vector3d(f[i].home).add(0,1,0),s);
            enemy.reset();
            live = ++score[i] < target;
            if (live && decoys && !bans.contains("Bobe_Decoy"))
              for (var uid : team.keySet())
                if (team.get(uid) != i) charges.merge(uid, 1, Integer::sum);
            say(s, names[i] + (live ? " scores! " : " wins! ") + score[0] + " : " + score[1]);
            if(!live){live=true;winDelay=5;saveIn=0;last=now;draw(s);return;}
          }
        }
      last = now;
      if (!live) {
        finish(s);
        return;
      }
      pulse -= dt;
      if (pulse <= 0) {
        pulse = waiting.isEmpty() ? .5f : .1f;
        draw(s);
      }
    }

    UUID near(Map<UUID, Vector3d> m, int side, Vector3d point) {
      for (var id : m.keySet())
        if (travel.getOrDefault(id, -1f) <= elapsed
            && team.get(id) == side
            && m.get(id).distance(point) <= (f[1 - side].drop == null ? 1.0 : .85)) return id;
      return null;
    }
  }

  public static class Input {
    String action, label;
    static final BuilderCodec<Input> CODEC =
        BuilderCodec.builder(Input.class, Input::new)
            .append(new KeyedCodec<>("@Label", Codec.STRING), (d, v) -> d.label = v, d -> d.label)
            .add()
            .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action)
            .add()
            .build();
  }

  static class Menu extends InteractiveCustomUIPage<Input> {
    Map<String, String> tags = new HashMap<>();
    boolean blinking, replay;
    Object shownData;
    Object viewData(Store<EntityStore> s){
      if(confirm||results||setupFiles||library||picking||(!settings&&!g.live&&admin()&&g.step!=11))return null;
      var online=new HashSet<UUID>();
      for(var member:s.getExternalData().getWorld().getPlayerRefs())if(g.team.containsKey(member.getUuid()))online.add(member.getUuid());
      return Arrays.asList(g.epoch,g.live,g.joinsOpen(),g.step,Map.copyOf(g.team),Set.copyOf(g.ready),online,g.choice,g.status,
          g.score[0],g.score[1],g.scouting,(int)Math.ceil(g.scoutLeft),g.f[0].revision,g.f[1].revision,
          g.waiting.containsKey(p.getUuid()),g.canRecall(p.getUuid()),g.canDrop(p.getUuid()),
          settings?List.of(g.target,g.speed,g.tracking,g.friendly,g.adventure,g.grace,g.loss,g.bans.size(),g.startingItems().size(),g.explore,g.decoyCount,g.autoReturn):null);
    }
    final Workshop.Page desk=new Workshop.Page();
    int seenRandomPlacementRevision;
    void syncMenu(Store<EntityStore> s){
      if(desk.open&&!g.live)return;
      if(g.randomPlacementHost!=null&&g.randomPlacementHost.equals(p.getUuid())){
        if(g.randomPlacementPending){
          if(blinking||replay||shown!=10||!g.terrainStep)return;
          g.randomPlacementDots=g.randomPlacementDots%3+1;
          var update=new UICommandBuilder();
          update.set("#Question.Text","Generating flag sites"+".".repeat(g.randomPlacementDots));
          update.set("#Info.Text","Loading candidate terrain; flags place automatically when ready.");
          sendUpdate(update,null,false);
          return;
        }
        if(g.randomPlacementRevision!=seenRandomPlacementRevision){
          seenRandomPlacementRevision=g.randomPlacementRevision;
          note=g.randomPlacementNotice;warning=g.randomPlacementError;searchIssue=null;
          rebuild();return;
        }
      }
      if(blinking||replay||shownData==null)return;
      if(!Objects.equals(shownData,viewData(s))){
        if(wasLive!=g.live)settings=false;
        note=null;warning=false;rebuild();
      }
    }
    PlayerRef p;
    Game g;
    String note;
    boolean warning;
    int pulseVersion;
    String problem(String text){warning=true;return text;}
    void pulseWarning(Ref<EntityStore> r,Store<EntityStore> s,int token){
      var world=s.getExternalData().getWorld();
      for(int i=1;i<=5;i++){
        boolean bright=i%2==0;
        java.util.concurrent.CompletableFuture.delayedExecutor(
                650L * i, java.util.concurrent.TimeUnit.MILLISECONDS)
            .execute(
                () ->
                    world.execute(
                        () -> {
                          if (token != pulseVersion || !warning || !r.isValid()) return;
                          var pl = s.getComponent(r, Player.getComponentType());
                          if (pl == null || pl.getPageManager().getCustomPage() != this) return;
                          var update = new UICommandBuilder();
                          update.set("#Pulse.Visible", bright);
                          sendUpdate(update, null, false);
                        }));
      }
    }

    Menu(PlayerRef p, Game g) {
      super(p, CustomPageLifetime.CanDismiss, Input.CODEC);
      this.p = p;
      this.g = g;
    }

    boolean eligible() {
      return (op(p) || p.hasPermission("bobe.host"));
    }

    boolean settings, library, writeKit, setupFiles,overview;
    int slotIndex = -1;
    String replaceName = "", kitReplace = "";

    static String shortName(String text) {
      return text.length() > 20 ? text.substring(0, 19) + "…" : text;
    }

    int kitIndex;
    static final String[] tabs={"Weapons","Armour","Ranged","Food","Tools","Supplies"};
    static final String[][] filters={
      {"All","Blades","Axes & maces","Shields","Other"},
      {"All","Head","Chest","Hands","Legs"},
      {"All","Bows","Guns","Ammo","Magic"},
      {"All","Cooked","Fruit & veg","Baked","Other"},
      {"All","Pickaxes","Hatchets","Farming","Other"},
      {"All","Potions","Healing","Light","Other"}};
    int tab,kind,sheet;
    String query="";
    static boolean matchesQuery(String id,String query){
      String hay=id.toLowerCase(Locale.ROOT).replace('_',' ');
      if(id.equals("Weapon_Arrow_Crude"))hay+=" arrows bow ammo";
      for(String word:query.toLowerCase(Locale.ROOT).replace('_',' ').strip().split("\\s+"))
        if(!hay.contains(word.replace("armour","armor")))return false;
      return true;
    }
    String pick;
    List<String> pool=List.of(),visible=List.of();
    static int group(String id){
      String v=id.toLowerCase(Locale.ROOT);
      if(v.startsWith("armor_")||v.startsWith("armour_"))return 1;
      if(v.matches(".*(blunderbuss|musket|flintlock|pistol|rifle|shotgun|minigun|firearm|_gun_|^gun_|ak_?47|revolver|bullet|ammo_|munition).*"))return 2;
      if(v.startsWith("weapon_"))return v.matches(".*(bow|arrow|staff|wand|spellbook|grimoire|magic|gun|cannon|sling).*" )?2:0;
      if(v.startsWith("food_"))return 3;
      if(v.startsWith("tool_"))return 4;
      if(v.matches("(potion|consumable|medical|bandage|torch|glider|backpack|deployable)_.*|.*_(bandage|torch|glider|lantern|bedroll|rope)(_[a-z]+)?"))return 5;
      return -1;
    }
    static int family(int cat,String id){
      String v=id.toLowerCase(Locale.ROOT);
      return switch(cat){
        case 0 -> v.matches(".*(sword|blade|dagger|katana|cutlass).*" )?1:v.matches(".*(axe|mace|club|hammer).*" )?2:v.contains("shield")?3:4;
        case 1 -> Game.armourSlot(id)+1;
        case 2 -> v.matches(".*(arrow|bullet|ammo|munition|cartridge|pellet).*" )?3:v.contains("bow")?1:v.matches(".*(staff|wand|spellbook|grimoire|magic).*" )?4:2;
        case 3 -> v.matches(".*(meat|cooked|grilled|roast|kebab|skewer|fish|soup|stew).*" )?1:v.matches(".*(fruit|apple|berry|berries|vegetable|carrot|corn|tomato|melon|mango).*" )?2:v.matches(".*(bread|cake|pie|baked|cookie|toast).*" )?3:4;
        case 4 -> v.contains("pickaxe")?1:v.matches(".*(hatchet|_axe_).*" )?2:v.matches(".*(hoe|water|sickle|scythe).*" )?3:4;
        case 5 -> v.contains("potion")?1:v.matches(".*(bandage|heal|medical).*" )?2:v.matches(".*(torch|light|lantern).*" )?3:4;
        default -> {int n=group(id);yield n>=0&&n<=2?n+1:4;}
      };
    }
    static String pretty(String id){if(id.equals("Weapon_Arrow_Crude"))return "Crude Arrow (Bow Ammo)";return id.replaceFirst("(?i)^(weapon|armor|armour|tool|food|potion)_","").replace('_',' ');}
    static String grade(Item asset){
      int ix=asset.getQualityIndex();if(ix<0)return "Standard";
      var q=com.hypixel.hytale.server.core.asset.type.item.config.ItemQuality.getAssetMap().getAsset(ix);
      return (q==null?"Standard":q.getId().replace('_',' '))+(asset.getItemLevel()>0?"  /  Lv "+asset.getItemLevel():"");
    }
    static int batch(String id){return group(id)==3?4:group(id)==2&&family(2,id)==3?24:5;}
    static boolean libraryId(String id){
      if(id==null||id.length()>=90||group(id)<0)return false;
      String v=id.toLowerCase(Locale.ROOT);
      if(v.matches(".*(?:^|_)(?:arrows?|arrowhead|arrowshaft)(?:_|$).*"))return id.equals("Weapon_Arrow_Crude");
      return !v.matches(".*_(?:npc[0-9]*|debug|template|placeholder|test[0-9]*|broken|projectile|dummy|unused|deprecated|wip|unfinished|unimplemented|devonly|npconly|mock|prototype|visualonly|equipped|inhand|in_hand)(?:_|$).*");
    }
    static boolean libraryItem(String id){
      if(!libraryId(id))return false;
      Item asset=Item.getAssetMap().getAsset(id);
      if(asset==null||asset.getBuilderTool()!=null||asset.getMaxStack()<1)return false;
      if(group(id)==1)return Game.armourSlot(id)>=0;
      if(Game.bow(id)){
        var actions=asset.getInteractions();
        String primary=actions==null?null:actions.get(InteractionType.Primary);
        return primary!=null&&!primary.isBlank()&&!primary.toLowerCase(Locale.ROOT).contains("unarmed")
          &&com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction.getAssetMap().getAsset(primary)!=null;
      }
      return true;
    }
    void openBrowser(){
      tab=kind=sheet=0;pick=null;query="";
      pool=Item.getAssetMap().getAssetMap().keySet().stream().filter(Menu::libraryItem)
        .sorted(Comparator.<String>comparingInt(id->id.equals("Weapon_Arrow_Crude")?0:id.endsWith("_Iron")||id.contains("_Iron_")?1:2).thenComparing(String.CASE_INSENSITIVE_ORDER)).toList();
    }
    void browser(UICommandBuilder b,UIEventBuilder e){
      b.append("KitBrowser.ui");rail(b,e);
      boolean searching=!query.isBlank();
      b.set("#Query.Value",query);
      e.addEventBinding(CustomUIEventBindingType.Validating,"#Query",EventData.of("Action","Find").put("@Label","#Query.Value"),false);
      bind(b,e,"Find","Find","Search");bind(b,e,"ResetQuery","ResetQuery","Clear");
      var all=pool.stream().filter(id->(searching?matchesQuery(id,query):group(id)==tab&&(kind==0||family(tab,id)==kind))&&Item.getAssetMap().getAsset(id)!=null).toList();
      int pages=Math.max(1,(all.size()+11)/12);sheet=Math.min(pages-1,Math.max(0,sheet));
      visible=all.subList(sheet*12,Math.min(all.size(),sheet*12+12));
      if(pick==null||!visible.contains(pick))pick=visible.isEmpty()?null:visible.get(0);
      b.set("#Heading.Text",searching?"Search results":"Kit   /   "+tabs[tab]);
      b.set("#Total.Text",g.kit.size()+" types in kit");
      for(int i=0;i<tabs.length;i++)bind(b,e,"Tab"+i,"Tab"+i,(!searching&&tab==i?"•  ":"")+tabs[i]);
      for(int i=0;i<5;i++)if(searching)b.set("#Kind"+i+".Visible",false);else bind(b,e,"Kind"+i,"Kind"+i,(kind==i?"•  ":"")+filters[tab][i]);
      for(int i=0;i<12;i++){
        String tag="Cell"+i;
        if(i>=visible.size()){b.set("#"+tag+".Visible",false);continue;}
        String id=visible.get(i),label=pretty(id);int amount=g.kit.getOrDefault(id,0);
        b.set("#"+tag+"Mark.Visible",id.equals(pick));
        b.set("#"+tag+"Icon.ItemId",id);
        b.set("#"+tag+"Sub.Text",g.bans.contains(id)?"BANNED":grade(Item.getAssetMap().getAsset(id))+(amount>0?"   •   x"+amount:""));
        bind(b,e,tag,tag,(id.equals(pick)?">  ":"")+(label.length()>24?label.substring(0,23)+"…":label));
      }
      String text=pick==null?(searching?"No matches. Try a shorter name or clear your search.":"No matching items on this server."):pretty(pick)+"    /    In kit: "+g.kit.getOrDefault(pick,0);
      normalInfo=note!=null?note:text;b.set("#Info.Text",normalInfo);
      b.set("#Hint.Text",searching?"Searching all categories. Clear the search or choose a tab to browse again.":tab==1?"Armour equips at spawn. One piece per slot; spare pieces stay in inventory.":tab==2?"Shortbows and crossbows use crude arrows. Guns depend on server assets.":"Search all categories by name or material, or select a card to change its quantity.");
      b.set("#Page.Text",(sheet+1)+" / "+pages+"   •   "+all.size()+" items");
      bind(b,e,"Prior","Prior","<   Previous");bind(b,e,"Following","Following","Next   >");
      bind(b,e,"Finish","Finish","Done");
      if(pick==null){for(String t:List.of("Less","MoreOne","Batch","Extra","Remove"))b.set("#"+t+".Visible",false);return;}
      bind(b,e,"Less","Less","- 1");bind(b,e,"MoreOne","MoreOne","+ 1");bind(b,e,"Batch","Batch","+ "+batch(pick));
      bind(b,e,"Extra","Extra",Game.bow(pick)?"Bow + 24 arrows":group(pick)==1?"Add matching set":"+ 10");bind(b,e,"Remove","Remove","Remove");
    }
    String browserTip(String k){
      if(k.equals("Find"))return "Search every category. Try iron sword, shortbow or bread.";
      if(k.equals("ResetQuery"))return "Clear search and return to the previous category.";
      if(k.startsWith("Cell")){int n=Integer.parseInt(k.substring(4));return n<visible.size()?pretty(visible.get(n))+"   •   Select to change amount":normalInfo;}
      if(k.startsWith("Tab")||k.startsWith("Kind"))return "Browse available items without changing the kit.";
      return switch(k){case "Finish"->"Keep your changes and return to Starting kit.";case "Remove"->"Remove all copies added on top of your inventory kit.";case "Less"->"Remove one additional copy.";case "Extra"->pick!=null&&group(pick)==1?"Add one of each matching armour piece. Banned pieces are skipped.":normalInfo;default->normalInfo;};
    }
    void editBrowser(String k,String text){
      if(k.equals("Find")||k.equals("ResetQuery")){
        query=k.equals("Find")&&text!=null?text.substring(0,Math.min(48,text.length())).strip():"";
        sheet=0;pick=null;return;
      }
      if(k.equals("Finish")){catalog=false;pool=visible=List.of();pick=null;return;}
      if(k.startsWith("Tab")){query="";tab=Integer.parseInt(k.substring(3));kind=sheet=0;pick=null;return;}
      if(k.startsWith("Kind")){kind=Integer.parseInt(k.substring(4));sheet=0;pick=null;return;}
      if(k.startsWith("Cell")){pick=visible.get(Integer.parseInt(k.substring(4)));return;}
      if(k.equals("Prior")||k.equals("Following")){sheet+=k.equals("Prior")?-1:1;return;}
      if(pick==null)return;
      if(k.equals("Extra")&&Game.bow(pick)){
        if(!g.canBundle(pick)){note="Bow or crude arrows unavailable or banned.";return;}
        g.adjust(pick,1);g.adjust("Weapon_Arrow_Crude",24);note="Added a bow and 24 crude arrows.";return;
      }
      if(k.equals("Extra")&&group(pick)==1){
        Set<Short> slots=new HashSet<>();String set=Game.setName(pick);
        for(String id:pool)if(group(id)==1&&Game.setName(id).equals(set)&&!g.bans.contains(id)&&slots.add(Game.armourSlot(id)))g.adjust(id,1);
        note="Added "+slots.size()+" matching armour pieces.";return;
      }
      int delta=switch(k){case "MoreOne"->1;case "Less"->-1;case "Batch"->batch(pick);case "Extra"->10;case "Remove"->-4096;default->0;};
      if(delta>0&&g.bans.contains(pick)){note="This item is banned. Change Banned Items first.";return;}
      if(delta<0&&g.extras().getOrDefault(pick,0)==0){note="No extras to remove. Saved inventory slots stay intact.";return;}
      if(delta!=0)g.adjust(pick,delta);
    }

    boolean catalog, specialPage; String searchIssue;

    static int progress(int step) {
      return step==14?13:step==13?14:step==11?15:step==12?4:step<3?step+1:step+2;
    }
    static int progressMarkers(int step){return Math.min(14,progress(step));}
    static int progressMarkerCount(boolean setup){return setup?14:13;}
    static int railCount(){return 15;}
    static int railSection(int row){if(row<0||row>=railCount())throw new IndexOutOfBoundsException(row);return Game.route[row];}
    static int railTarget(int row,Game g){return railSection(row);}
    int currentSection(){return g.step==10?(g.terrainStep?13:g.baseStep?14:10):g.step;}
    boolean picking;

    String[] barKeys = new String[36];
    int[] amounts = new int[36];
    String[] sections = new String[36];

    void inventory(Store<EntityStore> s) {
      Arrays.fill(barKeys, null);
      Arrays.fill(amounts, 0);
      Arrays.fill(sections, "Empty");
      var boxes = Vault.boxes(s, p);
      for (String name : List.of("hotbar", "storage")) {
        var box = boxes.get(name);
        boolean hot = name.equals("hotbar");
        for (short j = 0; j < Math.min(box.getCapacity(), hot ? 9 : 27); j++) {
          int idx = hot ? j : j + 9;
          var v = box.getItemStack(j);
          sections[idx] = (hot ? "Hotbar " : "Inventory ") + (j + 1);
          if (!ItemStack.isEmpty(v)) {
            barKeys[idx] = v.getItemId();
            amounts[idx] = v.getQuantity();
          }
        }
      }
    }

    static String gear(Game v) {
      var entries = v.kit.entrySet().stream().filter(e -> !v.bans.contains(e.getKey())).toList();
      if (entries.isEmpty()) return "No equipment";
      return entries.stream()
              .limit(3)
              .map(
                  e ->
                      shortName(
                              e.getKey()
                                  .replaceFirst("^(Weapon|Tool|Armor|Food|Ingredient)_", "")
                                  .replace('_', ' '))
                          + " ×"
                          + e.getValue())
              .collect(java.util.stream.Collectors.joining(" • "))
          + (entries.size() > 3 ? " +" + (entries.size() - 3) + " more" : "");
    }

    static String summons(Game v) {
      var result = new ArrayList<String>();
      for (String k : List.of("Guard", "Ranger", "Decoys", "Beacon", "BridgeEgg")) {
        int n = v.amount(k);
        if (n > 0)
          result.add(
              (k.equals("Guard")
                      ? "Swordsman"
                      : k.equals("Ranger")
                          ? "Archer"
                          : k)
                  + " ×"
                  + n);
      }
      return result.isEmpty() ? "No summons" : String.join(" • ", result);
    }

    String summary() {
      var all = g.startingItems();
      return all.size()
          + " item types   /   "
          + all.values().stream().mapToInt(Integer::intValue).sum()
          + " items per player";
    }

    String normalInfo = "";

    int visitPage;
    String hover(String key) {
      if(catalog&&g.step==6&&!key.startsWith("Jump"))return browserTip(key);
      if (key.equals("Delegate"))
        return g.playerBases
            ? "Return to host placement and random bases."
            : "A random bearer on each team plants a flag before grace.";
      if (key.startsWith("ScoutTime"))
        return "At timeout the flag goes at its bearer or the nearest valid site.";
      if (key.equals("ScoutCenter"))
        return "Start everyone at the arena centre. Opponents are hidden while scouting.";
      if(key.equals("ScoutNext"))return "See more teammates. Your bearer stays at the top.";
      if(key.startsWith("Visit"))return "Teleport to this teammate before your flag is placed.";
      if (results)
        return key.equals("Cancel")
            ? "Return to the menu"
            : key.equals("Earlier") ? "Previous eight players" : "Next eight players";
      if (key.startsWith("Jump"))
        return "Open "
            + Game.sections[Integer.parseInt(key.substring(4))]
            + ". Your selections stay; Continue confirms a section.";
      if(key.equals("ReviewMissing"))return "Open the first section that still needs confirmation.";
      if (key.startsWith("SetupSlot"))
        return "Select this save location. Nothing is changed until you confirm.";
      if (key.equals("Setups"))
        return setupFiles
            ? "Return without loading or saving."
            : g.step == 0
                ? "Browse named match setups from this world."
                : "Save rules, kits and arena coordinates for future matches.";
      if (key.equals("KitSavePage"))
        return "Save the chosen equipment, quantities and summons as a named kit.";
      if(key.equals("EnemyNames"))return "Off hides enemy names, including decoy names. Teammates keep coloured labels.";
      if (key.equals("Bands"))
        return "Player and decoy bands don't replace armor. Summoned skeletons always wear them.";
      if (key.matches("Bar[0-9]+")) {
        int j = Integer.parseInt(key.substring(3));
        String item = barKeys[j];
        return sections[j]
            + "   /   "
            + (item == null
                ? "Empty"
                : item.replace('_', ' ')
                    + " x"
                    + amounts[j]
                    + "   /   "
                    + (g.step == 5
                        ? (g.bans.contains(item) ? "Allow" : "Ban")
                        : g.bans.contains(item)
                            ? "Banned"
                            : g.kit.containsKey(item) ? "Remove from kit" : "Add stack to kit"));
      }
      if (key.equals("PickItems"))
        return picking
            ? "Keep your selections and return to Starting kit."
            : "Click stacks in your inventory to choose the starting kit.";
      if (key.startsWith("Loss"))
        return key.equals("Loss0")
            ? "Keep items on death. Carried flags always drop."
            : "Drop "
                + key.substring(4)
                + "% of each stack, rounded down (at least 1). Team chests stay with you.";
      if (key.equals("ClearSpecial"))
        return "Set all four deployable quantities to zero without changing ordinary kit items.";
      if (key.startsWith("Radius"))
        return "Find random flag sites up to "
            + g.segment(Integer.parseInt(key.substring(6)))
            + " m from centre; missing chunks can be requested for generation.";
      return switch (key) {
        case "Free" -> "Players choose Red or Blue, even when team sizes differ.";
        case "Even" -> "Newcomers join the smaller team.";
        case "FlagBeams" -> "A laser and a flare beam into the sky when the flag isn't home.";
        case "TrackYes" -> "Show both flags on the compass, including when carried.";
        case "TrackNo" -> "Hide enemy flag tracking. Your flag stays on the compass.";
        case "Supply" -> "Everyone gets a shortcut to their own team’s shared storage.";
        case "NoSupply" -> "Skip the bonus building blocks. Starting kits are unaffected.";
        case "KitPrev" -> "Browse backward through this world’s saved inventories.";
        case "KitNext" -> "Browse forward without equipping or changing a kit.";
        case "KitLoad" -> "Replace the round’s shared loadout with the selected saved kit.";
        case "Blade" -> "Add one sword to every player’s starting kit.";
        case "Shield" -> "Add one shield for blocking incoming hits.";
        case "Bow" -> "Add a bow. Choose arrows separately for ammunition.";
        case "Arrows" -> "Add 24 arrows to each starting inventory.";
        case "Meal" -> "Add four food items to each player’s kit.";
        case "Pick" -> "Add a pickaxe. Locked Terrain still prevents mining.";
        case "Axe" -> "Add a hatchet for gathering wood on Editable Terrain.";
        case "Red" -> "Join Red and defend the red flag. Joining resets your ready check.";
        case "Blue" -> "Join Blue and defend the blue flag. Joining resets your ready check.";
        case "Balance" -> "Join the smaller team. If both sides are equal, you join Red.";
        case "Leave" -> "Leave the roster without giving up hosting or changing the rules.";
        case "Restart" -> "Review setup from the first question without clearing your choices.";
        case "RoundInfo" -> "Review the terrain, teams, combat, flags, arena and loadout before starting.";
        case "EndOverview" -> "Return without changing any settings.";
        case "Prev" -> "Return to the previous question to change your selection.";
        case "Advance" ->
            g.step == 10 && !g.terrainStep
                ? "Keep this boundary and continue to flag placement."
                : g.step == 10
                    ? (g.playerBases
                        ? "Confirm player placement and review the round."
                        : "Check both flags are at least "
                            + g.minimumGap()
                            + " m apart and review the round.")
                    : "Keep the current selection and continue to the next step.";
        case "Cancel" -> "Return to the previous screen without confirming changes.";
        case "Workshop" -> "Build, publish or visit collaborative plots in this world.";
        case "Creator" -> "Send the creator’s YouTube link to your chat only.";
        case "DismissHost" -> "Free the host spot without revoking hosting permission or deleting setup.";
        case "Release" -> "Give up setup control so another eligible host can take over.";
        case "Stop" -> "End this match now and restore participants’ inventories.";
        case "Claim" -> "Take control of the setup wizard for this world.";
        case "Settings" -> "Inspect the host’s rules without changing them.";
        case "ReturnLobby" -> "Return to team selection and ready checks.";
        case "Results" -> "View individual statistics from the last match.";
        case "NextView" -> "Follow the next living teammate until you respawn.";
        case "BaseView" -> "Watch your own base from above until you respawn.";
        case "G0" -> "Skip preparation. The short starting countdown still plays.";
        case "Return" -> "After the round, teleport players back to their pre-match locations.";
        case "ProtectArena" -> "With a boundary, visitors can watch but cannot fight, mine or build in the arena.";
        case "Friendly" -> "On: teammates can hurt one another when world PvP is enabled.";
        case "Draw" -> "Place both flags within the selected radius; missing chunks may be generated on request.";
        case "ViewRed", "ViewBlue" -> "Teleport to the placed flag to inspect its site.";
        case "SetRed", "SetBlue" ->
            "Place the flag at your feet. Press Esc and walk to the next position.";
        case "SpawnR", "SpawnB" ->
            "Set this team’s spawn at your feet, at any distance from its flag.";
        case "Swap" -> "Exchange Red and Blue flag locations.";
        case "RoundCheck" -> "Check which section to confirm next.";
        case "Force" -> "Starts immediately with joined players, even if they have not marked ready.";
        case "Near", "Far", "DefaultSpawn" ->
            "Clear both pins. Each spawn rolls a new direction and distance up to 24 m.";
        case "CaptureKit" ->
            "Replace the kit with your item types and counts. Custom data is not copied.";
        case "GuardKit" -> "Add an iron sword, a shield and four food items to the kit.";
        case "ScoutKit" -> "Add a bow, 24 arrows and four food items.";
        case "BuilderKit" -> "Add a pickaxe, a hatchet and four food items.";
        case "Empty" -> "Clear all starting gear and summons. Saved kits are unchanged.";
        case "Add" -> "Give every player one more of the item in your active slot.";
        case "Remove" -> "Subtract one held item from the kit, not your own inventory.";
        case "Catalog" ->
            catalog
                ? "Keep these additions and return to Starting kit."
                : "Add individual items to the shared kit.";
        case "More" ->
            results
                ? "View the next player’s match statistics."
                : "Inspect the next item and its quantity in the starting kit.";
        case "Decoys" -> "Add one running copy per player. Conceding a point gives one extra.";
        case "W0" -> "Select an arena size.";
        case "W100", "W250", "W500", "W1000", "W2500", "W5000", "W10000" ->
            "Set the width. A centre you marked manually stays in place.";
        case "W6000000" -> "Play without an outer wall. Random searches still use the centre.";
        case "Center" -> "Set the arena centre at your current location.";
        case "Less", "Plus" -> "Adjust random search by 25 m, limited by the arena edge.";
        case "VoiceChat" -> switch (g.voiceMode) {
          case "ALL" -> "Nearby players can hear one another. Distance still matters.";
          case "OFF" -> "No player voice is sent to or received by CTF participants during a match.";
          default -> "Nearby teammates only. Distance still matters.";
        };
        case "RemoveBases" -> "Removes summoned prebuilt bases after a match. Player-built grace-period structures stay.";
        case "RandomForts" -> "Choose two published bases. One design can serve both teams.";
        case "FNone" -> "Clear both teams’ structure selections. Does not remove flags or terrain.";
        case "FPrev", "FNext" ->
            "Cycle full-size bases or None. Structures replace terrain. Back up your world.";
        case "Special" ->
            specialPage
                ? "Return to equipment."
                : "Give each player deployable allies, decoys or a healing beacon.";
        case "Guard" -> "Right-click to deploy, including during grace. Fights at close range.";
        case "Ranger" -> "Right-click to deploy, including during grace. Uses native ranged AI.";
        case "Beacon" -> "Heals allies within 5 m by 4% every 0.8 seconds for 12 seconds.";
        case "BridgeEgg" -> "Per-team quantity. Assigned randomly among teammates at match start. Throw to lay your team’s glass along a long arc.";
        case "Chest" -> "Deposit or withdraw items from your team’s shared chest.";
        case "Ban" -> "Ban this item for the match.";
        case "Allow" -> "Remove all bans.";
        case "Slot", "SlotPrev" ->
            "Change the selected setup slot. Loading or saving is a separate step.";
        case "Save" -> "Name the setup above. Saving stores settings, not terrain.";
        case "Load" ->
            "Replace settings with the selected setup. Players and scores are not loaded.";
        case "Explore" -> "Move freely outside the enemy ring, 47% of the distance between bases.";
        case "Stay" -> "Remain inside your team's ring, 47% of the distance between bases.";
        case "Ready" -> "Show the host you're ready. Click again to return to waiting.";
        case "Start" -> "Launch with the current roster. Everyone must be ready; solo is allowed.";
        case "Recall" -> "TP back to Base once within 60s after grace. Drops any carried flag.";
        case "Drop" -> "Leave the enemy flag here. Attackers can pick it up after two seconds.";
        case "Adv" -> "Locked Terrain: players cannot place or break blocks.";
        case "Surv" ->
            "Editable Terrain: place and break blocks outside protected flag areas. Changes persist.";
        case "Confirm" -> "Opens a confirmation screen. Nothing changes yet.";
        case "Clear" -> "Remove everyone from teams and reset ready status.";
        case "WriteKit" ->
            "Save selected gear and summons. Replacing a kit needs confirmation.";
        case "Library" ->
            library
                ? "Return to kit editing without changing your inventory."
                : "Browse kits saved in this world.";
        case "Shuffle" -> "Randomly split current participants as evenly as possible.";
        case "Close" -> "Close this screen. Reopen with /ctf.";
        default ->
            key.matches("C[0-9]+")
                ? "First team to capture " + key.substring(1) + " wins."
                : key.matches("S[0-4]")
                    ? "Stalemate begins after "
                        + times(g.limit[key.charAt(1) - 48])
                        + " of both flags being held."
                    : key.matches("G[0-9]+")
                        ? "Prepare for "
                            + times(Integer.parseInt(key.substring(1)))
                            + " before flags can be taken."
                        : normalInfo;
      };
    }

    static boolean advanceRequested(String key) {
      return "Advance".equals(key);
    }

    boolean selected(String k) {
      return k.equals("ScoutTime" + g.scoutSeconds)
          || k.equals("ScoutCenter") && g.fromCenter()
          || k.equals("EnemyNames")&&g.enemyNames
          || k.equals("Bands") && g.bands
          || k.equals("SetupSlot" + slotIndex)
          || k.equals("Loss" + g.loss)
          || k.equals("W" + g.width)
          || k.equals("FNone") && g.bare()
          || g.specials.contains("Bobe_" + k)
          || k.equals("Supply") && g.supply != null
          || (k.equals("DefaultSpawn") && g.spawnAt[0] == null && g.spawnAt[1] == null)
          || k.equals(g.adventure ? "Adv" : "Surv")
          || k.equals(g.choice ? "Free" : "Even")
          || k.equals("ProtectArena") && g.protectedArena
          || k.equals("RemoveBases") && g.removeBases
          || k.equals("FlagBeams") && g.flagBeams
          || k.equals(g.tracking ? "TrackYes" : "TrackNo")
          || g.grace > 0 && k.equals(g.explore ? "Explore" : "Stay")
          || k.equals("C" + g.target)
          || k.equals("G" + g.grace)
          || k.equals("S" + g.speed)
          || k.equals("Friendly") && g.friendly
          || k.equals("Return") && g.autoReturn
          || k.equals("Ready") && g.ready.contains(p.getUuid())
          || k.equals("Decoys") && g.decoys
          || k.equals("NoSupply") && g.supply == null;
    }

    void joined(UUID id) {
      g.ready.remove(id);
      int i = g.team.get(id);
      splash(p, "You joined the " + names[i] + " team", "", i == 0 ? "#ff757c" : "#78b9ff", 1.8f);
    }

    int offset;
    boolean results, confirm;
    Set<String> allowed = new HashSet<>();
    int shown;
    long version;
    boolean wasLive;

    boolean canDismiss(){
      return !g.live && g.host!=null && !g.host.equals(p.getUuid()) && op(p)
          && !PermissionsModule.get().getGroupsForUser(g.host).contains("hytale:Admin");
    }
    boolean admin() {
      return eligible() && p.getUuid().equals(g.host);
    }

    String on(boolean value) {
      return value ? "On" : "Off";
    }

    String point(int i) {
      var v = g.f[i].home;
      return v == null
          ? "unset"
          : String.format(
              "%d, %d, %d", (int) Math.floor(v.x), (int) Math.floor(v.y), (int) Math.floor(v.z));
    }

    String times(int sec) {
      return sec == 0
          ? "Off"
          : sec < 60
              ? sec + " sec"
              : sec % 60 == 0 ? sec / 60 + " min" : String.format("%d:%02d", sec / 60, sec % 60);
    }

    String brief(int n) {
      return switch (n) {
        case 0 -> g.adventure ? "Locked Terrain" : "Editable Terrain";
        case 1 -> (g.choice ? "Choice" : "Balanced") + " • Colours " + on(g.bands);
        case 2 -> "Fire " + on(g.friendly) + " • Return " + on(g.autoReturn);
        case 3 -> (g.tracking?"Both flags":"Own flag")+(g.flagBeams?" • Beacons":"");
        case 4 -> g.adventure ? "Editable Terrain only" : g.supply == null ? "Disabled" : "Shared supplies";
        case 5 -> g.bans.isEmpty() ? "No bans" : g.bans.size() + " banned";
        case 6 -> {
          var all = g.startingItems();
          yield all.isEmpty()
              ? "Empty kit"
              : all.size()
                  + " types • "
                  + all.values().stream().mapToInt(Integer::intValue).sum()
                  + " per player";
        }
        case 7 ->
            g.grace == 0
                ? "No grace"
                : times(g.grace) + (g.explore ? " • Explore" : " • Stay at base");
        case 8 -> "First to " + g.target;
        case 9 -> times(g.resetTime[g.speed]) + " to return";
        case 10 ->
            (g.width == 6000000 ? "No Boundary" : g.width + " m")
                + (g.bare() ? " • No forts" : " • Forts");
        case 14 -> g.bare()?"No bases":"Red: "+Workshop.name(g.fort)+" / Blue: "+Workshop.name(g.blueFort)+(g.removeBases?" • Remove":" • Keep");
        case 13 -> g.playerBases?"Players • "+times(g.scoutSeconds):
            g.f[0].home == null || g.f[1].home == null
                ? "Set both flags"
                : Math.round(g.flat(g.f[0].home, g.f[1].home))
                    + " m apart"
                    + (g.loadedStep() == 11 ? "" : " • Review");
        case 11 -> g.ready.size() + " / " + g.team.size() + " ready";
        case 12 -> g.loss == 0 ? "Keep items" : g.loss + "% per stack";
        default -> "";
      };
    }

    void rail(UICommandBuilder b, UIEventBuilder e) {
      b.set(
          "#CheckCount.Text",
          "REQUIRED   •   " + g.checksDone.size() + " / " + (Game.route.length-(g.adventure?1:0)) + " confirmed");
      b.set("#Rail.AutoScrollDown", progress(currentSection()) >= 9);
      for (int i = 0; i < railCount(); i++) {
        int n=railSection(i),target=railTarget(i,g);
        String tag = "Nav" + i, sel = "#" + tag;
        String navLabel=Game.sections[n];
        boolean skipped=g.skipSection(n),here=currentSection()==n;
        boolean done=g.checksDone.containsKey(n);
        b.set(sel + "Active.Visible", here);
        b.set(sel + "Stripe.Visible", here);
        b.set(sel + "Inactive.Visible", skipped);
        b.set(sel + "Summary.Text", brief(n));
        String status = skipped ? "Skip" : done ? "Done" : here ? "Here" : "Pending";
        for (String mark : List.of("Skip", "Done", "Here", "Pending"))
          b.set(sel + mark + ".Visible", status.equals(mark));
        if (skipped) b.set(sel + "Text.Text", navLabel);
        else bind(b, e, tag, "Jump" + target, navLabel);
      }
    }

    void jump(int n) {
      if (n < 0 || n >= Game.route.length || g.skipSection(n)) return;
      picking = library = writeKit = catalog = specialPage = setupFiles = false;
      slotIndex = -1;
      replaceName = kitReplace = "";
      offset = 0;
      g.terrainStep=n==13;
      g.baseStep=n==14;
      g.step=n==13||n==14?10:n;
      g.sound(p, "Click");
      rebuild();
    }

    void bind(UICommandBuilder b, UIEventBuilder e, String tag, String key, String label) {
      allowed.add(key);
      tags.put(key, tag);
      b.set("#" + tag + "Text.Text", label);
      e.addEventBinding(
          CustomUIEventBindingType.Activating,
          "#" + tag,
          key.equals("Find")?EventData.of("Action",key).put("@Label","#Query.Value"):
          (key.equals("Save") || key.equals("WriteKit"))
              ? EventData.of("Action", key).put("@Label", "#PresetName.Value")
              : EventData.of("Action", key),
          false);
      e.addEventBinding(
          CustomUIEventBindingType.MouseEntered,
          "#" + tag,
          EventData.of("Action", "?" + key),
          false);
      e.addEventBinding(
          CustomUIEventBindingType.MouseExited, "#" + tag, EventData.of("Action", "?"), false);
    }

    private volatile int chatGeneration;
    void showIncomingChat(String line) {
      int token = ++chatGeneration;
      var update = new UICommandBuilder();
      update.set("#IncomingChatText.Text", line);
      update.set("#IncomingChat.Visible", true);
      sendUpdate(update, null, false);
      java.util.concurrent.CompletableFuture.delayedExecutor(8, java.util.concurrent.TimeUnit.SECONDS)
          .execute(() -> {
            var ref = p.getReference();
            if (token != chatGeneration || ref == null || !ref.isValid()) return;
            var world = ref.getStore().getExternalData().getWorld();
            world.execute(() -> {
              var player = ref.getStore().getComponent(ref, Player.getComponentType());
              if (player == null || player.getPageManager().getCustomPage() != this || token != chatGeneration) return;
              var hide = new UICommandBuilder();
              hide.set("#IncomingChat.Visible", false);
              sendUpdate(hide, null, false);
            });
          });
    }

    public void build(Ref<EntityStore> r, UICommandBuilder b, UIEventBuilder e, Store<EntityStore> s) {
      buildContent(r, b, e, s);
      b.append("BobeChat.ui");
    }

    private void buildContent(
        Ref<EntityStore> r, UICommandBuilder b, UIEventBuilder e, Store<EntityStore> s) {
      if(g.live)desk.open=false;
      if(desk.open){desk.build(this,b,e,s);return;}
      pulseVersion++;
      boolean lobby = !admin() && !g.live && !results && !confirm && !settings;
      boolean grid =
          admin() && !g.live && !results && !confirm && (g.step == 5 || g.step == 6 && picking);
      boolean wizard = admin() && !g.live && !results && !confirm && !settings;
      boolean slider = wizard && g.step == 10 && g.terrainStep && !g.playerBases;
      if(!g.live&&(!wizard||g.step!=11||setupFiles))overview=false;
      boolean browsing=wizard&&catalog&&g.step==6;
      if(!results&&!overview&&!browsing)b.append(
          wizard
              ? (grid ? "SetupInventoryV82.ui" : slider ? "SetupArenaV82.ui" : "SetupBobeV82.ui")
              : lobby ? "Waiting.ui" : "Bobe.ui");
      if (wizard) g.reviewChanges();
      var id = p.getUuid();
      allowed.clear();
      tags.clear();
      version = g.epoch;
      wasLive = g.live;
      shown = g.step;
      shownData=viewData(s);
      if(browsing){browser(b,e);return;}
      if(lobby){b.set("#Workshop.Visible",op(p)||g.shop.hasPublic());bind(b,e,"Workshop","Workshop",op(p)?"Base Workshop":"Building Plots");}
      if(lobby)bind(b,e,"Creator","Creator","Created by ItsBrody   •   YouTube");
      if(overview){
        b.append("RoundOverview.ui");
        b.set("#Summary.Text",brief(0)+"    •    First to "+g.target+"    •    "+brief(11));
        String[] details={
          (g.choice?"Choose sides":"Balanced joins")+"   •   Team colours: "+on(g.bands),
          "Enemy names: "+on(g.enemyNames)+"   •   Friendly fire: "+on(g.friendly),
          brief(3)+"   •   Reset: "+times(g.resetTime[g.speed]),
          "Grace: "+brief(7)+"   •   Stalemate: "+times(g.limit[g.speed]),
          (g.width==6000000?"No Boundary":g.width+" m across")+"   •   Visitors: "+(!g.bounded()?"Unrestricted":g.protectedArena?"Watch only":"Open"),
          g.playerBases?"Players • "+times(g.scoutSeconds)+(g.fromCenter()?" • TP to centre":" • Start in place"):brief(13),
          Workshop.name(g.fort)+"  /  "+Workshop.name(g.blueFort)+(g.bare()?"":g.removeBases?" • Remove":" • Keep"),
          brief(6)+"   •   "+brief(5),
          "Death: "+brief(12)+"   •   Chest: "+on(!g.adventure&&g.supply!=null),
          g.autoReturn?"Return to pre-match positions":"Stay in the arena"};
        for(int n=0;n<details.length;n++)b.set("#Value"+n+".Text",details[n]);
        normalInfo=g.live?"Read only   •   Match in progress.":"Read only   •   Return to Ready Check to edit settings or start.";
        b.set("#Info.Text",normalInfo);bind(b,e,"Exit","EndOverview",g.live?"Back to match":"Back to Ready Check");return;
      }
      if (results) {
        b.append("Standings.ui");
        var view = g.live ? roundView(g) : g.lastRound;
        int count = view == null ? 0 : view.rows().size();
        scores(
            b,
            g.live ? "Live standings" : "Last round",
            view == null ? 0 : view.red(),
            view == null ? 0 : view.blue());
        b.set("#Rows.Visible", count > 0);
        b.set("#EmptyRound.Visible", count == 0);
        for (int i = 0; i < count; i++) {
          b.append("#Rows", view.sides().get(i) == 1 ? "RoundBlue.ui" : "RoundRed.ui");
          for (int j = 0; j < 7; j++)
            b.set("#Rows[" + i + "] #Stat" + j + ".Text", view.rows().get(i)[j]);
        }
        String[] fallback = {
          "Individual scoring",
          "Capture   +10     •     Kill   +2     •     Assist   +1",
          "",
          "Only captures count towards the team victory."
        };
        for (int i = 0; i < 4; i++)
          b.set("#Recap" + i + ".Text", view == null ? fallback[i] : view.details()[i]);
        normalInfo =
            count == 0
                ? ""
                : count
                    + (count == 1 ? " player" : " players")
                    + (count > 6 ? "    •    Scroll for more players" : "");
        b.set("#Info.Text", normalInfo);
        bind(b, e, "Exit", "Cancel", "Return");
        return;
      }
      boolean setup = wizard;
      var side = g.team.get(id);
      List<String> a = new ArrayList<>();
      String title = "Capture the Flag",
          q = "Choose a team",
          hint = "The host sets up the round. Reopen /ctf to see changes.",
          state =
              "Red   "
                  + Collections.frequency(g.team.values(), 0)
                  + "        /        Blue   "
                  + Collections.frequency(g.team.values(), 1),
          info = "Esc closes this panel. Open /ctf to return.",
          go = null,
          goLabel = "",
          back = "Results",
          backLabel = "Results",
          exit = "Close",
          exitLabel = "Close";
      if (settings) {
        title = "Host’s game settings";
        q =
            (g.adventure ? "Locked Terrain" : "Editable Terrain")
                + "   /   First to "
                + g.target
                + "   /   Grace: "
                + times(g.grace);
        hint =
            "Flag reset: "
                + times(g.resetTime[g.speed])
                + "   •   Tracking: "
                + on(g.tracking)
                + "   •   Friendly fire: "
                + on(g.friendly);
        state =
            "Teams: "
                + (g.choice ? "Free choice" : "Balanced")
                + "    /    "
                + g.startingItems().size()
                + " kit types   /   "
                + g.bans.size()
                + " banned";
        back = "ReturnLobby";
        backLabel = "Back to lobby";
        info = "Read only   •   Host: " + (g.host == null ? "Not assigned" : g.hostName);

      } else if (confirm && admin()) {
        title = "Match control";
        q = g.live ? "Stop this round?" : "Stop hosting?";
        hint =
            g.live
                ? "This ends play for everyone."
                : "Your settings stay here. Another eligible host can continue.";
        go = g.live ? "Stop" : "Release";
        goLabel = g.live ? "End round" : "Stop hosting?";
        back = "Cancel";
        backLabel = g.live ? "Cancel" : "Go back";
      } else if (setup) {
        title =
            new String[] {
                  "Terrain rules",
                  "Teams",
                  "Match rules",
                  "Flag visibility",
                  "Team chest",
                  "Banned items",
                  "Starting kit",
                  "Grace period",
                  "Capture goal",
                  "Flag reset",
                  "Place Flags",
                  "Ready Check",
                  "Death drops"
                }
                [g.step];
        back = g.step == 0 ? "Confirm" : "Prev";
        backLabel = g.step == 0 ? "Stop hosting" : "Back";
        exit = "Confirm";
        exitLabel = "Stop hosting";
        if (g.step == 0) {
          exit = null;
        }
        go = "Advance";
        goLabel = "Continue   >";
        info = "Use /ctf to resume this step.";
        switch (g.step) {
          case 0 -> {
            q = "Can players change the terrain?";
            hint = "Locked Terrain prevents building and mining. Editable Terrain allows both.";
            state =
                "Selected: "
                    + (g.adventure ? "Locked Terrain" : "Editable Terrain")
                    + (g.presetName.isBlank() ? "" : "   /   Based on: " + g.presetName);
            Collections.addAll(a, "Adv:Locked Terrain", "Surv:Editable Terrain");
            for (int n = 0; n < 3; n++)
              if (!g.presetLabel(s.getExternalData().getWorld(), n).isEmpty()) {
                a.add("Setups:Load setup…");
                break;
              }
            info = "Save rules at Ready Check before starting.";
          }
          case 1 -> {
            q = "Team settings";
            hint = "Set join rules, colours, nameplates, and voice.";
            state += "     /     " + (g.choice ? "Free choice" : "Balanced joins") + "     /     Voice: " + g.voiceLabel();
            info = "Voice needs Hytale Audio enabled. Enter opens chat.";
            Collections.addAll(
                a,
                "Free:Choose sides",
                "Even:Balanced joins",
                "Bands:Team Colours: " + on(g.bands),"EnemyNames:Enemy nameplates: "+on(g.enemyNames),
                "VoiceChat:Voice: " + g.voiceLabel());
          }
          case 2 -> {
            q = "Set match and visitor rules";
            hint = "Choose friendly fire, return, and visitor access.";
            state = "Friendly fire: " + on(g.friendly)
                + "   /   Return: " + on(g.autoReturn)
                + "   /   Visitors: " + (g.protectedArena ? "Watch only" : "Open");
            Collections.addAll(a, "Friendly:Toggle friendly fire", "Return:Return after match", "ProtectArena:Visitor access: "+(g.protectedArena?"Watch only":"Open"));
            info="Watch-only visitors need an arena boundary.";
          }
          case 12 -> {
            q = "How much should players drop on death?";
            hint = "Carried flags always drop.";
            state = g.loss == 0 ? "Keep inventory" : "Drop " + g.loss + "% per stack";
            for (int rate : new int[] {0, 10, 25, 50, 75, 100})
              a.add("Loss" + rate + ":" + (rate == 0 ? "Keep items" : rate + "%"));
          }
          case 3 -> {
            q = "Set flag visibility";
            hint = "Compass tracking and sky beacons are separate.";
            state = "Compass: " + (g.tracking?"Both flags":"Own flag")+"   /   Beacons: "+on(g.flagBeams);
            Collections.addAll(a, "TrackYes:Both flags", "TrackNo:Own flag only","FlagBeams:Flag beacons: "+on(g.flagBeams));
          }
          case 4 -> {
            q = "Give each team a shared chest?";
            hint = "Each player gets a chest item; contents are shared by team.";
            state = g.supply == null ? "No supplies" : g.supply;
            Collections.addAll(a, "Supply:Team chest", "NoSupply:No supplies");
          }
          case 5 -> {
            q = "Which items are banned?";
            hint = "Click an item to ban or allow it.";
            state = g.bans.size() + " banned   /   Red = banned";
            info = "Your original inventory is backed up and restored after the match.";
            a.add("Allow:Clear bans");
          }
          case 6 -> {
            if (picking) {
              q = "Choose starting items";
              hint = "Click a stack to add its quantity. Click again to remove that item type.";
              state = summary();
              info = "Green = selected   /   Red = banned";
              a.add("Empty:Clear kit");
              go = back = "PickItems";
              goLabel = "Done";
              backLabel = "Back";
              break;
            }
            if (specialPage) {
              title = "Specials & summons";
              q = "Set deployable specials";
              hint = "Bridge Egg quantity is per team and assigned to random teammates.";
              state = summary();
              for (String item :
                  List.of("Guard", "Ranger", "Decoys", "Beacon", "BridgeEgg")) {
                String label =
                    switch (item) {
                      case "Guard" -> "Swordsman";
                      case "Ranger" -> "Archer";
                      case "Decoys" -> "Decoy";
                      case "BridgeEgg" -> "Bridge Egg • per team";
                      default -> "Healing beacon";
                    };
                a.add(item + ":" + label + " x" + g.amount(item));
              }
              a.add("ClearSpecial:Clear all specials");
              go = "Special";
              goLabel = "Done";
              back = "Special";
              break;
            }
            if (library) {
              var files = g.kits(s);
              if (kitIndex >= files.size()) kitIndex = 0;
              go = back = "Library";
              goLabel = "Done";
              backLabel = "Back";
              if (writeKit) {
                title = "Save this Kit";
                q = "Name your selected kit";
                hint = "Saves selected equipment, quantities, armour and summons.";
                a.add(
                    "WriteKit:"
                        + (kitReplace.isEmpty() ? "Save this Kit" : "Confirm overwrite"));
                info = "Use a new name to keep both kits. Arena rules are saved separately.";
              } else {
                title = "Load Kit";
                q =
                    files.isEmpty()
                        ? "No kits saved yet"
                        : "Use this kit for every player?";
                state =
                    files.isEmpty()
                        ? "Select equipment, then choose Save this Kit."
                        : files.get(kitIndex)
                            + "    /    "
                            + (kitIndex + 1)
                            + " of "
                            + files.size();
                hint = "Select a kit to preview its equipment and summons.";
                if (!files.isEmpty()) {
                  if (files.size() > 1) a.add("KitPrev:< Previous");
                  a.add("KitLoad:Use this kit");
                  if (files.size() > 1) a.add("KitNext:Next >");
                }
                if (!files.isEmpty())
                  try {
                    var preview = new Game();
                    preview.kitFile(s, p, files.get(kitIndex), false);
                    hint = gear(preview);
                    info = summons(preview);
                  } catch (Exception ex) {
                    info = "Cannot read this kit.";
                    a.remove("KitLoad:Use this kit");
                  }
              }
              break;
            }
            q = "Choose starting gear";
            hint = "Choose items, saved kits, and deployable specials.";
            state = summary();
              Collections.addAll(
                  a,
                  "PickItems:See inventory",
                  "Catalog:Add individual items",
                  "Special:Specials & summons",
                  "Library:Load Kit",
                  "KitSavePage:Save this Kit",
                  "Empty:Clear kit");
            info =
                g.startingItems().isEmpty()
                    ? "No starting items selected."
                    : g.startingItems().entrySet().stream()
                            .limit(3)
                            .map(x -> x.getKey().replace('_', ' ') + " x" + x.getValue())
                            .collect(java.util.stream.Collectors.joining("  •  "))
                        + (g.startingItems().size() > 3
                            ? "  +" + (g.startingItems().size() - 3) + " more"
                            : "");
          }
          case 7 -> {
            q = "Set the grace period";
            hint = "Choose Explore or Stay at base, then set a duration.";
            state =
                g.grace == 0
                    ? "Grace off"
                    : (g.explore ? "Explore" : "Stay at base") + "     /     " + times(g.grace);
            Collections.addAll(a, "Explore:Explore", "Stay:Stay at base", "G0:No grace");
            for (int n : new int[] {120, 300, 600, 900, 1200, 1800, 2400, 2700, 3600})
              a.add("G" + n + ":" + times(n));
          }
          case 8 -> {
            q = "Set the capture goal";
            hint = "First team to reach it wins.";
            state = "First to " + g.target;
            for (int n : new int[] {1, 2, 3, 4, 5, 10, 20})
              a.add("C" + n + ":" + n + (n == 1 ? " capture" : " captures"));
          }
          case 9 -> {
            q = "Set flag timers";
            hint = "This sets return time and stalemate delay.";
            state =
                "Reset: "
                    + times(g.resetTime[g.speed])
                    + "     /     Stalemate: "
                    + times(g.limit[g.speed]);
            for (int n = 0; n < 5; n++)
              a.add("S" + n + ":" + times(g.resetTime[n]) + (n == 1 ? "  •  default" : ""));
          }
          case 10 -> {
            if (g.center == null)
              g.center =
                  new Vector3d(
                      s.getComponent(r, TransformComponent.getComponentType()).getPosition());
            if (!g.terrainStep && !g.baseStep) {
              title = "Arena Boundary";
              q = "Set the arena boundary";
              hint = "Choose a size and centre. Flags and bases come next.";
              state = g.width == 6000000 ? "No Boundary" : g.width + " m across";
              Collections.addAll(
                  a,
                  "W100:100 m",
                  "W250:250 m",
                  "W500:500 m",
                  "W1000:1,000 m",
                  "W2500:2,500 m",
                  "W5000:5,000 m",
                  "W10000:10,000 m",
                  "W6000000:No Boundary",
                  "Center:Set Arena Center Here");
              info = !g.bounded()?"No Boundary disables visitor restrictions.":g.protectedArena?"Visitors can watch only; no fighting or building.":"Visitors can fight and build.";
              goLabel = "Continue   >";
              break;
            }
            if (!g.terrainStep && g.baseStep) {
              title = "Prebuilt Bases";
              q = "Choose the bases for this match.";
              state = g.bare()?"No prebuilt bases":"Red: "+Workshop.name(g.fort)+"   /   Blue: "+Workshop.name(g.blueFort);
              hint = Workshop.books.isEmpty()?"No saved bases yet. OPs can publish bases in Base Workshop.":"Choose one published design per team; the same design may be used twice.";
              Collections.addAll(a,"FPrev:Red: "+Workshop.name(g.fort),"FNone:Clear Team Structures","FNext:Blue: "+Workshop.name(g.blueFort),"RandomForts:Pick 2 Random Bases","RemoveBases:Remove bases after match: "+on(g.removeBases));
              info = g.removeBases?"Prebuilt bases and foundations removed after the match.":"Prebuilt bases remain after the match.";
              goLabel = "Continue to Place Flags   >";
              break;
            }
            if (g.playerBases) {
              title = "Player flag placement";
              q = "Set scouting time";
              hint = "Each team sends a bearer to place its flag before time runs out.";
              state =
                  times(g.scoutSeconds)
                      + "   /   "
                      + (g.fromCenter() ? "Teleport to centre" : "Start in place")
                      + "   /   Both teams required";
              for (int sec : Game.placementTimes)
                a.add("ScoutTime" + sec + ":" + times(sec));
              if (g.bounded()) a.add("ScoutCenter:TP to centre: " + on(g.centerStart));
              a.add("Delegate:Host / random placement");
              info =
                  g.bounded()
                      ? "First flag has priority. Timeout uses the nearest valid ground."
                      : "No Boundary: players start where they are. No centre teleport.";
              break;
            }
            q = "Place both flags at least " + g.minimumGap() + " m apart";
            hint = "Set each flag here or search for random sites.";
            String gap =
                g.f[0].home == null || g.f[1].home == null
                    ? "—"
                    : String.format(Locale.ROOT, "%.1f m apart", g.flat(g.f[0].home, g.f[1].home));
            state = "Red: " + point(0) + "   •   " + gap + "   •   Blue: " + point(1);
            Collections.addAll(
                a,
                "SetRed:Set Red flag here",
                "Swap:Swap flags",
                "SetBlue:Set Blue flag here",
                "SpawnR:Set Red spawn here",
                "DefaultSpawn:Random spawns",
                  "SpawnB:Set Blue spawn here",
                  "ViewRed:See Red flag",
                  "Draw:Randomly Place Flags",
                  "ViewBlue:See Blue flag",
                  "Delegate:Let players place",
                  "Center:Set Arena Center Here");
            info = "Spawns: Red " + (g.spawnAt[0] == null ? "random" : "fixed")
                + " / Blue " + (g.spawnAt[1] == null ? "random" : "fixed") + ".";
            goLabel = "Continue   >";
          }
          case 11 -> {
            state += "     /     You: " + (side == null ? "Not playing" : names[side]);
            q = "Ready to play?";
            Collections.addAll(
                a,
                g.choice ? "Red:Play Red" : "Balance:Play • balanced",
                g.choice ? "Blue:Play Blue" : "Shuffle:Shuffle teams",
                "Leave:Leave team",
                side == null
                    ? "RoundInfo:Round overview"
                    : "Ready:" + (g.ready.contains(id) ? "Ready • undo" : "Mark ready"),
                "Clear:Clear teams",
                g.unfinished()<0?"Force:Force start":"RoundCheck:Next unfinished",
                "Setups:Save setup…",
                "Restart:Review from start",
                g.choice ? "Shuffle:Shuffle teams" : "RoundInfo:Round overview");
            if(side==null&&!g.choice)a.remove(a.size()-1);
            if(side!=null&&g.choice)a.add("RoundInfo:Round overview");
            go = "Start";
            goLabel = g.allReady() ? "Start match" : "Start when ready";

            info = g.playerBases?"Player flag placement needs one online player per team.":"Save setup to reuse these rules; saving is optional.";
            hint="Ready: "+g.ready.size()+" / "+g.team.size()+"   •   Return: "+on(g.autoReturn)+"   •   Live updates";
          }
        }
      } else {
        if (g.live) {
          a.add("ChatMode:"+(g.teamChat.contains(id)?"Chat: Team • toggle":"Chat: Global • toggle"));
          a.add("RoundInfo:Game settings overview");
          title = "Match in progress";
          q = "Red   " + g.score[0] + "    :    " + g.score[1] + "   Blue";
          hint = g.flag(0) + "      /      " + g.flag(1);
          state = side == null ? "Watching" : "Playing for " + names[side];
          info = g.status;
          if(g.constructing()){
            title="Building bases";
            q=Workshop.name(g.fort)+"   /   "+Workshop.name(g.blueFort);
            hint="Wait for construction to finish. Match time has not started.";
          }else if (g.scouting) {
            title = "Flag placement";
            q = "Scouting   /   " + (int) Math.ceil(g.scoutLeft) + "s remaining";
            hint = "Opponents are hidden. No combat or building until both bases are placed.";
            info = "Each team gathers at its flag once placed.";
            if (side != null && g.f[side].home == null) {
              UUID bearer = g.bearers[side];
              hint =
                  "Flag bearer: "
                      + g.roster.getOrDefault(bearer, "Teammate")
                      + "   /   Right-click ground to plant";
              var friends = new ArrayList<UUID>();
              for (var friend : s.getExternalData().getWorld().getPlayerRefs())
                if (g.canVisit(id, friend.getUuid())) friends.add(friend.getUuid());
              friends.sort(Comparator.comparing(x -> g.roster.getOrDefault(x, "")));
              if (friends.remove(bearer))
                a.add("Visit" + bearer + ":Flag • " + g.roster.getOrDefault(bearer, "Bearer"));
              int pages = Math.max(1, (friends.size() + 8) / 9);
              visitPage %= pages;
              for (int j = visitPage * 9; j < Math.min(friends.size(), visitPage * 9 + 9); j++) {
                var mate = friends.get(j);
                a.add("Visit" + mate + ":TP • " + g.roster.getOrDefault(mate, "Teammate"));
              }
              if (pages > 1) a.add("ScoutNext:More teammates");
              info = "Select a teammate to teleport. No combat or building during placement.";
            }
          }else if (side != null && g.waiting.containsKey(id)) {
            a.add("NextView:Next teammate");
            a.add("BaseView:Watch base");
            hint = "Spectating until respawn";
          } else if (side != null) {
            if (g.teamChest(id) != null) a.add("Chest:Team chest");
            if(g.canDrop(id))a.add("Drop:Drop flag");

            if(g.canRecall(id))a.add("Recall:TP back to Base");
          }
          if (admin()) {
            go = "Confirm";
            goLabel = "Stop round";
          }
        } else {
          if(!g.joinsOpen()){
            title="Waiting lobby";
            q="A host is needed to start a CTF game.";
            hint=g.host!=null?"Waiting for the host to reconnect.":eligible()?"Start hosting below to open team selection.":"You can join a team once someone starts hosting.";
            info="Team selection opens here automatically.";
            if(side!=null)a.add("Leave:Leave roster");
          }else{
          if (g.choice) Collections.addAll(a, "Red:Join Red", "Blue:Join Blue");
          else Collections.addAll(a, "Balance:Join team", "Results:Standings");
          title = "Waiting lobby";
          a.add("Settings:View host’s game settings");
          a.add("Leave:Leave roster");
          if (side != null)
            a.add("Ready:" + (g.ready.contains(id) ? "Ready  •  undo" : "Mark ready"));

          info = g.rosterLine(s);
          q = "Ready   " + g.ready.size() + " / " + g.team.size();
          state += "     /     You: " + (side == null ? "Not playing" : names[side]);
          hint = "Setup in progress. Only " + g.hostName + " can change the rules.";
          }
        }
        if(canDismiss()){go="DismissHost";goLabel="Remove host";}
        if (g.host == null && eligible()) {
          go = "Claim";
          goLabel = g.live ? "Take over hosting" : g.step == 0 ? "Set up a game" : "Resume setup";
        }
      }
      boolean managing = setup && setupFiles && (g.step == 0 || g.step == 11);
      if (managing) {
        boolean saving = g.step == 11;
        World world = s.getExternalData().getWorld();
        a.clear();
        title = saving ? "Save match setup" : "Load match setup";
        q = saving ? "Where should this setup be saved?" : "Which setup should be loaded?";
        hint =
            saving
                ? "Select a destination, then enter a name below. Occupied saves need confirmation."
                : "Preview a name, then Load to jump to Ready check.";
        state = "Choose a saved setup";
        info = "Rules, starting gear, arena, flags and spawns. No players or scores.";
        go = back = "Setups";
        goLabel = "Cancel";
        backLabel = "Back";
        for (int j = 0; j < 3; j++) {
          String name = g.presetLabel(world, j);
          if (saving || !name.isEmpty())
            a.add("SetupSlot" + j + ":" + (name.isEmpty() ? "Empty " + (j + 1) : shortName(name)));
        }
        if (slotIndex >= 0) {
          String name = g.presetLabel(world, slotIndex);
          state = name;
          info =
              name.isEmpty()
                  ? "New save. Type a name, then Save setup."
                  : (saving ? "Destination: " : "Selected: ") + name;
          if (!saving)
            try {
              var v = new Game();
              v.preset = slotIndex;
              v.load(world);
              q = name;
              state =
                  (v.adventure ? "Locked Terrain" : "Editable Terrain")
                      + " • First to "
                      + v.target
                      + " • Grace: "
                      + times(v.grace)
                      + " • Drops: "
                      + v.loss
                      + "%";
              hint =
                  (v.choice ? "Choose teams" : "Balanced")
                      + " • Friendly fire: "
                      + on(v.friendly)
                      + " • Tracking: "
                      + on(v.tracking)
                      + " • Reset: "
                      + times(v.resetTime[v.speed]);
              info =
                  (v.width == 6000000 ? "No boundary" : v.width + " m arena")
                      + " • "
                      + v.startingItems().size()
                      + " kit types • "
                      + v.bans.size()
                      + " bans • Forts: "
                      + (v.bare()?"Off":v.removeBases?"Remove":"Keep")+(v.playerBases?" • Scout: "+times(v.scoutSeconds):"");
            } catch (Exception ex) {
              info = "Cannot preview this setup. Check the saved file.";
            }
          go = saving ? "Save" : "Load";
          goLabel =
              saving ? (replaceName.isEmpty() ? "Save setup" : "Confirm overwrite") : "Load setup";
        }
      }
      b.set(
          "#Brand.Text",
          setup
              ? "BOBE    /    SETUP    •    STEP " + progress(currentSection()) + " OF 15"
              : "BOBE    /    CAPTURE THE FLAG");
      String tip =
          setup
              ? new String[] {
                    "TERRAIN",
                    "TEAM SETTINGS",
                    "MATCH & VISITOR RULES",
                    "FLAG VISIBILITY",
                    "TEAM CHEST",
                    "BANNED ITEMS",
                    "STARTING GEAR",
                    "GRACE PERIOD",
                    "CAPTURE GOAL",
                    "FLAG TIMERS",
                    "ARENA & FLAGS",
                    "READY CHECK",
                    "DEATH DROPS"
                  }
                  [g.step]
              : "FIELD GUIDE";
      String detail =
          setup
              ? new String[] {
                    "Choose locked or editable terrain.",
                    "Join rules, colours, nameplates, proximity voice.",
                    "Set friendly fire, return, and visitor access.",
                    "Compass tracking and sky beacons.",
                    "Shared chest contents for each team.",
                    "Bans apply only during CTF.",
                    "Gear and deployables for every player.",
                    "Choose Explore, Stay, or no grace.",
                    "Set the score needed to win.",
                    "Set flag return and stalemate timers.",
                    "Arena size, flag sites, and spawns.",
                    "Join a team, ready up, and start.",
                    "Choose how much gear drops on death."
                  }
                  [g.step]
              : "Steal their flag and bring it home. Guard your own flag to score.";
      if(setup&&g.playerBases&&g.step==10&&g.terrainStep){
        tip = "BEFORE GRACE";
        detail = "Scout together with /ctf. Teams regroup at their flags before the round begins.";
      }
      if (setup && g.playerBases && g.step == 11)
        detail =
            "Player placement: "
                + times(g.scoutSeconds)
                + "   /   One player per team needed to place flags.";
      if(g.scouting&&!confirm){
        tip = "TEAM SCOUTING";
        detail =
            "The first valid flag stays. Leave at least "
                + g.minimumGap()
                + " m between flags.";
      }
      if (settings) {
        tip = "MATCH RULES";
        detail =
            (g.grace == 0 ? "No grace" : g.explore ? "Explore" : "Stay at base")
                + " / Death drops: "
                + g.loss
                + "% / Decoys: "
                + g.decoyCount
                + "    /    Return after match: "
                + on(g.autoReturn);
      }
      if (managing) {
        tip = "MATCH SETUPS";
        detail = "Save setup is on the final Ready check screen, before Start match.";
      } else if (setup && g.step == 6 && library) {
        tip = "SAVED KITS";
        detail =
            writeKit
                ? "Only selected gear and summons are saved, not your personal inventory."
                : "Use this kit replaces equipment and summons. Add individual items afterward.";
      }
      if (grid) {
        inventory(s);
        b.set("#Second.Visible", false);
        for (int j = 0; j < 36; j++) {
          String item = barKeys[j], tag = "Bar" + j;
          b.set("#" + tag + "Icon.Visible", item != null);
          if (item != null) b.set("#" + tag + "Icon.ItemId", item);

          b.set("#" + tag + "Ban.Visible", item != null && g.bans.contains(item));
          b.set(
              "#" + tag + "Pick.Visible",
              picking && item != null && g.kit.containsKey(item) && !g.bans.contains(item));
          bind(b, e, tag, tag, item == null ? "" : String.valueOf(amounts[j]));
        }
        tip = picking ? "STARTING KIT" : "FAIR PLAY";
        detail =
            picking
                ? "Copies IDs and amounts, not durability. Your inventory stays intact."
                : "Banned items are removed from players’ inventories during CTF only.";
      }
      b.set("#Options.Visible", a.size() > 6);
      b.set("#Card.Visible", !lobby && a.size() <= 6);
      b.set("#Tip.Text", tip);
      b.set("#Detail.Text", detail);
      b.set("#Title.Text", title);
      b.set("#Host.Text", g.host == null ? "WAITING FOR HOST" : "Host: " + g.hostName);
      b.set("#Question.Text",slider&&searchIssue!=null?searchIssue:q);
      if (slider) {
        hint = "Radius: " + g.reach() + " m";
        for (int j = 0; j <= 10; j++) {
          int n = g.segment(j);
          bind(b, e, "Scale" + j, "Radius" + j, "" + n);
          b.set("#Scale" + j + "Fill.Visible", g.reach() >= n);
        }
      }
      b.set("#Hint.Text", hint);
      boolean savingKit = setup && g.step == 6 && library && writeKit;
      boolean naming = managing && g.step == 11 && slotIndex >= 0;
      boolean empty = false;
      b.set("#Under.Visible", empty);
      boolean readyTeams=setup&&g.step==11&&!managing;
      if(readyTeams){
        b.set("#ReadyTeams.Visible",true);b.set("#Question.Visible",false);
        for(int teamIndex=0;teamIndex<2;teamIndex++){
          var members=new ArrayList<PlayerRef>();
          for(var member:s.getExternalData().getWorld().getPlayerRefs())
            if(Objects.equals(g.team.get(member.getUuid()),teamIndex))members.add(member);
          members.sort(Comparator.comparing(PlayerRef::getUsername,String.CASE_INSENSITIVE_ORDER));
          b.set("#TeamHead"+teamIndex+".Text",names[teamIndex]+" team   /   "+members.size()+(members.size()>2?"   •   Scroll":""));
          String list="#TeamRows"+teamIndex;
          for(int j=0;j<Math.max(1,members.size());j++){
            String label="No players yet";
            if(!members.isEmpty()){
              var member=members.get(j);var uid=member.getUuid();
              label=member.getUsername()+(id.equals(uid)?" (you)":"")+"    •    "+(g.ready.contains(uid)?"Ready":"Waiting");
            }
            b.append(list,"ReadyMember.ui");
            String selector=list+"["+j+"] #MemberName";
            if(!members.isEmpty()&&g.ready.contains(members.get(j).getUuid())){
              Message row=Message.raw(label.substring(0,label.length()-5)).color("#f5f7fb");
              row.insert(Message.raw("Ready").color("#61eda5"));b.set(selector+".TextSpans",row);
            }else b.set(selector+".Text",label);
          }
        }
      }
      b.set("#Line.Visible", !readyTeams && !naming && !savingKit);
      b.set("#PresetName.Visible", naming || savingKit);
      if (savingKit) b.set("#PresetName.Value", kitReplace);
      if (naming)
        b.set(
            "#PresetName.Value",
            replaceName.isEmpty()
                ? g.presetLabel(s.getExternalData().getWorld(), slotIndex)
                : replaceName);
      boolean showTeams = lobby || g.live && !confirm && !results && !settings;
      b.set("#TeamLine.Visible", showTeams);
      b.set("#State.Visible", !showTeams);
      if (showTeams) {
        b.set("#RedCount.Text", "" + Collections.frequency(g.team.values(), 0));
        b.set("#BlueCount.Text", "" + Collections.frequency(g.team.values(), 1));
        b.set("#YourRed.Visible", Objects.equals(side, 0));
        b.set("#YourBlue.Visible", Objects.equals(side, 1));
        b.set("#YourNone.Visible", side == null);
      }
      b.set("#State.Text", empty && g.step != 5 ? "You aren't holding anything" : state);
      if(setup&&warning&&note!=null){
        b.set("#Info.Visible",false);b.set("#Warning.Visible",true);
        b.set("#Problem.Text","!   "+note);pulseWarning(r,s,pulseVersion);
      }
      normalInfo = note == null ? info : note;
      b.set("#Info.Text", note == null ? info : note);
      for (int n = 0; n < progressMarkerCount(setup); n++)
        b.set("#P" + n + ".Visible", !setup || n < progressMarkers(currentSection()));
      if(!setup)b.set("#FinishArena.Visible", true);
      if (!lobby)
        for (int row = 0; row < 4; row++) {
          int count = a.size() - row * 3;
          b.set("#One" + row + ".Visible", count == 1);
          b.set("#Two" + row + ".Visible", count == 2);
        }
      for (int i = 0; i < 12; i++) {

        if (lobby && i >= 5) continue;
        b.set("#Act" + i + ".Visible", i < a.size());
        if (i < a.size()) {
          var pair = a.get(i).split(":", 2);
          String key = pair[0];
          boolean red = Set.of("Red", "SetRed", "SpawnR", "FPrev").contains(key),
              blue = Set.of("Blue", "SetBlue", "SpawnB", "FNext").contains(key);
          String tag = "#Act" + i;
          if (key.equals("Force")) b.set(tag+"Force.Visible",true);
          if (key.equals("Center")) b.set(tag + "Yellow.Visible", true);
          b.set(tag + "Green.Visible", selected(key));
          boolean redBaseNone = key.equals("FPrev") && g.fort == 0;
          boolean blueBaseNone = key.equals("FNext") && g.blueFort == 0;
          boolean defaultSpawn = (key.equals("SpawnR") || key.equals("SpawnB")) && selected("DefaultSpawn");
          b.set(tag + "Muted.Visible", defaultSpawn);
          b.set(tag + "MutedRed.Visible", redBaseNone);
          b.set(tag + "MutedBlue.Visible", blueBaseNone);
          if (redBaseNone || blueBaseNone || defaultSpawn) red = blue = false;
          b.set(tag + "Red.Visible", red);
          b.set(tag + "Blue.Visible", blue);
          bind(b, e, "Act" + i, key, pair[1]);
        }
      }
      if (setup) {
        rail(b, e);
        if (g.step == 11 && !managing && g.unfinished() >= 0) {
          go = "ReviewMissing";
          goLabel = "Review unfinished";
          b.set(
              "#Hint.Text",
              "Continue to confirm: "
                  + Game.sections[g.unfinished()]
                  + ". Use the checklist to review any section.");
        }
      }
      if(go==null)b.set("#Go.Visible",false);else bind(b, e, "Go", go, goLabel);
      bind(b, e, "Back", back, backLabel);
      if(exit==null)b.set("#Exit.Visible",false);else bind(b, e, "Exit", exit, exitLabel);
    }

    void flashButton(String button,Ref<EntityStore> r,Store<EntityStore> s,Input d){
        if (blinking) return;
        blinking = true;
        var u = new UICommandBuilder();
        u.set("#" + button + "Flash.Visible", true);
        sendUpdate(u, null, false);
        var world = s.getExternalData().getWorld();
        java.util.concurrent.CompletableFuture.delayedExecutor(
                105, java.util.concurrent.TimeUnit.MILLISECONDS)
            .execute(
                () ->
                    world.execute(
                        () -> {
                          blinking = false;
                          if (!r.isValid()) return;
                          var pl = s.getComponent(r, Player.getComponentType());
                          if (pl == null || pl.getPageManager().getCustomPage() != this) return;
                          replay = true;
                          try {
                            handleDataEvent(r, s, d);
                          } finally {
                            replay = false;
                          }
                        }));
        return;
      }
    public void handleDataEvent(Ref<EntityStore> r, Store<EntityStore> s, Input d) {
      String k = d.action;
      if(desk.open||"Workshop".equals(k)&&allowed.contains(k)){
        if(g.live){desk.open=false;rebuild();return;}
        if(desk.open&&k!=null&&k.startsWith("tip")){var ui=new UICommandBuilder();ui.set("#Status.Text",desk.tips.getOrDefault(k,desk.normal));sendUpdate(ui,null,false);return;}
        if(desk.open&&!desk.actions.containsKey(k))return;
        if(!replay){
          if(blinking)return;
          g.sound(p,"Click");flashButton(desk.open?"W"+k.substring(k.lastIndexOf('_')+1):"Workshop",r,s,d);return;
        }
        if(!desk.open)desk.enter(this);else if(desk.act(this,k,d.label,s)){close();return;}
        rebuild();return;
      }
      if (k != null && k.startsWith("?")) {
        var changes = new UICommandBuilder();
        String key = k.substring(1);
        changes.set("#Info.Text", allowed.contains(key) ? hover(key) : normalInfo);
        sendUpdate(changes, null, false);
        return;
      }
      warning=false;note = null;searchIssue=null;
      var id = p.getUuid();
      if (k == null) return;
      if (!allowed.contains(k) || version != g.epoch || shown != g.step || wasLive != g.live) {
        confirm = false;
        note = problem("The room changed. Please choose again.");
        rebuild();
        return;
      }
      if(k.equals("Creator")){
        close();
        p.sendMessage(Message.raw("BOBE:CTF  •  ItsBrody on YouTube  •  Open channel").color("#ffb6a3").link("https://www.youtube.com/channel/UClJirPjBURxvHsCiHVHIbKw"));
        return;
      }
      if(k.equals("DismissHost")){
        if(canDismiss()){
          String previous=g.hostName;g.release();
          g.say(s,previous+" is no longer hosting. Setup is available.");
        }
        rebuild();return;
      }
      if(g.winDelay>0){close();return;}
      if(k.equals("ChatMode")&&g.live&&g.team.containsKey(id)){
        if(!g.teamChat.add(id)){g.teamChat.remove(id);g.chat(p,"Chat mode: normal/global","#b7c8d9");}
        else g.chat(p,"Chat mode: team-only [TEAM]","#73d8aa");
        rebuild();return;
      }
      if(g.live&&(k.equals("RoundInfo")||k.equals("EndOverview"))){overview=k.equals("RoundInfo");g.sound(p,"Click");rebuild();return;}
      if(catalog&&g.step==6&&admin()&&!g.live&&!k.startsWith("Jump")){
        editBrowser(k,d.label);g.sound(p,"Click");rebuild();return;
      }
      if (!replay && admin() && !g.live && !results && !confirm && tags.containsKey(k)) {
        flashButton(tags.get(k),r,s,d);return;
      }
      if(admin()&&!g.live&&!results&&!confirm&&!settings){
        if(g.step==11&&(k.equals("RoundInfo")||k.equals("EndOverview"))){
          overview=k.equals("RoundInfo");g.sound(p,"Click");rebuild();return;
        }
        if(k.startsWith("Jump")){jump(Integer.parseInt(k.substring(4)));return;}
        if (k.equals("ReviewMissing") || k.equals("RoundCheck")) {
          int n=g.unfinished();if(n>=0)jump(n);else rebuild();return;}
      }
      if (Set.of("Settings", "ReturnLobby").contains(k)) {
        settings = !k.equals("ReturnLobby");
        g.sound(p, "Click");
        rebuild();
        return;
      }
      if (admin()
          && g.step == 6
          && !g.live
          && Set.of("WriteKit", "Library", "KitSavePage", "KitNext", "KitPrev", "KitLoad")
              .contains(k)) {
        var labels = g.kits(s);
        try {
          switch (k) {
            case "Library", "KitSavePage" -> {
              library = !library;
              writeKit = library && k.equals("KitSavePage");
              kitReplace = "";
            }
            case "WriteKit" -> {
              String name = d.label == null ? "" : d.label.strip();
              if (labels.contains(name) && !kitReplace.equals(name)) {
                kitReplace = name;
                note = "Replace the saved kit “" + name + "”? Click Confirm overwrite.";
                rebuild();
                return;
              }
              g.kitFile(s, p, name, true);
              library = writeKit = false;
              kitReplace = "";
              kitIndex = g.kits(s).indexOf(name);
              note = "Saved and selected: " + name;
            }
            default -> {
              if (labels.isEmpty()) note = problem("Select items and save a kit first.");
              else if (k.equals("KitLoad")) {
                g.kitFile(s, p, labels.get(kitIndex % labels.size()), false);
                library = false;
                note = "Using: " + g.kitName;
              } else
                kitIndex = Math.floorMod(kitIndex + (k.equals("KitPrev") ? -1 : 1), labels.size());
            }
          }
        } catch (Exception ex) {
          note = problem("Kit not saved or loaded: " + ex.getMessage());
        }
        g.sound(p, "Click");
        rebuild();
        return;
      }
      if (admin()
          && !g.live
          && (g.step == 0 || g.step == 11)
          && (k.equals("Setups") || k.startsWith("SetupSlot"))) {
        if (k.equals("Setups")) {
          setupFiles = !setupFiles;
          slotIndex = -1;
        } else slotIndex = Integer.parseInt(k.substring(9));
        replaceName = "";
        g.sound(p, "Click");
        rebuild();
        return;
      }
      if(!g.joinsOpen()&&Set.of("Red","Blue","Balance","Ready").contains(k)&&!g.live){
        note="A host is needed to start a CTF game.";rebuild();return;
      }
      if (k.equals("Ready") && !g.live && g.team.containsKey(id)) {
        if (!g.ready.add(id)) g.ready.remove(id);
        g.sound(p, "Click");
        rebuild();
        return;
      }
      if (k.equals("Close")) {
        g.sound(p, "Back");
        close();
        return;
      }
      if (k.equals("Claim")) {
        if (eligible() && g.claim(id, p.getUsername())) g.sound(p, "Next");
        rebuild();
        return;
      }
      if (k.equals("Cancel")
          || k.equals("Results")
          || k.equals("Confirm")
          || k.equals("Earlier") || k.equals("More")
          ) {
        if(k.equals("Earlier"))offset--;else if (k.equals("More")) offset++;
        else {
          offset = 0;
          confirm = k.equals("Confirm");
          results = k.equals("Results");
        }
        g.sound(p, "Click");
        rebuild();
        return;
      }
      if (k.equals("Release") && admin() && !g.live && confirm) {
        g.release();
        confirm = false;
        g.sound(p, "Back");
        rebuild();
        return;
      }
      if (admin() && !g.live) {
        if (k.equals("PickItems")) {
          if (!picking && g.template != null)
            note = problem("Clear the named kit first to select different items.");
          else picking = !picking;

          g.sound(p, "Click");
          rebuild();
          return;
        }
        if ((g.step == 5 || g.step == 6 && picking) && k.matches("Bar[0-9]+")) {
          int j = Integer.parseInt(k.substring(3));
          String item = barKeys[j];
          int count = amounts[j];
          inventory(s);
          if (item == null || !item.equals(barKeys[j]) || count != amounts[j])
            note = problem("Choose an occupied slot.");
          else if (g.step == 5) {
            boolean ban = g.bans.add(item);
            if (!ban) g.bans.remove(item);
            note = (ban ? "Banned: " : "Allowed: ") + item.replace('_', ' ');
          } else if (g.bans.contains(item))
            note = problem("This type is banned. Allow it in Banned Items first.");
          else if (g.kit.remove(item) == null) {
            g.kit.put(item, Math.min(4096, count));
            note = "Added " + item.replace('_', ' ') + " x" + count;
          } else note = "Removed " + item.replace('_', ' ');
          g.sound(p, "Click");
          rebuild();
          return;
        }
        if (g.step == 12 && k.matches("Loss(0|10|25|50|75|100)")) {
          g.loss = Integer.parseInt(k.substring(4));
          g.sound(p, "Click");
          rebuild();
          return;
        }
        if (g.step == 10
            && g.terrainStep
            && (k.equals("Delegate") || k.startsWith("ScoutTime") || k.equals("ScoutCenter"))) {
          if(k.equals("Delegate")){g.playerBases=!g.playerBases;}
          else if(k.equals("ScoutCenter"))g.centerStart=!g.centerStart;
          else g.scoutSeconds=Game.placementTime(Integer.parseInt(k.substring(9)));
          g.sound(p,"Click");rebuild();return;
        }
        if (k.startsWith("Radius")) {
          note = null;
          g.range = g.segment(Integer.parseInt(k.substring(6)));
          g.resetFlagSearch();
          g.sound(p, "Click");
          rebuild();
          return;
        }
        if (k.equals("Prev") || k.equals("Advance")) {

          catalog = false;
          specialPage = false;
        }
        boolean direct = advanceRequested(k);
        switch (k) {
          case "Adv", "Surv" -> g.adventure = k.equals("Adv");
          case "Free", "Even" -> g.choice = k.equals("Free");
          case "FlagBeams" -> g.flagBeams=!g.flagBeams;
          case "TrackYes", "TrackNo" -> g.tracking = k.equals("TrackYes");
          case "Explore", "Stay" -> {
            g.explore = k.equals("Explore");
            direct = false;
          }
          case "Advance" -> {}
          case "Restart", "Prev" -> {
            if(k.equals("Prev")&&g.step==10&&g.terrainStep){g.terrainStep=false;g.baseStep=true;rebuild();return;}
            if(k.equals("Prev")&&g.step==10&&g.baseStep){g.baseStep=false;g.sound(p,"Back");rebuild();return;}
            g.terrainStep=k.equals("Prev")&&g.step==11;
            if(k.equals("Restart")){g.terrainStep=false;g.baseStep=false;}
            g.step =
                k.equals("Restart")
                    ? 0
                    : g.step == 12
                        ? 2
                        : g.step == 3
                            ? 12
                            : g.step == 5 && g.adventure ? 3 : Math.max(0, g.step - 1);
            offset = 0;
            g.sound(p, "Back");
            rebuild();
            return;
          }
          default -> {
            if (k.matches("[GCS][0-9]+")) {
              int n = Integer.parseInt(k.substring(1));
              switch (k.charAt(0)) {
                case 'G' -> g.grace = n;
                case 'C' -> g.target = n;
                case 'S' -> g.speed = n;
              }
            } else direct = false;
          }
        }
        if(direct&&g.step==10&&!g.terrainStep&&!g.baseStep){g.confirmSection(10);g.baseStep=true;g.sound(p,"Next");rebuild();return;}
        if(direct&&g.step==10&&!g.terrainStep&&g.baseStep){g.confirmSection(14);g.baseStep=false;g.terrainStep=true;g.sound(p,"Next");rebuild();return;}
        if (direct) {
          if (g.step==10 && !g.playerBases&&g.flagProblem()!=null){
            note=problem(g.flagProblem());
            g.sound(p, "Error");
          } else {
            g.confirmSection(currentSection());
            g.step =
                g.step == 2
                    ? 12
                    : g.step == 12 ? 3 : g.step == 3 && g.adventure ? 5 : Math.min(11, g.step + 1);
            offset = 0;
            g.sound(p, "Next");
          }
          rebuild();
          return;
        }
      }
      if (!k.equals("Start") && !k.equals("Drop")) g.sound(p, k.equals("Echo") ? "Echo" : "Click");
      if (g.live && g.team.containsKey(id)) {

        if(g.scouting&&k.equals("ScoutNext")){visitPage++;rebuild();return;}
        if(g.scouting&&k.startsWith("Visit")){
          UUID other=UUID.fromString(k.substring(5));
          if(g.canVisit(id,other))for(var q:s.getExternalData().getWorld().getPlayerRefs())if(other.equals(q.getUuid())&&q.getReference()!=null&&q.getReference().isValid()){
            var target=s.getComponent(q.getReference(),TransformComponent.getComponentType());if(target==null)break;
            g.warpScout(s,p,target.getPosition());close();return;
          }
          note="Teammate unavailable. Choose another player.";rebuild();return;
        }
        if (k.equals("Chest") && g.teamChest(id) != null) {
          close();
          s.getExternalData()
              .getWorld()
              .execute(
                  () -> {
                    if (r.isValid()) g.openChest(s, p);
                  });
          return;
        }
        if (k.equals("NextView") || k.equals("BaseView")) {
          if (g.waiting.containsKey(id)) {
            if (k.equals("BaseView")) g.camera.put(id, -1);
            else g.camera.put(id, g.camera.getOrDefault(id, -1) + 1);
            g.watch(s, p);
          }
          close();
          return;
        }
        if (k.equals("Recall")) {
          if(g.canRecall(id)&&g.recalled.add(id)) {
            int i = 1 - g.team.get(id);
            if (id.equals(g.f[i].carrier))
              g.drop(
                  s,
                  i,
                  new Vector3d(
                      s.getComponent(r, TransformComponent.getComponentType()).getPosition()));
            g.spawn.add(id);
            close();
            return;
          }
          note = "TP back to Base is available once in the first 60 seconds after grace.";
          rebuild();
          return;
        }
      }
      if (!g.live && k.equals("Balance") && !g.choice) {
        g.team.putIfAbsent(
            id,
            Collections.frequency(g.team.values(), 0) <= Collections.frequency(g.team.values(), 1)
                ? 0
                : 1);
        joined(id);
        rebuild();
        return;
      }
      if (g.live) {
        if("Drop".equals(k)&&g.canDrop(id)) {
          g.drop(
              s,
              1 - g.team.get(id),
              new Vector3d(s.getComponent(r, TransformComponent.getComponentType()).getPosition()));
          close();
          return;
        }
        if (admin() && confirm && "Stop".equals(k)) {
          confirm = false;
          g.live = false;
          g.say(s, "Match stopped.");
          g.finish(s);
        } else note = "Match running. Close with Esc.";
      } else if ("Leave".equals(k)) {
        g.team.remove(id);
        g.ready.remove(id);
        note = "Left roster.";
      } else if (g.choice && ("Red".equals(k) || "Blue".equals(k))) {
        g.team.put(id, k.equals("Red") ? 0 : 1);
        joined(id);
        note = "Joined " + k;
      } else if (admin())
        switch (k) {
          case "SpawnR", "SpawnB" -> {
            int index = k.equals("SpawnR") ? 0 : 1;
            var pos = s.getComponent(r, TransformComponent.getComponentType()).getPosition();
            g.spawnAt[index] = new Vector3d(pos);
            note = names[index]+" spawn set.";
          }
          case "DefaultSpawn" -> {
            g.spawnAt = new Vector3d[2];
            g.spread = 24;
            note = "Both teams now spawn at random distances, up to 24 m.";
          }
          case "EnemyNames" -> g.enemyNames=!g.enemyNames;
          case "VoiceChat" -> {
            g.cycleVoiceMode();
            note = "CTF voice mode: " + g.voiceLabel() + ".";
          }
          case "Bands" -> g.bands = !g.bands;
          case "ProtectArena" -> g.protectedArena=!g.protectedArena;
          case "Friendly" -> g.friendly = !g.friendly;
          case "Adventure" -> g.adventure = !g.adventure;
          case "Choice" -> g.choice = !g.choice;
          case "Return" -> g.autoReturn = !g.autoReturn;
          case "Locator" -> g.tracking = !g.tracking;

          case "Clear" -> {
            g.team.clear();
            g.ready.clear();
          }
          case "Special" -> specialPage = !specialPage;
          case "Guard", "Ranger", "Beacon", "Decoys", "BridgeEgg" -> {
            g.change(k, 1);
            note = k.equals("BridgeEgg")?"Per team: "+g.amount(k)+" • distributed randomly among teammates at match start.":"Per player: " + g.amount(k) + "   /   Maximum 64 of each type.";
          }
          case "ClearSpecial" -> {
            g.specials.clear();
            g.decoys = false;
            g.decoyCount = 0;
          }
          case "Catalog" -> {catalog=true;openBrowser();}
          case "CaptureKit" -> {
            if (!g.snapshot(s, r)) {
              note = problem("Inventory empty. Your shared kit was not changed.");
              break;
            }
            offset = 0;
            note =
                "Shared kit: "
                    + g.startingItems().size()
                    + " item types. Only IDs and counts are copied.";
          }
          case "GuardKit",
              "ScoutKit",
              "BuilderKit",
              "Blade",
              "Shield",
              "Bow",
              "Arrows",
              "Meal",
              "Pick",
              "Axe" ->
              note = g.addPack(k);
          case "Load", "Save" -> {
            if (!setupFiles || slotIndex < 0 || slotIndex > 2) return;
            var world = s.getExternalData().getWorld();
            g.preset = slotIndex;
            try {
              if (k.equals("Load")) {
                g.load(world);

                g.ready.clear();
                g.confirmSaved();
                g.step = g.loadedStep();
                g.terrainStep = g.step == 10;
                g.baseStep = false;
                note =
                    g.step == 11
                        ? "Loaded “"
                            + g.presetName
                            + "”. Back edits flags; Review from start edits rules."
                        : "Check both flag positions before continuing.";
              } else {
                String name = d.label == null ? "" : d.label.strip().replaceAll("[\\p{Cntrl}]", "");
                if (name.isBlank() || name.length() > 26) {
                  note = problem("Enter a setup name, up to 26 characters.");
                  rebuild();
                  return;
                }
                for (int n = 0; n < 3; n++)
                  if (n != slotIndex && name.equalsIgnoreCase(g.presetLabel(world, n))) {
                    note =
                        problem("That name is already used. Choose its slot or a different name.");
                    rebuild();
                    return;
                  }
                String old = g.presetLabel(world, slotIndex);
                if (!old.isEmpty() && !name.equals(replaceName)) {
                  replaceName = name;
                  note = "Replace “" + old + "” with “" + name + "”? Confirm to save.";
                  rebuild();
                  return;
                }
                g.presetName = name;
                g.save(world);
                note = "Saved “" + name + "”.";
              }
              setupFiles = false;
              slotIndex = -1;
              replaceName = "";
            } catch (Exception ex) {
              warning=true;note =
                  "Could not "
                      + k.toLowerCase(Locale.ROOT)
                      + " setup: "
                      + ex.getClass().getSimpleName();
            }
          }
          case "Swap" -> {
            var tmp = g.f[0].home;
            g.f[0].home = g.f[1].home;
            g.f[1].home = tmp;
            var point = g.spawnAt[0];
            g.spawnAt[0] = g.spawnAt[1];
            g.spawnAt[1] = point;
          }
          case "Draw" -> {
            if(g.randomPlacementPending){
              searchIssue="Generating flag sites.";
              note="Loading candidate terrain; flags place automatically when ready.";
              break;
            }
            var center = s.getComponent(r, TransformComponent.getComponentType()).getPosition();
            if (g.center != null) center = g.center;
            var pool = g.search(s.getExternalData().getWorld(), center);
            if (g.roll(s.getExternalData().getWorld(),center,pool)) {
              note=String.format(Locale.ROOT,"From centre: Red %.1f m   /   Blue %.1f m   •   Radius %d m   •   Spawns randomized",g.flat(center,g.f[0].home),g.flat(center,g.f[1].home),g.reach());
              g.markerPulse = 0;
              g.sound(p, "Next");
            } else {
              int requested = g.requestSearchChunks(s.getExternalData().getWorld(), center);
              if(requested!=0||!g.pendingFlagChunks.isEmpty()||!g.pendingSurfaceSections.isEmpty()){
                g.beginRandomPlacement(id,center);
                searchIssue="Generating flag sites.";
                note="Loading candidate terrain; flags place automatically when ready.";
                if(requested>0)g.sound(p,"Click");
              }else{
                searchIssue="No safe surface pair found.";
                note=problem("No safe pair found. Try a different radius or centre.");
                g.sound(p,"Error");
              }
            }
          }
          case "W100",
              "W250",
              "W500",
              "W1000",
              "W2500",
              "W5000",
              "W10000",
              "W6000000",
              "Center" -> {
            g.resetFlagSearch();
            if (k.equals("Center")) g.centreMarked = true;
            g.spotPulse = 0;
            if (!k.equals("Center")) {
              g.width = Integer.parseInt(k.substring(1));
              g.range = Game.maxRadius(g.width);
            }
            if (k.equals("Center") || !g.centreMarked)
              g.center =
                  new Vector3d(
                      s.getComponent(r, TransformComponent.getComponentType()).getPosition());
            note =
                "Center: "
                    + (int) g.center.x
                    + ", "
                    + (int) g.center.z
                    + " • Radius search centred here.";
          }
          case "Less", "Plus" ->
              g.range = Math.clamp(g.reach() + (k.equals("Plus") ? 25 : -25), 25, g.segment(10));
          case "RemoveBases" -> g.removeBases=!g.removeBases;
          case "RandomForts" -> {
            var options=new ArrayList<>(Workshop.books.keySet());Collections.shuffle(options);
            if(options.isEmpty()) {
              note="No prebuilt bases have been published on this server yet. Publish a base in Base Workshop first.";
            } else {
              g.fort=options.get(0);g.blueFort=options.get(options.size()>1?1:0);
            }
          }
          case "FNone" -> {g.clearBaseSelection();note="Both team structures cleared. No base or foundation will be placed.";}
          case "FPrev", "FNext" -> {
            if(Workshop.books.isEmpty()){note="No saved bases yet. An OP can publish one in Base Workshop.";break;}
            else if(k.equals("FPrev"))g.fort=Workshop.next(g.fort);
            else g.blueFort=Workshop.next(g.blueFort);
            note =
                g.bare()
                    ? "No terrain changes from structures."
                    : "Red: "
                        + Workshop.name(g.fort)
                        + "  /  Blue: "
                        + Workshop.name(g.blueFort)
                        + "  •  Leave "+g.minimumGap()+" m between flags.";
          }

          case "Supply" -> g.supply = "Team chest";
          case "NoSupply" -> g.supply = null;
          case "Empty" -> {
            g.clearKit();
            note = "Starting gear and all summons cleared.";
          }
          case "Allow" -> g.bans.clear();
          case "Add", "Remove", "Ban" -> {
            String key = g.slot(s, r);
            if (key == null) note = problem("Hold an item first.");
            else if (k.equals("Ban")) {
              if (!g.bans.add(key)) g.bans.remove(key);
            } else {
              int n = g.kit.getOrDefault(key, 0) + (k.equals("Add") ? 1 : -1);
              if (n <= 0) g.kit.remove(key);
              else g.kit.put(key, Math.min(4096, n));
            }
          }
          case "SetRed", "SetBlue" -> {
            g.f[k.equals("SetRed") ? 0 : 1].home =
                new Vector3d(
                    s.getComponent(r, TransformComponent.getComponentType()).getPosition());
            note = "Flag set.";
          }
          case "ViewRed", "ViewBlue" -> {
            int teamIndex = k.equals("ViewRed") ? 0 : 1;
            Vector3d at = g.f[teamIndex].home;
            var transform = s.getComponent(r, TransformComponent.getComponentType());
            if (at == null) {
              note = problem(names[teamIndex] + " flag is not placed yet.");
              g.sound(p, "Error");
            }
            else if (transform != null) {
              s.putComponent(r, Teleport.getComponentType(),
                  Teleport.createForPlayer(new Vector3d(at.x, at.y + 2, at.z), transform.getRotation()));
              note = "Viewing " + names[teamIndex] + " flag placement.";
            }
          }
          case "Mode" -> g.explore = !g.explore;
          case "Shuffle" -> {
            List<UUID> ids = new ArrayList<>();
            for (var q : s.getExternalData().getWorld().getPlayerRefs())
              if (g.team.containsKey(q.getUuid())) ids.add(q.getUuid());
            Collections.shuffle(ids);
            g.ready.clear();
            g.team.clear();
            int n = 0;
            for (var uid : ids) g.team.put(uid, n++ % 2);
            note = "Shuffled " + n + " joined players.";
          }
          case "Grace" -> {
            var times = List.of(0, 120, 300, 600, 900, 1200, 1800, 2700, 3600);
            g.grace = times.get((times.indexOf(g.grace) + 1) % times.size());
          }
          case "Speed" -> g.speed = (g.speed + 1) % 5;
          case "Target" ->
              g.target =
                  switch (g.target) {
                    case 5 -> 10;
                    case 10 -> 20;
                    case 20 -> 1;
                    default -> g.target + 1;
                  };
          case "Start", "Force" -> {
            if (g.step != 11) return;
            int needed=g.unfinished();if(needed>=0){
              note = problem("Confirm " + Game.sections[needed] + " before starting.");
              jump(needed);return;}
            if (k.equals("Start") && !g.allReady()) {
              note = problem("Waiting for ready checks. Force start skips this check.");
              rebuild();
              return;
            }

            var a = g.f[0].home;
            var b = g.f[1].home;
            Set<UUID> online = new HashSet<>();
            for (var q : s.getExternalData().getWorld().getPlayerRefs()) online.add(q.getUuid());
            g.team.keySet().retainAll(online);
            if (g.celebration > 0) note = problem("Wait for the rankings to appear.");
            else if (g.playerBases && !g.enoughTeams())
              note =
                  problem(
                      "To let players place flags, each team needs at least one online player.");
            else if (g.playerBases
                && g.bounded()
                && !g.centerStart
                && s.getExternalData().getWorld().getPlayerRefs().stream()
                    .anyMatch(
                        member -> {
                          if (!g.team.containsKey(member.getUuid())) return false;
                          var ref = member.getReference();
                          if (ref == null || !ref.isValid()) return true;
                          var transform =
                              s.getComponent(ref, TransformComponent.getComponentType());
                          return transform == null
                              || !g.inside(transform.getPosition().x, transform.getPosition().z, 0);
                        }))
              note =
                  problem(
                      "Bring both teams inside the arena or enable TP to centre in Place Flags.");
            else if (!g.playerBases && g.flagProblem() != null) note = problem(g.flagProblem());
            else if(g.bounded()&&g.width<g.minimumGap()+Forts.margin(g.fort)+Forts.margin(g.blueFort)&&g.fort!=0&&g.blueFort!=0)
              note=problem("Choose a larger arena for these bases.");
            else if(g.shop.job!=null)note=problem("Wait for the Workshop operation to finish.");
            else if(g.fort!=Workshop.valid(g.fort)||g.blueFort!=Workshop.valid(g.blueFort))note=problem("A base was deleted. Clear Team Structures and choose again.");
            else if(g.structure!=null||Files.exists(Forts.file(s.getExternalData().getWorld())))note=problem("Previous base cleanup pending. Reload the affected chunks first.");
            else if (g.team.isEmpty()) note = problem("Join a team to start.");
            else {
              Forts checked=null;
              if(!g.playerBases&&!g.bare())try{
                checked=Forts.prepare(g,s.getExternalData().getWorld());
              }catch(Exception ex){
                ex.printStackTrace();String reason=Game.startReason(ex);
                g.chat(p,"Base check failed: "+reason,"#ff8989");
                note=problem(reason.length()>82?"Base check failed. See chat for details.":reason);
                g.sound(p,"Error");rebuild();return;
              }
              for (var flag : g.f) flag.reset();
              Arrays.fill(g.score, 0);
              g.spawn = new HashSet<>(g.team.keySet());
              try {
                Vault.enter(s, g.team.keySet());
              } catch (Exception failure) {
                failure.printStackTrace();
                note = problem("Round cancelled: inventory backup or clear failed. Check log.");
                rebuild();
                return;
              }
              g.round = UUID.randomUUID().toString();
              var config = s.getExternalData().getWorld().getWorldConfig();
              if (!config.isPvpEnabled()) {
                config.setPvpEnabled(true);
                config.markChanged();
              }
              g.begin();g.cleanDeaths(s);
              g.live = true;
              if (g.playerBases) {
                try {
                  g.startScout(s);
                  g.maps(s);
                  g.checkpoint(s.getExternalData().getWorld(), 0);
                } catch (RuntimeException ex) {
                  ex.printStackTrace();
                  g.abortStart(s,"Could not begin placement: "+Game.startReason(ex));
                }
                close();
                return;
              }
              g.maps(s);
              g.startForts(s,checked);
              g.checkpoint(s.getExternalData().getWorld(),0);
              close();
              return;
            }
          }
        }
      if (k.equals("Start") && note != null) g.sound(p, "Error");
      rebuild();
    }
  }
}
