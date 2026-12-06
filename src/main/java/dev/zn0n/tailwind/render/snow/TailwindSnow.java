package dev.zn0n.tailwind.render.snow;

import dev.doctor4t.wathe.Wathe;
import dev.doctor4t.wathe.cca.MapVariablesWorldComponent;
import dev.doctor4t.wathe.client.WatheClient;
import dev.doctor4t.wathe.index.WatheParticles;
import dev.zn0n.tailwind.Tailwind;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;

public class TailwindSnow {
    private static final RenderLayer LAYER = RenderLayer.getEntityTranslucent(Tailwind.tex("environment", "train_snow"));
    private static final RenderLayer DEBUG_LAYER = RenderLayer.getEntityTranslucent(Tailwind.tex("environment", "debug_train_snow"));
    private static final int MAX_LAYERS = 12;
    private static final int SEGMENT_LENGTH = 4;
    private static final double TILE_SIZE = 16.0;
    private static final double END_FADE = 8.0;
    private static final double RIBBON_FALL_SPEED = 0.08;
    private static final RibbonPhase[][] RIBBON_PHASES = createRibbonPhases();

    private static ClientWorld activeWorld;
    private static float previousOutdoorBlend;
    private static float outdoorBlend;
    private static float spawnRemainder;

    private record RibbonPhase(double u, double v, double speedScale) {}

    private static RibbonPhase[][] createRibbonPhases() {
        java.util.Random random = new java.util.Random(0x5A0F12L);
        RibbonPhase[][] phases = new RibbonPhase[MAX_LAYERS * 2][3];

        for (RibbonPhase[] layer : phases) {
            for (int face = 0; face < layer.length; face++)
                layer[face] = new RibbonPhase(random.nextDouble(), random.nextDouble(), 0.9 + random.nextDouble() * 0.2);
        }

        return phases;
    }

    public static void reset() {
        activeWorld = null;
        spawnRemainder = 0.0f;
    }

    public static void tick(ClientWorld world) {
        if (Tailwind.CONFIG.snow.useWatheSnow()) return;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null || player.getWorld() != world || Tailwind.CONFIG.snow.noSnow() || WatheClient.gameComponent == null || !WatheClient.isTrainMoving() || !WatheClient.getTrainComponent().isSnowing()) {
            reset();
            return;
        }

        boolean outside = Wathe.isSkyVisibleAdjacent(player);
        if (activeWorld != world) {
            activeWorld = world;
            spawnRemainder = 0.0f;
            outdoorBlend = outside ? 1.0f : 0.0f;
        }

        previousOutdoorBlend = outdoorBlend;
        float step = 1.0f / Math.max(1, Tailwind.CONFIG.snow.transitionTicks());
        outdoorBlend = MathHelper.clamp(outdoorBlend + (outside ? step : -step), 0.0f, 1.0f);

