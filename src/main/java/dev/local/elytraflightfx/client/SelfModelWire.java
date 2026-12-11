package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class SelfModelWire implements MultiBufferSource {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final float DISSOLVE_START = 0.0F;
   private static final float DISSOLVE_END = 0.85F;
   private static final int OP_VERTEX = 1;
   private static final int OP_COLOR = 2;
   private static final int OP_UV = 3;
   private static final int OP_OVERLAY = 4;
   private static final int OP_UV2 = 5;
   private static final int OP_NORMAL = 6;
   private static final int OP_END = 7;
   private static final int MAX_CALLS = 36;
   private static final int LINE_STRIDE_FLOATS = 4;
   private static final int MAX_LINE_FLOATS = 1048576;
   private static final String WIRE_VERTEX_SOURCE = "#version 150\n\nin vec4 aPos;         // camera space position, w = height along the body 0..1\n\nuniform mat4 uProj;\n\nout float vHeight;\n\nvoid main() {\n    vHeight = aPos.w;\n    // Minecraft's entity vertices are already in view space (the level pose stack carries the\n    // camera rotation), so the projection alone puts the lines where the body was drawn.\n    if (aPos.z > -0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    gl_Position = uProj * vec4(aPos.xyz, 1.0);\n}\n";
   private static final String WIRE_FRAGMENT_SOURCE = "#version 150\n\nin float vHeight;\nout vec4 fragColor;\n\nuniform float uProgress;\nuniform float uTime;\n\nvoid main() {\n    // Same sweep / pulse / fade shape as the foot thruster's wire material, swept from the soles\n    // up the body instead of from the back of the pack to its nozzle end. The window is only 1.5 s,\n    // so the front has to cross the whole body inside it.\n    float front = clamp(vHeight, 0.0, 1.0);\n    float lit = smoothstep(front - 0.25, front + 0.05, uProgress * 1.45);\n    float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vHeight * 4.0);\n    float appear = smoothstep(0.0, 0.15, uProgress);\n    float fade = 1.0 - smoothstep(0.72, 0.98, uProgress);\n    vec3 wire = vec3(0.35, 0.75, 1.0);\n    fragColor = vec4(wire * lit * pulse * appear * fade * (1.4 + 1.6 * uProgress), 1.0);\n}\n";
   private static final List<SelfModelWire.Capture> CAPTURES = new ArrayList<>();
   private static FloatBuffer lineData = BufferUtils.createFloatBuffer(4096);
   private static boolean open;
   private static float progress;
   private static final Matrix4f worldToView = new Matrix4f();
   private static Quaternionf worldToModel;
   private static final Vector3f upAxis = new Vector3f(0.0F, 1.0F, 0.0F);
   private static double originX;
   private static double originY;
   private static double originZ;
   private static int primitives;
   private static int primitivesKept;
   private static long lastLogNanos;
   private static final Vector3f scratch = new Vector3f();
   private static int program = -1;
   private static boolean glFailed;
   private static int vao;
   private static int vbo;
   private static int attribPos = -1;
   private static int uniProj = -1;
   private static int uniProgress = -1;
   private static int uniTime = -1;
   private static final FloatBuffer projBuffer = BufferUtils.createFloatBuffer(16);
   private final MultiBufferSource delegate;

   private SelfModelWire(MultiBufferSource delegate) {
      this.delegate = delegate;
   }

   static void begin(float progress, Matrix4f modelViewMatrix, Quaternionf worldToModel, Vector3f modelUp, double ox, double oy, double oz) {
      SelfModelWire.progress = Mth.clamp(progress, 0.0F, 1.0F);
      worldToView.set(modelViewMatrix);
      SelfModelWire.worldToModel = worldToModel;
      upAxis.set(modelUp == null ? new Vector3f(0.0F, 1.0F, 0.0F) : modelUp);
      originX = ox;
      originY = oy;
      originZ = oz;
      lineData.clear();
      CAPTURES.clear();
      primitives = 0;
      primitivesKept = 0;
      open = true;
   }

   static MultiBufferSource wrap(MultiBufferSource delegate) {
      return (MultiBufferSource)(open ? new SelfModelWire(delegate) : delegate);
   }

   static void endCapture() {
      for (int i = 0; i < CAPTURES.size(); i++) {
         CAPTURES.get(i).flush();
      }

      CAPTURES.clear();
      open = false;
   }

   static boolean hasGeometry() {
      return lineData.position() >= 8;
   }

   public VertexConsumer getBuffer(RenderType type) {
      if (!open) {
         return this.delegate.getBuffer(type);
      } else {
         if (!CAPTURES.isEmpty()) {
            Capture previous = CAPTURES.getLast();
            if (previous.vertices == previous.primitiveSize) {
               previous.flush();
            }
         }
         SelfModelWire.Capture capture = new SelfModelWire.Capture(this.delegate.getBuffer(type), type.mode());
         CAPTURES.add(capture);
         return capture;
      }
   }

   private static boolean ensureLineData(int floats) {
      if (lineData.remaining() >= floats) {
         return true;
      } else if (lineData.position() + floats > 1048576) {
         return false;
      } else {
         int capacity = Math.max(lineData.capacity() * 2, lineData.position() + floats);
         FloatBuffer bigger = BufferUtils.createFloatBuffer(capacity);
         lineData.flip();
         bigger.put(lineData);
         lineData = bigger;
         return true;
      }
   }

   static void draw(float partialTick, double gameTime) {
      if (hasGeometry() && ensureGl()) {
         RenderSystem.assertOnRenderThread();
         float time = (float)((gameTime + partialTick) * 0.05);
         int previousProgram = GL11.glGetInteger(35725);
         int previousVao = GL11.glGetInteger(34229);
         int previousBuffer = GL11.glGetInteger(34964);
         int previousDepthFunc = GL11.glGetInteger(2932);
         boolean depthWasEnabled = GL11.glIsEnabled(2929);
         boolean blendWasEnabled = GL11.glIsEnabled(3042);
         boolean cullWasEnabled = GL11.glIsEnabled(2884);
         boolean depthMask = GL11.glGetBoolean(2930);
         lineData.flip();
         int lineVertices = lineData.remaining() / 4;

         try {
            if (lineVertices >= 2) {
               RenderSystem.getProjectionMatrix().get(projBuffer.clear());
               GL11.glEnable(2929);
               GL11.glDepthFunc(515);
               GL11.glDepthMask(false);
               GL11.glEnable(3042);
               GL11.glBlendFunc(1, 1);
               GL11.glDisable(2884);
               GL20.glUseProgram(program);
               GL20.glUniformMatrix4fv(uniProj, false, projBuffer);
               GL20.glUniform1f(uniProgress, progress);
               GL20.glUniform1f(uniTime, time);
               GL30.glBindVertexArray(vao);
               GL15.glBindBuffer(34962, vbo);
               GL15.glBufferData(34962, lineData, 35048);
               GL20.glEnableVertexAttribArray(attribPos);
               GL20.glVertexAttribPointer(attribPos, 4, 5126, false, 0, 0L);
               GL11.glDrawArrays(1, 0, lineVertices);
               long now = System.nanoTime();
               if (now - lastLogNanos > 1000000000L) {
                  lastLogNanos = now;
                  LOG.info(
                     "[projectmach] od_wire progress={} solid={}/{} lines={}",
                     new Object[]{String.format("%.2f", progress), primitivesKept, primitives, lineVertices}
                  );
               }

               return;
            }
         } finally {
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(34962, previousBuffer);
            GL11.glDepthFunc(previousDepthFunc);
            GL11.glDepthMask(depthMask);
            if (depthWasEnabled) {
               GL11.glEnable(2929);
            } else {
               GL11.glDisable(2929);
            }

            if (blendWasEnabled) {
               GL11.glEnable(3042);
            } else {
               GL11.glDisable(3042);
            }

            if (cullWasEnabled) {
               GL11.glEnable(2884);
            } else {
               GL11.glDisable(2884);
            }

            RenderSystem.setShader(() -> (ShaderInstance)null);
            lineData.clear();
         }
      }
   }

   private static boolean ensureGl() {
      if (program > 0) {
         return true;
      } else if (glFailed) {
         return false;
      } else {
         try {
            program = link(
               "#version 150\n\nin vec4 aPos;         // camera space position, w = height along the body 0..1\n\nuniform mat4 uProj;\n\nout float vHeight;\n\nvoid main() {\n    vHeight = aPos.w;\n    // Minecraft's entity vertices are already in view space (the level pose stack carries the\n    // camera rotation), so the projection alone puts the lines where the body was drawn.\n    if (aPos.z > -0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    gl_Position = uProj * vec4(aPos.xyz, 1.0);\n}\n",
               "#version 150\n\nin float vHeight;\nout vec4 fragColor;\n\nuniform float uProgress;\nuniform float uTime;\n\nvoid main() {\n    // Same sweep / pulse / fade shape as the foot thruster's wire material, swept from the soles\n    // up the body instead of from the back of the pack to its nozzle end. The window is only 1.5 s,\n    // so the front has to cross the whole body inside it.\n    float front = clamp(vHeight, 0.0, 1.0);\n    float lit = smoothstep(front - 0.25, front + 0.05, uProgress * 1.45);\n    float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vHeight * 4.0);\n    float appear = smoothstep(0.0, 0.15, uProgress);\n    float fade = 1.0 - smoothstep(0.72, 0.98, uProgress);\n    vec3 wire = vec3(0.35, 0.75, 1.0);\n    fragColor = vec4(wire * lit * pulse * appear * fade * (1.4 + 1.6 * uProgress), 1.0);\n}\n"
            );
            attribPos = GL20.glGetAttribLocation(program, "aPos");
            if (attribPos < 0) {
               throw new IllegalStateException("aPos not found");
            } else {
               uniProj = location(program, "uProj");
               uniProgress = location(program, "uProgress");
               uniTime = location(program, "uTime");
               vao = GL30.glGenVertexArrays();
               vbo = GL15.glGenBuffers();
               LOG.info("[projectmach] overdrive model wireframe pass compiled");
               return true;
            }
         } catch (Throwable var1) {
            glFailed = true;
            program = -1;
            LOG.error("[projectmach] overdrive model wireframe pass failed", var1);
            return false;
         }
      }
   }

   private static int link(String vertex, String fragment) {
      int vs = compile(35633, vertex);
      int fs = compile(35632, fragment);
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

   private static int location(int shaderProgram, String name) {
      return GL20.glGetUniformLocation(shaderProgram, name);
   }

   private static float vnoise3(float x, float y, float z) {
      float ix = (float)Math.floor(x);
      float iy = (float)Math.floor(y);
      float iz = (float)Math.floor(z);
      float fx = x - ix;
      float fy = y - iy;
      float fz = z - iz;
      float ux = fx * fx * (3.0F - 2.0F * fx);
      float uy = fy * fy * (3.0F - 2.0F * fy);
      float uz = fz * fz * (3.0F - 2.0F * fz);
      float n000 = hash31(ix, iy, iz);
      float n100 = hash31(ix + 1.0F, iy, iz);
      float n010 = hash31(ix, iy + 1.0F, iz);
      float n110 = hash31(ix + 1.0F, iy + 1.0F, iz);
      float n001 = hash31(ix, iy, iz + 1.0F);
      float n101 = hash31(ix + 1.0F, iy, iz + 1.0F);
      float n011 = hash31(ix, iy + 1.0F, iz + 1.0F);
      float n111 = hash31(ix + 1.0F, iy + 1.0F, iz + 1.0F);
      return Mth.lerp(
         uz,
         Mth.lerp(uy, Mth.lerp(ux, n000, n100), Mth.lerp(ux, n010, n110)),
         Mth.lerp(uy, Mth.lerp(ux, n001, n101), Mth.lerp(ux, n011, n111))
      );
   }

   private static float hash31(float x, float y, float z) {
      float px = fract(x * 0.1031F);
      float py = fract(y * 0.1031F);
      float pz = fract(z * 0.1031F);
      float dot = px * (py + 33.33F) + py * (pz + 33.33F) + pz * (px + 33.33F);
      px += dot;
      py += dot;
      pz += dot;
      return fract((px + py) * pz);
   }

   private static float fract(float value) {
      return value - (float)Math.floor(value);
   }

   private static float smoothStep(float edge0, float edge1, float value) {
      float t = Mth.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Capture implements VertexConsumer {
      private final VertexConsumer output;
      private final int primitiveSize;
      private final int[] op = new int[36];
      private final float[] arg = new float[144];
      private final float[] pos = new float[12];
      private int calls;
      private int vertices;

      Capture(VertexConsumer output, Mode mode) {
         this.output = output;

         this.primitiveSize = switch (mode) {
            case QUADS -> 4;
            case TRIANGLES -> 3;
            case LINES, DEBUG_LINES -> 2;
            default -> 1;
         };
      }

      private void record(int opcode, float a, float b, float c, float d) {
         if (this.calls >= 36) {
            this.flush();
         }

         int base = this.calls * 4;
         this.op[this.calls] = opcode;
         this.arg[base] = a;
         this.arg[base + 1] = b;
         this.arg[base + 2] = c;
         this.arg[base + 3] = d;
         this.calls++;
      }

      public VertexConsumer addVertex(float x, float y, float z) {
         if (this.vertices >= this.primitiveSize) {
            this.flush();
         }

         this.record(1, (float)x, (float)y, (float)z, 0.0F);
         int base = this.vertices * 3;
         this.pos[base] = (float)x;
         this.pos[base + 1] = (float)y;
         this.pos[base + 2] = (float)z;
         this.vertices++;
         return this;
      }

      public VertexConsumer setColor(int r, int g, int b, int a) {
         this.record(2, r, g, b, a);
         return this;
      }

      public VertexConsumer setUv(float u, float v) {
         this.record(3, u, v, 0.0F, 0.0F);
         return this;
      }

      public VertexConsumer setUv1(int u, int v) {
         this.record(4, u, v, 0.0F, 0.0F);
         return this;
      }

      public VertexConsumer setUv2(int u, int v) {
         this.record(5, u, v, 0.0F, 0.0F);
         return this;
      }

      public VertexConsumer setNormal(float x, float y, float z) {
         this.record(6, x, y, z, 0.0F);
         return this;
      }





      void flush() {
         if (this.calls != 0) {
            if (this.vertices > 0) {
               SelfModelWire.primitives++;
               boolean keep = this.keepSolid();
               if (keep) {
                  SelfModelWire.primitivesKept++;
               }

               this.captureEdges();
               if (keep) {
                  VertexConsumer out = this.output;

                  for (int i = 0; i < this.calls; i++) {
                     int base = i * 4;
                     switch (this.op[i]) {
                        case 1:
                           out.addVertex(this.arg[base], this.arg[base + 1], this.arg[base + 2]);
                           break;
                        case 2:
                           out.setColor((int)this.arg[base], (int)this.arg[base + 1], (int)this.arg[base + 2], (int)this.arg[base + 3]);
                           break;
                        case 3:
                           out.setUv(this.arg[base], this.arg[base + 1]);
                           break;
                        case 4:
                           out.setUv1((int)this.arg[base], (int)this.arg[base + 1]);
                           break;
                        case 5:
                           out.setUv2((int)this.arg[base], (int)this.arg[base + 1]);
                           break;
                        case 6:
                           out.setNormal(this.arg[base], this.arg[base + 1], this.arg[base + 2]);
                           break;
                     }
                  }
               }
            }

            this.calls = 0;
            this.vertices = 0;
         }
      }

      private boolean keepSolid() {
         float dissolve = SelfModelWire.smoothStep(0.0F, 0.85F, SelfModelWire.progress);
         if (dissolve <= 0.0F) {
            return true;
         } else if (dissolve >= 1.0F) {
            return false;
         } else {
            float cx = 0.0F;
            float cy = 0.0F;
            float cz = 0.0F;

            for (int i = 0; i < this.vertices; i++) {
               cx += this.pos[i * 3];
               cy += this.pos[i * 3 + 1];
               cz += this.pos[i * 3 + 2];
            }

            float inv = 1.0F / this.vertices;
            SelfModelWire.scratch.set(cx * inv, cy * inv, cz * inv);
            SelfModelWire.scratch.sub((float)SelfModelWire.originX, (float)SelfModelWire.originY, (float)SelfModelWire.originZ);
            if (SelfModelWire.worldToModel != null) {
               SelfModelWire.scratch.rotate(SelfModelWire.worldToModel);
            }

            float noise = SelfModelWire.vnoise3(
               SelfModelWire.scratch.x * 11.0F + 7.3F, SelfModelWire.scratch.y * 11.0F + 7.3F, SelfModelWire.scratch.z * 11.0F + 7.3F
            );
            float threshold = -0.15F + 1.3F * dissolve;
            return noise > threshold + 0.005F;
         }
      }

      private void captureEdges() {
         int edges;
         if (this.vertices == 4) {
            edges = 4;
         } else if (this.vertices == 3) {
            edges = 3;
         } else {
            if (this.vertices != 2) {
               return;
            }

            edges = 1;
         }

         if (SelfModelWire.ensureLineData(edges * 2 * 4)) {
            for (int e = 0; e < edges; e++) {
               this.emit(e, (e + 1) % (this.vertices == 2 ? 2 : this.vertices));
            }
         }
      }

      private void emit(int a, int b) {
         this.putLineVertex(a);
         this.putLineVertex(b);
      }

      private void putLineVertex(int index) {
         float x = this.pos[index * 3];
         float y = this.pos[index * 3 + 1];
         float z = this.pos[index * 3 + 2];
         SelfModelWire.scratch.set(x, y, z);
         float height = (float)(
            (SelfModelWire.scratch.x - SelfModelWire.originX) * SelfModelWire.upAxis.x
               + (SelfModelWire.scratch.y - SelfModelWire.originY) * SelfModelWire.upAxis.y
               + (SelfModelWire.scratch.z - SelfModelWire.originZ) * SelfModelWire.upAxis.z
         );
         // The custom line shader takes view-space positions. Vanilla vertices are camera-relative here.
         SelfModelWire.worldToView.transformPosition(SelfModelWire.scratch);
         SelfModelWire.lineData.put(SelfModelWire.scratch.x);
         SelfModelWire.lineData.put(SelfModelWire.scratch.y);
         SelfModelWire.lineData.put(SelfModelWire.scratch.z);
         SelfModelWire.lineData.put(Mth.clamp(height * 0.5F + 0.5F, 0.0F, 1.0F));
      }
   }
}
