package com.pandaismyname1.ultraterraforged.world.worldgen.tile.filter;

import java.util.function.IntFunction;

import com.pandaismyname1.ultraterraforged.data.preset.settings.FilterSettings;
import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Levels;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.NoiseUtil;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Size;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import com.pandaismyname1.ultraterraforged.world.worldgen.util.FastRandom;

public class Erosion implements Filter {
    // erosion eases off over this many blocks towards the cells it leaves alone
    private static final int EASE = 4;
    private static final float DIAGONAL = 1.4F;
    private float erodeSpeed;
    private float depositSpeed;
    private float initialSpeed;
    private float initialWaterVolume;
    private int maxDropletLifetime;
    private int[][] erosionBrushIndices;
    private float[][] erosionBrushWeights;
    private int seed;
    private int mapSize;
    private Modifier modifier;
    private boolean easeOff;
    
    public Erosion(int seed, int mapSize, FilterSettings.Erosion settings, Modifier modifier, boolean easeOff) {
        this.easeOff = easeOff;
        this.seed = seed;
        this.mapSize = mapSize;
        this.modifier = modifier;
        this.erodeSpeed = settings.erosionRate;
        this.depositSpeed = settings.depositeRate;
        this.initialSpeed = settings.dropletVelocity;
        this.initialWaterVolume = settings.dropletVolume;
        this.maxDropletLifetime = settings.dropletLifetime;
        this.erosionBrushIndices = new int[mapSize * mapSize][];
        this.erosionBrushWeights = new float[mapSize * mapSize][];
        this.initBrushes(mapSize, 4);
    }
    
    public int getSize() {
        return this.mapSize;
    }
    
    @Override
    public void apply(Tile tile, int regionX, int regionZ, int iterationsPerChunk) {
        int chunkX = tile.getBlockX() >> 4;
        int chunkZ = tile.getBlockZ() >> 4;
        int lengthChunks = tile.getBlockSize().total() >> 4;
        int borderChunks = tile.getBlockSize().border() >> 4;
        Size size = tile.getBlockSize();
        int mapSize = size.total();
        float maxPos = mapSize - 2;
        Cell[] cells = tile.getBacking();
        // how much of the erosion each cell gets, or null for all of it; not a field, as tiles are filtered on many threads
        float[] share = this.easeOff ? share(cells, mapSize) : null;
        TerrainPos gradient1 = new TerrainPos();
        TerrainPos gradient2 = new TerrainPos();
        FastRandom random = new FastRandom();
        for (int i = 0; i < iterationsPerChunk; ++i) {
            long iterationSeed = NoiseUtil.seed(this.seed, i);
            for (int cz = 0; cz < lengthChunks; ++cz) {
                int relZ = cz << 4;
                int seedZ = chunkZ + cz - borderChunks;
                for (int cx = 0; cx < lengthChunks; ++cx) {
                    int relX = cx << 4;
                    int seedX = chunkX + cx - borderChunks;
                    long chunkSeed = NoiseUtil.seed(seedX, seedZ);
                    random.seed(chunkSeed, iterationSeed);
                    float posX = relX + random.nextInt(16);
                    float posZ = relZ + random.nextInt(16);
                    posX = NoiseUtil.clamp(posX, 1.0f, maxPos);
                    posZ = NoiseUtil.clamp(posZ, 1.0f, maxPos);
                    this.applyDrop(posX, posZ, cells, share, mapSize, gradient1, gradient2);
                }
            }
        }
    }
    
    // the walls of canyons are kept from erosion; worn down in full right beside them, the ground left their rims standing
    // as rows of spikes (#25). From 0 at the cells erosion leaves alone to 1 further off, by their distance, found in a
    // pass from either corner
    private static float[] share(Cell[] cells, int mapSize) {
        float[] distance = new float[cells.length];
        for (int i = 0; i < distance.length; i++) {
            distance[i] = cells[i].erosionMask ? 0.0F : EASE + 1;
        }
        for (int i = 0; i < distance.length; i++) {
            nearer(distance, i, mapSize, -1);
        }
        for (int i = distance.length - 1; i >= 0; i--) {
            nearer(distance, i, mapSize, 1);
        }
        for (int i = 0; i < distance.length; i++) {
            distance[i] /= EASE + 1;
        }
        return distance;
    }

