package com.pandaismyname1.ultraterraforged.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.util.context.ContextKey;
import net.minecraft.util.context.ContextMap;

// see ContextMapAccessor
@Mixin(ContextMap.Builder.class)
public interface ContextMapBuilderAccessor {

	@Accessor("params")
	Map<ContextKey<?>, Object> ultraterraforged$params();
}
