# BOBE Capture the Flag 0.2.3 • Hytale 0.8.3
Replace older copies in UserData/Mods with **only** BOBE-CaptureTheFlag-0.2.3.jar while the game is closed. Back up the world and first test with expendable gear. Enable BOBE:CTF. Do not install the source ZIP.

**Terrain rules:** Locked Terrain disallows breaking and placing blocks. Editable Terrain allows both outside protected areas. Saved settings remain compatible. Ready Check → Round overview shows the full rules without changing them.

**Flag effects:** A missing flag sends up a laser and a rising flare every five seconds. The beam begins 0.5 m above the drop position or 3.5 m above the carrier position. The flare rises 40 m and its top glow lasts 2.5 seconds. The carrier emits the stolen flag's colour continuously while carrying, even with Flag Beacons off. A capture launches a firework in the scoring team's colour at its own flag. Preview commands have been removed.

**Teams → Enemy nameplates:** Off by default. Switch off to hide opposing players' labels from participants. Decoys copy the summoner’s name, colour and visibility. Visible participant names use their team colour independently of equipment bands. Normal labels return after play.

**Stalemate:** Your HUD shows only the opposing team's shared HP. Damage drains their pool. If it reaches zero first, your flag returns; you still need to capture to score. After 180 seconds, both teams lose 1 HP every 3 seconds.

**Flag tracking:** Flag Beacons pulse a red or blue sky laser for 1.7 seconds every five seconds while carried or dropped. No beam at home or during scouting. Everyone nearby, including Survival spectators, can see these public signals independently of compass tracking. The server sends them within 320 m; client visibility depends on rendering and terrain. Turn off Flag Beacons in Step 5 to keep locations private. Ready Check shows scrollable teams; names and readiness update automatically. Force Start? immediately bypasses readiness only.

**Host checklist:** Click a row to edit it. Continue confirms the current settings; Arena Boundary, Prebuilt Bases and Place Flags are reviewed on separate screens. 14 Ready Check reviews missing choices. Results shows a scrollable roster with team colours, duration (including grace, excluding the no-grace countdown) and a settings snapshot for the last round in this session, ordered by points, then captures, then kills, like the top-three podium. Gold marks your location, green checks mark confirmed choices. Ready check is the launch screen, not a setting. Locked Terrain skips Team chest. Reopen /ctf to resume the current session. Loading a setup confirms saved rules; invalid flags still require placement. Force start skips player readiness only.

**Individual points:** 10 per capture, 2 per kill, 1 per assist. Only captures decide the match. Each other teammate who damaged the victim in the last 10 seconds gets one assist on a player kill. Recent hit history is not carried across a server restart.

**Visitor Restrictions:** Combat → Visitor Restrictions defaults on for bounded games. Visitors can enter to watch. Player mining, building and direct entity combat involving a visitor are blocked inside or across the arena boundary. No Boundary leaves protection inactive. Not a full region claim: containers, pickups, environmental hazards and unowned explosions are not isolated.

**World PvP:** Starting a match enables PvP for this entire world at the beginning of grace or countdown. It remains enabled after the match, including for nonparticipants.

### Room and hosting
`/ctf` opens the waiting lobby. View host’s game settings is read only. Choose a side and mark ready. Lobby and Ready Check poll for changes twice per second. Only Hytale admins or `bobe.host` can claim setup. OPs can toggle direct permission using `/ctf can_host username` with an online player in the same world. One host per world. Esc suspends setup. Reopen `/ctf` to resume; disconnect frees the seat after 15 seconds of world ticks.

### Choosing what to save • 0.83.0
**Whole match:** Ready check → Save setup → select an empty location, type a name, Save setup. Select an occupied one to replace it, then confirm. Three world-local files (BobeCTF-0.properties through BobeCTF-2.properties), compatible with earlier saves. A name identifies the save, not a fourth location. Game mode → Load setup appears only when a file exists. Load setup jumps to Ready check. Back edits flags; Review from start edits rules. Missing, out-of-bounds or too-close flags open Place flags instead. Loading clears readiness, not team choices. Results and manual stop clear both teams and readiness. The last settings may remain in memory between rounds.

The setup stores mode, team rules, bands, combat, loss, tracking, team chest option, bans, gear, summons, grace, goal, reset, return, boundary, centre, radius, structures, flags, spawn pins. A named inventory is embedded as a copy: updating the kit later does not rewrite older setups. No terrain, players or scores. The automatic active-round checkpoint is for recovery, not a selectable setup; personal inventory journals are separate.

