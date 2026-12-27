package org.seedatlas.xaero.integration.biome;

import org.seedatlas.xaero.nativeapi.Dimension;

/** Projection, ground heights and mesh of the seed layer in the 3D map; no window or native work. */
public final class SeedReliefTest {
    public static void run() {
        short[] land = SeedRelief.groundTops(Dimension.OVERWORLD, new float[]{100, 30, Float.NaN});
        check(land[0] == 101 && land[1] == 63 && land[2] == 63, "Land keeps its height, seas fill to sea level");
        check(SeedRelief.groundTops(Dimension.END, new float[]{0})[0] == SeedRelief.VOID, "End void has no ground");
        check(SeedRelief.groundTops(Dimension.OVERWORLD, null) == null, "Missing heights stay flat");

        double sin = Math.sin(Math.toRadians(50)), cos = Math.cos(Math.toRadians(50));
        var camera = new SeedRelief.Camera(sin, cos, 0, 0, 2, 400, 300);
        check(Math.abs(camera.zAt(camera.screenY(80, -37), 80) + 37) < 1e-9, "zAt inverts screenY");
        check(camera.screenY(100, 0) < camera.screenY(63, 0), "Higher ground is drawn further up");

        check(SeedRelief.cellSize(0.5, 1, 256) == 4, "Cells cover at least two pixels");
        check(SeedRelief.cellSize(0.001, 16, 2048) == 2048, "A cell never exceeds its slice");

        float[] flat = mesh(camera, (x, z) -> 63, false);
        check(flat.length > 0 && flat.length % SeedRelief.QUAD_FLOATS == 0, "Flat ground is meshed");
        float previous = -Float.MAX_VALUE;
        for (int i = 0; i < flat.length; i += SeedRelief.QUAD_FLOATS) {
            check(flat[i + 1] >= previous, "Rows run north to south");
            previous = flat[i + 1];
            check(flat[i + SeedRelief.CORNER_FLOATS + 1] > flat[i + 1], "Quads face the camera");
        }
        // One more quad for the wall, and the drop splits no row.
        float[] step = mesh(camera, (x, z) -> z < 32 ? 80 : 63, false);
        check(step.length == flat.length + SeedRelief.QUAD_FLOATS, "A drop to the south gets one wall");
        check(mesh(camera, (x, z) -> z < 32 ? 63 : 80, false).length == flat.length, "A rise to the south hides its wall");
        check(mesh(camera, (x, z) -> 63, true).length > flat.length, "A skirt closes the south edge");
        check(mesh(camera, (x, z) -> Float.NaN, true).length == 0, "Void draws nothing");
        check(SeedRelief.mesh(camera, (x, z) -> 63, 100_000, 0, 100_256, 256, 4, 63, 256,
            0, 0, 1, 1, 1 / 256F, true).length == 0, "Off-screen ground draws nothing");

        int[] hit = SeedRelief.pick(camera, (x, z) -> z == 20 ? 120 : 63,
            camera.screenX(5.5), camera.screenY(120, 20) + 0.01, 63, 256);
        check(hit != null && hit[0] == 5 && hit[1] == 119 && hit[2] == 20, "The nearest ridge hides the ground behind it");
        check(SeedRelief.pick(camera, (x, z) -> Float.NaN, 200, 150, 63, 256) == null, "Void cannot be picked");
        System.out.println("3D seed relief tests passed");
    }

    private static float[] mesh(SeedRelief.Camera camera, SeedRelief.Ground ground, boolean skirt) {
        return SeedRelief.mesh(camera, ground, 0, 0, 64, 64, 4, 63, 256, 0, 0, 1, 1, 1 / 64F, skirt);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
