package org.seedatlas.xaero.integration.guimap;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import org.seedatlas.xaero.compat.XaeroCompatibility;
import org.seedatlas.xaero.config.SeedAtlasClientState;
import org.seedatlas.xaero.integration.ExploredTerrainRenderTypes;
import org.seedatlas.xaero.integration.MapNavigator;
import org.seedatlas.xaero.integration.SeedAtlasXaeroIntegration;
import org.seedatlas.xaero.integration.biome.SeedAtlasBiomeOverlayRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import xaero.lib.client.config.ClientConfigManager;
import xaero.lib.client.gui.widget.Tooltip;
import xaero.lib.common.config.option.ConfigOption;
import xaero.map.MapProcessor;
import xaero.map.WorldMap;
import xaero.map.common.config.option.WorldMapProfiledConfigOptions;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.map.gui.GuiMap;
import xaero.map.gui.TooltipButton;

/**
 * GuiMapMixin's behaviour without transforming {@link GuiMap}. On NeoForge 26.4, FML recomputes the
 * stack frames of every class a mixin touches, and ASM 9.11 gives up on GuiMap.extractRenderState
 * ("Too many operations"), so any mixin on GuiMap crashes the game. The loader drives the screen
 * lifecycle through its events, the render hooks run from mixins on the classes GuiMap calls, and
 * GuiMap's private state is reached through reflection.
 */
public final class GuiMapHooks {
    private static final Logger LOGGER = LoggerFactory.getLogger("seedatlas_xaero");
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private static Access access;
    private static boolean accessFailed;

    // Screen state; only one GuiMap is open at a time.
    private static Button layerButton;
    private static Button settingsButton;
    private static Button mapSettingsButton;
    private static long displayedRevision = Long.MIN_VALUE;
    private static boolean fullMapActive;

    // Frame state, render thread only.
    private static boolean drawing;
    private static boolean armed;
    private static int capturedRenderers;
    private static MultiTextureRenderTypeRenderer terrainFlush;
    private static int flooredCameraX;
    private static int flooredCameraZ;

    private GuiMapHooks() {
    }

    private record Access(VarHandle cameraX, VarHandle cameraZ, VarHandle scale, VarHandle shouldResetCameraPos,
                          VarHandle attachedCamera, VarHandle settingsButton, MethodHandle onSettingsButton) {
    }

    /** Null when the integration is off or GuiMap's private members cannot be reached. */
    private static Access access() {
        if (access != null || accessFailed) return access;
        if (!XaeroCompatibility.current().compatible()) {
            accessFailed = true;
            return null;
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(GuiMap.class, MethodHandles.lookup());
            access = new Access(
                lookup.findVarHandle(GuiMap.class, "cameraX", double.class),
                lookup.findVarHandle(GuiMap.class, "cameraZ", double.class),
                lookup.findVarHandle(GuiMap.class, "scale", double.class),
                lookup.findVarHandle(GuiMap.class, "shouldResetCameraPos", boolean.class),
                lookup.findStaticVarHandle(GuiMap.class, "attachedCamera", boolean.class),
                lookup.findVarHandle(GuiMap.class, "settingsButton", Button.class),
                lookup.findVirtual(GuiMap.class, "onSettingsButton", MethodType.methodType(void.class, Button.class)));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            accessFailed = true;
            LOGGER.error("Seed Atlas cannot reach Xaero's full map; the seed layer stays off there", exception);
        }
        return access;
    }

    // Screen lifecycle, from the loader's screen and tick events.

    /** After any screen's init: on GuiMap, adds the compact Seed Atlas controls. */
    public static void afterInit(Screen screen) {
        if (screen instanceof GuiMap map) afterInit(map);
    }

    /** Any screen is closing. */
    public static void closing(Screen screen) {
        if (screen instanceof GuiMap) removed();
    }

    /** Start of every client tick: GuiMap ticks later in it, if it is the screen. */
    public static void beforeTick(Minecraft minecraft) {
        if (minecraft.gui.screen() instanceof GuiMap map) {
            beforeTick(map);
        } else {
            // Another screen replaced GuiMap without a closing event.
            removed();
        }
    }