**Player placement (optional):** Step 14 → Let players place → choose 1, 2, 3, 4, 5, 10 or 20 minutes (default 2; legacy 30s/90s choices round up). Bounded arenas can teleport everyone to the centre; mark a safe centre first. With centre TP off everyone must already be inside the boundary. No Boundary always starts in place. Both teams need an online player. Select Host / random placement to switch back.

One random bearer per side receives a large flag in the selected hotbar slot. Right-click solid ground within 6 m with three blocks of headroom. /ctf lists teammates for teleportation, bearer first. Opponents are hidden, combat and building disabled. First valid placement wins priority. Keep flags at least 15 m apart without bases. With bases the minimum and perimeter margin depend on the selected footprints. Each team rallies at its base and stays within 6 m. Both placements unlock the usual preparation or countdown and kits. Scouting is separate from match duration.

Timeout uses the bearer position; disconnect uses the last valid recorded position. Rejoining bearers lose their placement flag even during the fallback search. Players still offline when scouting ends receive their pending starting kit once and spawn at their team base on return during the same match. Invalid sites trigger a bounded nearest-ground search on loaded terrain (96 blocks horizontally per axis, 16 vertically, block centres). If none is found, the round is cancelled and inventories restored. Test with two players on a backed-up world first.

**Flags:** Set both flags manually or use Randomly Place Flags. Old candidate lists are ignored.

**Experimental team bands:** Teams → Team Colours (default on; saved choices are respected). Cosmetic head, forearm and lower-leg attachments for players and decoys. Summoned archers and swordsmen always receive their team bands regardless of this setting. No equipment changes. Check clipping, first-person view, flag overlap and cleanup on a test world. Bulky gear may hide them.

**Team storage:** Editable Terrain → Team chest gives every player a reusable shortcut. Right-click or open /ctf → Team chest. Access follows the opener’s team, never the item. Teammates share deposits and withdrawals; opponents only see their own supplies. No spectator access. Storage expires at match end.

### Kits and personal items
Starting kit → Save this Kit → enter a name → Save this Kit. Names are 1–26 letters, digits, spaces, dashes or underscores; saving the same name replaces it. Load Kit → Previous/Next browse this world’s kits. Use this kit equips that layout for the round. Save this Kit records only selections, quantities and summons, not unselected personal items. Earlier inventory-based kits preserve serialized stacks and slots; incompatible slots can fall back to storage. Named kits include selected summons. Add individual items layers extras over a loaded kit without overwriting it. Save setup retains those extras. Clear kit removes equipment and summons. Clear before switching to the slot picker. See inventory opens the inventory and hotbar picker. Clicking a stack selects its type and amount; clicking the same type again removes it. Green marks picks. Selected stacks copy IDs and counts, not metadata. An empty kit now means an empty start. Never save private or valuable container contents into a shared kit.

Before play the plugin writes and verifies a per-participant inventory journal, then clears the players’ inventory sections. It restores saved slots at the end or retries when the player is alive in this world. The world’s `BobeCTF/pending` directory holds pending `.inv` files, `BobeCTF/last` holds the last restored copy, and `BobeCTF/kits` stores named kits. Do not move/delete these files during a round. A pending recovery prevents a new round for that player. On failure, do not continue playing or make new changes; back up the world and journal and check the logs. Do not remove the plugin with pending restores. This is not a replacement for world backups.

Round-issued gear and participant drops handled by the drop event carry a round tag. Tagged ground entities are removed when the round is over and their chunks tick. Unrelated ground items are not targeted. This does not roll back terrain, clear external containers, undo trades or guarantee cleanup of items stripped of metadata by other mods. Keep players in one world while testing.

### Changes in 0.19.0
Active rounds save to `BobeCTF/active.properties` about every two seconds during play and on key flag/score transitions. A world restart checks the pending inventory journals before resuming. If the checkpoint cannot be read or a journal is missing, it falls back to normal recovery. No retroactive resumption of older matches. A round pauses when no participants are online. Disconnecting while other players remain drops your flag; the last participant can resume with it. Do not remove the pending journals. Always back up before testing. Live summon entities, unfinished build queues and exact movement state do not survive world shutdown. A crash can roll back recent changes. End a resumed round through /ctf to restore original items. Round participants recover health and receive 10 seconds of damage protection at the end.

