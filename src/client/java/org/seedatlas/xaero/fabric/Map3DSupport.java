package org.seedatlas.xaero.fabric;

import java.lang.reflect.Method;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.seedatlas.xaero.integration.biome.SeedAtlasBiomeOverlayRenderer;
import org.seedatlas.xaero.integration.biome.SeedRelief;
import org.slf4j.LoggerFactory;

/** Reflective glue to the optional Xaero's Map: 3D and Diorama mods; any mismatch turns only this off. */
public final class Map3DSupport {
    private static Access access;
    private static boolean failed;

    private Map3DSupport() {
    }

    public static void draw(GuiRenderState target, Object view, float night, boolean aboveTerrain) {
        if (failed) return;
        try {
            Access a = access();
            SeedAtlasBiomeOverlayRenderer.INSTANCE.render3D(target, new SeedRelief.Camera(
                (double)a.sin.invoke(null), (double)a.cos.invoke(null),
                (double)a.centerU.invoke(view), (double)a.centerV.invoke(view), (double)a.zoom.invoke(view),
                (int)a.width.invoke(view), (int)a.height.invoke(view)
            ), (int)a.dim.invoke(null, night, 255), aboveTerrain);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError problem) {
            fail(problem);
        }
    }

    public static double groundY(double x, double z, double fallback) {
        return failed ? fallback : SeedAtlasBiomeOverlayRenderer.INSTANCE.groundY3D(x, z, fallback);
    }

    /** Keeps the explored block the 3D map found, else hands Xaero the predicted one under the mouse. */
    public static void pick(boolean explored, int x, int z) {
        if (failed) return;
        try {
            Access a = access();
            int[] block = SeedAtlasBiomeOverlayRenderer.INSTANCE.pick3D(
                explored, x, z, (int)a.mouseX.invoke(null), (int)a.mouseY.invoke(null));
            Object sink = a.sink.invoke(null);
            if (block != null && sink != null) a.setMouseBlock.invoke(sink, block[0], block[1], block[2]);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError problem) {
            fail(problem);
        }
    }

    private static Access access() throws ReflectiveOperationException {
        if (access == null) access = Access.find();
        return access;
    }

    private static void fail(Throwable problem) {
        failed = true;
        LoggerFactory.getLogger("seedatlas_xaero").warn(
            "Seed layer is unavailable in the 3D map; the 2D map is unaffected", problem);
    }

    private record Access(
        Method sin, Method cos, Method dim, Method centerU, Method centerV, Method zoom, Method width, Method height,
        Method mouseX, Method mouseY, Method sink, Method setMouseBlock
    ) {
        private static Access find() throws ReflectiveOperationException {
            Class<?> projection = Class.forName("dev.diorama.Projection");
            Class<?> view = Class.forName("dev.diorama.render.MapViewport$View");
            Class<?> mode = Class.forName("com.kuronami.xaerodiorama.client.Map3DMode");
            return new Access(
                method(projection, "sin"), method(projection, "cos"),
                method(Class.forName("dev.diorama.render.NightLook"), "dim", float.class, int.class),
                method(view, "centerU"), method(view, "centerV"), method(view, "zoom"),
                method(view, "width"), method(view, "height"),
                method(mode, "mouseX"), method(mode, "mouseY"), method(mode, "sink"),
                method(Class.forName("com.kuronami.xaerodiorama.client.MouseBlockSink"),
                    "xaeroDiorama$setMouseBlock", int.class, int.class, int.class));
        }

        private static Method method(Class<?> owner, String name, Class<?>... parameters) throws NoSuchMethodException {
            Method method = owner.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method;
        }
    }
}
