package com.pandaismyname1.ultraterraforged.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.pandaismyname1.ultraterraforged.data.preset.settings.Preset;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Heightmap;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.TerrainType;

/**
 * Lakes keep to the land. Their warp moves them hundreds of blocks, out to sea too, where the islands of lakes rose
 * from the sea floor as pillars (#22).
 */
public class OceanLakesTest {

	@BeforeAll
	static void bootstrap() {
		TestBootstrap.init();
	}

	@Test
	void noLakesInTheSea() {
		// the place from the issue: open sea
		assertEquals(0, lakes(1231216646, 18950, 4470, 300, 5)[1], "cells of lakes in the sea");
		// a wide area with lakes on land and across the coast
		int[] wide = lakes(4321, 0, 0, 12000, 40);
		assertTrue(wide[0] > 200, "only " + wide[0] + " cells of lakes on land");
		assertEquals(0, wide[1], "cells of lakes in the sea");
	}

	// cells of lakes and their islands around a place, where the terrain without them is land and where it's under the sea
	private static int[] lakes(int seed, int centerX, int centerZ, int radius, int step) {
		Preset preset = BuiltinPresetRenderTest.presets().get("default").get();
		GeneratorContext context = GeneratorContext.makeCached(preset, seed, 3, 6, false);
		Heightmap heightmap = context.localHeightmap.get();
		Levels levels = context.levels;
		int[] counts = new int[2];
		Cell cell = new Cell();
		for (int x = centerX - radius; x < centerX + radius; x += step) {
			for (int z = centerZ - radius; z < centerZ + radius; z += step) {
				context.lookup.compute(cell.reset(), x, z);
				if (cell.terrain == TerrainType.LAKE || cell.terrain == TerrainType.RIVER_ISLAND) {
					counts[levels.scale(heightmap.sampleGround(x, z).height) < levels.waterY - 5 ? 1 : 0]++;
				}
			}
		}
		System.out.printf("lakes around %d %d: %d cells on land, %d in the sea%n", centerX, centerZ, counts[0], counts[1]);
		return counts;
	}
}
