package com.pandaismyname1.ultraterraforged.client.gui.createworld;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import com.pandaismyname1.ultraterraforged.UTFCommon;
import com.pandaismyname1.ultraterraforged.client.data.UTFTranslationKeys;
import com.pandaismyname1.ultraterraforged.client.gui.screen.presetconfig.RenderMode;
import com.pandaismyname1.ultraterraforged.concurrent.ThreadPools;
import com.pandaismyname1.ultraterraforged.config.PerformanceConfig;
import com.pandaismyname1.ultraterraforged.data.preset.settings.Preset;
import com.pandaismyname1.ultraterraforged.data.preset.settings.WorldSettings;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.biome.spawn.SpawnType;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import com.pandaismyname1.ultraterraforged.world.worldgen.util.PosUtil;

/**
 * A map of the terrain the current settings will generate. Rendering happens on a background thread shortly after
 * the last change, so dragging a slider never blocks the screen. Scroll to zoom, drag to move.
 */
public class TerrainPreview extends AbstractWidget {
	// blocks per pixel is the zoom; the tile is always this many pixels across
	private static final int TILE_SIZE = 4;
	private static final int RESOLUTION = (1 << 4) << TILE_SIZE;
	private static final long DEBOUNCE_MS = 150;
	private static final float MIN_ZOOM = 1.0F;
	private static final float MAX_ZOOM = 400.0F;

	private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(ThreadPools.daemonFactory("UTF-Preview"));
	private static final AtomicInteger GENERATION = new AtomicInteger();
	private static final Identifier TEXTURE_ID = UTFCommon.location("preview/terrain");
	@Nullable
	private static TextureResources texture;

	private final PreviewSource state;
	private RenderMode mode = RenderMode.BIOME_TYPE;
	private float zoom = 40.0F;
	private float panX;
	private float panZ;

	private int renderedRevision = -1;
	private long renderedSeed;
	@Nullable
	private ScheduledFuture<?> scheduled;
	@Nullable
	private Rendered rendered;
	private boolean loading;

	// what's currently in the texture, for the hover readout; the pixels are kept to upload again after a release
	private record Rendered(Tile tile, float centerX, float centerZ, float zoom, int[] pixels) {
	}

	public TerrainPreview(PreviewSource state) {
		super(0, 0, 0, 0, Component.translatable(UTFTranslationKeys.GUI_TERRAIN_TAB_PREVIEW));
		this.state = state;
	}

	public void setBounds(int x, int y, int size) {
		this.setX(x);
		this.setY(y);
		this.width = size;
		this.height = size;
	}

	public RenderMode mode() {
		return this.mode;
	}

	public void setMode(RenderMode mode) {
		this.mode = mode;
		this.refresh();
	}

	// schedules a new render with the current settings, replacing any that hasn't started
	public void refresh() {
		this.renderedRevision = this.state.revision();
		this.renderedSeed = this.state.seed();
		if (this.scheduled != null) {
			this.scheduled.cancel(false);
		}
		int generation = GENERATION.incrementAndGet();
		Preset preset = this.state.preset().copy();
		long seed = this.renderedSeed;
		float zoom = this.zoom;
		float panX = this.panX;
		float panZ = this.panZ;
		RenderMode mode = this.mode;
		this.loading = true;
		this.scheduled = EXECUTOR.schedule(() -> this.generate(generation, preset, seed, zoom, panX, panZ, mode), DEBOUNCE_MS, TimeUnit.MILLISECONDS);
	}

	private void generate(int generation, Preset preset, long seed, float zoom, float panX, float panZ, RenderMode mode) {
		if (generation != GENERATION.get()) {
			return;
		}
		try {
			int batchCount = PerformanceConfig.read(PerformanceConfig.DEFAULT_FILE_PATH).resultOrPartial(UTFCommon.LOGGER::error).orElseGet(PerformanceConfig::makeDefault).batchCount();
			GeneratorContext context = GeneratorContext.makeUncached(preset, (int) seed, TILE_SIZE, 0, batchCount);

			// center on the continent the player will spawn on, like the world does
			float centerX = panX;
			float centerZ = panZ;
			WorldSettings.Properties properties = preset.world().properties;
			if (properties.spawnType == SpawnType.CONTINENT_CENTER) {
				long center = context.localHeightmap.get().continent().getNearestCenter(0.0F, 0.0F);
				centerX += PosUtil.unpackLeft(center);
				centerZ += PosUtil.unpackRight(center);
			}
			Tile tile = context.generator.generateZoomed(centerX, centerZ, zoom, false).join();

			Levels levels = new Levels(properties.terrainScaler(), properties.seaLevel);
			int[] pixels = new int[RESOLUTION * RESOLUTION];
			tile.iterate((cell, x, z) -> {
				if (x < RESOLUTION && z < RESOLUTION) {
					pixels[z * RESOLUTION + x] = mode.getColor(cell, levels);
				}
			});
			Rendered rendered = new Rendered(tile, centerX, centerZ, zoom, pixels);
			Minecraft.getInstance().execute(() -> {
				if (generation == GENERATION.get()) {
					upload(pixels);
					this.rendered = rendered;
					this.loading = false;
				}
			});
		} catch (Throwable t) {
			UTFCommon.LOGGER.error("Couldn't render the terrain preview", t);
			Minecraft.getInstance().execute(() -> this.loading = false);
		}
	}

