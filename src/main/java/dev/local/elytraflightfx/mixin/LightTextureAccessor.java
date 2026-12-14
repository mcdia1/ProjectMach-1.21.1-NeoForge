package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the vanilla 16x16 light lookup on the render thread, never the scene framebuffer. */
@Mixin(LightTexture.class)
public interface LightTextureAccessor {
   @Accessor(value = "lightPixels", remap = false)
   NativeImage projectmach$lightPixels();
}
