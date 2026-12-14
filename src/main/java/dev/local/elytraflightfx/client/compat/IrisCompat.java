package dev.local.elytraflightfx.client.compat;

import java.lang.reflect.Method;

/** No Iris or Sodium classes in public signatures. Cache API access, never the pack state. */
public final class IrisCompat {
   private IrisCompat() {}
   private static final class Access {
      static final Class<?> API = api();
      static final Method INSTANCE = lookup("getInstance");
      static final Method PACK = lookup("isShaderPackInUse");
      static final Method SHADOW = lookup("isRenderingShadowPass");
      private static Class<?> api() {
         try {
            return Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, IrisCompat.class.getClassLoader());
         } catch (ClassNotFoundException | LinkageError | RuntimeException ignored) { return null; }
      }
      private static Method lookup(String name) {
         try { return API == null ? null : API.getMethod(name); }
         catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { return null; }
      }
      static boolean query(Method method) {
         if (INSTANCE == null || method == null) return false;
         try { return Boolean.TRUE.equals(method.invoke(INSTANCE.invoke(null))); }
         catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { return false; }
      }
   }
   public static boolean shaderPackInUse() { return Access.query(Access.PACK); }
   public static boolean renderingShadowPass() { return Access.query(Access.SHADOW); }
}
