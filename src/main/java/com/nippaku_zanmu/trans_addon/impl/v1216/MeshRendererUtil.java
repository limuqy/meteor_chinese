package com.nippaku_zanmu.trans_addon.impl.v1216;

import com.mojang.blaze3d.textures.GpuTextureView;
import meteordevelopment.meteorclient.renderer.MeshRenderer;

public class MeshRendererUtil implements com.nippaku_zanmu.trans_addon.util.MeshRendererUtil {
    @Override
    public MeshRenderer sampler(MeshRenderer meshRenderer, String name, GpuTextureView gpuTextureView) {
        return meshRenderer.sampler(name, gpuTextureView);
    }
}
