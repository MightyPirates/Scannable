/* SPDX-License-Identifier: MIT */

package li.cil.scannable.api.prefab;

import li.cil.scannable.api.scanning.ScanResultProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.annotation.Nullable;
import java.util.Collection;

/**
 * Helper base class for scan result providers, providing some common
 * functionality for drawing result information.
 */
public abstract class AbstractScanResultProvider implements ScanResultProvider {
    protected Player player;
    protected Vec3 center;
    protected int radius;

    // --------------------------------------------------------------------- //
    // ScanResultProvider

    @Override
    public void initialize(final Player player, final Collection<ItemStack> modules, final Vec3 center, final float radius, final int scanTicks) {
        this.player = player;
        this.center = center;
        this.radius = (int)radius;
    }

    @Override
    public void reset() {
        player = null;
        center = null;
        radius = 0;
    }

    // --------------------------------------------------------------------- //

    /**
     * Extracts an icon with a label that is only shown when looked at. This is
     * what's used to render the entity labels for example.
     *
     * @param graphics        the graphics to extract into.
     * @param camera          the camera of the current frame.
     * @param projection      the projection used for level rendering.
     * @param displayDistance the distance to show in the label. Zero or negative to hide.
     * @param resultPos       the interpolated position of the result.
     * @param icon            the icon to display.
     * @param label           the label text. May be null.
     */
    protected static void extractIconLabel(final GuiGraphicsExtractor graphics, final CameraRenderState camera, final Matrix4fc projection, final float displayDistance, final Vec3 resultPos, final Identifier icon, @Nullable final Component label) {
        final Vector4f clipPos = new Vector4f(
            (float) (resultPos.x - camera.pos.x),
            (float) (resultPos.y - camera.pos.y),
            (float) (resultPos.z - camera.pos.z),
            1);
        camera.viewRotationMatrix.transform(clipPos);
        projection.transform(clipPos);
        if (clipPos.w <= 0) {
            return;
        }

        final float screenX = (clipPos.x / clipPos.w * 0.5f + 0.5f) * graphics.guiWidth();
        final float screenY = (0.5f - clipPos.y / clipPos.w * 0.5f) * graphics.guiHeight();

        final Vec3 lookVec = new Vec3(camera.orientation.transform(new Vector3f(0, 0, -1)));
        final float lookDirDot = (float) lookVec.dot(resultPos.subtract(camera.pos).normalize());
        final float sqLookDirDot = lookDirDot * lookDirDot;
        final float sq2LookDirDot = sqLookDirDot * sqLookDirDot;
        final float focusScale = Mth.clamp(sq2LookDirDot * sq2LookDirDot + 0.005f, 0.5f, 1f);
        final float scale = 0.0025f * focusScale * projection.m11() * graphics.guiHeight();

        graphics.pose().pushMatrix();
        graphics.pose().translate(screenX, screenY);
        graphics.pose().scale(scale);

        if (lookDirDot > 0.999f && label != null) {
            final Component text;
            if (displayDistance > 0) {
                text = withDistance(label, Mth.ceil(displayDistance));
            } else {
                text = label;
            }

            final Font font = Minecraft.getInstance().font;
            final int width = font.width(text) + 16;
            final int height = font.lineHeight + 5;
            graphics.fill(0, -height / 2, width, height - height / 2, 0x99000000);
            graphics.text(font, text, 12, -4, 0xFFFFFFFF, true);
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, icon, -8, -8, 0, 0, 16, 16, 16, 16);

        graphics.pose().popMatrix();
    }

    // --------------------------------------------------------------------- //

    private static Component withDistance(final Component caption, final float distance) {
        return Component.translatable("gui.scannable.overlay.distance", caption, Mth.ceil(distance));
    }
}
