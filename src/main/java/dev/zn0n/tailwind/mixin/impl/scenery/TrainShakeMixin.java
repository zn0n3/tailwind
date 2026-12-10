package dev.zn0n.tailwind.mixin.impl.scenery;

import dev.doctor4t.wathe.Wathe;
import dev.doctor4t.wathe.WatheConfig;
import dev.doctor4t.wathe.client.WatheClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.PerlinNoiseSampler;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** @author rezelyn */
@Mixin(GameRenderer.class)
public class TrainShakeMixin {
    @Unique private final PerlinNoiseSampler tailwind$wind = new PerlinNoiseSampler(Random.create());

    @Unique private float tailwind$outdoorBlend; // 0 = indoors, 1 = outdoors
    @Unique private float tailwind$windBlend; // 0 = not exposed to wind, 1 = exposed to wind
    @Unique private long tailwind$lastFrameNanos;
    @Unique private double tailwind$currentShakePhase;

    @ModifyArg(method = "renderWorld", index = 5, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lnet/minecraft/client/render/LightmapTextureManager;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private Matrix4f tailwind$shakeWorld(Matrix4f view) {
        var client = MinecraftClient.getInstance();
        var player = client.player;

        if (WatheConfig.disableScreenShake || !WatheClient.isTrainMoving() || player == null || WatheClient.moodComponent == null) {
            tailwind$outdoorBlend = 0;
            tailwind$windBlend = 0;
            tailwind$lastFrameNanos = 0;
            tailwind$currentShakePhase = 0;
            return view;
        }

        boolean isOutdoor = Wathe.isSkyVisibleAdjacent(player);
        boolean isInWind = isOutdoor && Wathe.isExposedToWind(player);

        long now = System.nanoTime();
        boolean firstFrame = tailwind$lastFrameNanos == 0;
        float elapsedSeconds = firstFrame ? 0 : (float) Math.min((now - tailwind$lastFrameNanos) / 1_000_000_000.0, 0.25);
        tailwind$lastFrameNanos = now;

        if (firstFrame) {
            tailwind$outdoorBlend = isOutdoor ? 1 : 0;
        } else {
            float outdoorTarget = isOutdoor ? 1 : 0;
            float windTarget = isInWind ? 1 : 0;
            tailwind$outdoorBlend = tailwind$approach(tailwind$outdoorBlend, outdoorTarget, elapsedSeconds, 0.25f);
            tailwind$windBlend = tailwind$approach(tailwind$windBlend, windTarget, elapsedSeconds, 0.45f);
        }

        float delta = client.getRenderTickCounter().getTickDelta(false);
        float phaseSpeed = 0.5f + 0.5f * tailwind$outdoorBlend;

        if (firstFrame) {
            tailwind$currentShakePhase = (player.age + delta) * phaseSpeed;
        } else {
            tailwind$currentShakePhase += elapsedSeconds * 20.0 * phaseSpeed;
        }

        Matrix4f shaken = new Matrix4f();
        if (tailwind$windBlend > 0) {
            float t = (player.getWorld().getTime() % 24000 + delta) / 0.2f;
            float pitch = (float) Math.toRadians(client.gameRenderer.getCamera().getPitch());
            float pitchOffset = (float) Math.toRadians(0.9 * tailwind$wind.sample(t, -10, 0) * tailwind$windBlend);
            float yawOffset = (float) Math.toRadians(0.9 * tailwind$wind.sample(t, 10, 0) * tailwind$windBlend);
            shaken.rotateX(pitch + pitchOffset).rotateY(yawOffset).rotateX(-pitch);
        }

        double phase = tailwind$currentShakePhase;
        float intensity = MathHelper.lerp(tailwind$outdoorBlend, 0.25f, 1f) + 0.5f * tailwind$windBlend;
        float moodScale = (2 - WatheClient.moodComponent.getMood()) * 2.5f;
        float amplitude = 0.01f * moodScale * intensity;

        return shaken.mul(view).translate(0, (float) -Math.sin(phase) * amplitude / 2, (float) -Math.cos(phase) * amplitude);
    }

    @Unique
    private static float tailwind$approach(float current, float target, float elapsedSeconds, float transitionSeconds) {
        float next = MathHelper.lerp((float) (1 - Math.exp(-elapsedSeconds / transitionSeconds)), current, target);
        return Math.abs(target - next) < 0.01f ? target : next;
    }
}