No Boundary search radius: 50, 100, 250, 400, 750, 1200, 1800, 2500, 4000, 5750, 7500 m. Decoys now take at least 0.36 seconds to descend one block and ease into the landing.

Banned Items and See inventory show only 27 main inventory slots and the nine-slot hotbar. Click to toggle an item type. Red means banned. Green means selected. Starting kit totals include specials and summons, merge matching types and skip banned items. Bans apply only to participants during active matches, including preparation. The plugin removes banned stacks from carried inventory sections during play, including newly picked up items. It does not erase pre-match backups, unrelated players’ items, world containers or ground loot. Old exclusion lists become bans.

CTF hides existing map icons for participants, not observers. New personal and shared markers remain available. After the round normal map tracking repopulates the icons. Grace particles sample loaded terrain column heights, and the centre marker repeats until launch or host release. Healing beacons heal 4% every 0.8 seconds in a 5 m radius. The flag root is now an attachment piece named Chest with chest-relative geometry. Check emotes and mantling from another client.

Step 14 shows the radius inline. Randomly Place Flags searches immediately. Flag rows are centred rich text. Dropped flags pass through vegetation. The flag uses one fixed Chest attachment, shifted 24 model units left. No timed bobbing or running pose swaps. Copied flags last for the decoy’s lifetime.
Skeletons have no countdown; they remain until killed or the match ends. Players begin at full health and recover 2% of maximum health per second inside their own grace circle. The lobby colours just the counts and your team. Carriers use a single Chest attachment; decoys copy the flag visually only. The respawn strip sits inside the scoreboard. Left/right click cycles living teammates and base; /ctf is the fallback.

Death drops follows Combat. Keep items (default), 10%, 25%, 50%, 75% or 100% applies to each valid inventory stack except the team chest, rounded down, minimum one at any positive rate. Single items can drop even at 10%. Only CTF participants are affected; preset saves the rule. With drops enabled the starting kit is not replenished on death. Carried flags always drop. The plugin spawns item drops directly and reports totals in chat. Only in-match inventory counts; pre-match belongings are stored separately.

### Arena and starting bases
The flag radius is measured from arena centre to candidate random flag sites. During grace, dotted map rings mark the same protection radius as the world particles. Own flag always shows; enemy flag and ring require tracking. Flag markers get a fresh ID on pickup, drop and reset.

Outside saved setup loading, only Continue moves to the next setup question. Before marking flags, choose a square arena. The Minecraft width → maximum random radius pairs in metres are 100 → 50, 250 → 120, 500 → 240, 1,000 → 490, 2,500 → 1,240, 5,000 → 2,490, 10,000 → 4,990 and No Boundary → 7,500. No Boundary disables the outer perimeter. Searches retry smaller radii on loaded ground; large widths do not force world generation. Choosing a size anchors the center to your feet unless you already marked it. Center here moves it and adds a yellow marker until the match starts. Only rostered players are confined. Nearby edge particles warn participants; the last 1.25 m apply a stronger inward push. If you still cross, the game corrects your position locally without a forced flag drop. This is not a global server border. Select search distance on the stepped meter. Pick 2 random bases samples loaded terrain around the center (or host if unset), within 12 blocks vertically. Large searches can fail when distant chunks are unloaded. Random search rejects known tree blocks in a 3×3 footprint from the ground through six blocks above the flag position. Check the coordinates and inspect both locations before starting.

### Base Workshop • 0.83.0
Start with no bundled designs. Old setup references 1–4 become None. Finish all matches before upgrading. Use a backed-up test world. The Workshop is available in the idle `/ctf` lobby, not during a match or while navigating the hosting wizard.

