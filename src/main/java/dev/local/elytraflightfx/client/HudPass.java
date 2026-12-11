package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderInstance;

public final class HudPass {
   public static void begin() {
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
   }

   public static void bind(ShaderInstance shader) {
      RenderSystem.setShader(() -> shader);
      begin();
   }

   private HudPass() {
   }
}
