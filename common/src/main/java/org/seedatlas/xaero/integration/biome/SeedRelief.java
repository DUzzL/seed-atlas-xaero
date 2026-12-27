package org.seedatlas.xaero.integration.biome;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.ARGB;
import org.seedatlas.xaero.nativeapi.Dimension;

/** Geometry of the seed layer in an oblique north-facing map view (Xaero's Map: 3D). */
public final class SeedRelief {
    static final short VOID = Short.MIN_VALUE;
    private static final double MIN_CELL_PIXELS = 2.0;
    private static final float SKIRT_BLOCKS = 64.0F;
    /** Vertical faces are darker than the tops, like the sides of blocks. */
    private static final float WALL_SHADE = 0.8F;
    /** x, y, u, v, shade for each of a quad's four corners. */
    static final int CORNER_FLOATS = 5;
    static final int QUAD_FLOATS = 4 * CORNER_FLOATS;

    private SeedRelief() {
    }

    /** Ground height of a block column; NaN where there is nothing to draw. */
    interface Ground {
        float at(long x, long z);
    }

    /** Screen x grows with u = x, screen y with v = z * sin - y * cos; sizes are GUI pixels. */
    public record Camera(
        double sin, double cos, double centerU, double centerV, double zoom, int width, int height
    ) {
        boolean valid() {
            return this.sin > 0.01 && this.zoom > 0 && this.width > 0 && this.height > 0
                && Double.isFinite(this.cos) && Double.isFinite(this.centerU)
                && Double.isFinite(this.centerV) && Double.isFinite(this.zoom);
        }

        double v(double y, double z) {
            return z * this.sin - y * this.cos;
        }

        double screenX(double x) {
            return this.width / 2.0 + (x - this.centerU) * this.zoom;
        }

        double screenY(double y, double z) {
            return this.height / 2.0 + (v(y, z) - this.centerV) * this.zoom;
        }

        /** World z seen at a screen row on ground of height y. */
        double zAt(double screenY, double y) {
            return (this.centerV + (screenY - this.height / 2.0) / this.zoom + y * this.cos) / this.sin;
        }

        double uAt(double screenX) {
            return this.centerU + (screenX - this.width / 2.0) / this.zoom;
        }
    }

