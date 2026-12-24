package dev.zn0n.tailwind.mixin.impl.scenery.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.doctor4t.wathe.compat.IrisHelper;
import dev.doctor4t.wathe.compat.SodiumShaderInterface;
import java.nio.ByteBuffer;

import dev.zn0n.tailwind.render.scenery.TrainScenery;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferUsage;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlMutableBuffer;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.irisshaders.iris.api.v0.IrisApi;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
public class ChunkRendererMixin {
    @Unique private static final TrainScenery tailwind$scenery = new TrainScenery();
    @Unique private static final ByteBuffer tailwind$offsets = BufferUtils.createByteBuffer(RenderRegion.REGION_SIZE * 16);
    @Unique private static boolean tailwind$shadowPass;

    @Unique private MultiDrawBatch tailwind$movingBatch;
    @Unique private GlMutableBuffer tailwind$uniform;
    @Unique private boolean tailwind$zeroUploaded;

    @ModifyArg(method = "fillCommandBuffer", index = 0, at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;getDataPointer(I)J"))
    private static int tailwind$locateSection(int index, @Local(argsOnly = true, name = "renderRegion") RenderRegion region) {
        if (!tailwind$scenery.moving()) return index;

        int x = region.getOriginX() + 16 * LocalSectionIndex.unpackX(index);
        int y = region.getOriginY() + 16 * LocalSectionIndex.unpackY(index);
        int z = region.getOriginZ() + 16 * LocalSectionIndex.unpackZ(index);

        tailwind$scenery.locate(x, y, z);

        int base = index * 16;

        tailwind$offsets.putFloat(base, tailwind$scenery.dx());
        tailwind$offsets.putFloat(base + 4, tailwind$scenery.dy());
        tailwind$offsets.putFloat(base + 8, tailwind$scenery.dz());

        return index;
    }

    @ModifyExpressionValue(method = "fillCommandBuffer", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataUnsafe;getSliceMask(J)I"))
    private static int tailwind$cullSection(int mask, @Local(name = "chunkX") int x, @Local(name = "chunkY") int y, @Local(name = "chunkZ") int z) {
        if (mask == 0 || !tailwind$scenery.moving()) return mask;
        return tailwind$scenery.visible(x << 4, y << 4, z << 4, tailwind$shadowPass) ? mask : 0;
    }

    @WrapOperation(method = "fillCommandBuffer", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;getVisibleFaces(IIIIII)I"))
    private static int tailwind$cullFaces(int originX, int originY, int originZ, int chunkX, int chunkY, int chunkZ, Operation<Integer> original) {
        if (tailwind$scenery.moving()) {
            originX -= Math.round(tailwind$scenery.dx());
            originY -= Math.round(tailwind$scenery.dy());
            originZ -= Math.round(tailwind$scenery.dz());
        }

        return original.call(originX, originY, originZ, chunkX, chunkY, chunkZ);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void tailwind$beginPass(ChunkRenderMatrices matrices, CommandList commandList, ChunkRenderListIterable renderLists, TerrainRenderPass renderPass, CameraTransform camera, boolean indexedRenderingEnabled, CallbackInfo ci) {
        tailwind$scenery.begin(matrices.modelView(), matrices.projection(), camera.x, camera.y, camera.z);
        tailwind$shadowPass = tailwind$scenery.moving() && IrisHelper.isIrisShaderPackInUse() && IrisApi.getInstance().isRenderingShadowPass();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;"))
    private MultiDrawBatch tailwind$selectBatch(RenderRegion region, TerrainRenderPass pass, Operation<MultiDrawBatch> original) {
        if (!tailwind$scenery.moving()) return original.call(region, pass);
        if (tailwind$movingBatch == null) tailwind$movingBatch = new MultiDrawBatch(ModelQuadFacing.COUNT * RenderRegion.REGION_SIZE + 1);

        tailwind$movingBatch.clear();
        return tailwind$movingBatch;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/gl/tessellation/GlTessellation;Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;)V"))
    private void tailwind$bindOffsets(CallbackInfo ci, @Local(name = "shader") ChunkShaderInterface shader, @Local(argsOnly = true, name = "commandList") CommandList commands) {
        if (tailwind$uniform == null) tailwind$uniform = commands.createMutableBuffer();
        if (tailwind$scenery.moving() || !tailwind$zeroUploaded) {
            tailwind$zeroUploaded = !tailwind$scenery.moving();

            if (tailwind$zeroUploaded) MemoryUtil.memSet(tailwind$offsets, 0);
            commands.uploadData(tailwind$uniform, tailwind$offsets, GlBufferUsage.STREAM_DRAW);
        }

        ((SodiumShaderInterface) shader).wathe$set(tailwind$uniform);
    }

    @Inject(method = "delete", at = @At("HEAD"))
    private void tailwind$releaseBuffers(CommandList commandList, CallbackInfo ci) {
      if (tailwind$uniform != null) commandList.deleteBuffer(tailwind$uniform);
      if (tailwind$movingBatch != null) tailwind$movingBatch.delete();
    }
}
