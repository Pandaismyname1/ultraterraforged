package com.pandaismyname1.ultraterraforged.world.worldgen.rivermap;

import org.jetbrains.annotations.Nullable;

import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;

/**
 * Keeps carvers out of the water of rivers and lakes above the sea. RaisedWater puts that water in before the surface is
 * built, so before the carvers run, and a carver fills what it carves with what the aquifer says, which above the sea is
 * air: a cave crossing a lake left a cave-shaped hole of air in its water (issue #9), and one passing just under its bed
 * or beside its bank left the water standing against air. While the carvers run, the chunk's aquifer asks this before
 * turning a block into air, and the block stays if it is water or has water right above it or beside it.
 */
public final class RaisedWaterGuard {
	private static final int NONE = Integer.MIN_VALUE;

	@Nullable
	private final RaisedWater inside;
	private final GeneratorContext context;
	private final int minX;
	private final int minZ;
	// for the ring of columns around the chunk (18 by 18, the chunk's own unused), the ground under its raised water and
	// the water's surface, or NONE; the neighbouring chunks may not have their water yet
	@Nullable
	private int[] beside;

	// the chunk's own raised water, null if it has none, and the chunk's corner
	public RaisedWaterGuard(@Nullable RaisedWater inside, GeneratorContext context, int minX, int minZ) {
		this.inside = inside;
		this.context = context;
		this.minX = minX;
		this.minZ = minZ;
	}

	public boolean keeps(int x, int y, int z) {
		return this.water(x, y, z) || this.water(x, y + 1, z)
			|| this.water(x - 1, y, z) || this.water(x + 1, y, z) || this.water(x, y, z - 1) || this.water(x, y, z + 1);
	}

	private boolean water(int x, int y, int z) {
		int dx = x - this.minX;
		int dz = z - this.minZ;
		if (dx >= 0 && dx < 16 && dz >= 0 && dz < 16) {
			return this.inside != null && this.inside.isWater(dx, y, dz);
		}
		int[] beside = this.beside();
		int i = ((dz + 1) * 18 + dx + 1) * 2;
		return y > beside[i] && y <= beside[i + 1];
	}

	private int[] beside() {
		if (this.beside == null) {
			Levels levels = this.context.levels;
			Cell cell = new Cell();
			int[] beside = new int[18 * 18 * 2];
			for (int dz = -1; dz <= 16; dz++) {
				for (int dx = -1; dx <= 16; dx++) {
					int i = ((dz + 1) * 18 + dx + 1) * 2;
					beside[i] = NONE;
					beside[i + 1] = NONE;
					if (dx >= 0 && dx < 16 && dz >= 0 && dz < 16) {
						continue;
					}
					this.context.lookup.apply(cell.reset(), this.minX + dx, this.minZ + dz, true);
					int surface = cell.waterLevel > 0.0F ? levels.scale(cell.waterLevel) : NONE;
					// the sea is the aquifer's
					if (surface > levels.waterY) {
						beside[i] = levels.scale(cell.height) - 1;
						beside[i + 1] = surface;
					}
				}
			}
			this.beside = beside;
		}
		return this.beside;
	}
}
