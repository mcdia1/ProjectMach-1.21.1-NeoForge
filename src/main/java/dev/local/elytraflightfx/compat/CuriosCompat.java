package dev.local.elytraflightfx.compat;

import dev.local.elytraflightfx.item.MachDriveItem;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.Optional;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CuriosCompat {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String CURIO_MOD_ID = "curios";
   private static final String API_CLASS = "top.theillusivec4.curios.api.CuriosApi";
   private static final String HANDLER_INTERFACE = "top.theillusivec4.curios.api.type.capability.ICuriosItemHandler";
   private static Boolean loaded;
   private static Method getCuriosInventory;
   private static Method getEquippedCurios;
   private static volatile boolean failed;
   private static UUID cachedPlayer;
   private static int cachedTick = Integer.MIN_VALUE;
   private static ItemStack cachedStack = ItemStack.EMPTY;

   private CuriosCompat() {
   }

   public static boolean available() {
      return active();
   }

   private static synchronized boolean active() {
      if (loaded == null) {
         boolean present;
         try {
            present = ModList.get() != null && ModList.get().isLoaded("curios");
         } catch (Throwable var4) {
            present = false;
         }

         if (present) {
            try {
               Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
               getCuriosInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
               Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
               getEquippedCurios = handler.getMethod("getEquippedCurios");
            } catch (Throwable var3) {
               failed = true;
               LOG.warn("[projectmach] Curios is installed but its API could not be reached, accessory slots stay disabled: {}", var3.toString());
            }
         }

         loaded = present;
      }

      return loaded && !failed;
   }

   public static ItemStack wornStack(Player player) {
      if (player != null && active()) {
         UUID id = player.getUUID();
         int tick = player.tickCount;
         if (id.equals(cachedPlayer) && tick == cachedTick) {
            return cachedStack;
         } else {
            ItemStack found = ItemStack.EMPTY;

            try {
               if (getCuriosInventory.invoke(null, player) instanceof Optional<?> optional) {
                  Object handler = optional.orElse(null);
                  if (handler != null && getEquippedCurios.invoke(handler) instanceof IItemHandlerModifiable items) {
                     for (int slot = 0; slot < items.getSlots(); slot++) {
                        ItemStack stack = items.getStackInSlot(slot);
                        if (stack.getItem() instanceof MachDriveItem) {
                           found = stack;
                           break;
                        }
                     }
                  }
               }
            } catch (Throwable var11) {
               failed = true;
               LOG.warn("[projectmach] Curios inventory read failed, accessory slots stay disabled: {}", var11.toString());
               return ItemStack.EMPTY;
            }

            cachedPlayer = id;
            cachedTick = tick;
            cachedStack = found;
            return found;
         }
      } else {
         return ItemStack.EMPTY;
      }
   }
}
