package com.pandaismyname1.ultraterraforged.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.pandaismyname1.ultraterraforged.data.preset.settings.LandformSettings;
import com.pandaismyname1.ultraterraforged.data.preset.settings.Preset;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Heightmap;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.domain.Domain;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.RiverRoutes;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.Rivermap;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.river.Network;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.populator.RiverPopulator;
import com.pandaismyname1.ultraterraforged.world.worldgen.util.PosUtil;

/**
 * The land beside rivers and canyons: valley sides without a cliff at each step of the water (#26), no water standing
 * over a wetland behind a thin wall (#23), no spikes on the rims of canyons (#25), and rivers whole wherever they are
 * moved (#5).
 */
public class RiverValleysTest {
	private static final int SIZE = 256;
	private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	@BeforeAll
	static void bootstrap() {
		TestBootstrap.init();
	}

	private static Preset preset() {
		return BuiltinPresetRenderTest.presets().get("default").get();
	}

	// rivers alone
	private static GeneratorContext rivers() {
		Preset p = preset();
		Preset bare = new Preset(p.world(), p.surface(), p.caves(), p.climate(), p.terrain(), p.rivers(), p.filters(), p.structures(), p.miscellaneous(), LandformSettings.makeNone(), p.coasts(), p.caveFeatures(), p.oceans());
		return GeneratorContext.makeCached(bare, PresetRenderer.SEED, 3, 6, false);
	}

	private static Cell[][] grid(GeneratorContext context, float centerX, float centerZ) {
		Cell[][] grid = new Cell[SIZE][SIZE];
		for (int i = 0; i < SIZE; i++) {
			for (int j = 0; j < SIZE; j++) {
				context.lookup.apply(grid[i][j] = new Cell(), (int) centerX - SIZE / 2 + i, (int) centerZ - SIZE / 2 + j, true);
			}
		}
		return grid;
	}

	private interface Visitor {
		void visit(Network main, Network network, Domain warp) throws Exception;
	}

	private static void rivermaps(GeneratorContext context, Visitor visitor) throws Exception {
		Heightmap heightmap = context.localHeightmap.get();
		List<Rivermap> seen = new ArrayList<>();
		for (float[] at : new float[][] { { 0.0F, 0.0F }, { 6000.0F, 2000.0F }, { -5000.0F, 4000.0F } }) {
			Cell cell = new Cell();
			heightmap.applyContinent(cell, at[0], at[1]);
			Rivermap rivermap = Rivermap.get(cell, null, heightmap);
			if (seen.contains(rivermap)) {
				continue;
			}
			seen.add(rivermap);
			for (Network network : (Network[]) field("networks").get(rivermap)) {
				visit(network, network, (Domain) field("riverWarp").get(rivermap), visitor);
			}
		}
	}

	private static void visit(Network main, Network network, Domain warp, Visitor visitor) throws Exception {
		visitor.visit(main, network, warp);
		for (Network child : network.children()) {
			visit(main, child, warp, visitor);
		}
	}

	private static Field field(String name) throws NoSuchFieldException {
		Field field = Rivermap.class.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	// places on rivers well above the sea, evenly taken from all of them
	private static List<float[]> spots(GeneratorContext context, int count) throws Exception {
		List<float[]> all = new ArrayList<>();
		rivermaps(context, (main, network, warp) -> {
			RiverPopulator carver = network.riverCarver();
			for (float t = 0.1F; t < 0.9F; t += 0.1F) {
				if (carver.waterLevelAt(t) >= context.levels.water(10)) {
					long world = RiverRoutes.channelInWorld(carver, t);
					all.add(new float[] { PosUtil.unpackLeftf(world), PosUtil.unpackRightf(world) });
				}
			}
		});
		List<float[]> spots = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			spots.add(all.get(i * all.size() / count));
		}
		return spots;
	}

