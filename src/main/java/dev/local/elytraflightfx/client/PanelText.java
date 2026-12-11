package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalFeedback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

final class PanelText {
   static boolean chinese = true;
   static final String[] STAGE_ZH = new String[]{"悬浮", "巡航", "推进", "超音速", "超限推进", "边界跃迁"};
   static final String[] STAGE_EN = new String[]{"HOVER", "CRUISE", "PUSH", "SUPERSONIC", "OVERDRIVE", "BORDER JUMP"};
   static final String[] SPEED_ZH = new String[]{"75 km/h", "420 km/h", "约 1 340 km/h", "6 174 km/h", "37 044 km/h", "30M 格"};
   static final String[] SPEED_EN = new String[]{"75 KM/H", "420 KM/H", "~1,340 KM/H", "6,174 KM/H", "37,044 KM/H", "30M BLOCKS"};

   private PanelText() {
   }

   static String t(String zh, String en) {
      return chinese ? zh : en;
   }

   static String stage(int index) {
      if (index >= 0 && index < 6) {
         return chinese ? STAGE_ZH[index] : STAGE_EN[index];
      } else {
         return "";
      }
   }

   static String speed(int index) {
      if (index >= 0 && index < 6) {
         return chinese ? SPEED_ZH[index] : SPEED_EN[index];
      } else {
         return "";
      }
   }

   static String num(double value) {
      double rounded = Math.round(value * 10.0) / 10.0;
      String text = Math.abs(rounded - Math.rint(rounded)) < 0.05 ? String.valueOf((long)Math.rint(rounded)) : String.format("%.1f", rounded);
      int dot = text.indexOf(46);
      String head = dot < 0 ? text : text.substring(0, dot);
      String tail = dot < 0 ? "" : text.substring(dot);
      StringBuilder out = new StringBuilder();

      for (int i = 0; i < head.length(); i++) {
         if (i > 0 && (head.length() - i) % 3 == 0) {
            out.append(' ');
         }

         out.append(head.charAt(i));
      }

      return out + tail;
   }

   static String roman(int level) {
      String[] romans = new String[]{"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
      return level >= 1 && level <= romans.length ? romans[level - 1] : String.valueOf(level);
   }

   static String mk(int level) {
      return "MK-" + roman(level);
   }

   static String percent(double value) {
      return String.format("%.0f%%", Math.max(0.0, Math.min(100.0, value)));
   }

   static String trackName(int track) {
      return switch (track) {
         case 0 -> t("热上限", "heat cap");
         case 1 -> t("散热", "cooling");
         case 2 -> t("油箱", "fuel tank");
         default -> "?";
      };
   }

   private static String itemName(String id) {
      try {
         Item item = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
         if (item != null) {
            return new ItemStack(item).getHoverName().getString();
         }
      } catch (RuntimeException var2) {
      }

      return id;
   }

   static String feedback(SurvivalFeedback result) {
      if (result == null) {
         return "";
      } else {
         return switch (result.code()) {
            case 0 -> t("生存规则未启用", "Survival rules are disabled");
            case 1 -> t("需要先落地", "Land before upgrading");
            case 2 -> t("需要先穿马赫核心", "Wear a Mach core first");
            case 3 -> t("本服 MK 上限 " + num(result.b()), "MK-" + num(result.b()) + " is the cap on this server");
            case 4 -> t("需要 " + num(result.a()) + " 级经验，当前 " + num(result.b()) + " 级", "Need " + num(result.a()) + " XP levels, have " + num(result.b()));
            case 5 -> t(
               "需要飞行 " + num(result.a()) + " km，当前 " + num(result.b()) + " km", "Need " + num(result.a()) + " km flown, have " + num(result.b()) + " km"
            );
            case 6 -> t(
               "需要" + trackName(result.index()) + " " + num(result.a()) + " 级，当前 " + num(result.b()) + " 级",
               "Requires " + trackName(result.index()) + " level " + num(result.a()) + ", have " + num(result.b())
            );
            case 7 -> t(
               "缺少 " + itemName(result.itemId()) + " ×" + num(result.a()) + "（背包 " + num(result.b()) + "）",
               "Missing " + itemName(result.itemId()) + " ×" + num(result.a()) + " (have " + num(result.b()) + ")"
            );
            case 8 -> t("已升级到 MK-" + roman((int)Math.round(result.b())), "Upgraded to MK-" + roman((int)Math.round(result.b())));
            case 9 -> t(trackName(result.index()) + "已满级", trackName(result.index()) + " is already maxed");
            case 10 -> t(trackName(result.index()) + "升到 " + num(result.a()) + " 级", trackName(result.index()) + " reached level " + num(result.a()));
            case 11 -> t("充能 +" + num(result.a()) + " 续航分", "Charged +" + num(result.a()) + " endurance");
            case 12 -> t("油箱已满", "Tank already full");
            case 13 -> t("背包里没有可用燃料", "No usable fuel in the inventory");
            default -> t("未知操作", "Unknown action");
            case 15 -> t("需要带着龙蛋（不消耗）", "Carry a dragon egg (not consumed)");
         };
      }
   }
}
