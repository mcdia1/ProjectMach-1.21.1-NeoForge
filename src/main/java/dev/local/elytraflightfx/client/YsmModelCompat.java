package dev.local.elytraflightfx.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class YsmModelCompat {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static boolean warned;

   private YsmModelCompat() {
   }

   static boolean renders(Entity entity) {
      if (entity == null || Bindings.INSTANCE == null) {
         return false;
      }
      try {
         return Bindings.INSTANCE.renders(entity);
      } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
         warn(error);
         return false;
      }
   }

   private static void warn(Throwable error) {
      if (!warned) {
         warned = true;
         LOG.warn("[projectmach] Could not determine the active Yes Steve Model renderer. Using the vanilla flight pose.", error);
      }
   }

   // YSM 2.6.5 NeoForge 1.21.1 has no public selection API. These are the
   // checks its EntityRenderDispatcher mixin uses to replace vanilla rendering.
   private record Bindings(Method available, Field disableEntityModel, Method findModel, Method enabled, Method ready) {
      private static final Bindings INSTANCE = resolve();

      private static Bindings resolve() {
         String ysm = "com.elfmcys.yesstevemodel.";
         try {
            Class<?> model = Class.forName(ysm + "OoOO0o0O00o00OoOO0OO0OOo");
            Class<?> config = Class.forName(ysm + "oOOoO0O0ooOo00O0o0OOOo0O");
            return new Bindings(
               Class.forName(ysm + "YesSteveModel").getMethod("isAvailable"),
               config.getField("OoooO0OO0000O00oo0Oo00OO"),
               model.getMethod("oOoo00O0o0oO0o0oO00OO0O0", Entity.class),
               model.getMethod("OoO0ooo0Ooo0Oo0oooo00ooo"),
               model.getMethod("OOO0oooOOo00OOooo0OooOOo")
            );
         } catch (ReflectiveOperationException | LinkageError error) {
            warn(error);
            return null;
         }
      }

      boolean renders(Entity entity) throws ReflectiveOperationException {
         if (!Boolean.TRUE.equals(this.available.invoke(null))) {
            return false;
         }
         BooleanValue disabled = (BooleanValue)this.disableEntityModel.get(null);
         if (disabled == null || disabled.get()) {
            return false;
         }
         Optional<?> selection = (Optional<?>)this.findModel.invoke(null, entity);
         if (selection.isEmpty()) {
            return false;
         }
         Object activeModel = selection.get();
         return Boolean.TRUE.equals(this.enabled.invoke(activeModel)) && Boolean.TRUE.equals(this.ready.invoke(activeModel));
      }
   }
}
