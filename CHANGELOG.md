### New in 1.0.6
* First release for Minecraft 26.4.1, on Fabric and NeoForge (NeoForge itself is still in beta there). Terrain is the same as on 26.3 with the same seed and settings; the new Ice Caves generate too.
* Buttes and other cliffs are solid again instead of riddled with holes (#24): rock shelters, the overhangs worn into the foot of cliffs, were cut into every step of a cliff's face, all the way up. They keep to the foot.
* No more lakes in the sea (#22), where their islands rose from the sea floor as tall pillars.
* The sides of river valleys slope down along the river (#26): every small waterfall was a cliff running all the way up the valley beside it.
* Rivers and wetlands agree on where the water lies (#23): a river could stand high above the wetland around it, held in by thin walls.
* No more rows of spikes along the rims of canyons (#25): erosion wore the ground down right beside their walls, but not the walls.
* Rivers go further around high ground instead of climbing over it (#5): up to 768 blocks, twice as far as before. In a test area they climb 45% less.
* For other mods: `WorldLookup.getHeightmap()` is back, and docs/integration.md lists how to read UltraTerraForged's terrain (#15).
* Terrain changes in newly generated chunks, rivers above all, so existing worlds can show a seam where new chunks meet old ones.

### New in 1.0.5
* Fabric: starts with Fabric API 0.165 and newer (#21): it stopped at launch with "getSortedModifiers() was not located".
* Trees and other features placed by UltraTerraForged's rules no longer crash the server in a dimension that has the overworld's biomes but not UltraTerraForged's terrain, like Lost Cities' or a datapack's (#14).
* A mod's ore no longer forms rock layers across the whole world (#18, Hazen 'n Stuff's zenalite): blocks tagged as ores, or named or built like one, are left out of the stone a world's rock layers are picked from. Rock layers change in newly generated chunks only when a mod's ore was among them.

### New in 1.0.4
* No more wide flats at sea level where the sea should be, off cold coasts above all: skerries, the small rocky islets that form in shallow sea, raised all the sea between them to the water's surface, leaving plains of gravel, stone and grass with ocean biomes, beaches that ended in a step, and water only where the sea was deeper. Terrain changes in newly generated chunks.
* Rivers no longer stand on embankments above the valley they run through (#6): a stream inside a bigger river's valley, or where the valleys of rivers and lakes overlap, took its water level from the land as if those valleys weren't there. Each river's water now comes from the land as the other rivers and lakes really leave it, and rivers climb a little less. Terrain changes in newly generated chunks.
* Chunks no longer wait for each other while the rivers of a new stretch of land are worked out: every lookup of any river map waited for one being made, so with many big rivers the world's generator threads all queued behind one (#2).
* The height of the terrain at a column is the same whichever thread asks for it, and whenever: off the chunk generator's own structure step it was worked out without the finishing passes over the land (erosion, smoothing), 1-2 blocks off. Mods that place structures ahead of the players on their own threads (Panda's Structure Optimizer) now put them where the game would. Locating a structure stays quick, with the rough terrain.
* Terrain changes in newly generated chunks (rivers inside other valleys, the sea around skerries), so existing worlds can show a seam where new chunks meet old ones.

### New in 1.0.3
* Alex's Caves: its cave biomes generate in UltraTerraForged worlds about as often as in vanilla ones (#7). Alex's Caves chooses them by the climate at the centre of each of its cells, and UltraTerraForged's land rarely reached the values it asks for; inland it now reads the value vanilla has over the same share of the world, so its own settings keep their meaning. UltraTerraForged's caves stay out of its biomes. After Mikaaah's Terraforged-Alexs-Caves-Fix.
* Structures of every mod, Alex's Caves' underground chambers among them, can start near rivers: a rule meant for villages kept every structure away from rivers.
* Streams Reflowing: UltraTerraForged's rivers get its currents, running the way the river flows, raised rivers too (discussion #3). This was Mikaaah's UltraTerraForged-Streams-Currents add-on, which is no longer needed. Streams' own streams no longer cut away the water of UltraTerraForged's rivers and lakes.
* No more air under raised rivers and lakes (#9): vanilla's and other mods' carvers took their water away, and UltraTerraForged's own caves hollowed out the ground under them, leaving water hanging.
* Canyon walls are slopes again instead of columns of very different heights (#10): narrow canyons are shallower.
* Where a stream joins a river, the river's water no longer drops to the stream's level in a step with walls of water around it: the stream's last stretch rises to the river's level.
* Fabric: reopening a world no longer crashes with "Biome decoration … Index -1 out of bounds" (#11), and a biome modifier that fails is logged and left out instead of stopping the world from loading.
* The Experimental continent type works: creating a world with it failed at once.
* Pillars in giant caverns stand in their lakes instead of ending at the water.
* With World Preview installed, chunks are no longer generated at full height, slower, for the rest of the session once a preview has been shown.
* With a second dimension on UltraTerraForged's terrain, its caches no longer stop letting go of what they no longer need, so memory no longer grows for the rest of the session; more fixes from Mikaaah's audit (discussion #12).
* Terrain changes in newly generated chunks (canyons, streams where they join rivers, the ground under raised rivers and lakes, caves inside Alex's Caves' biomes), so existing worlds can show a seam where new chunks meet old ones.
* Thanks to Mikaaah for the Alex's Caves fix, the Streams Reflowing add-on and the audit this release builds on.

### New in 1.0.2
* Far less memory used while chunks generate, above all with Distant Horizons: every chunk waiting to be generated kept a whole stretch of UltraTerraForged's terrain in memory, about 4 MB, long after it was done with it. With thousands of them waiting, memory filled up and the game slowed to a crawl.
* Rivers no longer run along walls above the land, and water no longer stands high above dry ground near rivers' sources. Rivers and lakes now take their water level from the land where they actually lie, so rivers sit a few blocks lower than before.
* Lakes no longer build wide raised platforms around themselves.
* Rivers Follow the Land is on the Terrain tab too: turn it off for the original rivers, all cut down to sea level.
* Terrain changes along rivers and lakes above the sea, in newly generated chunks, so existing worlds can show a seam where new chunks meet old ones. Presets with Rivers Follow the Land off, like the original TerraForged presets, generate as before.

### New in 1.0.1
* Other dimensions generate as their own again. With TerraBlender installed, the Nether, the Aether, Deeper Darker and other dimensions were cut off chunk by chunk at the overworld's height, in flat steps, and got its rivers and lakes.
* Without TerraBlender, generating the Nether or the End crashed the server.
* No more shipwrecks and ocean ruins on dry ground: islands and peninsulas no longer get ocean biomes.
* New worlds leave vanilla's overworld density functions alone, so modded dimensions built on them keep their own terrain. Existing worlds keep the preset they were created with.
* Works next to C2ME's OpenCL module: UltraTerraForged's worlds generate as usual instead of stopping the game; vanilla dimensions still use the graphics card.
* Fabric: needs Fabric API 0.160.5+26.3 or newer (it asked for 0.161.0+26.3).
* Terrain is the same as in 1.0.0; only biomes on islands and peninsulas change, in newly generated chunks.

### New in 1.0.0
* Vanilla's variant biomes generate: cherry groves, pale gardens, sunflower plains, ice spikes, bamboo and sparse jungles, old growth birch forests and pine taigas, frozen peaks, eroded badlands, windswept savannas and dappled forests. They never did: every region got the plain version of its biome.
* Wetlands are swamps and mangrove swamps, and rivers are rivers and frozen rivers, as in vanilla.
* Chunks get the biome `/locate` finds. A chunk could get another biome than the one `/locate` reported there, even a land biome in the sea.
* Trees grow on grass again: since 26.1 they only grew on bare dirt, and forests and jungles had few of them.
* Trees generate at all: on 26.3 every tree template was read as air.
* NeoForge no longer warns about the mod's logo on every start.
* Terrain is the same as in 0.1.0-alpha.1; biomes and trees differ, so in existing worlds new chunks can meet old ones at a visible seam.

### UltraTerraForged
* UltraTerraForged is a continuation of ReTerraForged (by raccoonman, Steveplays28 and EdoEquin0x), which continued TerraForged (by dags and Won-Ton). Full credit and history are in the README and this repository, a fork of ReTerraForged.
* It has its own mod id, `ultraterraforged`, and isn't compatible with worlds made with ReTerraForged. The first start copies `config/reterraforged` to `config/ultraterraforged`, keeping saved presets and modpack setups. Dedicated servers use `level-type=ultraterraforged:ultraterraforged`.
* The first release for Minecraft 26.3, on Fabric (with Fabric API) and NeoForge 26.3 (a beta). It needs Java 25, as Minecraft 26.3 does. Minecraft 26.3 rewrote world generation and UltraTerraForged was rebuilt on it; its terrain is the same as in the 1.20.1, 1.21.1, 26.1 and 26.2 releases.

### Creating worlds
* A Terrain tab in Create World: presets, the main settings as sliders, and a live map of the result. UltraTerraForged is the default world type (configurable).
* The full editor a click away, with search, per-page reset and a marker on changed settings.
* Built-in presets (Default, Archipelago, Supercontinent, Highlands, Prairie, Badlands, Frozen North, Tropics, Volcanic Isles, Waterlands, Patchwork, and the original TerraForged presets); save your own or share them as codes.
* Dedicated servers create worlds from `config/ultraterraforged/server-preset.json`; modpacks can ship presets and choose the default.

### Terrain
* Landforms: buttes and mesas, canyons, sea cliffs and stacks, volcanic surfaces, fjords, atolls, dunes, tors, salt flats, alluvial fans, glacial valleys and cirques, moraines and drumlins, barrier islands and lagoons, karst with sinkholes and cenotes, river deltas.
* Rivers wind through the land; rivers and lakes can sit above the sea and step down in waterfalls, frozen in the cold; river beds and banks suit their setting; gorges.
* Coasts: peninsulas, headlands and bays, coastal islands and tombolos, spits, skerries, volcanic island arcs, river and lake islands.
* Oceans: continental shelves, submarine canyons, trenches, seamounts and guyots, mid-ocean ridges with hydrothermal vents, blue holes, coral reefs, sand waves, whale falls, and sand, gravel and clay sea floors.
* Caves shaped by the land, biomes untouched: underground rivers, springs, karst caves, lava tubes, sea caves and arches, layered caves, giant caverns, rock shelters, glacier caves; cave mouths in slopes.
* A snow line that depends on which way slopes face; rock layers from vanilla and modded stone.
* `/utf locate <terrain>` finds landforms and puts you on their surface.

### Performance
* The Terrain tab recommends performance mods and shows which are installed: C2ME, Lithium and Sodium. With them, new land generates as fast as vanilla or faster. C2ME OpenCL, Noisium, ModernFix and AllTheLeaks have no 26.3 builds.
* Rock shelters no longer recompute the terrain for every block around a chunk (up to a third faster chunk generation in badlands and plateaus).

### Fixes
* Fixed an ArrayIndexOutOfBoundsException generating chunks, from terrain tiles reused after being closed.
* Fixed from ReTerraForged: rivers generated before the terrain (no rivers at all), missing cave and structure settings, presets losing their scales, `/rtf locate` (now `/utf locate`) sending players to random places, bare rock over the sea floor, and a crash placing some trees.
