package com.pandaismyname1.ultraterraforged.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.util.context.ContextKey;
import net.minecraft.util.context.ContextMap;

// a sampler context's fields, to pass on with one more (MixinNoiseChunk)
@Mixin(ContextMap.class)
public interface ContextMapAccessor {

	@Accessor("params")
	Map<ContextKey<?>, Object> ultraterraforged$params();
}
