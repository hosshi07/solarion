package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;

/** Depth state for immediate-mode world effects, independent of the preceding RenderType. */
final class WorldEffectDepth {
    private WorldEffectDepth() {}

    static void enable() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    static void beginTranslucent() {
        enable();
        // Test against terrain without letting a halo obscure subsequent layers.
        RenderSystem.depthMask(false);
    }
}