1. As an OP, choose Base Workshop → Create Plot. Select 15, 20, 25, 30, 35, 40 or 50 m. Preview outlines for about 30 seconds. Create centres the build above your current feet (floor surface +6 m). The entire box and platform layer must be loaded and empty of blocks. Use dry, open sky, away from existing structures. Stay nearby until chat confirms completion.
2. Active Plots → select coordinates → Teleport to flag. Everyone can build with ordinary permissions and materials. Enable public teleport individually to offer Building Plots in that world’s lobby. Only loaded plots with safe flag clearance can receive visitors. No special boundary enforcement or ownership protection. The overlapping particle outline and non-interactive gold flag aren't saved. Outside edits remain ordinary world changes.
3. The stone deck is temporary. Build your own floor on it. Solid cubes touching the deck can extend into gaps down to 40 m during matches. Leave air underneath intentional overhangs and floating structures; move the flag onto your own raised floor with Set flag at my feet. Keep 5 × 5 × 3 air around the yellow flag (two blocks each way, starting at your feet). This applies to OPs too. Move the flag aside before building a raised floor, then reposition it. For a floating structure move the flag up with it. A flag at deck level relies on natural ground in the match.
4. Team colours: choose each side using held blocks or Browse, then Add pair. Choose equivalent shapes; every matching material swaps, orientation stays unchanged. Pairs apply on publication. Use ordinary single-cell building blocks. Multi-block fillers and block entities such as containers can block saving/removal; remove those manually. No liquid layer, contents, scripts, entities or custom metadata are captured.
5. Enter a unique name (max 22 characters) and Save as new base. Stop building until chat confirms. Update replaces the linked publication after confirmation. Saved Bases → rename, delete or create an editable copy above your current position. Copies preserve original materials, original plot dimensions and flag offsets for 0.83.0+ saves. Older publications use the smallest fitting preset; update from the original plot to record exact dimensions. Removing a plot permanently clears its whole volume plus platform layer, including unsaved work. Move everyone outside first. Removing a plot does not delete the published base, and deleting a publication does not remove plots.
6. Arena Boundary → set the arena width and centre. Continue to the separate Prebuilt Bases page to choose Red and Blue structures, clear structures or pick two random published bases. A single design can serve both teams. Match placement anchors horizontally at the saved flag, vertically at deck height, preserving elevated flags. Outer space is trimmed; air within the trimmed box can clear terrain. Avoid valuable terrain. **Remove bases after match defaults to Off. This makes match terrain changes permanent, including displaced objects.** Turn it On to attempt restoration. Cancelled construction still rolls back. Unloaded chunks delay cleanup. This is not full world rollback. Continue to Place Flags to set host positions or configure player scouting.

The 0.83.0 terrain journal includes filler codes and verified serializable block components. Named chests, containers, portals and bedrock remain protected. A stateful restore conflict preserves a conflict-*.gz copy for manual investigation. Never downgrade mid-round. Test on a backup: engine side effects, active crafts, inventories, multi-block objects and crashes need live validation.

Storage: plugin data directory/Bases contains server-wide numbered .ctf.gz designs and sequence; preserve the entire folder across updates. World save/BobeCTF/Plots holds each plot’s metadata; its actual build lives in the world. Back up both together. Jobs are batched on the world thread; an interrupted edit can leave a partial plot. Large match preflight checks and compression are synchronous. Start small. Do not change the library while another world is starting a match.

### Supplies and deployables
Each side shares one 54-slot inventory with 53 starting stacks total: 24 team materials, 8 stone, 8 wood, 4 dirt, 3 logs, 2 sand and 4 torches, subject to asset availability. Full inventory? Delivery retries when space opens. Chest shortcuts are exempt from death drops; withdrawn supplies are not.

Starting kit → Specials & summons. Click to add one or Clear all specials to reset all four counts. Each player receives the displayed quantities (up to 64 each) at start, subject to inventory space. Counts are saved in presets. Right-click open ground within 6 m (decoy and beacon require the game to start). Swordsmen and archers use native skeleton NPC roles, with normal AI until death or round end. CTF overrides their attitudes toward players and other summons; the attitude memory initialization is specific to 0.8.3. If no compatible role can spawn the item is retained. They ignore friendly players, even with friendly fire enabled. World combat rules still apply. A beacon heals allies in a 5 m radius for 12 seconds. Decoys start in the summoner’s facing direction. They display the first available non-excluded weapon from the hotbar, storage, backpack or utility, otherwise an empty hand. No weapon is transferred. The conceding team receives another decoy when enabled.

### Timing
The original trigger_timer functions start the transition one 20 Hz tick before 1:45, 2:30, 3:00, 3:30 and 4:00 respectively. A dropped flag pauses the shared carry timer. Death starts a 5 second grace or 12 second active-round timer. The plugin requests native respawn and uses spectator mode for the remaining wait.

