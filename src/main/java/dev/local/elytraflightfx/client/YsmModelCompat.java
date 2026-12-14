package dev.local.elytraflightfx.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class YsmModelCompat {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static boolean warned;

   private YsmModelCompat() {
   }

   static boolean renders(Entity entity) {
      if (entity == null || !(ModList.get().isLoaded("yes_steve_model") || ModList.get().isLoaded("ysm"))
         || Bindings.INSTANCE == null) {
         return false;
      }
      try {
         return Bindings.INSTANCE.renders(entity);
      } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
         warn(error);
         return false;
      }
   }

   // YSM evaluates variables for many players. Resolve the owner from the evaluation
   // context, so one pilot's animation cannot pin other players' head rotations.
   private static final class AnimationContext {
      static final Method OWNER = resolve();
      private static Method resolve() {
         try {
            return Class.forName("com.elfmcys.yesstevemodel.O000o00000000OOoO0OooOO0")
               .getMethod("oOo0OO0O0o000OO0O000oo0o");
         } catch (ReflectiveOperationException | LinkageError error) {
            return null;
         }
      }
   }

   static Player animationPlayer(Object context) {
      Method owner = AnimationContext.OWNER;
      if (context == null || owner == null || !owner.getDeclaringClass().isInstance(context)) return null;
      try {
         return owner.invoke(context) instanceof Player player ? player : null;
      } catch (ReflectiveOperationException | LinkageError error) {
         return null;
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
