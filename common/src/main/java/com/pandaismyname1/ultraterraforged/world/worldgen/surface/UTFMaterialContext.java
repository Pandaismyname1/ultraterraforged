package com.pandaismyname1.ultraterraforged.world.worldgen.surface;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import com.pandaismyname1.ultraterraforged.mixin.MaterialRuleContextAccessor;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.UTFRandomState;

/**
 * What UltraTerraForged's material rules and conditions find through vanilla's material rule context. The context
 * doesn't know the column of noise it's in, so ChunkTerrainBuilder's mixin keeps the column's height for this thread.
 */
public final class UTFMaterialContext {
	// outside of a column
	public static final int NO_COLUMN = Integer.MIN_VALUE;
	private static final ThreadLocal<int[]> COLUMN_TOP = ThreadLocal.withInitial(() -> new int[] { NO_COLUMN });

	private UTFMaterialContext() {
	}

	public static RandomState randomState(MaterialRuleContext context) {
		return ((MaterialRuleContextAccessor) (Object) context).ultraterraforged$randomState();
	}

	@Nullable
	public static UTFRandomState utfRandomState(MaterialRuleContext context) {
		return (Object) randomState(context) instanceof UTFRandomState utfRandomState ? utfRandomState : null;
	}

	@Nullable
	public static GeneratorContext generatorContext(MaterialRuleContext context) {
		UTFRandomState randomState = utfRandomState(context);
		return randomState != null ? randomState.generatorContext() : null;
	}

	public static UTFSurfaceSystem surfaceSystem(MaterialRuleContext context) {
		return (UTFSurfaceSystem) ((MaterialRuleContextAccessor) (Object) context).ultraterraforged$system();
	}

	// the top block, water included, of the column this thread is building, before carving; NO_COLUMN outside of it
	public static int columnTop() {
		return COLUMN_TOP.get()[0];
	}

	public static void setColumnTop(int blockY) {
		COLUMN_TOP.get()[0] = blockY;
	}
}