### Match and testing
Choose Play or Host only at final review. Mark ready if playing. Start requires everyone ready; Force start bypasses readiness but still requires one joined player and safe backups. All participants enter Hytale Adventure (Editable Terrain uses the same native mode with building permitted by plugin rules). Inventory recovery also restores the prior mode for new journals. A disconnected participant stays in the active match; if it ends while away, return alive to the same world and allow a few seconds for recovery. Old 0.6 journals have inventory only.

Grace rings use 47% of horizontal flag separation. A renewable entity effect attaches the diagonal standard to the Chest bone. It does not equip an inventory item or replace your model. The effect clears on drop or finish and expires in five minutes if updates stop. Decoys ignore non-solid vegetation and use a jump arc on one-block climbs. Check in third person and from another client. No grace still has a short countdown. Test with one capture first. The native compass receives your flag and, when enabled, the enemy flag. World and client map settings can affect visibility. `/ctf drop` leaves the flag at your feet. Dropped flags have separate timer bars and a 2-second recovery delay. Both victory and host stop open a podium page; Esc dismisses your own page. More statistics are under Results.

First check a stop and a victory with a few disposable items, then a disconnect/rejoin, simultaneous drops and a fresh server restart. The sandbox can load the plugin and test actual server item container classes, but has no Hytale client or default world-generation assets. Visuals, attachment alignment, pickups and real player lifecycle need game testing.

### Source
JDK 25 with Hytale Server 0.8.3 as Server.jar. `javac -proc:none -cp Server.jar -d classes Bobe.java Vault.java Forts.java Workshop.java` then `jar --create --file BOBE-CaptureTheFlag-0.2.3.jar manifest.json Common Server -C classes brody`. Compile Verify.java, WorkshopTest.java and VaultTest.java with Server.jar and classes on the classpath. Run brody.Verify and brody.VaultTest with assertions enabled from this directory.

### 0.24.0 • CTF specials and underground arenas
Available specials: Swordsman, Archer, Decoy and Healing beacon. Older saved special selections ignore retired entries.

Random respawns sample the flag floor elevation ±2 m, not the surface, then fall back to the flag. Set a fixed spawn in the same cavern to avoid adjacent tunnels. Keep overhead room and avoid generated forts in tight caves. Team separation is horizontal.

Simulated two-player stalemates cover all five timer thresholds, paused progress while dropped, shared health, sudden death, ties and resolution. Live client testing still needed.

### 0.57.0 • Hytale 0.8.3
Plugin identifier is derived from the manifest. After updating the displayed mod name, confirm Capture the Flag is enabled for each world. Save directories, permissions and commands are unchanged. Remove older copies. Capture requires your own flag at home. The empty pedestal remains at home while the standard is away. Start notices now read “Game starts!”

Dropped flags lean 14 degrees without a stand. Place flags shows horizontal separation and failed searches leave existing flags intact. **TP back to Base** appears once on Editable Terrain for the first 60 seconds immediately after grace ends. Drop flag requires carrying the enemy standard.

### 0.57.0 • Mining and block targets
On Editable Terrain, mining and placement share the original protected box at each flag (±6 horizontally, ±2 vertically). The larger grace circles govern movement, not mining. Other world or server restrictions still apply. Right-click placement needs a targeted block; empty air no longer creates a fallback point.

### Held items • 0.57.0
The swordsman, archer, decoy, beacon and shared team chest now use stepped gemstone models with matching transparent inventory icons. Only the handheld assets and icons changed; deployed entities and item IDs are unchanged.

### 0.57.0 • Reconnect cleanup and crystal finish
Finishing a match immediately removes both standard and pedestal references. A dedicated check discards orphaned BOBE flag props when loaded. The crystals use raised 3D emblems, thin alpha facets and a main-hand Item pose. Run gem_art.py with Pillow to regenerate the art. Test both first-person and third-person views.
Static grip: removed the floating loop, raised the crystals and refined the outlines and symbols. The new 512×256 texture atlases retain translucent panes. Hotbar icons remain 64×64.
The 0.57.0 decoy can walk down clear drops of one to four blocks. The crystal textures use the final hotbar emblem palette with slightly more transparent panes and edges.
Central glass uses alpha 89/255 (34.9%). Decoys maintain their running pose over one-block steps; longer drops use a falling pose only after descending more than a block, ending at touchdown.

