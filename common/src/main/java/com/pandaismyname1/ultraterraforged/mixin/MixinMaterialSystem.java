package com.pandaismyname1.ultraterraforged.mixin;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import com.pandaismyname1.ultraterraforged.UTFCommon;
import com.pandaismyname1.ultraterraforged.world.worldgen.surface.UTFSurfaceSystem;
import com.pandaismyname1.ultraterraforged.world.worldgen.surface.rule.StrataStack;

@Mixin(MaterialSystem.class)
@Implements(@Interface(iface = UTFSurfaceSystem.class, prefix = UTFCommon.MOD_ID + "$UTFSurfaceSystem$"))
class MixinMaterialSystem {
	private static final Identifier STRATA_RANDOM = UTFCommon.location("strata");
	@Shadow
	@Final
	private PositionalRandomFactory noiseRandom;
	private RandomSource strataRandom;
	private Map<Identifier, List<StrataStack>> strata;

	// the rock layers' random comes from the world's positional random, as it did from the random state's before 26.3
	// (the material system is given that same random)
	@Inject(
		at = @At("TAIL"),
		method = "<init>"
	)
	private void ultraterraforged$init(CallbackInfo callback) {
		this.strataRandom = this.noiseRandom.fromHashOf(STRATA_RANDOM);
		this.strata = new ConcurrentHashMap<>();
	}

	public List<StrataStack> ultraterraforged$UTFSurfaceSystem$getOrCreateStrata(Identifier cacheId, Function<RandomSource, List<StrataStack>> factory) {
		return this.strata.computeIfAbsent(cacheId, (k) -> {
			return factory.apply(this.strataRandom.fork());
		});
	}
}
