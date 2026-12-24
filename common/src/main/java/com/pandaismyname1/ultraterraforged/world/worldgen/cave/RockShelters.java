package com.pandaismyname1.ultraterraforged.world.worldgen.cave;

import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Noise;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Noises;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.Terrain;
import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.TerrainType;

/**
 * Rock shelters: overhangs worn into the foot of cliffs in badlands, plateaus and canyons, as the softer rock at the
 * bottom of a cliff wears back faster than the rock above it. Carved column by column into the cliff's own chunk.
 */
final class RockShelters implements CaveFeatures.Feature {
	private static final int[][] DIRECTIONS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
	// a cliff rises at least this many blocks over its foot, within REACH blocks
	private static final int CLIFF = 8;
	private static final int REACH = 6;
	// ground this close to a drop as high as a cliff is a step in the cliff's face, not its foot
	private static final int FACE = 3;
	// the ground in and around a chunk that carving it looks at
	private static final int BORDER = REACH + FACE;
	private static final int SIZE = 16 + BORDER * 2;

	private final Noise depth;
	private final Noise height;
	private final float frequency;

	RockShelters(int seed, float frequency) {
		this.depth = Noises.perlin(seed, 20, 2);
		this.height = Noises.perlin(seed + 1, 14, 1);
		this.frequency = frequency;
	}

	@Override
	public void carve(CaveCarving carving) {
		// only chunks in the right country
		Cell middle = carving.cell(carving.minX + 8, carving.minZ + 8);
		if (!suits(middle.terrain)) {
			return;
		}
		int[] ground = new int[SIZE * SIZE];
		for (int dz = 0; dz < SIZE; dz++) {
			for (int dx = 0; dx < SIZE; dx++) {
				ground[dz * SIZE + dx] = carving.ground(carving.minX + dx - BORDER, carving.minZ + dz - BORDER);
			}
		}
		for (int dz = 0; dz < 16; dz++) {
			for (int dx = 0; dx < 16; dx++) {
				int x = carving.minX + dx;
				int z = carving.minZ + dz;
				int column = (dz + BORDER) * SIZE + dx + BORDER;
				int top = ground[column];
				for (int[] direction : DIRECTIONS) {
					// the foot of the cliff this column is part of, and how far this column lies back from its face
					for (int step = 1; step <= REACH; step++) {
						int at = column + (direction[1] * SIZE + direction[0]) * step;
						int foot = ground[at];
						// a cliff's face comes down in steps, each of them well below the last: only the lowest is its foot.
						// Worn in at every step, the whole face was riddled with holes (#24)
						if (foot > top - CLIFF || onFace(ground, at)) {
							continue;
						}
						float worn = (1.0F + this.depth.compute(x, z, 0) * 6.0F) * this.frequency;
						if (step - 1 < worn) {
							int height = 3 + Math.round(this.height.compute(x, z, 0) * 3.0F);
							// a roof of rock stays over it
							for (int y = foot + 1; y <= foot + height && y < top - 2; y++) {
								carving.clear(x, y, z, CaveCarving.DRY);
							}
						}
						break;
					}
				}
			}
		}
	}

	// whether the cliff goes on down from a place
	private static boolean onFace(int[] ground, int at) {
		int lowest = ground[at] - CLIFF;
		for (int step = 1; step <= FACE; step++) {
			if (ground[at + step] <= lowest || ground[at - step] <= lowest || ground[at + step * SIZE] <= lowest || ground[at - step * SIZE] <= lowest) {
				return true;
			}
		}
		return false;
	}

	private static boolean suits(Terrain terrain) {
		return terrain.includes(TerrainType.BADLANDS) || terrain.includes(TerrainType.PLATEAU) || terrain == TerrainType.KARST;
	}
}