    // a cell's distance by way of the neighbours on one side, before it (-1) or after it (1)
    private static void nearer(float[] distance, int index, int mapSize, int side) {
        int x = index % mapSize;
        int z = index / mapSize;
        boolean ahead = x + side >= 0 && x + side < mapSize;
        boolean behind = x - side >= 0 && x - side < mapSize;
        float nearest = distance[index];
        if (ahead) {
            nearest = Math.min(nearest, distance[index + side] + 1.0F);
        }
        if (z + side >= 0 && z + side < mapSize) {
            int row = index + side * mapSize;
            nearest = Math.min(nearest, distance[row] + 1.0F);
            if (ahead) {
                nearest = Math.min(nearest, distance[row + side] + DIAGONAL);
            }
            if (behind) {
                nearest = Math.min(nearest, distance[row - side] + DIAGONAL);
            }
        }
        distance[index] = nearest;
    }

    private static float share(float[] shares, int index) {
        return shares == null ? 1.0F : shares[index];
    }

    private void applyDrop(float posX, float posY, Cell[] cells, float[] shares, int mapSize, TerrainPos gradient1, TerrainPos gradient2) {
        float dirX = 0.0f;
        float dirY = 0.0f;
        float sediment = 0.0f;
        float speed = this.initialSpeed;
        float water = this.initialWaterVolume;
        gradient1.reset();
        gradient2.reset();
        for (int lifetime = 0; lifetime < this.maxDropletLifetime; ++lifetime) {
            int nodeX = (int) posX;
            int nodeY = (int) posY;
            int dropletIndex = nodeY * mapSize + nodeX;
            float cellOffsetX = posX - nodeX;
            float cellOffsetY = posY - nodeY;
            gradient1.at(cells, mapSize, posX, posY);
            dirX = dirX * 0.05f - gradient1.gradientX * 0.95f;
            dirY = dirY * 0.05f - gradient1.gradientY * 0.95f;
            float len = (float) Math.sqrt(dirX * dirX + dirY * dirY);
            if (Float.isNaN(len)) {
                len = 0.0f;
            }
            if (len != 0.0f) {
                dirX /= len;
                dirY /= len;
            }
            posX += dirX;
            posY += dirY;
            if ((dirX == 0.0f && dirY == 0.0f) || posX < 0.0f || posX >= mapSize - 1 || posY < 0.0f || posY >= mapSize - 1) {
                return;
            }
            float newHeight = gradient2.at(cells, mapSize, posX, posY).height;
            float deltaHeight = newHeight - gradient1.height;
            float sedimentCapacity = Math.max(-deltaHeight * speed * water * 4.0f, 0.01f);
            if (sediment > sedimentCapacity || deltaHeight > 0.0f) {
                float amountToDeposit = (deltaHeight > 0.0f) ? Math.min(deltaHeight, sediment) : ((sediment - sedimentCapacity) * this.depositSpeed);
                sediment -= amountToDeposit;
                this.deposit(cells[dropletIndex], share(shares, dropletIndex) * amountToDeposit * (1.0f - cellOffsetX) * (1.0f - cellOffsetY));
                this.deposit(cells[dropletIndex + 1], share(shares, dropletIndex + 1) * amountToDeposit * cellOffsetX * (1.0f - cellOffsetY));
                this.deposit(cells[dropletIndex + mapSize], share(shares, dropletIndex + mapSize) * amountToDeposit * (1.0f - cellOffsetX) * cellOffsetY);
                this.deposit(cells[dropletIndex + mapSize + 1], share(shares, dropletIndex + mapSize + 1) * amountToDeposit * cellOffsetX * cellOffsetY);
            } else {
                float amountToErode = Math.min((sedimentCapacity - sediment) * this.erodeSpeed, -deltaHeight);
                for (int brushPointIndex = 0; brushPointIndex < this.erosionBrushIndices[dropletIndex].length; ++brushPointIndex) {
                    int nodeIndex = this.erosionBrushIndices[dropletIndex][brushPointIndex];
                    Cell cell = cells[nodeIndex];
                    float brushWeight = this.erosionBrushWeights[dropletIndex][brushPointIndex];
                    float weighedErodeAmount = amountToErode * brushWeight;
                    float deltaSediment = Math.min(cell.height, weighedErodeAmount) * share(shares, nodeIndex);
                    this.erode(cell, deltaSediment);
                    sediment += deltaSediment;
                }
            }
            speed = (float) Math.sqrt(speed * speed + deltaHeight * 3.0f);
            water *= 0.99f;
            if (Float.isNaN(speed)) {
                speed = 0.0f;
            }
        }
    }
    