	private static void upload(int[] pixels) {
		// a new texture each time: since 26.4 one is made from its image, and the texture manager doesn't close the old one
		try (NativeImage image = new NativeImage(RESOLUTION, RESOLUTION, false)) {
			for (int z = 0; z < RESOLUTION; z++) {
				for (int x = 0; x < RESOLUTION; x++) {
					// RenderMode colours are ARGB, like NativeImage
					image.setPixel(x, z, pixels[z * RESOLUTION + x]);
				}
			}
			TextureResources old = texture;
			texture = TextureResources.from2dImage(TEXTURE_ID::toString, image);
			Minecraft.getInstance().getTextureManager().registerProvider(TEXTURE_ID, new ExternalTextureProvider(texture));
			if (old != null) {
				old.close();
			}
		}
	}

	// frees the texture once the Create World screen is gone; a preview that's shown again uploads its last image
	public static void releaseTexture() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(TEXTURE_ID);
			texture.close();
			texture = null;
		}
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		if (this.state.revision() != this.renderedRevision || this.state.seed() != this.renderedSeed) {
			this.refresh();
		}
		if (this.rendered != null && texture == null) {
			upload(this.rendered.pixels());
		}
		int x = this.getX();
		int y = this.getY();
		graphics.fill(x - 1, y - 1, x + this.width + 1, y + this.height + 1, 0xFF000000);
		if (this.rendered != null) {
			graphics.blit(GuiPipeline.TEXTURED, TEXTURE_ID, x, y, 0, 0, this.width, this.height, this.width, this.height);
		} else {
			graphics.fill(x, y, x + this.width, y + this.height, 0xFF202020);
		}

		Font font = Minecraft.getInstance().font;
		if (this.loading) {
			graphics.text(font, Component.translatable(UTFTranslationKeys.GUI_TERRAIN_TAB_PREVIEW_LOADING), x + 4, y + 4, 0xFFFFFFFF);
		}
		if (this.rendered != null && this.isMouseOver(mouseX, mouseY)) {
			this.renderReadout(graphics, font, mouseX, mouseY);
		} else {
			// only where it fits, the editor's preview can be small
			Component hint = Component.translatable(UTFTranslationKeys.GUI_TERRAIN_TAB_PREVIEW_HINT).withStyle(ChatFormatting.GRAY);
			if (font.width(hint) <= this.width - 8) {
				graphics.text(font, hint, x + 4, y + this.height - 12, 0xFFFFFFFF);
			}
		}
	}

	private void renderReadout(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
		Rendered rendered = this.rendered;
		int pixelX = Math.clamp((int) ((mouseX - this.getX()) * (float) RESOLUTION / this.width), 0, RESOLUTION - 1);
		int pixelZ = Math.clamp((int) ((mouseY - this.getY()) * (float) RESOLUTION / this.height), 0, RESOLUTION - 1);
		Cell cell = rendered.tile().lookup(pixelX, pixelZ);
		int blockX = Mth.floor(rendered.centerX() + (pixelX - RESOLUTION / 2.0F) * rendered.zoom());
		int blockZ = Mth.floor(rendered.centerZ() + (pixelZ - RESOLUTION / 2.0F) * rendered.zoom());
		String terrain = cell.terrain.isRiver() ? "river" : cell.terrain.getName().toLowerCase();
		String text = blockX + ", " + blockZ + "  " + terrain + "  " + cell.biomeType.name().toLowerCase();
		int y = this.getY() + this.height - 12;
		graphics.fill(this.getX(), y - 2, this.getX() + this.width, this.getY() + this.height, 0xA0000000);
		graphics.text(font, text, this.getX() + 4, y, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
		if (!this.isMouseOver(mouseX, mouseY)) {
			return false;
		}
		this.zoom = Math.clamp(this.zoom * (delta > 0 ? 0.8F : 1.25F), MIN_ZOOM, MAX_ZOOM);
		this.refresh();
		return true;
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		float blocksPerScreenPixel = this.zoom * RESOLUTION / (float) this.width;
		this.panX -= dragX * blocksPerScreenPixel;
		this.panZ -= dragY * blocksPerScreenPixel;
		this.refresh();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.getMessage());
	}
}
