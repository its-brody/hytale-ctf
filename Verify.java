package brody;

import com.hypixel.hytale.codec.util.RawJsonReader;
import com.hypixel.hytale.common.plugin.PluginManifest;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Vector3d;

public class Verify {
  public static void main(String[] args) throws Exception {
    byte[] modIcon=Files.readAllBytes(Path.of("icon-256.png"));
    assert modIcon.length>8&&modIcon[0]==(byte)0x89&&modIcon[1]=='P'&&modIcon[2]=='N'&&modIcon[3]=='G';
    assert java.nio.ByteBuffer.wrap(modIcon,16,8).getInt()==256&&java.nio.ByteBuffer.wrap(modIcon,20,4).getInt()==256;
    String tooltipSource=Files.readString(Path.of("Bobe.java"));
    assert tooltipSource.contains("Removes summoned prebuilt bases after a match")&&tooltipSource.contains("Player-built grace-period structures stay");
    assert tooltipSource.contains("MutedRed.Visible")&&tooltipSource.contains("MutedBlue.Visible");
    assert tooltipSource.contains("No prebuilt bases have been published on this server yet");
    String setupUiForBases=Files.readString(Path.of("Common/UI/Custom/SetupBobeV82.ui"));
    assert setupUiForBases.contains("#3d668c");
    assert setupUiForBases.contains("Enter: chat");
    assert Files.readString(Path.of("Common/UI/Custom/Bobe.ui")).contains("Enter: chat");
    assert Files.readString(Path.of("Common/UI/Custom/Waiting.ui")).contains("Enter: chat");
    for(String panel:List.of("Bobe.ui","Waiting.ui","SetupBobeV82.ui","SetupArenaV82.ui","SetupInventoryV82.ui"))
      assert !Files.readString(Path.of("Common/UI/Custom/"+panel)).contains("#FlagInspect"):panel;
    Bobe.Game voiceSettings = new Bobe.Game();
    assert voiceSettings.voiceMode.equals("TEAM")&&!voiceSettings.voiceRestricted();
    voiceSettings.live=true; assert voiceSettings.voiceRestricted();
    voiceSettings.cycleVoiceMode(); assert voiceSettings.voiceMode.equals("ALL")&&!voiceSettings.voiceRestricted();
    voiceSettings.cycleVoiceMode(); assert voiceSettings.voiceMode.equals("OFF")&&voiceSettings.voiceRestricted();
    voiceSettings.cycleVoiceMode(); assert voiceSettings.voiceMode.equals("TEAM")&&voiceSettings.voiceRestricted();
    voiceSettings.live=false; assert !voiceSettings.voiceRestricted();
    assert voiceSettings.settings().getProperty("voiceMode").equals("TEAM");
    assert Bobe.Game.validVoiceMode("bad").equals("TEAM");
    for(String panel:List.of("SetupArenaV82.ui","SetupBobeV82.ui","SetupInventoryV82.ui")){
      String ui=Files.readString(Path.of("Common/UI/Custom/"+panel));
      for(int i=0;i<12;i++)for(String state:new String[]{"Muted","MutedRed","MutedBlue"})
        assert ui.contains("Group #Act"+i+state+" "):panel+" missing #Act"+i+state;
    }
    String pluginSource=Files.readString(Path.of("Bobe.java"));
    assert !pluginSource.contains("new BowCheck")&&!pluginSource.contains("new MiningCheck")&&!pluginSource.contains("bowcheck")&&!pluginSource.contains("miningcheck");
    assert pluginSource.contains("addPlayerVoiceInterceptor")&&pluginSource.contains("restrictProximityTo(teammates)")&&pluginSource.contains("frame.excludeListener(participant)")&&pluginSource.contains("frame.drop()");
    assert pluginSource.contains("q = \"Team settings\"")&&pluginSource.contains("TEAM SETTINGS")&&pluginSource.contains("Join rules, colours, nameplates, proximity voice.");
    assert pluginSource.contains("MATCH & VISITOR RULES")&&pluginSource.contains("FLAG VISIBILITY")&&pluginSource.contains("ARENA & FLAGS");
    assert pluginSource.contains("readyFlagChunks")&&pluginSource.contains("for (long index : chunks)")&&pluginSource.contains("max * Math.sqrt(rng.nextDouble())");
    assert pluginSource.contains("getChunkSectionReferenceAtBlockAsync(bx,(section<<5)+16,bz,36)")&&pluginSource.contains("pendingSurfaceSections");
    assert pluginSource.contains("FluidSection.getComponentType()")&&pluginSource.contains("hasFluidAt(w,bx,fy,bz)");
    assert pluginSource.contains("searchIssue=\"Generating flag sites.\"")&&pluginSource.contains("Loading candidate terrain; flags place automatically when ready.");
    assert pluginSource.contains("advanceRandomPlacement(s,dt)")&&pluginSource.contains("Generating flag sites\"+\".\".repeat");
    assert pluginSource.contains("return -pendingCount")&&pluginSource.contains("requested!=0");
    assert pluginSource.contains("Missing section in a loaded chunk is air")&&pluginSource.contains("holdFlagChunk(index,ref)")&&pluginSource.contains("releaseFlagChunks()");
    assert pluginSource.contains("pairs.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(pairs.size()))")&&pluginSource.contains("accepted=true;clearFlagSearchCache()");
    assert pluginSource.contains("g.resetFlagSearch();")&&pluginSource.contains("void resetFlagSearch()");
    assert pluginSource.contains("getChunkReferenceAsync(index, 36)")&&pluginSource.contains("requestSearchChunks");
    assert pluginSource.contains("ViewRed:See Red flag")&&pluginSource.contains("ViewBlue:See Blue flag")&&pluginSource.contains("Center:Set Arena Center Here");
    assert pluginSource.indexOf("ViewRed:See Red flag")<pluginSource.indexOf("ViewBlue:See Blue flag");
    assert pluginSource.indexOf("ViewBlue:See Blue flag")>pluginSource.indexOf("SpawnB:Set Blue spawn here");
    assert pluginSource.contains("hint = \"Radius: \" + g.reach() + \" m\"");
    assert pluginSource.contains("g.menuClock=.25f")&&pluginSource.contains("randomPlacementDots=g.randomPlacementDots%3+1");
    assert !pluginSource.contains("#FlagInspect")&&pluginSource.contains("Yellow.Visible");
    assert Files.readString(Path.of("Common/UI/Custom/SetupArenaV82.ui")).contains("#Act10Yellow");
    assert pluginSource.contains("g.sound(p, \"Error\");");
    assert pluginSource.contains("requestedFlagChunks")&&pluginSource.contains("pendingFlagChunks");
    assert pluginSource.contains("Vector3d surfaceFlagSite(World w,double x,double z)")&&pluginSource.contains("getCollisionHeight(bx&31,bz&31)")&&pluginSource.contains("See Red flag");
    assert pluginSource.contains("return Math.max(minimumGap(),reach()/2)")&&pluginSource.contains("randomSeparation()");
    assert pluginSource.contains("Search radius: ")==false;
    assert !pluginSource.contains("How should players join?")&&!pluginSource.contains("TEAM BALANCE")&&!pluginSource.contains("Balanced joins send newcomers to the smaller team.");
    assert pluginSource.contains("Enter opens chat.");
    String setupUi=Files.readString(Path.of("Common/UI/Custom/SetupBobeV82.ui"));
    for(String panel:List.of("SetupArenaV82.ui","SetupInventoryV82.ui","KitBrowser.ui")){ 
      String ui=Files.readString(Path.of("Common/UI/Custom/"+panel));
      for(int i=0;i<15;i++)for(String suffix:new String[]{"Active ","Stripe ","Inactive ","Summary ","Text ","Here ","Skip ","Done ","Pending "})assert ui.contains("#Nav"+i+suffix):panel+" missing #Nav"+i+suffix;
    }
    for(int i=0;i<12;i++)assert setupUi.contains("Group #Act"+i+"Muted "):"Missing muted layer for action slot "+i;

    for(int side=0;side<2;side++){
      String team=Bobe.names[side];
      for(String[] row:new String[][]{{"Take","Blue took the "+team+" flag!","Take","Steal"},{"Drop",team+" flag dropped!","Recoverable","Drop"},{"Return",team+" flag returned.","Return","EnemyReturn"},{"Score",team+" scores!","Score","Conceded"},{"Win",team+" wins!","Triumph","Defeat"}}){
        assert Bobe.Game.eventSound(row[0],row[1],side).equals(row[2]);
        assert Bobe.Game.eventSound(row[0],row[1],1-side).equals(row[3]);
      }
      assert Bobe.Game.eventSound("Return","Draw: both flags returned.",side).equals("Return");
    }
    assert Bobe.Menu.matchesQuery("Weapon_Sword_Iron","  IRON  sword ")&&Bobe.Menu.matchesQuery("Armor_Copper_Head","armour copper");
    assert !Bobe.Menu.matchesQuery("Tool_Hatchet_Iron","iron sword");
    var gate=new Bobe.Game();assert !gate.joinsOpen();assert gate.claim(UUID.randomUUID(),"Host");assert gate.joinsOpen();
    gate.absent=1;assert !gate.joinsOpen();gate.absent=0;gate.live=true;assert !gate.joinsOpen();gate.live=false;gate.release();assert !gate.joinsOpen();
    for(String bad:List.of("Weapon_Arrow_Iron","Weapon_Arrow_Clearshot","Weapon_Arrow_Deadeye","Weapon_Arrow_Trueshot","Weapon_Arrow","Weapon_Arrow_Crude_Projectile","Weapon_Sword_Test","Tool_Debug_Pickaxe","Weapon_Shortbow_NPC","Weapon_Wand_Unimplemented"))assert !Bobe.Menu.libraryId(bad):bad;
    for(String good:List.of("Weapon_Arrow_Crude","Weapon_Shortbow_Iron","Weapon_Blunderbuss","Weapon_Sword_Iron","Armor_Iron_Head","Food_Bread","Tool_Pickaxe_Crude"))assert Bobe.Menu.libraryId(good):good;
    assert Bobe.Menu.matchesQuery("Weapon_Arrow_Crude","bow ammo");
    assert Bobe.Menu.group("Weapon_Sword_Iron")==0;
    assert Bobe.Menu.group("Armor_Copper_Hands")==1;
    assert Bobe.Menu.group("Weapon_Blunderbuss")==2;
    assert Bobe.Menu.family(2,"Weapon_Blunderbuss")==2;
    assert Bobe.Game.bow("Weapon_Shortbow_Iron")&&Bobe.Game.bow("Weapon_Crossbow_Hostile");
    assert Bobe.Menu.batch("Weapon_Arrow_Crude")==24&&Bobe.Menu.batch("Food_Bread")==4;
    assert Bobe.Game.setName("Armor_Iron_Head").equals(Bobe.Game.setName("Armor_Iron_Chest"));
    var p =
        RawJsonReader.readSync(java.nio.file.Path.of("manifest.json"), PluginManifest.CODEC, null);
    assert p.getMain().equals("brody.Bobe");
    System.out.println(p.getMain() + " " + p.getServerVersion());
    class Trial extends Bobe.Game {
      @Override
      void say(
          com.hypixel.hytale.component.Store<
                  com.hypixel.hytale.server.core.universe.world.storage.EntityStore>
              store,
          String text) {
        status = text;
      }
    }
    for (int mode = 0; mode < 5; mode++) {
      var trial = new Trial();
      var one = UUID.randomUUID();
      var two = UUID.randomUUID();
      trial.team.put(one, 0);
      trial.team.put(two, 1);
      trial.speed = mode;
      trial.adventure = true;
      trial.live = true;
      trial.f[0].home = new Vector3d(0, 20, 0);
      trial.f[1].home = new Vector3d(80, 20, 0);
      trial.f[0].carrier = two;
      trial.f[1].carrier = one;
      var positions = Map.of(one, trial.f[0].home, two, trial.f[1].home);
      trial.showdown(null, 10, positions);
      trial.f[1].carrier = null;
      trial.f[1].drop = new Vector3d();
      trial.showdown(null, 2, positions);
      assert trial.held == 10;
      trial.f[1].drop = null;
      trial.f[1].carrier = one;
      for (int j = 0; j < (trial.limit[mode] - 10) * 4 - 1; j++)
        trial.showdown(null, .25f, positions);
      assert !trial.duel;
      trial.showdown(null, .25f, positions);
      assert trial.duel && trial.pool[0] == 300 && trial.pool[1] == 300;
      for (int j = 0; j < 732; j++) trial.showdown(null, .25f, positions);
      assert trial.pool[0] == 299 && trial.pool[1] == 299;
      trial.pool[0] = 0;
      if (mode == 0) trial.pool[1] = 0;
      if (mode == 1) trial.f[0].reset();
      trial.showdown(null, .05f, positions);
      assert !trial.duel && trial.lock > 0;
      if (mode == 0) assert trial.f[0].carrier == null && trial.f[1].carrier == null;
      if (mode > 1) assert trial.f[1].carrier == null && trial.f[0].carrier == two;
      trial.adventure = false;
      for (var kind : List.of("Guard", "Beacon")) trial.change(kind, 1);
      var copy = new Bobe.Game();
      var legacy = trial.settings();
      legacy.setProperty("specials", "Bobe_Mine,Bobe_Orb,Bobe_TNT," + legacy.getProperty("specials"));
      copy.readSettings(legacy);
      assert copy.specials.equals(trial.specials) && copy.specials.size() == 2;
      trial.spawnAt[0] = new Vector3d(1, 19, 0);
      assert trial.spawnPoint(null, 0).y == 19;
      trial.spawnAt[0]=new Vector3d(375,19,205);
      trial.spawnAt[1]=new Vector3d(-284,44,-170);
      copy.readSettings(trial.settings());
      for(int side=0;side<2;side++) assert copy.spawnPoint(null,side).equals(trial.spawnAt[side]);
    }
    System.out.println(
        "Two-player stalemate simulations passed all 5 timers, pause, drain, draw, return and win;"
            + " terrain guard and fixed cave spawn passed");
var cap=new Bobe.Game();var runner=UUID.randomUUID();var rival=UUID.randomUUID();cap.team.put(runner,0);cap.team.put(rival,1);cap.f[0].home=new Vector3d(1,12,4);cap.f[1].carrier=runner;var atHome=Map.of(runner,cap.f[0].home);assert cap.captureAt(0,atHome);cap.f[0].carrier=rival;assert cap.away(0)&&!cap.captureAt(0,atHome);cap.f[0].carrier=null;cap.f[0].drop=new Vector3d(cap.f[0].home);assert !cap.captureAt(0,atHome);cap.f[0].reset();assert !cap.away(0)&&cap.captureAt(0,atHome)&&!cap.captureAt(0,Map.of());System.out.println("Capture at home, stolen, dropped, returned and absent carrier checks passed");
cap.live=true;cap.adventure=false;cap.grace=120;cap.delay=12;assert cap.canDrop(runner)&&!cap.canDrop(rival)&&!cap.canRecall(runner);cap.delay=0;cap.elapsed=0;assert cap.canRecall(runner);cap.elapsed=2;assert cap.canRecall(runner);cap.elapsed=3;assert cap.canRecall(runner);cap.elapsed=59.99f;assert cap.canRecall(runner);cap.elapsed=60;assert !cap.canRecall(runner);cap.elapsed=4;cap.recalled.add(runner);assert !cap.canRecall(runner);cap.waiting.put(runner,1f);assert !cap.canDrop(runner);System.out.println("Drop/recall eligibility checks passed");
    for(String prefix:List.of("Bobe_", "Bobe_Fallen", "Bobe_Foot"))for(String side:List.of("Red","Blue")) assert Bobe.flagProp(prefix+side);
    assert !Bobe.flagProp(null)&&!Bobe.flagProp("Bobe_BeaconRed")&&!Bobe.flagProp("Bobe_BackRed")&&!Bobe.flagProp("Bobe_View");
    var cleanup = new Bobe.Game(); cleanup.tilted[1]=true;cleanup.markerPulse=1;cleanup.clearFlagProps(null);cleanup.clearFlagProps(null);assert !cleanup.tilted[1]&&cleanup.markerPulse==0;
    System.out.println("Flag sweep whitelist and repeat cleanup passed");
    var wizard=new Bobe.Game();wizard.adventure=true;
    wizard.step=11;assert wizard.unfinished()==0;
    wizard.confirmSaved();assert wizard.unfinished()==13 && !wizard.checksDone.containsKey(4);
    wizard.adventure=false;assert wizard.unfinished()==0;wizard.confirmSection(0);assert wizard.unfinished()==4;
    wizard.confirmSection(4);wizard.loss++;assert wizard.unfinished()==12;
    wizard.loss--;assert wizard.unfinished()==12;wizard.confirmSection(12);assert wizard.unfinished()==13;
    System.out.println("Checklist skip, jump, invalidation and confirmation passed");
    var combat=new Bobe.Game();UUID victim=UUID.randomUUID(),killer=UUID.randomUUID(),helper=UUID.randomUUID(),second=UUID.randomUUID(),late=UUID.randomUUID();
    for(var u:List.of(victim,killer,helper,second,late)){combat.team.put(u,u.equals(victim)?0:1);combat.stats.put(u,new int[4]);combat.hit(victim,u,0);}
    combat.hit(victim,killer,5);combat.hit(victim,helper,1);combat.hit(victim,helper,2);combat.hit(victim,second,1);
    combat.elimination(victim,killer,10_000_000_001L);
    assert combat.stats.get(killer)[2]==1&&combat.stats.get(killer)[1]==0;
    assert combat.stats.get(helper)[1]==1&&combat.stats.get(second)[1]==1&&combat.stats.get(late)[1]==0;
    combat.hit(victim,helper,20);combat.elimination(victim,null,21);assert combat.hits.isEmpty()&&combat.stats.get(helper)[1]==1;
    assert Bobe.points(new int[]{1,1,1,5})==13;
    System.out.println("Kill exclusion, repeat hits, multiple helpers, expiry, environment and scoring passed");
    assert Workshop.books.isEmpty()&&Workshop.valid(1)==0;
    var sample=Workshop.layout(new Vector3d(),15,null);var capture=new Workshop.Capture(sample);
    capture.add(0,"Rock_Sample",3);var demo=capture.finish();
    Workshop.books.put(5,new Workshop.Book(5,"Example","Builder",1,1,List.of(),demo));
    var flags=new Bobe.Game();flags.fort=flags.blueFort=0;
    assert flags.flagProblem().contains("Red and Blue");
    flags.f[0].home=new Vector3d(0,1,0);assert flags.flagProblem().contains("Blue");
    flags.f[1].home=new Vector3d(0,8,0);assert flags.flagProblem().contains("overlap")&&flags.flagProblem().contains("15 m");
    flags.f[1].home=new Vector3d(12,8,0);assert flags.flagProblem().contains("12.0 m");
    flags.fort=5;assert flags.flagProblem().contains("37 m");
    System.out.println("Missing, overlapping and close flag warnings passed");
    {
      var scout=new Bobe.Game();scout.playerBases=true;scout.scoutSeconds=60;scout.center=new Vector3d(0,70,0);
      assert !scout.fromCenter();scout.width=100;assert scout.fromCenter();scout.centerStart=false;
      assert scout.loadedStep()==11;scout.confirmSaved();assert scout.unfinished()==-1;
      scout.scoutSeconds=120;assert scout.unfinished()==13;
      var red=UUID.randomUUID();var blue=UUID.randomUUID();var mate=UUID.randomUUID();
      scout.team.put(red,0);scout.team.put(mate,0);assert !scout.enoughTeams();scout.team.put(blue,1);assert scout.enoughTeams();
      scout.live=scout.scouting=true;scout.bearers=new UUID[]{red,blue};scout.scoutLeft=47;scout.round=UUID.randomUUID().toString();
      for(var uid:scout.team.keySet())scout.stats.put(uid,new int[4]);
      assert scout.canVisit(mate,red)&&!scout.canVisit(red,blue)&&!scout.canVisit(mate,mate);
      var first=new Vector3d(.5,70,.5);scout.f[0].home=first;
      assert !scout.canVisit(mate,red)&&!scout.spaced(1,first)&&scout.spaced(1,new Vector3d(15.5,70,.5));
      var search=new Bobe.Game.GroundSearch(first);
      for(int n=0;n<180&&!search.scan(scout,1,v->v.y==70);n++){}
      assert search.best!=null&&search.best.distance(first)==15&&first.equals(scout.f[0].home);
      scout.fort=5;assert !scout.spaced(1,search.best);
      var search2=new Bobe.Game.GroundSearch(first);
      for(int n=0;n<180&&!search2.scan(scout,1,v->v.y==70);n++){}
      assert search2.best!=null&&search2.best.distance(first)>=37&&scout.fits(search2.best);
      assert Arrays.equals(Bobe.Game.placementTimes,new int[]{60,120,180,240,300,600,1200});
      assert Bobe.Game.placementTime(30)==60&&Bobe.Game.placementTime(90)==120;
      for(int time:Bobe.Game.placementTimes){scout.scoutSeconds=time;var loadedScout=new Bobe.Game();loadedScout.readSettings(scout.settings());assert loadedScout.scoutSeconds==time;}
      scout.scoutSeconds=120;assert scout.mayCarryStandard(blue,1);scout.fallback[1]=search2;
      assert !scout.mayCarryStandard(blue,1)&&!scout.mayCarryStandard(red,0);
      scout.issue.add(blue);scout.queueAbsentSpawns(Set.of(red,mate));
      scout.validTrail[1]=search2.best;
      var restart=new Bobe.Game();restart.resume(scout.snapshotRound());
      assert restart.scouting&&restart.playerBases&&!restart.centerStart&&restart.scoutLeft==47&&restart.scoutSeconds==120;
      assert !restart.mayCarryStandard(blue,1)&&restart.spawn.contains(blue)&&restart.issue.contains(blue);
      System.out.println("Placement time presets, fallback lock and pending offline kit/spawn passed");
      assert restart.bearers[1].equals(blue)&&restart.validTrail[1].equals(search2.best)&&restart.f[1].home==null&&restart.f[0].home.equals(first);
      System.out.println("Player placement: teams, TP, timer, boundary, priority, nearest ground, 37 m forts and mid-scout resume passed");
    }
    for(int side=0;side<2;side++){
      var light=Bobe.Game.teamLight(side);assert light.radius==9&&(side==0?light.red>light.blue:light.blue>light.red);
      for(var style:List.of("FlagBeam","flare","firework"))assert java.nio.file.Files.exists(java.nio.file.Path.of("Server/Particles/Bobe/Bobe_"+style+"_"+Bobe.names[side]+".particlesystem"));
    }
    var labels=new Bobe.Game();var viewer=UUID.randomUUID();labels.team.put(viewer,0);labels.enemyNames=false;
    assert labels.teamPlate(viewer,1,"Blue").text.isEmpty();assert labels.teamPlate(viewer,0,"Red").text.equals("Red");
    labels.enemyNames=true;assert labels.teamPlate(viewer,1,"Blue").text.equals("Blue");
    assert Byte.toUnsignedInt(labels.teamPlate(viewer,1,"Blue").color.blue)==255;
    labels.pool[0]=12;labels.pool[1]=80;assert labels.opposingHealth(0)==80&&labels.opposingHealth(1)==12;
    var echo=new Bobe.Game.Echo(new Vector3d(),new Vector3d(3,0,0),1,false);
    echo.ownerName="BlueBearer";
    assert labels.teamPlate(viewer,echo.side,echo.ownerName).text.equals("BlueBearer");
    labels.enemyNames=false;assert labels.teamPlate(viewer,echo.side,echo.ownerName).text.isEmpty();
    assert labels.teamPlate(UUID.randomUUID(),echo.side,echo.ownerName).text.equals("BlueBearer");
    System.out.println("Decoy label policy for visible, hidden and spectator views passed");
    labels.enemyNames=false;var copyLabels=new Bobe.Game();copyLabels.readSettings(labels.settings());assert !copyLabels.enemyNames;
    System.out.println("Signals, opponent-only health, team labels and saved visibility passed");
    var beams=new Bobe.Game();var observer=UUID.randomUUID();beams.team.put(observer,1);beams.live=true;
    assert !beams.beaconActive(1)&&!beams.pulseDue(1,.01f);
    beams.f[1].carrier=UUID.randomUUID();beams.f[0].drop=new Vector3d();
    assert beams.pulseDue(1,.01f)&&!beams.pulseDue(1,4.9f)&&beams.pulseDue(1,.11f);
    beams.tracking=false;assert beams.beaconActive(0)&&beams.beaconActive(1);
    var glow=new Bobe.Game();glow.live=true;glow.team.put(observer,1);glow.f[0].carrier=observer;
    assert glow.glowSide(observer)==0;glow.flagBeams=false;assert glow.glowSide(observer)==0;
    glow.scouting=true;assert glow.glowSide(observer)==-1;glow.scouting=false;
    glow.f[0].carrier=null;assert glow.glowSide(observer)==-1;
    glow.f[1].carrier=observer;glow.team.put(observer,0);assert glow.glowSide(observer)==1;
    glow.live=false;assert glow.glowSide(observer)==-1;
    beams.flagBeams=false;assert !beams.beaconActive(1);beams.flagBeams=true;
    beams.scouting=true;assert !beams.beaconActive(0);beams.scouting=false;
    beams.f[1].carrier=null;assert !beams.pulseDue(1,.01f);
    beams.f[1].drop=new Vector3d();assert beams.pulseDue(1,.01f);
    beams.live=false;assert !beams.beaconActive(0);
    System.out.println("Public sky beam timing, home, dropped, carried and scouting checks passed");
    var savedBeams=new Bobe.Game();savedBeams.readSettings(beams.settings());assert savedBeams.flagBeams;
    System.out.println("Flag beacon visibility and saved preference passed");
    var arena=new Bobe.Game();var guest=UUID.randomUUID();var member=UUID.randomUUID();var foe=UUID.randomUUID();
    arena.team.put(member,0);arena.team.put(foe,1);arena.center=new Vector3d(20,75,30);arena.live=true;
    assert !arena.protectedMatch();arena.width=100;assert arena.protectedMatch();
    assert arena.visitorCombat(guest,member,false,true)&&arena.visitorCombat(member,guest,true,false);
    assert arena.visitorCombat(guest,UUID.randomUUID(),true,true)&&arena.visitorCombat(guest,null,true,true);
    assert !arena.visitorCombat(member,foe,true,true)&&!arena.visitorCombat(guest,member,false,false);
    assert arena.protect(guest,69,20,29)&&arena.miningRestriction(guest,69,42,29)!=null;
    assert !arena.protect(guest,71,20,29)&&arena.miningRestriction(guest,71,42,29)==null;
    arena.protectedArena=false;assert !arena.protect(guest,20,75,30);var rules=new Bobe.Game();rules.readSettings(arena.settings());assert !rules.protectedArena;
    arena.protectedArena=true;arena.live=false;assert !arena.visitorCombat(guest,member,true,true);
    System.out.println("Visitor isolation, boundary crossings, open mode and saved protection passed");
    var ranks=new Bobe.Game();
    for(int i=0;i<10;i++){var player=UUID.randomUUID();ranks.roster.put(player,"Player"+i);ranks.stats.put(player,new int[]{i,20+i,i/2,30+i});}
    var leaders=Bobe.ranked(ranks);ranks.team.put(leaders.get(0),1);ranks.team.put(leaders.get(1),0);
    ranks.elapsed=75;ranks.grace=120;ranks.delay=0;ranks.adventure=true;
    var recap=Bobe.roundView(ranks);ranks.clearRoster();ranks.adventure=false;
    assert recap.rows().size()==10&&recap.sides().get(0)==1&&recap.sides().get(1)==0;
    assert recap.details()[0].contains("3:15")&&recap.details()[0].contains("Locked Terrain");
    System.out.println("Ten-player round snapshot, colours, duration and settings passed");
    var table=Bobe.standings(ranks);
    assert Arrays.equals(table.get(0),new String[]{"1","Player9","4","29","39","9","127"});
    assert table.get(8)[1].equals("Player1");
    assert wizard.checksDone.containsKey(10)&&!wizard.checksDone.containsKey(13);
    wizard.width=123;assert wizard.unfinished()==10;
    System.out.println("Separate boundary and flags, standings order and stat columns passed");
    int number = 1;
    for (int step : new int[] {0, 1, 2, 12, 3, 4, 5, 6, 7, 8, 9, 10, 14, 13, 11})
      assert Bobe.Menu.progress(step) == number++;
    var clearSelection=new Bobe.Game();clearSelection.fort=4;clearSelection.blueFort=5;clearSelection.removeBases=true;clearSelection.clearBaseSelection();assert clearSelection.bare()&&clearSelection.removeBases;
    assert Bobe.Menu.progress(10)==12&&Bobe.Menu.progress(14)==13&&Bobe.Menu.progress(13)==14&&Bobe.Menu.progress(11)==15;
    assert Bobe.Menu.progressMarkers(10)==12&&Bobe.Menu.progressMarkers(14)==13&&Bobe.Menu.progressMarkers(13)==14&&Bobe.Menu.progressMarkers(11)==14;
    assert Bobe.Menu.progressMarkerCount(true)==14&&Bobe.Menu.progressMarkerCount(false)==13;
    assert Bobe.Game.route.length==15;
    assert Bobe.Menu.railCount()==15;
    assert Bobe.Menu.railSection(11)==10&&Bobe.Menu.railSection(12)==14&&Bobe.Menu.railSection(13)==13&&Bobe.Menu.railSection(14)==11;
    assert Bobe.Menu.railSection(2)==2&&Bobe.Menu.railSection(3)==12;
    for(int i=0;i<Bobe.Menu.railCount();i++)assert setupUi.contains("#Nav"+i+"Active "):"Missing rail slot "+i;
    assert !setupUi.contains("#Nav15Active")&&!setupUi.contains("#Nav13Number")&&!setupUi.contains("#P14");
    String n10=setupUi.substring(setupUi.indexOf("Button #Nav10 "),setupUi.indexOf("Button #Nav11 "));
    String n11=setupUi.substring(setupUi.indexOf("Button #Nav11 "),setupUi.indexOf("Button #Nav12 "));
    String n12=setupUi.substring(setupUi.indexOf("Button #Nav12 "),setupUi.indexOf("Button #Nav13 "));
    String n13=setupUi.substring(setupUi.indexOf("Button #Nav13 "));
    assert n10.contains("Text: \"11\"")&&n11.contains("Text: \"12\"")&&n12.contains("Text: \"13\"")&&n13.contains("Text: \"14\"");
    String n14=setupUi.substring(setupUi.indexOf("Button #Nav14 "));assert n14.contains("Text: \"15\"");
    for(String suffix:new String[]{"Active ","Stripe ","Inactive ","Summary ","Text ","Here ","Skip ","Done ","Pending "})for(int i=0;i<Bobe.Menu.railCount();i++)assert setupUi.contains("#Nav"+i+suffix):"Missing nav selector #Nav"+i+suffix;
    for(int i=0;i<14;i++)assert setupUi.contains("#P"+i+" "):"Missing progress element "+i;
    assert Bobe.Game.route[11]==10&&Bobe.Game.route[12]==14&&Bobe.Game.route[13]==13&&Bobe.Game.route[14]==11;
    var oldPins = Set.of("user_personal_old", "user_shared_old");
    assert Bobe.matchIcon("BobeFlag123", oldPins)
        && Bobe.matchIcon("BobeEdge2", oldPins)
        && Bobe.matchIcon("BobeRing2", oldPins)
        && !Bobe.matchIcon("user_personal_old", oldPins)
        && !Bobe.matchIcon("user_shared_old", oldPins)
        && Bobe.matchIcon("user_personal_new", oldPins)
        && Bobe.matchIcon("user_shared_new", oldPins)
        && !Bobe.matchIcon("Spawn", oldPins);
    assert Bobe.Game.descent(0) == 0
        && Bobe.Game.descent(.4) > 0
        && Bobe.Game.descent(.4) < .25
        && Bobe.Game.descent(.75) > 0
        && Bobe.Game.descent(1) == 1;
    System.out.println("14 setup steps, round map visibility and step-down arc passed");
    for (int drop = 1; drop <= 4; drop++) {
      boolean sawFall = false;
      for (int frame = 0; frame <= 100; frame++) {
        double distance = drop * Bobe.Game.fallProgress(frame / 100.0, .25);
        boolean falling = Bobe.Game.fallingPose(10, 10-distance, 10-drop);
        if (distance <= 1 || frame == 100) assert !falling;
        sawFall |= falling;
      }
      assert sawFall == (drop > 1);
    }
    System.out.println("One-block run, delayed longer falls and landing pose passed");
    class Cliff extends Bobe.Game {
      int drop; boolean wall;
      @Override boolean pass(com.hypixel.hytale.server.core.universe.world.World w,double x,double y,double z) {
        return y >= (x<1?10:10-drop) && !(wall && x>=1 && y==8);
      }
      @Override boolean floor(com.hypixel.hytale.server.core.universe.world.World w,double x,double y,double z){return y<(x<1?10:10-drop);}
    }
    var cliff=new Cliff();
    for(int height=1;height<=5;height++) {
      cliff.drop=height;
      var edge=cliff.downhill(null,new Vector3d(.85,10,0),new Vector3d(1,0,0),10);
      if(height==5){assert edge==null;continue;}
      assert edge!=null && edge.end().y==10-height && edge.end().x>1.31;
      assert Bobe.Game.fallProgress(1,edge.edgeFraction())==1;
      assert Bobe.Game.fallProgress(.1,edge.edgeFraction())==0;
    }
    cliff.drop=4;cliff.wall=true;
    assert cliff.downhill(null,new Vector3d(.85,10,0),new Vector3d(1,0,0),10)==null;
    System.out.println("Decoy drops 1–4 accepted, five-block and obstructed drops rejected");
    var test = new Bobe.Game();
    var uid = UUID.randomUUID();
    test.team.put(uid, 1);
    test.round = UUID.randomUUID().toString();
    test.f[0].home = new Vector3d(10, 80, 3);
    test.f[1].home = new Vector3d(40, 81, 30);
    test.begin();
    test.f[0].carrier = uid;
    test.last.put(uid, new Vector3d(21, 90, 11));
    test.score[1] = 2;
    test.elapsed = 36.5f;
    test.kit.put("Test", 4);
    test.bans.add("Ban");
    test.spawn.clear();
    test.issue.clear();
    var reloaded = new Bobe.Game();
    reloaded.resume(test.snapshotRound());
    assert reloaded.live
        && reloaded.score[1] == 2
        && reloaded.elapsed == 36.5f
        && uid.equals(reloaded.f[0].carrier)
        && reloaded.kit.get("Test") == 4
        && reloaded.bans.contains("Ban")
        && reloaded.last.get(uid).x == 21
        && reloaded.issue.isEmpty();
    int[] radii19 = {50, 100, 250, 400, 750, 1200, 1800, 2500, 4000, 5750, 7500};
    for (int j = 0; j < 11; j++) assert test.segment(j) == radii19[j];
    test.change("Guard", 1);
    test.change("Guard", 1);
    test.change("Decoys", 1);
    test.change("Beacon", 1);
    assert test.startingItems().size() == 4
        && test.startingItems().values().stream().mapToInt(Integer::intValue).sum() == 8;
    test.bans.add("Bobe_Guard");
    assert test.startingItems().size() == 3 && test.startingItems().get("Bobe_Decoy") == 1;
    System.out.println("All eleven radii, summon counts and banned-kit filtering passed");
    test.protection.put(uid, java.lang.System.currentTimeMillis() + 10000);
    assert test.shielded(uid);
    test.protection.put(uid, 1L);
    assert !test.shielded(uid);
    System.out.println("Round checkpoint, gradual radius and protection expiry passed");
    var supplies = new Bobe.Game();
    supplies.adventure = false;
    supplies.supply = "Builder chest";
    var red = UUID.randomUUID();
    var blue = UUID.randomUUID();
    supplies.team.put(red, 0);
    supplies.team.put(blue, 1);
    var allyId = UUID.randomUUID();
    supplies.team.put(allyId, 0);
    supplies.begin();
    assert supplies.builders.equals(Set.of(red, blue, allyId));
    var flag = supplies.f[0];
    flag.home = new Vector3d(11, 12, 13);
    flag.carrier = blue;
    supplies.last.put(blue, new Vector3d(99, 2, 44));
    long prev = flag.revision;
    assert !supplies.location(flag).equals(flag.home);
    flag.reset();
    assert flag.revision != prev && supplies.location(flag).equals(flag.home);
    assert Bobe.Game.direction(0).z == -1
        && Math.abs(Bobe.Game.direction(Math.PI / 2).x + 1) < .00001;
    System.out.println("Team chest distribution, compass reset and decoy facing passed");
    var g = new Bobe.Game();
    var a = UUID.randomUUID();
    assert g.claim(a, "First");
    assert !g.claim(UUID.randomUUID(), "Second");
    assert g.host.equals(a);
    g.release();
    assert g.claim(UUID.randomUUID(), "Next");
    g.release();
    assert !g.allReady();
    g.team.put(a, 0);
    assert !g.allReady();
    g.ready.add(a);
    assert g.allReady();
    g.ready.clear();
    assert g.radius(200) == 94;
    assert g.radius(500) > g.radius(200);
    assert g.flat(new Vector3d(), new Vector3d(3, 99, 4)) == 5;
    assert g.spread == 24;
    assert Arrays.equals(g.limit, new int[] {105, 150, 180, 210, 240});
    var zone = new Bobe.Game();
    assert Bobe.Game.dropCount(10, 50) == 5
        && Bobe.Game.dropCount(1, 50) == 1
        && Bobe.Game.dropCount(7, 50) == 3
        && Bobe.Game.dropCount(64, 0) == 0
        && Bobe.Game.dropCount(64, 100) == 64;
    assert Bobe.Game.vegetation("Plant_Grass_Tall", false)
        && Bobe.Game.vegetation("Plant_Flower_Yellow", false)
        && !Bobe.Game.vegetation("Soil_Grass", true)
        && !Bobe.Game.vegetation("Rock_Stone", false);
    assert Bobe.Game.stepProgress(.39) == 0 && Bobe.Game.stepProgress(1) == 1;
    zone.center = new Vector3d();
    assert zone.inside(4000000, 0, 0)
        && zone.push(new Vector3d(4000000, 0, 0)).lengthSquared() == 0;
    java.lang.System.out.println("Death drops, vegetation, decoy clearance and No Boundary passed");
    assert Bobe.Game.cycle(-2, 2) == 1
        && Bobe.Game.cycle(2, 2) == -1
        && Bobe.Game.cycle(0, 0) == -1;
    assert zone.loss == 0;
    assert Arrays.equals(
        Bobe.Game.widths, new int[] {100, 250, 500, 1000, 2500, 5000, 10000, 6000000});
    int[] radii = {50, 120, 240, 490, 1240, 2490, 4990, 7500};
    for (int i = 0; i < 8; i++) assert Bobe.Game.maxRadius(Bobe.Game.widths[i]) == radii[i];
    for (String k : List.of("Adv", "Surv", "Free", "Even", "TrackYes", "G120", "C3", "S2"))
      assert !Bobe.Menu.advanceRequested(k);
    assert Bobe.Menu.advanceRequested("Advance");
    assert Bobe.Game.jumpHeight(0) == 0
        && Bobe.Game.jumpHeight(.4) > 1
        && Bobe.Game.jumpHeight(.65) > 1.2
        && Bobe.Game.jumpHeight(1) == 1;
    var counts = new Bobe.Game();
    counts.team.put(a, 0);
    for (String k : List.of("Guard", "Decoys", "Ranger", "Beacon")) {
      for (int n = 0; n < 3; n++) counts.change(k, 1);
      counts.change(k, -1);
      assert counts.amount(k) == 2;
    }
    counts.begin();
    assert counts.pendingTools.get(a).size() == 6 && counts.charges.get(a) == 2;
    System.out.println("Boundary radii, quantities, jump and Continue checks passed");
    zone.width = 100;
    var corner = zone.constrain(new Vector3d(60, 10, -80));
    assert zone.inside(corner.x, corner.z, 1.5) && corner.y == 10;
    assert zone.push(new Vector3d(49, 0, 0)).x == -17;
    zone.center = new Vector3d(0, 90, 0);
    assert zone.push(new Vector3d(51, 0, -52)).x < 0 && zone.push(new Vector3d(51, 0, -52)).z > 0;
    assert zone.push(new Vector3d()).lengthSquared() == 0;
    assert Bobe.Game.deployable(true, 120, 55)
        && !Bobe.Game.deployable(false, 120, 55)
        && !Bobe.Game.deployable(true, 0, 4);
    assert zone.reach() == 50;
    assert zone.inside(49, 49, 0) && !zone.inside(51, 0, 0);
    assert zone.segment(0) == 25 && zone.segment(10) == 50;
    zone.team.put(a, 1);
    zone.friendly = true;
    assert zone.protectSummon(1, a);
    assert !zone.protectSummon(0, a);
    zone.friendly = false;
    assert zone.protectSummon(1, a);
    System.out.println("Friendly summon protection checks passed");
    zone.friendly = true;
    assert zone.ally(1, a) && !zone.ally(0, a);
    var opponent = UUID.randomUUID();
    zone.team.put(opponent, 0);
    assert !zone.eligibleTarget(1, a, false) && zone.eligibleTarget(1, opponent, false);
    assert zone.eligibleTarget(1, a, true) && !zone.eligibleTarget(1, opponent, true);
    zone.waiting.put(opponent, 2f);
    assert !zone.eligibleTarget(1, opponent, false);
    for (int i = 0; i < 5; i++) {
      zone.speed = i;
      zone.held = zone.limit[i] - .1f;
      assert !zone.stalemateDue();
      zone.held += .05f;
      assert zone.stalemateDue();
    }
    Workshop.books.clear();
    WorkshopTest.main(new String[0]);
    var draw = new Bobe.Game();
    var north = new Vector3d(0, 5, 1);
    var south = new Vector3d(0, 5, 48);
    assert !draw.draw(List.of(north, new Vector3d(0, 100, 2)), 15);
    draw.spawnAt[0] = north;
    assert draw.draw(List.of(north, south), 45);
    assert draw.spawnAt[0] == null;
    var first = draw.f[0].home;
    assert draw.draw(List.of(north, south), 45);
    assert !draw.f[0].home.equals(first);
    System.out.println("Base draw, reroll and horizontal separation passed");
    g.f[0].home = new Vector3d();
    g.f[1].home = new Vector3d(30, 0, 0);
    g.begin();
    g.live = true;
    assert g.delay == 120;
    assert g.standards.size() == 2;
    assert g.ready.isEmpty();
    var practice = new Bobe.Game();
    practice.grace = 0;
    practice.begin();
    assert practice.delay > 5 && practice.delay < 6;
    assert g.protect(a, 50, 5, 20);
    assert !g.protect(UUID.randomUUID(), 0, 0, 0);
    g.adventure = false;
    assert !g.protect(a, 50, 5, 20);
    assert g.protect(a, 1, 1, 1);
    assert g.delay > 0 && g.miningRestriction(a, 1, -1, 0) != null;
    assert g.miningRestriction(a, 15, -1, 0) == null;
    assert g.flagProtected(6,2,6) && g.flagProtected(24,-2,6);
    assert !g.flagProtected(6.01,0,0) && !g.flagProtected(0,2.01,0);
    assert g.radius(30) < 14.5;
    for (int x=-10;x<40;x++) for(int z=-20;z<=20;z++)
      assert (g.miningRestriction(a,x,-1,z)!=null)==g.protect(a,x+.5,-.5,z+.5);
    assert g.miningRestriction(a, 15, -1, 18) == null;
    assert g.miningRestriction(a, 29, -1, 0) != null;
    assert g.miningRestriction(a, 0, -1, 0) != null;
    assert g.miningRestriction(a, 30, -1, 0) != null;
    g.adventure = true;
    assert g.miningRestriction(a, 15, -1, 0) != null;
    g.adventure = false;
    System.out.println("Editable Terrain grace mining, both six-block zones and Locked Terrain mining checks passed");
    var m = Map.of(a, new Vector3d(29, 0, 0));
    assert a.equals(g.near(m, 0, g.f[1].home));
    assert g.near(m, 1, g.f[1].home) == null;
    g.f[1].drop = g.f[1].home;
    assert g.near(m, 0, g.f[1].drop) == null;
    g.travel.put(a, 10f);
    assert g.near(m, 0, m.get(a)) == null;
    g.elapsed = 11;
    assert a.equals(g.near(m, 0, m.get(a)));
    assert g.vec(g.xyz(g.f[1].home)).equals(g.f[1].home);
    assert g.compass(g.f[0].home, g.f[1].home).startsWith("E");
    g.duel = true;
    g.held = 181;
    g.pool[0] = 100;
    g.pool[1] = 100;
    g.f[0].carrier = a;
    for (int i = 0; i < 12; i++) g.showdown(null, .25f, m);
    assert g.pool[0] == 99 && g.pool[1] == 99;
    g.ready.add(a);
    g.team.put(a, 0);
    g.stats.put(a, new int[] {1, 2, 3, 4});
    g.clearRoster();
    assert g.ready.isEmpty() && g.team.isEmpty() && g.stats.get(a)[2] == 3;
    var setup = new Bobe.Game();
    setup.bands = true;
    setup.presetName = "Rocky Ridge";
    var data = setup.settings();
    var restored = new Bobe.Game();
    restored.readSettings(data);
    assert restored.bands && data.getProperty("label").equals("Rocky Ridge");
    data.remove("bands");
    restored.readSettings(data);
    assert restored.bands && new Bobe.Game().bands;
    data.setProperty("bands", "false");
    restored.readSettings(data);
    assert !restored.bands;
    assert restored.loadedStep() == 10;
    restored.f[0].home = north;
    restored.f[1].home = south;
    assert restored.loadedStep() == 11;
    restored.confirmSaved();assert restored.unfinished()==-1;
    restored.bands=!restored.bands;assert restored.unfinished()==1;
    restored.bands=!restored.bands;restored.confirmSection(1);assert restored.unfinished()==-1;
    restored.f[1].home = north;assert restored.unfinished()==13;
    assert restored.loadedStep() == 10;
    for (String tree :
        List.of("Plant_Leaves_Oak", "Wood_Beech_Trunk", "Tree_Canopy", "Plant_Branch", "Oak_Log"))
      assert Bobe.Game.treeBlock(tree);
    assert !Bobe.Game.treeBlock("Soil_Grass");
    System.out.println("Ready/flag routing, tree filters and Team Colours passed");
    assert !Bobe.Menu.advanceRequested("Catalog");
    System.out.println("Roster reset, names, bands and legacy default passed. Rules OK");
  }
}