### 0.57.0
Winning capture announces the winner, locks scoring and protects participants for five seconds before cleanup and rankings. Participant death markers are filtered during play and at cleanup against a per-world pre-round ID list. Native limits on death history still apply. Stop hosting frees the seat. An OP can use Remove host in the waiting lobby for a non-OP host without revoking permission.

### 0.83.0 • Team audio
Steals, drops, returns, captures and victories use separate team cues. A winning capture plays victory or defeat instead of the ordinary capture. The waiting lobby creator button sends a private link to [ItsBrody on YouTube](https://www.youtube.com/channel/UClJirPjBURxvHsCiHVHIbKw).

### 0.83.0 • Individual equipment
Starting kit → Add individual items opens a 12-card browser using the server’s loaded item IDs and quality data. Pick a tab and filter, select a card and adjust the amount. Search across all six categories by name or material, then press Clear to return. Done returns to Starting kit without confirming the setup step. Special summons are still separate. Loaded inventory kits keep their saved stacks; remove only extras here. Use Clear kit to start over. Use Save this Kit to reuse an assembled selection independently of match rules.

Matching armour sets use the item's naming pattern and native slot. Already equipped saved gear takes priority. Eligible armour fills empty slots before extra gear goes into inventory. Ranged → Bows includes a bow plus 24 crude arrows shortcut. Crude arrows are issued without CTF loan tags for native ammo matching. Ranged → Guns relies on installed assets, not a bundled firearm. Registry presence does not guarantee that an experimental item is functional. Banned items are excluded from grants. Right-click messages omit distance; reach checks remain unchanged.

Team selection requires an active host. Existing roster members may leave while waiting.

Individual equipment search: press Enter or select Search. Newly granted crude arrows prefer storage; kit bows and crude arrows omit CTF loan tags.

0.83.0: The catalogue and its search share a filter. Only Crude Arrow is shown for arrow ammunition. Internal/test identifiers, editor tools, invalid stacks and bows lacking a registered non-unarmed primary action are filtered. Existing kit files and personal items are not rewritten.

### v0.83.0 Workshop usability
- Plot outline preview lasts about 30 seconds (instead of 5).
- Opening `/ctf` while standing inside one of your plots opens its management page.
- Press Enter in the block search field to search.
- Red/Blue material pairs use a plain equals sign.
- Moving the flag into a crowded area reports a clear-space error.

### v0.83.0 Setup navigation
The setup checklist now has distinct numbered steps: Arena Boundary 12, Prebuilt Bases 13, Place Flags 14 and Ready Check 15. Base selection, random selection, clear structures and post-match removal are regular buttons on the Prebuilt Bases page, not banner controls. All Workshop buttons now show hover guidance.

The setup rail displays all 15 setup sections independently. All panel variants (standard, flag-placement, and inventory-selection) now share the same 15-row scrolling sidebar. New plot presets top out at 50 m.

### v0.83.0 checklist clarity
The setup header labels the current page as “STEP n OF 15.” The sidebar counter says “required confirmations”; in Locked Terrain, Team chest is skipped, so only 14 confirmations are required. Remove bases after match is green when enabled. Ready Check is labelled 15 in the sidebar.

The final sidebar rows keep fixed step labels regardless of selection: Arena Boundary 12, Prebuilt Bases 13, Place Flags 14, Ready Check 15. Ready Check no longer repeats its number in the title.

### Name and version display • 0.2.3
Manifest display name: Capture the Flag. Manifest version: 0.2.3.

### 0.2.3 voice lifecycle and setup copy
Voice restrictions are match-only and turn off as soon as the match finishes. Setup → Teams copy now covers joining rules, colours, nameplates, and voice. Enter opens native Hytale chat.

### 0.2.3 setup wording review
Updated headings and helper text across Terrain, Teams, Combat, Flag visibility, Team chest, Bans, Starting gear, Grace, Goal, Timers, Arena/Flags, Ready Check, and Death drops. Native chat prompt is shown in the main menus.

### 0.2.3
Renamed the combat-only setup heading to Match & Visitor Rules, clarified the radius hint, and improved random flag search to favor widely separated sites within the selected radius.

### 0.2.3
Random flag placement requests up to 16 candidate chunks for generation when loaded terrain is insufficient. Added host teleport buttons to inspect the Red and Blue flag sites.

### 0.2.3
Flag terrain requests are tracked asynchronously, limited to 16 concurrent chunks and 64 per search setup (reset when centre or boundary selection changes). Paired compact See Red/See Blue buttons and missing-flag error feedback.

### 0.2.3
Random flag search checks the full build height range rather than only 12 blocks around the host. See Red/Blue are now dedicated compact side-by-side buttons on the flag setup page.

### 0.2.3
Guarded the compact flag-inspection selector so it is only updated when the relevant main CTF UI template is present; avoids missing-selector disconnects on overview/results screens.

### 0.2.3
Removed the problematic FlagInspect custom UI selector entirely. Flag inspection actions use the existing stable setup-option controls, side by side.

### 0.2.3
Random flag pairs now require at least 250 m separation whenever the chosen search radius is 250 m or greater (otherwise target separation scales with radius and base spacing). Search only accepts the top surface and does not fall through into caves.

### 0.2.3
Random placement now selects candidate chunks uniformly by area within the chosen radius, waits for those chunks to load, samples surface sites from those chunks only, and chooses a random valid pair rather than favoring currently loaded nearby terrain.

### 0.2.3
Fixed surface scanning for generated chunks: absent vertical sections inside a loaded chunk are treated as air, not as an unloaded chunk. Requested candidate chunks are kept loaded while placement scans them and released after success or when the search centre/boundary changes.

### 0.2.3
Chunk generation requests are issued in smaller, high-priority batches (4 chunks) to avoid a large remote-generation burst. Pending requests now report their actual in-progress count instead of appearing to request a new batch each time.

### 0.2.3
Changing the selected random radius clears cached candidate chunks so a prior smaller search cannot constrain a larger radius. Required flag separation scales to at least half the selected radius, and pair selection favours the farthest 8% of valid random pairs.

### 0.2.3
Surface site validation now uses the generated chunk heightmap directly, then checks ground and clearance at that top surface. This avoids scanning empty vertical sections as if they contained terrain. Radius changes reset candidate chunk caches, and target separation is half the selected radius.

### 0.2.3
After generating each candidate chunk column, flag search now explicitly requests the vertical terrain sections around the heightmap surface before validating a site. The process reports pending chunk and section requests separately and retries site sampling after section generation.

### 0.2.3
Shows a concise generation status instead of an error while chunk or section requests are pending. Surface candidates are rejected if any fluid occupies the flag column above the ground, preventing water placement and ocean-floor sites.

### 0.2.3
Random flag placement is now a one-click asynchronous operation. The UI animates one to three dots while the server generates/loads candidate terrain, retries automatically, and places flags or reports a concise final failure. Water-filled flag columns and ocean-bottom sites are rejected.

### 0.2.3
Accelerated the loading dots to 250 ms, moved See Blue flag beneath Set Blue spawn here, shortened the radius hint, and added a Center here action on Place Flags without removing it from Arena Boundary.

### 0.2.3
Removed the unsupported dynamic yellow selector for action buttons; Center here uses the stable default action style across all setup UI templates.

### 0.2.3
Shortened the radius hint to fit, restored the yellow Center action overlay with coverage for slot 10, renamed both center actions to Set Arena Center Here, and cleared cached candidate sites after success so subsequent clicks search fresh random areas and choose from all valid pairs.

### 0.2.3
Added the missing Nav14 progress row to KitBrowser.ui, which the plugin appends while browsing individual starting-kit items. Prevents the #Nav14Active selector disconnect.

**Workshop front:** The FRONT compass cue points toward the active match center; when none is set it uses north until the base is placed.
**Bridge Egg:** Added to kit summons. Quantities are per team, spread randomly among that team at match start. Throw it to lay team glass along its ballistic path.
**Team chat:** Open /ctf and choose Chat: Global/Team to toggle. Team messages are marked [TEAM].

**0.2.3 fixes:** subtler Workshop front cue; door blocks no longer prevent plot removal; Bridge Egg summon selection, per-team distribution and tooltip corrected; Blue bases rotate 180° so their fronts face inward; live CTF chat now adds a [CTF] tag with the sender name in red, while team chat remains team-only.

**0.2.3 fixes:** Workshop outline and front particles use long overlapping lifetimes; removing a plot can clear doors and ignores players standing in it; Bridge Egg option toggles/tooltip and per-team counts fixed, each egg is randomly assigned independently; eggs now visibly fly on a high ballistic arc and lay team glass block-by-block; Blue bases rotate 180° and the capture clearance/floor is prepared so ordinary terrain does not cancel startup.