    /** Ground level drawn where no heights are known. */
    static int flatLevel(Dimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> 63;
            case NETHER -> 64;
            case END -> 60;
        };
    }

    static int lowest(Dimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> 63;
            case NETHER -> 32;
            case END -> 0;
        };
    }

    static int highest(Dimension dimension) {
        return dimension == Dimension.OVERWORLD ? 256 : 128;
    }

    /** Highest-block samples to ground tops, with seas filled and End void marked. */
    static short[] groundTops(Dimension dimension, float[] heights) {
        if (heights == null) return null;
        short[] tops = new short[heights.length];
        for (int i = 0; i < tops.length; ++i) {
            float height = heights[i];
            if (dimension == Dimension.END && height <= 0.0F) {
                tops[i] = VOID;
            } else if (!Float.isFinite(height)) {
                tops[i] = (short)flatLevel(dimension);
            } else {
                tops[i] = (short)Math.max(lowest(dimension), Math.round(height) + 1);
            }
        }
        return tops;
    }

    /** Smallest power-of-two cell that is neither finer than the samples nor needlessly small on screen. */
    static int cellSize(double zoom, int sampleStep, long sliceSize) {
        long cell = sampleStep;
        while (cell * zoom < MIN_CELL_PIXELS && cell < sliceSize) cell *= 2;
        return (int)Math.min(cell, sliceSize);
    }

    /**
     * Block-like steps for one map rectangle: flat tops, and a wall wherever the ground drops to the south.
     * Rows run north to south so nearer ground covers what is behind; equal neighbours share one quad.
     * The skirt deepens the walls of the south edge and closes gaps to a neighbour with other heights.
     */
    static float[] mesh(
        Camera camera, Ground ground, long minX, long minZ, long maxX, long maxZ, int cell,
        int lowest, int highest, float u0, float v0, float u1, float v1, float texel, boolean skirt
    ) {
        long west = Math.max(minX, minX + Math.floorDiv((long)Math.floor(camera.uAt(0)) - minX, cell) * cell);
        long east = Math.min(maxX, minX + (Math.floorDiv((long)Math.floor(camera.uAt(camera.width)) - minX, cell) + 1) * cell);
        long north = Math.max(minZ, minZ + Math.floorDiv((long)Math.floor(camera.zAt(0, lowest)) - minZ, cell) * cell);
        long south = Math.min(maxZ,
            minZ + (Math.floorDiv((long)Math.floor(camera.zAt(camera.height, highest)) - minZ, cell) + 1) * cell);
        if (west >= east || north >= south) return new float[0];

        int columns = (int)((east - west) / cell);
        int rows = (int)((south - north) / cell);
        float[] out = new float[0];
        int used = 0;
        double uScale = (double)(u1 - u0) / (maxX - minX);
        double vScale = (double)(v1 - v0) / (maxZ - minZ);
        float[] back = row(ground, west, north, columns, cell);
        for (int r = 0; r < rows; ++r) {
            long z0 = north + (long)r * cell;
            long z1 = z0 + cell;
            float[] front = row(ground, west, z1, columns, cell);
            float t0 = (float)(v0 + (z0 - minZ) * vScale);
            float t1 = (float)(v0 + (z1 - minZ) * vScale);
            int needed = used + columns * 2 * QUAD_FLOATS;
            if (out.length < needed) out = Arrays.copyOf(out, Math.max(needed, out.length * 2));
            boolean edge = skirt && z1 == maxZ;
            for (int c = 0, end; c < columns; c = end) {
                float own = back[c];
                float next = or(front[c], own);
                end = c + 1;
                while (end < columns && Float.compare(back[end], own) == 0
                    && Float.compare(or(front[end], own), next) == 0) ++end;
                if (Float.isNaN(own)) continue;
                long x0 = west + (long)c * cell;
                long x1 = west + (long)end * cell;
                float left = (float)camera.screenX(x0);
                float right = (float)camera.screenX(x1);
                float s0 = (float)(u0 + (x0 - minX) * uScale);
                float s1 = (float)(u0 + (x1 - minX) * uScale);
                float lip = (float)camera.screenY(own, z1);
                used = quad(out, used, camera.height, left, right,
                    (float)camera.screenY(own, z0), lip, s0, s1, t0, t1, 1.0F);
                float foot = edge ? Math.min(own, next) - SKIRT_BLOCKS : next;
                if (foot < own) {
                    float t = t1 - texel / 2;
                    used = quad(out, used, camera.height, left, right,
                        lip, (float)camera.screenY(foot, z1), s0, s1, t, t, WALL_SHADE);
                }
            }
            back = front;
        }
        return Arrays.copyOf(out, used);
    }

    private static float or(float height, float fallback) {
        return Float.isNaN(height) ? fallback : height;
    }

    private static float[] row(Ground ground, long west, long z, int columns, int cell) {
        float[] row = new float[columns];
        for (int c = 0; c < columns; ++c) row[c] = ground.at(west + (long)c * cell, z);
        return row;
    }

    private static int quad(
        float[] out, int at, int screenHeight, float left, float right, float top, float bottom,
        float s0, float s1, float t0, float t1, float shade
    ) {
        if (bottom < 0 || top > screenHeight) return at;
        at = corner(out, at, left, top, s0, t0, shade);
        at = corner(out, at, left, bottom, s0, t1, shade);
        at = corner(out, at, right, bottom, s1, t1, shade);
        return corner(out, at, right, top, s1, t0, shade);
    }

    private static int corner(float[] out, int at, float x, float y, float u, float v, float shade) {
        out[at] = x;
        out[at + 1] = y;
        out[at + 2] = u;
        out[at + 3] = v;
        out[at + 4] = shade;
        return at + CORNER_FLOATS;
    }

    /** Nearest ground under a screen point as {x, y, z}, or null. */
    static int[] pick(Camera camera, Ground ground, double screenX, double screenY, int lowest, int highest) {
        long x = (long)Math.floor(camera.uAt(screenX));
        long north = (long)Math.floor(camera.zAt(screenY, lowest));
        for (long z = (long)Math.floor(camera.zAt(screenY, highest)); z >= north; --z) {
            float y = ground.at(x, z);
            if (!Float.isNaN(y) && camera.screenY(y, z) <= screenY) {
                return new int[]{(int)x, Math.round(y) - 1, (int)z};
            }
        }
        return null;
    }

    record Element(
        TextureSetup textureSetup, float[] vertices, int color, ScreenRectangle bounds
    ) implements GuiElementRenderState {
        static Element of(TextureSetup textures, float[] vertices, int color, Camera camera) {
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int i = 0; i < vertices.length; i += CORNER_FLOATS) {
                minX = Math.min(minX, vertices[i]);
                maxX = Math.max(maxX, vertices[i]);
                minY = Math.min(minY, vertices[i + 1]);
                maxY = Math.max(maxY, vertices[i + 1]);
            }
            int left = (int)Math.floor(minX), top = (int)Math.floor(minY);
            return new Element(textures, vertices, color, new ScreenRectangle(0, 0, camera.width, camera.height)
                .intersection(new ScreenRectangle(left, top, (int)Math.ceil(maxX) - left, (int)Math.ceil(maxY) - top)));
        }

        @Override
        public GuiPipeline pipeline() {
            return GuiPipeline.TEXTURED;
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }

        @Override
        public void buildVertices(VertexConsumer consumer) {
            for (int i = 0; i < this.vertices.length; i += CORNER_FLOATS) {
                consumer.addVertex(this.vertices[i], this.vertices[i + 1], 0.0F)
                    .setUv(this.vertices[i + 2], this.vertices[i + 3])
                    .setColor(ARGB.scaleRGB(this.color, this.vertices[i + 4]));
            }
        }
    }
}
