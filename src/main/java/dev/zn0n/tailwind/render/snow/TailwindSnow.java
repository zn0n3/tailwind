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
    private static final int MAX_LAYERS = 12;
    private static final int SEGMENT_LENGTH = 4;
    private static final double NOSE_LENGTH = 12.0;
    private static final double END_FADE = 8.0;
    private static final double RIBBON_FALL_SPEED = 0.08;
    private static final double ROOF_DROP = 0.75;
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
        double minX = Math.max(hull.minX - NOSE_LENGTH, camera.x - range);
        double maxX = Math.min(hull.maxX + NOSE_LENGTH, camera.x + range);
        if (maxX <= minX || camera.z < hull.minZ - range || camera.z > hull.maxZ + range) return;

        float delta = context.tickCounter().getTickDelta(false);
        double tick = context.world().getTime() + (double) delta;
        float inside = 1.0f - MathHelper.lerp(delta, previousOutdoorBlend, outdoorBlend);
        VertexConsumer vertices = consumers.getBuffer(LAYER);
        MatrixStack.Entry pose = matrices.peek();

        drawStack(vertices, pose, camera, hull, minX, maxX, tick, Tailwind.CONFIG.snow.outsideLayers(), Tailwind.CONFIG.snow.outsideDistance(), Tailwind.CONFIG.snow.outsideSpacing(), Tailwind.CONFIG.snow.ribbonOpacity(), MAX_LAYERS, 4);
        drawStack(vertices, pose, camera, hull, minX, maxX, tick, Tailwind.CONFIG.snow.insideLayers(), Tailwind.CONFIG.snow.insideDistance(), Tailwind.CONFIG.snow.insideSpacing(), inside * Tailwind.CONFIG.snow.ribbonOpacity(), 0, 0);
    }

    private static void drawStack(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, Box hull, double minX, double maxX, double tick, int layers, double firstDistance, double spacing, float opacity, int phaseStart, double sidePadding) {
        if (opacity < 0.01f) return;

        for (int layer = Math.min(layers, MAX_LAYERS) - 1; layer >= 0; layer--) {
            double distance = firstDistance + layer * spacing;
            RibbonPhase[] phases = RIBBON_PHASES[phaseStart + layer];
            drawRibbon(vertices, pose, camera, hull, minX, maxX, tick, distance, opacity, phases[0], -1, sidePadding);
            drawRibbon(vertices, pose, camera, hull, minX, maxX, tick, distance, opacity, phases[1], 1, sidePadding);
            drawRibbon(vertices, pose, camera, hull, minX, maxX, tick, distance, opacity, phases[2], 0, sidePadding);
        }
    }

    private static void drawRibbon(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, Box hull, double minX, double maxX, double tick, double distance, float opacity, RibbonPhase phase, int side, double sidePadding) {
        double speed = Tailwind.CONFIG.snow.ribbonSpeed() * phase.speedScale();
        double uOrigin = minX / 16 - tick * speed / 16 + phase.u();
        uOrigin -= Math.floor(uOrigin);

        double baseSpan = side == 0 ? hull.maxZ - hull.minZ : hull.maxY - hull.minY;
        double crossSpan = baseSpan + 2.0 * sidePadding;
        double repeatsAcross = 2.0 * crossSpan / Math.max(1.0, baseSpan);

        double vOrigin = side == 0 ? phase.v() : phase.v() - tick * RIBBON_FALL_SPEED * phase.speedScale() * repeatsAcross / crossSpan;
        vOrigin -= Math.floor(vOrigin);

        float topV = (float) vOrigin;
        float bottomV = (float) (vOrigin + repeatsAcross);

        double x = minX;
        while (x < maxX) {
            double next = Math.min(maxX, (Math.floor(x / SEGMENT_LENGTH) + 1.0) * SEGMENT_LENGTH);
            float u = (float) (uOrigin + (x - minX) / 16);
            float nextU = (float) (uOrigin + (next - minX) / 16);
            int alpha = edgeAlpha(x, minX, maxX, opacity);
            int nextAlpha = edgeAlpha(next, minX, maxX, opacity);

            vertex(vertices, pose, camera, hull, x, distance, side, false, u, bottomV, alpha, sidePadding);
            vertex(vertices, pose, camera, hull, next, distance, side, false, nextU, bottomV, nextAlpha, sidePadding);
            vertex(vertices, pose, camera, hull, next, distance, side, true, nextU, topV, nextAlpha, sidePadding);
            vertex(vertices, pose, camera, hull, x, distance, side, true, u, topV, alpha, sidePadding);
            x = next;
        }
    }

    private static int edgeAlpha(double x, double minX, double maxX, float opacity) {
        double edge = Math.min(x - minX, maxX - x);
        return (int) (255.0 * opacity * MathHelper.clamp(edge / END_FADE, 0.0, 1.0));
    }

    private static void vertex(VertexConsumer vertices, MatrixStack.Entry pose, Vec3d camera, Box hull, double x, double distance, int side, boolean farEdge, float u, float v, int alpha, double sidePadding) {
        double y;
        double z;
        if (side == 0) {
            y = hull.maxY + distance + (farEdge ? ROOF_DROP : 0.0);
            z = farEdge ? hull.maxZ : hull.minZ;
        } else {
            y = farEdge ? hull.maxY + sidePadding : hull.minY - sidePadding;
            double wall = side < 0 ? hull.minZ : hull.maxZ;
            z = wall + side * distance;
        }

        BlockPos pos = BlockPos.ofFloored(x, y, z);
        vertices.vertex(pose.getPositionMatrix(), (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z))
                .color(255, 255, 255, alpha)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.pack(activeWorld.getLightLevel(LightType.BLOCK, pos), Math.max(10, activeWorld.getLightLevel(LightType.SKY, pos))))
                .normal(pose, 0.0f, side == 0 ? 1.0f : 0.0f, side);
    }
}