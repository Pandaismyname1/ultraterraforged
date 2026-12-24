package com.pandaismyname1.ultraterraforged.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.NoiseColumn;
import com.pandaismyname1.ultraterraforged.world.worldgen.VolumeAquifer;
import com.pandaismyname1.ultraterraforged.world.worldgen.surface.UTFMaterialContext;

// since 26.4 the surface is built and carved a column at a time, from the noise. While a column is, UltraTerraForged's
// material rules know its height (UTFMaterialContext), and the aquifer keeps carvers out of raised water (VolumeAquifer)
@Mixin(ChunkTerrainBuilder.class)
class MixinChunkTerrainBuilder {

	@Inject(at = @At("HEAD"), method = "fillColumn")
	private void ultraterraforged$fillColumn$HEAD(ChunkAccess chunk, NoiseColumn column, int blockX, int blockZ, CarvingMask.Column carvingColumn, Aquifer aquifer, CallbackInfo callback) {
		UTFMaterialContext.setColumnTop(column.topBlockY());
		if(aquifer instanceof VolumeAquifer volumeAquifer) {
			volumeAquifer.setCarving(true);
		}
	}

	@Inject(at = @At("RETURN"), method = "fillColumn")
	private void ultraterraforged$fillColumn$RETURN(ChunkAccess chunk, NoiseColumn column, int blockX, int blockZ, CarvingMask.Column carvingColumn, Aquifer aquifer, CallbackInfo callback) {
		UTFMaterialContext.setColumnTop(UTFMaterialContext.NO_COLUMN);
		if(aquifer instanceof VolumeAquifer volumeAquifer) {
			volumeAquifer.setCarving(false);
		}
	}
}