        float rate = MathHelper.lerp(outdoorBlend, Tailwind.CONFIG.snow.insideParticlesPerTick(), Tailwind.CONFIG.snow.outsideParticlesPerTick());
        float budget = MathHelper.clamp(rate, 0.0f, 200.0f) + spawnRemainder;
        int count = (int) budget;
        spawnRemainder = budget - count;
        if (count > 0) spawnParticles(world, player, count);
    }

    private static void spawnParticles(ClientWorld world, ClientPlayerEntity player, int count) {
        Random random = player.getRandom();
        Vec3d movement = player.getMovement();
        double sourceX = player.getX() - Tailwind.CONFIG.snow.particleLead() + movement.x;
        double sourceY = player.getY() + movement.y;
        double sourceZ = player.getZ() + movement.z;
        double velocityX = Tailwind.CONFIG.snow.particleSpeed() + movement.x;
        double radius = Tailwind.CONFIG.snow.particleRadius();
        BlockPos.Mutable sample = new BlockPos.Mutable();

        for (int i = 0; i < count; i++) {
            double x = sourceX + random.nextFloat();
            double y = sourceY + (random.nextFloat() * 2.0 - 1.0) * radius;
            double z = sourceZ + (random.nextFloat() * 2.0 - 1.0) * radius;
            sample.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
            if (world.isSkyVisible(sample)) world.addParticle(WatheParticles.SNOWFLAKE, x, y, z, velocityX, movement.y, movement.z);
        }
    }

    public static void render(WorldRenderContext context) {
        if (Tailwind.CONFIG.snow.useWatheSnow()) return;
        if (Tailwind.CONFIG.snow.noSnow() || !Tailwind.CONFIG.snow.ribbons() || activeWorld != context.world()) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        MapVariablesWorldComponent map = MapVariablesWorldComponent.KEY.get(context.world());
        Box resetArea = map.getResetTemplateArea().offset(Vec3d.of(map.getResetPasteOffset()));
        double padding = Math.max(0.0, Tailwind.CONFIG.snow.hullPadding());
        Box hull = new Box(resetArea.minX - padding, resetArea.minY, resetArea.minZ - padding, resetArea.maxX + 1.0 + padding, resetArea.maxY + 1.0 + padding, resetArea.maxZ + 1.0 + padding);

        Vec3d camera = context.camera().getPos();
        double range = Math.max(8, Tailwind.CONFIG.snow.ribbonRange());
        double minX = Math.max(hull.minX, camera.x - range);
        double maxX = Math.min(hull.maxX, camera.x + range);
        if (maxX <= minX || camera.z < hull.minZ - range || camera.z > hull.maxZ + range) return;

        float delta = context.tickCounter().getTickDelta(false);
        double tick = context.world().getTime() + (double) delta;
        float inside = 1.0f - MathHelper.lerp(delta, previousOutdoorBlend, outdoorBlend);
        VertexConsumer vertices = Tailwind.CONFIG.snow.showSnowRibbonDebugTexture() ? consumers.getBuffer(DEBUG_LAYER) : consumers.getBuffer(LAYER);
        MatrixStack.Entry pose = matrices.peek();

        drawStack(vertices, pose, camera, hull, minX, maxX, tick, Tailwind.CONFIG.snow.outsideLayers(), Tailwind.CONFIG.snow.outsideDistance(), Tailwind.CONFIG.snow.outsideSpacing(), Tailwind.CONFIG.snow.ribbonOpacity(), MAX_LAYERS, 4);
        drawStack(vertices, pose, camera, hull, minX, maxX, tick, Tailwind.CONFIG.snow.insideLayers(), Tailwind.CONFIG.snow.insideDistance(), Tailwind.CONFIG.snow.insideSpacing(), inside * Tailwind.CONFIG.snow.ribbonOpacity(), 0, 0);
    }

    private static void drawStack(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, Box hull, double minX, double maxX, double tick, int layers, double firstDistance, double spacing, float opacity, int phaseStart, double sidePadding) {
        if (opacity < 0.01f) return;

        for (int layer = Math.min(layers, MAX_LAYERS) - 1; layer >= 0; layer--) {
            double distance = firstDistance + layer * spacing;

            double minY = hull.minY - sidePadding;
            double maxY = hull.maxY + sidePadding + distance;

            double minZ = hull.minZ - distance;
            double maxZ = hull.maxZ + distance;

            RibbonPhase[] phases = RIBBON_PHASES[phaseStart + layer];

            drawRibbon(vertices, pose, camera, minX, maxX, tick, minY, minZ, maxY, minZ, opacity, phases[0], -1);
            drawRibbon(vertices, pose, camera, minX, maxX, tick, minY, maxZ, maxY, maxZ, opacity, phases[1], 1);
            drawRibbon(vertices, pose, camera, minX, maxX, tick, maxY, minZ, maxY, maxZ, opacity, phases[2], 0);
        }
    }

    private static void drawRibbon(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, double minX, double maxX, double tick, double y0, double z0, double y1, double z1, float opacity, RibbonPhase phase, int side) {
        double speed = Tailwind.CONFIG.snow.ribbonSpeed() * phase.speedScale();
        double uOrigin = (minX - tick * speed) / TILE_SIZE + phase.u();
        uOrigin -= Math.floor(uOrigin);

        double crossSpan = Math.hypot(y1 - y0, z1 - z0);
        if (crossSpan <= 0.0) return;

        double vOrigin = phase.v();
        if (side != 0) vOrigin -= tick * RIBBON_FALL_SPEED * phase.speedScale() / TILE_SIZE;
        vOrigin -= Math.floor(vOrigin);

        float v0 = (float) (vOrigin + crossSpan / TILE_SIZE);
        float v1 = (float) vOrigin;
        double x = minX;
        while (x < maxX) {
            double next = Math.min(maxX, (Math.floor(x / SEGMENT_LENGTH) + 1.0) * SEGMENT_LENGTH);

            float u0 = (float) (uOrigin + (x - minX) / TILE_SIZE);
            float u1 = (float) (uOrigin + (next - minX) / TILE_SIZE);

            int alpha0 = edgeAlpha(x, minX, maxX, opacity);
            int alpha1 = edgeAlpha(next, minX, maxX, opacity);

            vertex(vertices, pose, camera, x, y0, z0, u0, v0, alpha0, side);
            vertex(vertices, pose, camera, next, y0, z0, u1, v0, alpha1, side);
            vertex(vertices, pose, camera, next, y1, z1, u1, v1, alpha1, side);
            vertex(vertices, pose, camera, x, y1, z1, u0, v1, alpha0, side);

            x = next;
        }
    }

    private static int edgeAlpha(double x, double minX, double maxX, float opacity) {
        double edge = Math.min(x - minX, maxX - x);
        return (int) (255.0 * opacity * MathHelper.clamp(edge / END_FADE, 0.0, 1.0));
    }

    private static void vertex(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, double x, double y, double z, float u, float v, int alpha, int side) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        vertices.vertex(pose.getPositionMatrix(), (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z))
                .color(255, 255, 255, alpha)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(Tailwind.CONFIG.snow.emissiveSnowRibbons() ? LightmapTextureManager.MAX_LIGHT_COORDINATE : LightmapTextureManager.pack(activeWorld.getLightLevel(LightType.BLOCK, pos), Math.max(10, activeWorld.getLightLevel(LightType.SKY, pos))))
                .normal(pose, 0.0f, side == 0 ? 1.0f : 0.0f, side);
    }
}