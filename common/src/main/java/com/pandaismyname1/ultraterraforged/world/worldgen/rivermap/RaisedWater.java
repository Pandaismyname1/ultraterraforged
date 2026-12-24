package com.pandaismyname1.ultraterraforged.world.worldgen.rivermap;

import java.util.Arrays;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;

/**
 * The water of rivers, lakes and wetlands above the sea in a chunk: the noise only fills water up to sea level. Since
 * 26.4 vanilla turns each column of noise into its finished blocks in one go, so the water is worked out for the whole
 * chunk beforehand and put into each column as it's prepared (MixinNoiseChunk): the surface is built under it. Where the
 * water steps down to a lower stretch of river, or might meet another chunk's, it's left to flow.
 */
public final class RaisedWater {
	// water is filled at most this deep below its surface; anything deeper is a cave under the river bed
	private static final int MAX_DEPTH = 24;
	private static final int NONE = Integer.MIN_VALUE;
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();

	// for each column, x first, the top block of its water and the lowest block above its bed, or NONE
	private final int[] tops = new int[256];
	private final int[] bottoms = new int[256];

	private RaisedWater() {
	}

	/**
	 * The chunk's raised water, or null if it has none.
	 */
	@Nullable
	public static RaisedWater of(GeneratorContext context, DensityVolume volume, NoiseBlocks noise) {
		int[] surfaces = surfaces(context, volume.minBlockX() >> 4, volume.minBlockZ() >> 4);
		if (surfaces == null) {
			return null;
		}
		RaisedWater water = new RaisedWater();
		for (int i = 0; i < 256; i++) {
			water.tops[i] = NONE;
			water.bottoms[i] = NONE;
			int surface = surfaces[i];
			if (surface == NONE) {
				continue;
			}
			int x = i & 15;
			int z = i >> 4;
			for (int y = Math.min(surface, volume.maxBlockY()); y >= Math.max(volume.minBlockY(), surface - MAX_DEPTH); y--) {
				BlockState state = noise.get(x, y - volume.minBlockY(), z);
				if (state == NoiseColumn.SOLID) {
					break;
				}
				if (state.isAir()) {
					water.tops[i] = Math.max(water.tops[i], y);
				}
				water.bottoms[i] = y;
			}
		}
		return water;
	}

	/**
	 * The height of the highest raised water in the chunk, or Integer.MIN_VALUE: a lake can stand above all of the
	 * chunk's ground.
	 */
	public static int highest(GeneratorContext context, ChunkPos chunkPos) {
		int[] surfaces = surfaces(context, chunkPos.x(), chunkPos.z());
		int highest = NONE;
		if (surfaces != null) {
			for (int surface : surfaces) {
				highest = Math.max(highest, surface);
			}
		}
		return highest;
	}

	@Nullable
	private static int[] surfaces(GeneratorContext context, int chunkX, int chunkZ) {
		Tile.Chunk cells = context.cache.provideAtChunk(chunkX, chunkZ).getChunkReader(chunkX, chunkZ);
		Levels levels = context.levels;
		int[] surfaces = null;
		for (int i = 0; i < 256; i++) {
			Cell cell = cells.getCell(i & 15, i >> 4);
			int surface = cell.waterLevel > 0.0F ? levels.scale(cell.waterLevel) : NONE;
			// the noise fills the sea already
			if (surface > levels.waterY) {
				if (surfaces == null) {
					surfaces = new int[256];
					Arrays.fill(surfaces, NONE);
				}
				surfaces[i] = surface;
			}
		}
		return surfaces;
	}

	// the top block of a column's raised water, or Integer.MIN_VALUE
	public int top(int x, int z) {
		return this.tops[z << 4 | x];
	}

	// whether there's raised water at a block of the chunk
	public boolean isWater(int x, int blockY, int z) {
		int i = z << 4 | x;
		return blockY <= this.tops[i] && blockY >= this.bottoms[i];
	}

	/**
	 * Fills the water into its column of noise.
	 */
	public void fill(NoiseColumn column, int x, int z) {
		int i = z << 4 | x;
		for (int y = this.tops[i]; y != NONE && y >= this.bottoms[i]; y--) {
			if (column.isEmpty(y)) {
				column.setFluid(y, WATER);
			}
		}
	}

	// water that can spill: beside a column with less or no water, or at the edge of the chunk
	public boolean spills(int x, int z) {
		int i = z << 4 | x;
		int top = this.tops[i];
		return top != NONE && (x == 0 || z == 0 || x == 15 || z == 15
			|| this.tops[i - 1] < top || this.tops[i + 1] < top || this.tops[i - 16] < top || this.tops[i + 16] < top);
	}

	/**
	 * What the noise puts at a block of the chunk, counted from the bottom: NoiseColumn.SOLID, air or a fluid.
	 */
	public interface NoiseBlocks {
		@Nullable
		BlockState get(int x, int y, int z);
	}
}
