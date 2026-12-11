package dev.local.elytraflightfx.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

final class EffectShaders {
   private static final String DESKTOP_VERSION = "#version 150\n";
   private static final String ES_VERSION = "#version 300 es\nprecision highp float;\nprecision highp int;\n";

   private EffectShaders() {
   }

   static void setSource(int shader, String source) {
      String version = GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION);
      GL20.glShaderSource(shader, sourceForBackend(source, version));
   }

   static String sourceForBackend(String source, String version) {
      if (version != null && version.contains("GLSL ES")) {
         String code = source.stripLeading();
         if (code.startsWith(DESKTOP_VERSION)) {
            return ES_VERSION + code.substring(DESKTOP_VERSION.length());
         }
      }
      return source;
   }
}