    private static void afterInit(GuiMap map) {
        Access access = access();
        if (access == null) return;
        SeedAtlasClientState.refreshContext(Minecraft.getInstance());
        SeedAtlasXaeroIntegration.setFullMapActive(true);
        fullMapActive = true;

        // Xaero reserves x=0 in 20px rows along the left edge. Its own buttons
        // occupy h-40/-60/-100/-120; h-20 is free for SA.
        layerButton = new TooltipButton(0, Math.max(0, map.height - 20), 20, 20,
            compactLayerButtonText(), button -> {
            SeedAtlasClientState.toggleLayer();
            button.setMessage(compactLayerButtonText());
            SeedAtlasXaeroIntegration.synchronizeRevision();
        }, () -> new Tooltip(layerButtonText()));
        map.addButton(layerButton);

        // Compact controls in the top-left corner; full names remain available as tooltips.
        Button xaeroSettings = (Button) access.settingsButton.get(map);
        Tooltip mapTooltip = new Tooltip(Component.translatable("options.seedatlas_xaero.map_settings"));
        Tooltip atlasTooltip = new Tooltip(Component.translatable("options.seedatlas_xaero.seed_atlas_settings"));
        mapSettingsButton = new TooltipButton(0, 0, 20, 20, Component.literal("M"),
            button -> openXaeroSettings(access, map, xaeroSettings), () -> mapTooltip);
        map.addButton(mapSettingsButton);
        settingsButton = new TooltipButton(22, 0, 20, 20, Component.literal("SA"),
            button -> SeedAtlasClientState.openSettings(map), () -> atlasTooltip);
        map.addButton(settingsButton);
        if (xaeroSettings != null) {
            xaeroSettings.setVisible(false);
            xaeroSettings.active = false;
        }
        displayedRevision = SeedAtlasClientState.revision();
    }

    private static void openXaeroSettings(Access access, GuiMap map, Button xaeroSettings) {
        try {
            access.onSettingsButton.invoke(map, xaeroSettings);
        } catch (Throwable throwable) {
            LOGGER.warn("Could not open Xaero's map settings", throwable);
        }
    }

    private static void beforeTick(GuiMap map) {
        Access access = access();
        if (access == null) return;
        if (!fullMapActive) {
            // GuiMap was opened without a screen init event reaching us (should not happen).
            SeedAtlasXaeroIntegration.setFullMapActive(true);
            fullMapActive = true;
        }
        // Xaero recentres on the player until its first frame; wait for that, then jump.
        if (MapNavigator.hasPendingCamera() && !(boolean) access.shouldResetCameraPos.get(map)) {
            var target = MapNavigator.takeCamera();
            access.attachedCamera.set(false);
            access.cameraX.set(map, target.x());
            access.cameraZ.set(map, target.z());
        }
        MapNavigator.tickWaypoint();
        SeedAtlasClientState.refreshContext(Minecraft.getInstance());
        SeedAtlasXaeroIntegration.synchronizeRevision();
        observeXaeroView(access, map);
        for (Button button : new Button[] {layerButton, settingsButton, mapSettingsButton}) {
            if (button != null) button.setVisible(!GuiMap.hiddenUI);
        }
        long revision = SeedAtlasClientState.revision();
        if (revision == displayedRevision) return;
        displayedRevision = revision;
        if (layerButton != null) layerButton.setMessage(compactLayerButtonText());
    }

    private static void removed() {
        if (!fullMapActive) return;
        fullMapActive = false;
        armed = false;
        terrainFlush = null;
        layerButton = null;
        settingsButton = null;
        mapSettingsButton = null;
        SeedAtlasXaeroIntegration.setFullMapActive(false);
    }

    private static void observeXaeroView(Access access, GuiMap map) {
        try {
            MapProcessor processor = map.getMapProcessor();
            if (processor == null || processor.getMapWorld() == null
                || processor.getMapWorld().getCurrentDimension() == null) {
                return;
            }
            SeedAtlasXaeroIntegration.observeMapView(
                processor.getMapWorld().getCurrentDimension().getDimId(),
                (double) access.cameraX.get(map),
                (double) access.cameraZ.get(map),
                (double) access.scale.get(map),
                Minecraft.getInstance().getWindow().getWidth(),
                Minecraft.getInstance().getWindow().getHeight());
        } catch (RuntimeException ignored) {
            // GuiMap can swap dimensions while a frame is being prepared.
        }
    }

    private static Component layerButtonText() {
        Component state = Component.translatable(SeedAtlasClientState.config().layerEnabled()
            ? "options.seedatlas_xaero.on" : "options.seedatlas_xaero.off");
        return Component.translatable("options.seedatlas_xaero.layer", state);
    }

