/* SPDX-License-Identifier: MIT */

package li.cil.scannable.client;

import com.mojang.blaze3d.vertex.PoseStack;
import li.cil.scannable.api.scanning.ScanResult;
import li.cil.scannable.api.scanning.ScanResultProvider;
import li.cil.scannable.api.scanning.ScannerModule;
import li.cil.scannable.client.renderer.LevelProjection;
import li.cil.scannable.client.renderer.ScannerRenderer;
import li.cil.scannable.common.config.ServerConfig;
import li.cil.scannable.common.item.ScannerModuleItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.BiConsumer;

public final class ScanManager {
    // The number of ticks over which to compute scan results. Which is at the
    // same time the use time of the scanner item.
    public static final int SCAN_COMPUTE_DURATION = 40;
    // Initial radius of the scan wave.
    private static final int SCAN_INITIAL_RADIUS = 10;
    // Scan wave growth time offset to avoid super slow start speed.
    private static final int SCAN_TIME_OFFSET = 200;
    // How long the ping takes to reach the end of the visible area.
    private static final int SCAN_GROWTH_DURATION = 2000;
    // Reference render distance the above constants are relative to.
    private static final int REFERENCE_RENDER_DISTANCE = 12;

    // --------------------------------------------------------------------- //

    private static float computeTargetRadius() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f;
    }

    public static int computeScanGrowthDuration() {
        return SCAN_GROWTH_DURATION * Minecraft.getInstance().options.renderDistance().get() / REFERENCE_RENDER_DISTANCE;
    }

    public static float computeRadius(final long start, final float duration) {
        // Scan wave speeds up exponentially. To avoid the initial speed being
        // near zero due to that we offset the time and adjust the remaining
        // parameters accordingly. Base equation is:
        //   r = a + (t + b)^2 * c
        // with r := 0 and target radius and t := 0 and target time this yields:
        //   c = r1/((t1 + b)^2 - b*b)
        //   a = -r1*b*b/((t1 + b)^2 - b*b)

        final float r1 = computeTargetRadius();
        final float t1 = duration;
        final float b = SCAN_TIME_OFFSET;
        final float n = 1f / ((t1 + b) * (t1 + b) - b * b);
        final float a = -r1 * b * b * n;
        final float c = r1 * n;

        final float t = System.currentTimeMillis() - start;

        return SCAN_INITIAL_RADIUS + a + (t + b) * (t + b) * c;
    }

    // --------------------------------------------------------------------- //

    // List of providers currently used to scan.
    private static final Set<ScanResultProvider> collectingProviders = new HashSet<>();
    // List for collecting results during an active scan.
    private static final Map<ScanResultProvider, List<ScanResult>> collectingResults = new HashMap<>();

    // Results get copied from the collectingResults list in here when a scan
    // completes. This is to avoid clearing active results by *starting* a scan.
    private static final Map<ScanResultProvider, List<ScanResult>> pendingResults = new HashMap<>();
    private static final Map<ScanResultProvider, List<ScanResult>> renderingResults = new HashMap<>();
    // Temporary, re-used list to collect visible results each frame.
    private static final List<ScanResult> renderingList = new ArrayList<>();

    private static int scanningTicks = -1;
    private static long currentStart = -1;
    @Nullable private static Level lastScanLevel;
    @Nullable private static Vec3 lastScanCenter;

    // --------------------------------------------------------------------- //

    public static void beginScan(final Player player, final List<ItemStack> stacks) {
        cancelScan();

        float scanRadius = ServerConfig.baseScanRadius;

        final List<ScannerModule> modules = new ArrayList<>();
        for (final ItemStack stack : stacks) {
            final Optional<ScannerModule> module = ScannerModuleItem.getModule(stack);
            module.ifPresent(modules::add);
        }
        for (final ScannerModule module : modules) {
            final ScanResultProvider provider = module.getResultProvider();
            if (provider != null) {
                collectingProviders.add(provider);
            }

            scanRadius = module.adjustGlobalRange(scanRadius);
        }

        if (collectingProviders.isEmpty()) {
            return;
        }

        lastScanLevel = player.level();

        final Vec3 center = player.position();
        for (final ScanResultProvider provider : collectingProviders) {
            provider.initialize(player, stacks, center, scanRadius, SCAN_COMPUTE_DURATION);
        }
    }

    public static void updateScan(final Entity entity, final boolean finish) {
        final int remaining = SCAN_COMPUTE_DURATION - scanningTicks;

        if (!finish) {
            if (remaining <= 0) {
                return;
            }

            for (final ScanResultProvider provider : collectingProviders) {
                provider.computeScanResults();
            }

            ++scanningTicks;

            return;
        }

        for (int i = 0; i < remaining; i++) {
            for (final ScanResultProvider provider : collectingProviders) {
                provider.computeScanResults();
            }
        }

        for (final ScanResultProvider provider : collectingProviders) {
            provider.collectScanResults(entity.level(), result -> collectingResults.computeIfAbsent(provider, p -> new ArrayList<>()).add(result));
            provider.reset();
        }

        clear();

        lastScanLevel = entity.level();
        lastScanCenter = Objects.requireNonNull(entity.position());
        currentStart = System.currentTimeMillis();

        pendingResults.putAll(collectingResults);
        pendingResults.values().forEach(list -> list.sort(Comparator.comparing(result -> -lastScanCenter.distanceTo(result.getPosition()))));

        ScannerRenderer.INSTANCE.ping(lastScanCenter);

        cancelScan();
    }

    public static void cancelScan() {
        collectingProviders.forEach(ScanResultProvider::reset);
        collectingProviders.clear();
        collectingResults.clear();
        scanningTicks = 0;
    }

    @SuppressWarnings("PMD.CompareObjectsWithEquals")
    public static void tick() {
        if (lastScanLevel != null && lastScanLevel != Minecraft.getInstance().level) {
            cancelScan();
            clear();
            return;
        }

        if (lastScanCenter == null || currentStart < 0) {
            return;
        }

        removeInvalidResults();

        if (ServerConfig.scanStayDuration < (int) (System.currentTimeMillis() - currentStart)) {
            pendingResults.forEach((provider, results) -> results.forEach(ScanResult::close));
            pendingResults.clear();
            synchronized (renderingResults) {
                if (!renderingResults.isEmpty()) {
                    for (final Iterator<Map.Entry<ScanResultProvider, List<ScanResult>>> iterator = renderingResults.entrySet().iterator(); iterator.hasNext(); ) {
                        final Map.Entry<ScanResultProvider, List<ScanResult>> entry = iterator.next();
                        final List<ScanResult> list = entry.getValue();
                        for (int i = Mth.ceil(list.size() * 0.5f); i > 0; i--) {
                            list.remove(list.size() - 1).close();
                        }
                        if (list.isEmpty()) {
                            iterator.remove();
                        }
                    }
                }

                if (renderingResults.isEmpty()) {
                    clear();
                }
            }
            return;
        }

        if (pendingResults.isEmpty()) {
            return;
        }

        final float radius = computeRadius(currentStart, computeScanGrowthDuration());
        final float sqRadius = radius * radius;

        final Iterator<Map.Entry<ScanResultProvider, List<ScanResult>>> iterator = pendingResults.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<ScanResultProvider, List<ScanResult>> entry = iterator.next();
            final ScanResultProvider provider = entry.getKey();
            final List<ScanResult> results = entry.getValue();

            while (!results.isEmpty()) {
                final int index = results.size() - 1;
                final Vec3 position = results.get(index).getPosition();
                if (lastScanCenter.distanceToSqr(position) <= sqRadius) {
                    final ScanResult result = results.remove(index);
                    if (!result.isValid()) {
                        result.close();
                        continue;
                    }
                    synchronized (renderingResults) {
                        renderingResults.computeIfAbsent(provider, p -> new ArrayList<>()).add(result);
                    }
                } else {
                    break; // List is sorted, so nothing else is in range.
                }
            }

            if (results.isEmpty()) {
                iterator.remove();
            }
        }
    }

    public static void renderLevel(final CameraRenderState camera, final float partialTick) {
        synchronized (renderingResults) {
            if (renderingResults.isEmpty()) {
                return;
            }

            final PoseStack poseStack = new PoseStack();
            poseStack.last().pose().set(camera.viewRotationMatrix);
            poseStack.translate(-camera.pos.x, -camera.pos.y, -camera.pos.z);
            forEachVisible(camera, (provider, results) -> provider.renderLevel(poseStack, camera, partialTick, results));
        }
    }

    public static void extractHud(final GuiGraphicsExtractor graphics, final float partialTick) {
        final CameraRenderState camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        synchronized (renderingResults) {
            if (renderingResults.isEmpty()) {
                return;
            }

            final Matrix4f projection = LevelProjection.compute(camera);
            forEachVisible(camera, (provider, results) -> provider.extractHud(graphics, camera, projection, partialTick, results));
        }
    }

    private static void forEachVisible(final CameraRenderState camera, final BiConsumer<ScanResultProvider, List<ScanResult>> consumer) {
        // We render all results in batches, grouped by their provider.
        // This allows providers to do more optimized rendering, in e.g.
        // setting up the render state once before rendering all visuals.
        try {
            for (final Map.Entry<ScanResultProvider, List<ScanResult>> entry : renderingResults.entrySet()) {
                // Quick and dirty frustum culling.
                for (final ScanResult result : entry.getValue()) {
                    final AABB bounds = result.getRenderBounds();
                    if (bounds == null || camera.cullFrustum.isVisible(bounds)) {
                        renderingList.add(result);
                    }
                }

                if (!renderingList.isEmpty()) {
                    consumer.accept(entry.getKey(), renderingList);
                    renderingList.clear();
                }
            }
        } finally {
            renderingList.clear();
        }
    }

    // --------------------------------------------------------------------- //

    private static void clear() {
        pendingResults.clear();

        synchronized (renderingResults) {
            renderingResults.forEach((provider, results) -> {
                provider.reset();
                results.forEach(ScanResult::close);
            });
            renderingResults.clear();
        }

        lastScanLevel = null;
        lastScanCenter = null;
        currentStart = -1;
    }

    private static void removeInvalidResults() {
        synchronized (renderingResults) {
            renderingResults.values().removeIf(results -> {
                results.removeIf(result -> {
                    if (result.isValid()) {
                        return false;
                    }
                    result.close();
                    return true;
                });
                return results.isEmpty();
            });
        }
    }
}
