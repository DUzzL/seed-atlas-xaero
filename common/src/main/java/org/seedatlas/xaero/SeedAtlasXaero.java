package org.seedatlas.xaero;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.network.chat.Component;
import org.seedatlas.xaero.compat.XaeroCompatibility;
import org.seedatlas.xaero.config.SeedAtlasClientState;
import org.seedatlas.xaero.integration.SeedAtlasXaeroIntegration;
import org.slf4j.LoggerFactory;

/** Shared client lifecycle, called by each loader's client entry point. */
public final class SeedAtlasXaero {
    public static final String MOD_ID = "seedatlas_xaero";
    /** Wait briefly after joining so Xaero's world context resolves and loading screens clear. */
    private static final int SERVER_TUTORIAL_SETTLE_TICKS = 40;
    private static final int SERVER_TUTORIAL_DURATION_MS = 10_000;

    private static boolean incompatibilityShown;
    private static String pendingTutorialContext = "";
    private static int pendingTutorialTicks;
    private static String handledTutorialContext = "";
    private static TutorialToast activeTutorialToast;

    private SeedAtlasXaero() { }

    public static void initialize(Path configDirectory) {
        SeedAtlasClientState.initialize(configDirectory);
        if (xaeroCompatible()) {
            SeedAtlasXaeroIntegration.initialize();
        } else {
            LoggerFactory.getLogger(MOD_ID).warn("Seed Atlas is disabled for this Xaero's World Map version: {}",
                XaeroCompatibility.current().summary());
        }
        SeedAtlasClientState.save();
    }

    public static void tick(Minecraft client) {
        SeedAtlasClientState.refreshContext(client);
        if (xaeroCompatible()) {
            SeedAtlasXaeroIntegration.tickBackground(client);
            updateServerSeedTutorial(client);
        } else if (!incompatibilityShown && client.player != null) {
            incompatibilityShown = true;
            client.player.sendSystemMessage(incompatibleMessage());
        }
    }

    /**
     * Shows a one-time tutorial toast when joining a multiplayer server that has no seed set yet,
     * and dismisses it immediately once a seed is configured or the player leaves.
     */
    private static void updateServerSeedTutorial(Minecraft client) {
        if (client.player == null || client.level == null) {
            dismissTutorialToast();
            pendingTutorialContext = "";
            pendingTutorialTicks = 0;
            handledTutorialContext = "";
            return;
        }
        if (client.getSingleplayerServer() != null) {
            dismissTutorialToast();
            return;
        }
        String contextKey = SeedAtlasClientState.currentContextKey();
        if (contextKey.isEmpty()) {
            return;
        }
        if (SeedAtlasClientState.hasActiveSeed()) {
            dismissTutorialToast();
            handledTutorialContext = contextKey;
            pendingTutorialContext = contextKey;
            pendingTutorialTicks = 0;
            return;
        }
        if (contextKey.equals(handledTutorialContext)) {
            return;
        }
        if (!contextKey.equals(pendingTutorialContext)) {
            pendingTutorialContext = contextKey;
            pendingTutorialTicks = 0;
            return;
        }
        if (++pendingTutorialTicks < SERVER_TUTORIAL_SETTLE_TICKS) {
            return;
        }
        if (client.font == null || client.gui == null) {
            return;
        }
        handledTutorialContext = contextKey;
        showServerSeedTutorial(client);
    }

    private static void showServerSeedTutorial(Minecraft client) {
        dismissTutorialToast();
        TutorialToast toast = new TutorialToast(
            client.font,
            TutorialToast.Icons.RECIPE_BOOK,
            Component.translatable("toast.seedatlas_xaero.server_seed.title"),
            Component.translatable("toast.seedatlas_xaero.server_seed.description"),
            true,
            SERVER_TUTORIAL_DURATION_MS
        );
        activeTutorialToast = toast;
        client.gui.toastManager().addToast(toast);
    }

    private static void dismissTutorialToast() {
        if (activeTutorialToast != null) {
            activeTutorialToast.hide();
            activeTutorialToast = null;
        }
    }

    /**
     * False when the installed Xaero's World Map changed something Seed Atlas uses. Its mixins
     * were then not applied, and no code that touches Xaero may run.
     */
    public static boolean xaeroCompatible() {
        return XaeroCompatibility.current().compatible();
    }

    public static Component incompatibleMessage() {
        return Component.translatable("message.seedatlas_xaero.xaero_incompatible",
            XaeroCompatibility.current().summary());
    }
}