    private static Component compactLayerButtonText() {
        return Component.literal("SA").withStyle(SeedAtlasClientState.config().layerEnabled()
            ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    // Rendering, from mixins on the classes GuiMap.extractRenderState calls.

    /**
     * MapProcessor.getMultiTextureRenderTypeRenderers is about to return to GuiMap.extractRenderState:
     * the terrain is about to be drawn. Draws the biome background into the same FBO and pose, and
     * arms the biome focus for when both terrain batches have been flushed.
     */
    public static void beforeTerrain(MapProcessor processor) {
        if (drawing || !calledFrom(MapProcessor.class, GuiMap.class)) return;
        Access access = access();
        if (access == null || !(Minecraft.getInstance().gui.screen() instanceof GuiMap map)) return;
        armed = true;
        capturedRenderers = 0;
        terrainFlush = null;
        // As GuiMap computes them for its FBO, just before this call.
        double cameraX = (double) access.cameraX.get(map);
        double cameraZ = (double) access.cameraZ.get(map);
        double scale = (double) access.scale.get(map);
        if (scale >= 1.0) {
            flooredCameraX = (int) Math.floor(cameraX);
            flooredCameraZ = (int) Math.floor(cameraZ);
        } else {
            double pixelInBlocks = 1.0 / scale;
            flooredCameraX = (int) Math.floor(Math.floor(cameraX / pixelInBlocks) * pixelInBlocks);
            flooredCameraZ = (int) Math.floor(Math.floor(cameraZ / pixelInBlocks) * pixelInBlocks);
        }
        render(processor, access, map, false);
    }

    /** GuiMap requested a renderer: its explored terrain gets the Seed Atlas render type. */
    public static RenderType terrainRenderType(RenderType type) {
        if (drawing || !calledFrom(MultiTextureRenderTypeRendererProvider.class, GuiMap.class)) return type;
        return ExploredTerrainRenderTypes.replace(type);
    }

    /** The first two renderers GuiMap takes per frame are its lit and unlit terrain batches. */
    public static void rendererTaken(MultiTextureRenderTypeRenderer renderer) {
        if (drawing || !armed || capturedRenderers >= 2
            || !calledFrom(MultiTextureRenderTypeRendererProvider.class, GuiMap.class)) {
            return;
        }
        if (++capturedRenderers == 2) terrainFlush = renderer;
    }

    /** After a batch was drawn: once the second terrain batch is flushed, draws the biome focus. */
    public static void afterDraw(MultiTextureRenderTypeRenderer renderer) {
        if (drawing || !armed || renderer != terrainFlush) return;
        armed = false;
        terrainFlush = null;
        Access access = access();
        if (access == null || !(Minecraft.getInstance().gui.screen() instanceof GuiMap map)) return;
        render(map.getMapProcessor(), access, map, true);
    }

    private static void render(MapProcessor processor, Access access, GuiMap map, boolean focus) {
        drawing = true;
        try {
            PoseStack pose = WorldMap.worldMapClientOnly.getMapScreenPoseStack();
            SeedAtlasBiomeOverlayRenderer.INSTANCE.renderBackground(
                pose, processor.getMapWorld().getCurrentDimension().getDimId(),
                (double) access.cameraX.get(map), (double) access.cameraZ.get(map), (double) access.scale.get(map),
                flooredCameraX, flooredCameraZ, processor.getMultiTextureRenderTypeRenderers(), focus);
        } finally {
            drawing = false;
        }
    }

    /**
     * GuiMap.applyZoomLimits asks whether zooming out is unlimited. With the seed layer on it is, as
     * far as Xaero allows at all, because the layer is made for overviews.
     */
    public static boolean unlimitedZoomOut(ConfigOption<?> option) {
        return option == WorldMapProfiledConfigOptions.UNLIMITED_ZOOM_OUT
            && SeedAtlasXaeroIntegration.isLayerConfigured()
            && calledFrom(ClientConfigManager.class, GuiMap.class);
    }

    /** Whether the method of {@code callee} running on this thread was called directly by {@code caller}. */
    private static boolean calledFrom(Class<?> callee, Class<?> caller) {
        return WALKER.walk(frames -> frames
            .dropWhile(frame -> frame.getDeclaringClass() != callee)
            .dropWhile(frame -> frame.getDeclaringClass() == callee)
            .findFirst()
            .map(frame -> frame.getDeclaringClass() == caller)
            .orElse(false));
    }
}
