/* SPDX-License-Identifier: MIT */

package li.cil.scannable.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;

public final class LevelProjection {
    public static Matrix4f compute(final CameraRenderState camera) {
        final GameRenderer gameRenderer = Minecraft.getInstance().gameRenderer;
        final PoseStack bobStack = new PoseStack();
        gameRenderer.bobHurt(camera, bobStack);
        if (gameRenderer.gameRenderState().optionsRenderState.bobView) {
            gameRenderer.bobView(camera, bobStack);
        }
        return new Matrix4f(camera.projectionMatrix).mul(bobStack.last().pose());
    }

    private LevelProjection() {
    }
}
