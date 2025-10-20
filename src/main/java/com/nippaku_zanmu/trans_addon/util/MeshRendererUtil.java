package com.nippaku_zanmu.trans_addon.util;

import com.mojang.blaze3d.textures.GpuTextureView;
import meteordevelopment.meteorclient.renderer.MeshRenderer;

public interface MeshRendererUtil {
    MeshRenderer sampler(MeshRenderer meshRenderer, String name, GpuTextureView gpuTextureView);
}
