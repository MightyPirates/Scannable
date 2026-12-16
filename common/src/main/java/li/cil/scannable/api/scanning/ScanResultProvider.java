/* SPDX-License-Identifier: MIT */

package li.cil.scannable.api.scanning;

import com.mojang.blaze3d.vertex.PoseStack;
import li.cil.scannable.api.API;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interface for a scan result provider.
 * <p>
 * This is essentially just a fancy {@link Iterator} with support for partial
 * advancement so as to allow distributing scan workload over multiple ticks.
 * <p>
 * If your implementation is not that computationally expensive, it is fine to
 * just collect all scan results in {@link #collectScanResults(BlockGetter, Consumer)}.
 * <p>
 * Otherwise, the implementation should prepare for spread out collection of
 * results in {@link #initialize(Player, Collection, Vec3, float, int)},
 * over the specified number of ticks. Each tick until the scan is complete,
 * {@link #computeScanResults()} will be called. Implementations should gather
 * results and return all valid results when <code>collectScanResults</code>
 * is called.
 */
public interface ScanResultProvider {
    /**
     * The registry name of the registry holding scan result providers.
     */
    ResourceKey<Registry<ScanResultProvider>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(API.MOD_ID, "scan_result_provider"));

    /**
     * Called each time a scan is started by the player.
     * <p>
     * Prepare internal structures for incoming calls to {@link #computeScanResults()}.
     * <p>
     * Note that the radius should be treated as a <em>maximum</em> radius.
     * Implementations are free to only scan smaller area if they so please.
     *
     * @param player    the player that is scanning.
     * @param modules   the modules installed in the scanner.
     * @param center    the center of the scanned sphere.
     * @param radius    the maximum radius of the scanned sphere.
     * @param scanTicks the total number of ticks the scan will take.
     */
    void initialize(final Player player, final Collection<ItemStack> modules, final Vec3 center, final float radius, final int scanTicks);

    /**
     * Called each tick during an ongoing scan. Perform internal computations
     * to build a list of scan results over several ticks.
     */
    void computeScanResults();

    /**
     * Called after scanning is completed to collect the final results. Perform
     * any post-scan filtering and baking here and report results using the
     * provided callback.
     *
     * @param level    the level to check for.
     * @param callback the callback to feed results to.
     */
    void collectScanResults(final BlockGetter level, final Consumer<ScanResult> callback);

    /**
     * Render the specified results into the level.
     * <p>
     * Called after the level has been rendered, with its projection still bound.
     * This is delegated as a batch call to the provider to allow optimized
     * rendering of large numbers of results. The provided results are
     * guaranteed to have been produced by this provider via its
     * {@link #collectScanResults(BlockGetter, Consumer)} method.
     * <p>
     * The specified list has been frustum culled using the results' bounds
     * provided from {@link ScanResult#getRenderBounds()}.
     *
     * @param poseStack    the pose stack transforming world coordinates into view space.
     * @param camera       the camera the level was rendered with.
     * @param partialTicks partial ticks of the currently rendered frame.
     * @param results      the results to render.
     */
    default void renderLevel(final PoseStack poseStack, final CameraRenderState camera, final float partialTicks, final List<ScanResult> results) {
    }

    /**
     * Extract HUD elements for the specified results, such as icons and labels.
     * <p>
     * Called while the HUD is extracted, before the crosshair and the other
     * default HUD elements, so these are drawn behind them. Use the camera and
     * projection to project world positions into GUI coordinates. The specified list is culled like the one passed to
     * {@link #renderLevel(PoseStack, CameraRenderState, float, List)}.
     *
     * @param graphics     the graphics to extract HUD elements into.
     * @param camera       the camera of the current frame.
     * @param projection   the projection used for level rendering, including view bobbing.
     * @param partialTicks partial ticks of the currently rendered frame.
     * @param results      the results to extract HUD elements for.
     */
    default void extractHud(final GuiGraphicsExtractor graphics, final CameraRenderState camera, final Matrix4fc projection, final float partialTicks, final List<ScanResult> results) {
    }

    /**
     * Called when a scan is complete or is canceled.
     * <p>
     * Use this to dispose internal structures to avoid memory leaks. This is
     * called after the scan is no longer being rendered, so this can be used
     * to clean up rendering data as well.
     */
    void reset();
}
