package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.FloatBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class OdExitRays {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   static final int RAY_COUNT = 72;
   static final float RAY_SPEED = 520.0F;
   static final float RAY_WIDTH = 6.0F;
   static final float RAY_LEN = 200.0F;
   static final float RAY_DUR = 1.2F;
   private static final float RAY_BRIGHT_SCALE = 0.8F;
   private static final int MAX_RAYS = 96;
   private static final int FLOATS_PER_VERTEX = 9;
   private static final FloatBuffer VERTICES = BufferUtils.createFloatBuffer(5184);
   private static final FloatBuffer PROJ_BUFFER = BufferUtils.createFloatBuffer(16);
   private static final String VERTEX_SOURCE = "#version 150\n\nin vec3 aPos;\nin vec3 aDir;\nin float aU;\nin float aW;\nin float aSide;\n\nuniform mat4 uProj;\nuniform vec3 uCamPos;\nuniform vec3 uCamRight;\nuniform vec3 uCamUp;\nuniform vec3 uCamForward;\n\nout float vU;\nout float vSide;\n\nvoid main() {\n    vec3 toCam = normalize(uCamPos - aPos);\n    vec3 side = cross(normalize(aDir + vec3(1.0e-6)), toCam);\n    float sl = length(side);\n    side = sl < 1.0e-5 ? vec3(0.0, 1.0, 0.0) : side / sl;\n    vec3 pos = aPos + side * (aSide * aW * 0.5);\n    vec3 rel = pos - uCamPos;\n    float depth = dot(rel, uCamForward);\n    vU = aU;\n    vSide = aSide;\n    if (depth <= 0.05) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nin float vU;\nin float vSide;\nout vec4 fragColor;\n\nuniform float uBright;\n\n// GPU occlusion: scene depth copy of the frame, so a hill in front of the burst hides the rays.\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\n\nvoid main() {\n    if (uUseDepth == 1) {\n        float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        if (gl_FragCoord.z > scene + 0.00002) {\n            discard;\n        }\n    }\n    float t = abs(vSide);\n    float soft = exp(-t * t * 3.2) * pow(max(1.0 - t * t, 0.0), 1.2);\n    float along = smoothstep(0.0, 0.05, vU) * (1.0 - smoothstep(0.55, 1.0, vU));\n    vec3 col = mix(vec3(1.0, 0.96, 0.86), vec3(1.0, 0.52, 0.18), clamp(vU, 0.0, 1.0));\n    float a = soft * along * uBright;\n    if (a < 0.002) {\n        discard;\n    }\n    fragColor = vec4(col * a, 1.0);\n}\n";
   private static int program = -1;
   private static int vao;
   private static int vbo;
   private static int attribPos = -1;
   private static int attribDir = -1;
   private static int attribU = -1;
   private static int attribW = -1;
   private static int attribSide = -1;
   private static int uProj = -1;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uBright = -1;
   private static int uDepthTex = -1;
   private static int uUseDepth = -1;
   private static int uScreen = -1;
   private static boolean failed;
   private static int occlusionDepth = -1;
   private static int occlusionWidth = 1;
   private static int occlusionHeight = 1;

   static void setOcclusionDepth(int texture, int width, int height) {
      occlusionDepth = texture;
      occlusionWidth = Math.max(1, width);
      occlusionHeight = Math.max(1, height);
   }

   private OdExitRays() {
   }

   static boolean active(float flashAge) {
      return flashAge > 0.0F && flashAge < 1.2F;
   }

   static void draw(Vec3 head, Vec3 camPos, Vector3f camRight, Vector3f camUp, Vector3f camForward, float flashAge, float worldScale) {
      if (active(flashAge) && ensureInitialized()) {
         float scale = Math.max(0.01F, Math.min(40000.0F, worldScale));
         float progress = Math.min(1.0F, flashAge / 1.2F);
         float fade = (float)Math.pow(Math.max(0.0F, 1.0F - progress), 1.5);
         if (!(fade <= 0.002F)) {
            VERTICES.clear();

            for (int i = 0; i < 72; i++) {
               float ha = hash(i * 3.1F + 1.7F);
               float hb = hash(i * 11.9F + 8.3F);
               float hc = hash(i * 5.7F + 2.9F);
               float hd = hash(i * 7.3F + 4.1F);
               float z = ha * 2.0F - 1.0F;
               float angle = hb * (float) (Math.PI * 2);
               float radius = (float)Math.sqrt(Math.max(0.0F, 1.0F - z * z));
               float dx = radius * (float)Math.cos(angle);
               float dz = radius * (float)Math.sin(angle);
               float speed = 520.0F * (0.55F + 0.9F * hc);
               float dist = speed * flashAge * scale;
               float len = 200.0F * (0.45F + 0.9F * hd) * (1.0F - 0.35F * progress) * scale;
               float sx = (float)head.x + dx * dist;
               float sy = (float)head.y + z * dist;
               float sz = (float)head.z + dz * dist;
               float ex = sx + dx * len;
               float ey = sy + z * len;
               float ez = sz + dz * len;
               float w = 6.0F * (0.45F + hd) * scale;
               float w0 = w * 0.12F;
               vertex(sx, sy, sz, dx, z, dz, 0.0F, w0, -1.0F);
               vertex(sx, sy, sz, dx, z, dz, 0.0F, w0, 1.0F);
               vertex(ex, ey, ez, dx, z, dz, 1.0F, w, -1.0F);
               vertex(ex, ey, ez, dx, z, dz, 1.0F, w, -1.0F);
               vertex(sx, sy, sz, dx, z, dz, 0.0F, w0, 1.0F);
               vertex(ex, ey, ez, dx, z, dz, 1.0F, w, 1.0F);
            }

            VERTICES.flip();
            int previousProgram = GL11.glGetInteger(35725);
            int previousVao = GL11.glGetInteger(34229);
            int previousBuffer = GL11.glGetInteger(34964);
            int previousActiveTexture = GL11.glGetInteger(34016);
            GL13.glActiveTexture(33985);
            int previousTexture1 = GL11.glGetInteger(32873);
            GL13.glActiveTexture(previousActiveTexture);

            try {
               RenderSystem.getProjectionMatrix().get(PROJ_BUFFER.clear());
               GL20.glUseProgram(program);
               GL20.glUniformMatrix4fv(uProj, false, PROJ_BUFFER);
               GL20.glUniform3f(uCamPos, (float)camPos.x, (float)camPos.y, (float)camPos.z);
               GL20.glUniform3f(uCamRight, camRight.x, camRight.y, camRight.z);
               GL20.glUniform3f(uCamUp, camUp.x, camUp.y, camUp.z);
               GL20.glUniform3f(uCamForward, camForward.x, camForward.y, camForward.z);
               GL20.glUniform1f(uBright, 32.0F * fade);
               GL20.glUniform1i(uUseDepth, occlusionDepth > 0 ? 1 : 0);
               GL20.glUniform1i(uDepthTex, 1);
               GL20.glUniform2f(uScreen, occlusionWidth, occlusionHeight);
               GL13.glActiveTexture(33985);
               GL11.glBindTexture(3553, occlusionDepth > 0 ? occlusionDepth : 0);
               GL13.glActiveTexture(33984);
               GL30.glBindVertexArray(vao);
               GL15.glBindBuffer(34962, vbo);
               GL15.glBufferData(34962, VERTICES, 35048);
               int stride = 36;
               attribute(attribPos, 3, stride, 0);
               attribute(attribDir, 3, stride, 12);
               attribute(attribU, 1, stride, 24);
               attribute(attribW, 1, stride, 28);
               attribute(attribSide, 1, stride, 32);
               GL11.glDrawArrays(4, 0, 432);
            } finally {
               GL13.glActiveTexture(33985);
               GL11.glBindTexture(3553, previousTexture1);
               GL13.glActiveTexture(previousActiveTexture);
               GL30.glBindVertexArray(previousVao);
               GL15.glBindBuffer(34962, previousBuffer);
               GL20.glUseProgram(previousProgram);
            }
         }
      }
   }

   private static void attribute(int location, int size, int stride, int offset) {
      if (location >= 0) {
         GL20.glEnableVertexAttribArray(location);
         GL20.glVertexAttribPointer(location, size, 5126, false, stride, offset);
      }
   }

   private static void vertex(float x, float y, float z, float dx, float dy, float dz, float u, float w, float side) {
      VERTICES.put(x).put(y).put(z).put(dx).put(dy).put(dz).put(u).put(w).put(side);
   }

   private static float hash(float n) {
      float s = (float)Math.sin(n * 127.1F + 311.7F) * 43758.547F;
      return s - (float)Math.floor(s);
   }

   private static boolean ensureInitialized() {
      if (program > 0) {
         return true;
      } else if (failed) {
         return false;
      } else {
         try {
            program = link(
               "#version 150\n\nin vec3 aPos;\nin vec3 aDir;\nin float aU;\nin float aW;\nin float aSide;\n\nuniform mat4 uProj;\nuniform vec3 uCamPos;\nuniform vec3 uCamRight;\nuniform vec3 uCamUp;\nuniform vec3 uCamForward;\n\nout float vU;\nout float vSide;\n\nvoid main() {\n    vec3 toCam = normalize(uCamPos - aPos);\n    vec3 side = cross(normalize(aDir + vec3(1.0e-6)), toCam);\n    float sl = length(side);\n    side = sl < 1.0e-5 ? vec3(0.0, 1.0, 0.0) : side / sl;\n    vec3 pos = aPos + side * (aSide * aW * 0.5);\n    vec3 rel = pos - uCamPos;\n    float depth = dot(rel, uCamForward);\n    vU = aU;\n    vSide = aSide;\n    if (depth <= 0.05) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n",
               "#version 150\n\nin float vU;\nin float vSide;\nout vec4 fragColor;\n\nuniform float uBright;\n\n// GPU occlusion: scene depth copy of the frame, so a hill in front of the burst hides the rays.\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\n\nvoid main() {\n    if (uUseDepth == 1) {\n        float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        if (gl_FragCoord.z > scene + 0.00002) {\n            discard;\n        }\n    }\n    float t = abs(vSide);\n    float soft = exp(-t * t * 3.2) * pow(max(1.0 - t * t, 0.0), 1.2);\n    float along = smoothstep(0.0, 0.05, vU) * (1.0 - smoothstep(0.55, 1.0, vU));\n    vec3 col = mix(vec3(1.0, 0.96, 0.86), vec3(1.0, 0.52, 0.18), clamp(vU, 0.0, 1.0));\n    float a = soft * along * uBright;\n    if (a < 0.002) {\n        discard;\n    }\n    fragColor = vec4(col * a, 1.0);\n}\n"
            );
            attribPos = GL20.glGetAttribLocation(program, "aPos");
            attribDir = GL20.glGetAttribLocation(program, "aDir");
            attribU = GL20.glGetAttribLocation(program, "aU");
            attribW = GL20.glGetAttribLocation(program, "aW");
            attribSide = GL20.glGetAttribLocation(program, "aSide");
            uProj = GL20.glGetUniformLocation(program, "uProj");
            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uBright = GL20.glGetUniformLocation(program, "uBright");
            uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
            uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
            uScreen = GL20.glGetUniformLocation(program, "uScreen");
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            LOG.info("[projectmach] od exit ray pass compiled");
            return true;
         } catch (Throwable var1) {
            failed = true;
            program = -1;
            LOG.error("[projectmach] od exit ray pass failed", var1);
            return false;
         }
      }
   }

   private static int link(String vertexSource, String fragmentSource) {
      int vs = compile(35633, vertexSource);
      int fs = compile(35632, fragmentSource);
      int shaderProgram = GL20.glCreateProgram();
      GL20.glAttachShader(shaderProgram, vs);
      GL20.glAttachShader(shaderProgram, fs);
      GL20.glLinkProgram(shaderProgram);
      if (GL20.glGetProgrami(shaderProgram, 35714) == 0) {
         throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(shaderProgram));
      } else {
         GL20.glDeleteShader(vs);
         GL20.glDeleteShader(fs);
         return shaderProgram;
      }
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }
}
