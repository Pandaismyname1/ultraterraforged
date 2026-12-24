package com.pandaismyname1.ultraterraforged.mixin;

import java.util.BitSet;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.level.levelgen.NoiseColumn;

// the fluids in a column that are left to flow; raised water joins them (MixinNoiseChunk)
@Mixin(NoiseColumn.class)
public interface NoiseColumnAccessor {

	@Accessor("fluidUpdates")
	BitSet ultraterraforged$fluidUpdates();
}
