package com.pandaismyname1.ultraterraforged.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import com.pandaismyname1.ultraterraforged.data.preset.settings.Preset;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.UTFRandomState;
import com.pandaismyname1.ultraterraforged.world.worldgen.VolumeAquifer;
import com.pandaismyname1.ultraterraforged.world.worldgen.densityfunction.CellSampler;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.RaisedWater;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.RaisedWaterGuard;

@Mixin(NoiseChunk.class)
class MixinNoiseChunk {
	@Shadow
	@Final
	private DensityVolume volume;
	@Shadow
	@Final
	@Mutable
	private Aquifer aquifer;
	@Shadow
	@Final
	private ScopedDensityBuffer densityBuffer;
	@Shadow
	@Final
	private int[] columnMaxYs;
	// the chunk's rivers and lakes above the sea; null for a chunk without, and for the single columns structures ask
	// about, which only want the ground
	@Unique
	@Nullable
	private RaisedWater ultraterraforged$raisedWater;

	// the chunk's cells for its density functions to read (CellSampler), beside the chunk's beardifier
	@ModifyVariable(
		method = "<init>",
		at = @At("HEAD"),
		ordinal = 0,
		argsOnly = true
	)
	private static ContextMap ultraterraforged$samplerFields(ContextMap fields, RandomState randomState, DensityVolume volume) {
		GeneratorContext generatorContext;
		if((Object) randomState instanceof UTFRandomState utfRandomState && (generatorContext = utfRandomState.generatorContext()) != null) {
			CellSampler.ChunkCells cells = CellSampler.chunkCells(generatorContext, volume);
			if(cells != null) {
				ContextMap.Builder builder = ContextMap.builder();
				((ContextMapBuilderAccessor) (Object) builder).ultraterraforged$params().putAll(((ContextMapAccessor) (Object) fields).ultraterraforged$params());
				return builder.set(CellSampler.CHUNK, cells).build();
			}
		}
		return fields;
	}

	// lava below the preset's lava level instead of vanilla's -54
	@ModifyVariable(
		method = "<init>",
		at = @At("HEAD"),
		ordinal = 0,
		argsOnly = true
	)
	private static Aquifer.FluidPicker ultraterraforged$fluidPicker(Aquifer.FluidPicker fluidPicker, RandomState randomState) {
		if((Object) randomState instanceof UTFRandomState utfRandomState) {
			@Nullable
			Preset preset = utfRandomState.preset();
			if(preset != null && utfRandomState.generatorContext() != null) {
				int lavaLevel = preset.world().properties.lavaLevel;
				Aquifer.FluidStatus lava = new Aquifer.FluidStatus(lavaLevel, Blocks.LAVA.defaultBlockState());
				int seaLevel = randomState.verticalAnchors().seaLevel();
				int lavaTop = Math.min(lavaLevel, seaLevel);
				// at the sea and above it, vanilla's picker always gives the default fluid
				return (x, y, z) -> y < lavaTop ? lava : fluidPicker.computeFluid(x, Math.max(y, seaLevel), z);
			}
		}
		return fluidPicker;
	}

	// the water of rivers and lakes above the sea, which counts for the columns' heights as the sea does; and the
	// chunk's aquifer keeps carvers out of it (VolumeAquifer)
	@Inject(
		method = "<init>",
		at = @At("TAIL")
	)
	private void ultraterraforged$init(RandomState randomState, DensityVolume volume, ContextMap samplerFields, DensityFunction finalDensity, Aquifer.Config aquiferConfig, Aquifer.FluidPicker fluidPicker, CallbackInfo callback) {
		GeneratorContext generatorContext;
		if(!((Object) randomState instanceof UTFRandomState utfRandomState) || (generatorContext = utfRandomState.generatorContext()) == null) {
			return;
		}
		if(volume.sizeX() == 16 && volume.sizeZ() == 16) {
			Aquifer aquifer = this.aquifer;
			this.ultraterraforged$raisedWater = RaisedWater.of(generatorContext, volume, (x, y, z) -> {
				return aquifer.computeSubstance(volume.blockX(x), volume.blockY(y), volume.blockZ(z), this.densityBuffer.get(volume.indexUnchecked(x, y, z)));
			});
			if(this.ultraterraforged$raisedWater != null) {
				for(int z = 0; z < 16; z++) {
					for(int x = 0; x < 16; x++) {
						int top = this.ultraterraforged$raisedWater.top(x, z);
						if(top != Integer.MIN_VALUE) {
							int index = x + z * 16;
							this.columnMaxYs[index] = Math.max(this.columnMaxYs[index], top - volume.minBlockY());
						}
					}
				}
			}
		}
		this.aquifer = new VolumeAquifer(this.aquifer, Aquifer.createDisabled(fluidPicker), volume.maxBlockY(), new RaisedWaterGuard(this.ultraterraforged$raisedWater, generatorContext, volume.minBlockX(), volume.minBlockZ()));
	}

	@Inject(
		method = "prepareColumn",
		at = @At("RETURN")
	)
	private void ultraterraforged$prepareColumn(int x, int z, CallbackInfoReturnable<NoiseColumn> callback) {
		RaisedWater raisedWater = this.ultraterraforged$raisedWater;
		if(raisedWater != null) {
			NoiseColumn column = callback.getReturnValue();
			raisedWater.fill(column, x, z);
			if(raisedWater.spills(x, z)) {
				((NoiseColumnAccessor) (Object) column).ultraterraforged$fluidUpdates().set(raisedWater.top(x, z) - column.minBlockY());
			}
		}
	}
}