	@Test
	void valleysHaveNoLedgesOrThinWalls() throws Exception {
		GeneratorContext context = rivers();
		Levels levels = context.levels;
		int sides = 0, ledges = 0, wet = 0, walls = 0;
		for (float[] spot : spots(context, 24)) {
			Cell[][] grid = grid(context, spot[0], spot[1]);
			for (int i = 5; i < SIZE - 5; i++) {
				for (int j = 5; j < SIZE - 5; j++) {
					Cell cell = grid[i][j];
					int y = levels.scale(cell.height);
					int water = levels.scale(cell.waterLevel);
					if (cell.waterLevel > 0.0F && y < water) {
						wet++;
						for (int[] side : SIDES) {
							if (wall(levels, grid, i, j, side, water)) {
								walls++;
							}
						}
					} else if (cell.erosionMask && cell.riverBank > 1.3F && cell.waterLevel <= 0.0F) {
						sides++;
						for (int[] side : new int[][] { SIDES[0], SIDES[2] }) {
							Cell next = grid[i + side[0]][j + side[1]];
							if (next.erosionMask && next.riverBank > 1.3F && Math.abs(levels.scale(next.height) - y) >= 4) {
								ledges++;
								break;
							}
						}
					}
				}
			}
		}
		System.out.printf("%d cells of valley sides, %d at a ledge; %d cells of raised water, %d behind a thin wall%n", sides, ledges, wet, walls);
		assertTrue(sides > 20000 && wet > 20000, "too few cells: " + sides + " of valley sides, " + wet + " of water");
		assertTrue(ledges < sides / 500, ledges + " ledges on " + sides + " cells of valley sides");
		assertTrue(walls < wet / 250, walls + " walls beside " + wet + " cells of water");
	}

	// whether the ground drops 5 blocks below the water within 4 blocks behind its bank
	private static boolean wall(Levels levels, Cell[][] grid, int i, int j, int[] side, int water) {
		Cell bank = grid[i + side[0]][j + side[1]];
		if (bank.waterLevel > 0.0F && levels.scale(bank.height) < levels.scale(bank.waterLevel)) {
			return false;
		}
		for (int k = 2; k <= 5; k++) {
			if (levels.scale(grid[i + side[0] * k][j + side[1] * k].height) <= water - 5) {
				return true;
			}
		}
		return false;
	}

	@Test
	void canyonRimsHaveNoSpikes() {
		Preset preset = preset();
		preset.landforms().tors.enabled = false;
		preset.landforms().buttes.enabled = false;
		// the canyons of CanyonWallsTest
		GeneratorContext context = GeneratorContext.makeCached(preset, (int) -2567989122628637348L, 3, 6, false);
		Levels levels = context.levels;
		int spikes = 0;
		for (float[] spot : new float[][] { { 1528, 4628 }, { 1712, 4628 }, { 1528, 4812 }, { 1712, 4812 } }) {
			Cell[][] grid = grid(context, spot[0], spot[1]);
			for (int i = 1; i < SIZE - 1; i++) {
				for (int j = 1; j < SIZE - 1; j++) {
					int y = levels.scale(grid[i][j].height);
					int lower = 0;
					for (int k = 0; k < 9; k++) {
						if (k != 4 && levels.scale(grid[i + k / 3 - 1][j + k % 3 - 1].height) <= y - 2) {
							lower++;
						}
					}
					if (lower >= 6) {
						spikes++;
					}
				}
			}
		}
		System.out.println(spikes + " spikes around canyons");
		assertTrue(spikes < 300, spikes + " spikes around canyons");
	}

	@Test
	void movedRiversStayInTheirNetworksBounds() throws Exception {
		int[] counts = new int[2];
		rivermaps(GeneratorContext.makeCached(preset(), 1111, 3, 6, false), (main, network, warp) -> {
			RiverPopulator carver = network.riverCarver();
			for (float t = 0.0F; t <= 1.0F; t += 0.01F) {
				long world = RiverRoutes.channelInWorld(carver, t);
				float x = PosUtil.unpackLeftf(world);
				float z = PosUtil.unpackRightf(world);
				counts[0]++;
				if (!main.contains(warp.getX(x, z, 0), warp.getZ(x, z, 0))) {
					counts[1]++;
				}
			}
		});
		assertTrue(counts[0] > 1000, "only " + counts[0] + " points of rivers");
		assertEquals(0, counts[1], "points of rivers cut off by their network's bounds");
	}

	// other mods look it up by name (#15)
	@Test
	void otherModsCanGetTheHeightmap() {
		GeneratorContext context = GeneratorContext.makeCached(preset(), 1111, 3, 6, false);
		assertSame(context.localHeightmap.get(), context.lookup.getHeightmap());
	}
}
