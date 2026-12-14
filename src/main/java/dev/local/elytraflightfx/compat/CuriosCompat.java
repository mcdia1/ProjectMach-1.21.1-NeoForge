package dev.local.elytraflightfx.compat;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Only the nested bridge links Curios classes. It is never initialized on a plain NeoForge install. */
public final class CuriosCompat {
   private static volatile boolean incompatible;
   private static volatile boolean reported;

   private CuriosCompat() {}

   public static boolean available() {
      ModList mods = ModList.get();
      return !incompatible && mods != null && mods.isLoaded("curios");
   }

   public static ItemStack wornStack(Player player) {
      if (player == null || !available()) return ItemStack.EMPTY;
      try {
         return Bridge.wornStack(player);
      } catch (LinkageError error) {
         incompatible = true;
         LoggerFactory.getLogger("ProjectMach").warn("Incompatible Curios API, using the chest slot only", error);
      } catch (RuntimeException error) {
         // A capability can be temporarily unavailable while the player changes worlds.
         if (!reported) {
            reported = true;
            LoggerFactory.getLogger("ProjectMach").warn("Could not query the player's Curios slots", error);
         }
      }
      return ItemStack.EMPTY;
   }

   private static final class Bridge {
      static ItemStack wornStack(Player player) {
         // This overload searches active equipment only. Never share an ItemStack by UUID
         // between the integrated server and client or across player replacement.
         return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player)
            .flatMap(inventory -> inventory.findFirstCurio(stack -> stack.getItem() instanceof MachDriveItem))
            .map(top.theillusivec4.curios.api.SlotResult::stack)
            .orElse(ItemStack.EMPTY);
      }
   }
}
