package com.pandaismyname1.ultraterraforged.mixin;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SpawnTargetPoint;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import com.pandaismyname1.ultraterraforged.data.preset.settings.Preset;
import com.pandaismyname1.ultraterraforged.data.preset.settings.WorldSettings;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.UTFRandomState;
import com.pandaismyname1.ultraterraforged.world.worldgen.WorldGenFlags;
import com.pandaismyname1.ultraterraforged.world.worldgen.biome.spawn.SpawnFinder;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.NoiseUtil;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.RaisedWater;

@Mixin(value = NoiseBasedChunkGenerator.class, priority = 9001 /* we need this so we don't break noisium */)
class MixinNoiseBasedChunkGenerator {

	@Shadow
	@Final
    private Holder<NoiseGeneratorSettings> settings;

	// caves shaped by the land, carved into the finished surface; since 26.4 the noise, the surface and the carvers are
	// one pass over the columns, so the caves follow the carvers
	@Inject(
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/ChunkTerrainBuilder;fillChunk(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseChunk;Lnet/minecraft/world/level/chunk/CarvingMask;)V",
			shift = At.Shift.AFTER
		),
		method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;",
		require = 1
	)
	private void ultraterraforged$carveCaves(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes, NoiseSettings noiseSettings, CallbackInfoReturnable<ChunkAccess> callback) {
		GeneratorContext generatorContext;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null) {
			// the caves look for the ground; vanilla works its heightmaps out later, over these
			Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG));
			generatorContext.caveFeatures.carve(chunk);
		}
	}

	// noise is only filled in up to the highest ground of the chunk, or its highest water, and air above it
	@Redirect(
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;chunkVolume(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/levelgen/densityfunction/DensityVolume;"
		),
		method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;",
		require = 1
	)
	private DensityVolume chunkVolume(ChunkAccess chunk, NoiseSettings noiseSettings, ChunkAccess chunk2, Blender blender, RandomState randomState) {
		ChunkPos chunkPos = chunk.getPos();
		int height = noiseSettings.height();
		GeneratorContext generatorContext;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null) {
			int ground = generatorContext.lookup.getGenerationHeight(chunkPos.x(), chunkPos.z(), this.settings.value(), true);
			int water = RaisedWater.highest(generatorContext, chunkPos);
			height = Math.min(height, water > noiseSettings.minY() ? Math.max(ground, water - noiseSettings.minY() + 1) : ground);
		}
		return new DensityVolume(16, height, 16, chunkPos.getMinBlockX(), noiseSettings.minY(), chunkPos.getMinBlockZ());
	}

	@Redirect(
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/NoiseSettings;height()I"
		),
		require = 2,
		method = "getBaseColumn"
	)
	private int getBaseColumn(NoiseSettings settings, int blockX, int blockZ, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		GeneratorContext generatorContext;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null) {
			if(generatorContext.lookup.approximate()) {
				// the heightmap's column isn't held to the tile's highest point, nor to whether the tile is made yet
				return settings.height();
			}
			return Math.min(settings.height(), generatorContext.lookup.getGenerationHeight(SectionPos.blockToSectionCoord(blockX), SectionPos.blockToSectionCoord(blockZ), this.settings.value(), true));
		} else {
			return settings.height();
		}
	}

	// the spawn is searched for around the spawn type's center (the middle of a continent) instead of the world origin
	@Inject(at = @At("HEAD"), method = "getOrigin", cancellable = true)
	private void getOrigin(RandomState randomState, CallbackInfoReturnable<ChunkPos> callback) {
		GeneratorContext generatorContext;
		Preset preset;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null && (preset = utfRandomState.preset()) != null) {
			BlockPos center = preset.world().properties.spawnType.getSearchCenter(generatorContext);
			List<SpawnTargetPoint> targetPoints = this.settings.value().spawnTarget();
			// the search only looks, over a wide area where no tile is made yet: the heightmap's cells, as it always had
			BlockPos spawn = targetPoints.isEmpty() ? center : WorldGenFlags.approximately(() -> SpawnFinder.findSpawnPosition(targetPoints, randomState.samplersWithContext(SamplerContext.builder().enableCaches().build()), center));
			callback.setReturnValue(ChunkPos.containing(spawn));
		}
	}

	@Inject(
		at = @At("TAIL"),
		method = "addDebugScreenInfo"
	)
    private void addDebugScreenInfo(BiConsumer<String, String> addFact, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext, CallbackInfo callback) {
		@Nullable
		GeneratorContext generatorContext;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null) {
			Cell cell = new Cell();
			generatorContext.lookup.apply(cell, blockPos.getX(), blockPos.getZ());

			WorldSettings worldSettings = generatorContext.preset.world();
			WorldSettings.ControlPoints controlPoints = worldSettings.controlPoints;

			addFact.accept("Terrain Type", String.valueOf(cell.terrain.getName()));
			addFact.accept("Terrain Region", String.valueOf(cell.terrainRegionEdge));
			addFact.accept("Terrain Mask", String.valueOf(cell.terrainMask));
			addFact.accept("Continent Edge", String.valueOf(cell.continentEdge));
			addFact.accept("Ground Variance", String.valueOf(NoiseUtil.map(cell.continentNoise, controlPoints.coast, controlPoints.farInland)));
			addFact.accept("River Distance", String.valueOf(cell.riverDistance));
			addFact.accept("Mountain Chain", String.valueOf(cell.mountainChainAlpha));
			addFact.accept("Biome Type", String.valueOf(cell.biomeType.name()));
			addFact.accept("Macro Biome", String.valueOf(cell.macroBiomeId));
			addFact.accept("Temperature", String.valueOf(cell.regionTemperature));
			addFact.accept("Moisture", String.valueOf(cell.regionMoisture));
    	}
    }
}