    private void initBrushes(int size, int radius) {
        int[] xOffsets = new int[radius * radius * 4];
        int[] yOffsets = new int[radius * radius * 4];
        float[] weights = new float[radius * radius * 4];
        float weightSum = 0.0f;
        int addIndex = 0;
        for (int i = 0; i < this.erosionBrushIndices.length; ++i) {
            int centreX = i % size;
            int centreY = i / size;
            if (centreY <= radius || centreY >= size - radius || centreX <= radius + 1 || centreX >= size - radius) {
                weightSum = 0.0f;
                addIndex = 0;
                for (int y = -radius; y <= radius; ++y) {
                    for (int x = -radius; x <= radius; ++x) {
                        float sqrDst = (float)(x * x + y * y);
                        if (sqrDst < radius * radius) {
                            int coordX = centreX + x;
                            int coordY = centreY + y;
                            if (coordX >= 0 && coordX < size && coordY >= 0 && coordY < size) {
                                float weight = 1.0f - (float) Math.sqrt(sqrDst) / radius;
                                weightSum += weight;
                                weights[addIndex] = weight;
                                xOffsets[addIndex] = x;
                                yOffsets[addIndex] = y;
                                ++addIndex;
                            }
                        }
                    }
                }
            }
            int numEntries = addIndex;
            this.erosionBrushIndices[i] = new int[numEntries];
            this.erosionBrushWeights[i] = new float[numEntries];
            for (int j = 0; j < numEntries; ++j) {
                this.erosionBrushIndices[i][j] = (yOffsets[j] + centreY) * size + xOffsets[j] + centreX;
                this.erosionBrushWeights[i][j] = weights[j] / weightSum;
            }
        }
    }
    
    private void deposit(Cell cell, float amount) {
        if (!cell.erosionMask) {
        	float change = this.modifier.modify(cell, amount);
            cell.height += change;
            cell.sediment += change;
            cell.sediment2 += 0.1F;
        }
    }
    
    private void erode(Cell cell, float amount) {
        if (!cell.erosionMask) {
            float change = this.modifier.modify(cell, amount);
            cell.height -= change;
            cell.localErosion -= change;
            cell.localErosion2 += 0.005F;
        }
    }
    
    public static IntFunction<Erosion> factory(GeneratorContext context) {
        return new Factory(context.seed.root(), context.preset.filters(), context.levels, context.preset.landforms().canyons.enabled);
    }
    
    private static class TerrainPos {
        private float height;
        private float gradientX;
        private float gradientY;
        
        private TerrainPos at(Cell[] nodes, int mapSize, float posX, float posY) {
            int coordX = (int)posX;
            int coordY = (int)posY;
            float x = posX - coordX;
            float y = posY - coordY;
            int nodeIndexNW = coordY * mapSize + coordX;
            float heightNW = nodes[nodeIndexNW].height;
            float heightNE = nodes[nodeIndexNW + 1].height;
            float heightSW = nodes[nodeIndexNW + mapSize].height;
            float heightSE = nodes[nodeIndexNW + mapSize + 1].height;
            this.gradientX = (heightNE - heightNW) * (1.0f - y) + (heightSE - heightSW) * y;
            this.gradientY = (heightSW - heightNW) * (1.0f - x) + (heightSE - heightNE) * x;
            this.height = heightNW * (1.0f - x) * (1.0f - y) + heightNE * x * (1.0f - y) + heightSW * (1.0f - x) * y + heightSE * x * y;
            return this;
        }
        
        private void reset() {
            this.height = 0.0f;
            this.gradientX = 0.0f;
            this.gradientY = 0.0f;
        }
    }
    
    private static class Factory implements IntFunction<Erosion> {
        private static final int SEED_OFFSET = 12768;
        private final int seed;
        private final Modifier modifier;
        private final FilterSettings.Erosion settings;
        private final boolean easeOff;
        
        private Factory(int seed, FilterSettings filters, Levels levels, boolean easeOff) {
            this.easeOff = easeOff;
            this.seed = seed + SEED_OFFSET;
            this.settings = filters.erosion.copy();
            this.modifier = Modifier.range(levels.ground, levels.ground(15));
        }
        
        @Override
        public Erosion apply(int size) {
            return new Erosion(this.seed, size, this.settings, this.modifier, this.easeOff);
        }
    }
}
