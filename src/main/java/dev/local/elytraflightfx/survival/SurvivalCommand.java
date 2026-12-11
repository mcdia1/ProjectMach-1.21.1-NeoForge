package dev.local.elytraflightfx.survival;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.local.elytraflightfx.FxConfig;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(
   modid = "projectmach"
)
public final class SurvivalCommand {
   private SurvivalCommand() {
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent event) {
      CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                              "projectmach"
                           )
                           .then(Commands.literal("status").executes(ctx -> status((CommandSourceStack)ctx.getSource()))))
                        .then(Commands.literal("charge").executes(ctx -> charge((CommandSourceStack)ctx.getSource()))))
                     .then(
                        ((LiteralArgumentBuilder)Commands.literal("fill").requires(source -> source.hasPermission(2)))
                           .executes(ctx -> fill((CommandSourceStack)ctx.getSource()))
                     ))
                  .then(
                     ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("upgrade")
                                    .requires(source -> source.hasPermission(2)))
                                 .then(Commands.literal("mk").executes(ctx -> upgradeMk((CommandSourceStack)ctx.getSource()))))
                              .then(Commands.literal("heatcap").executes(ctx -> upgradeTrack((CommandSourceStack)ctx.getSource(), 0))))
                           .then(Commands.literal("cool").executes(ctx -> upgradeTrack((CommandSourceStack)ctx.getSource(), 1))))
                        .then(Commands.literal("fuel").executes(ctx -> upgradeTrack((CommandSourceStack)ctx.getSource(), 2)))
                  ))
               .then(
                  Commands.literal("skip")
                     .then(
                        Commands.argument("dim", StringArgumentType.word())
                           .then(
                              Commands.argument("state", BoolArgumentType.bool())
                                 .executes(
                                    ctx -> setSkip(
                                       (CommandSourceStack)ctx.getSource(), StringArgumentType.getString(ctx, "dim"), BoolArgumentType.getBool(ctx, "state")
                                    )
                                 )
                           )
                     )
               ))
            .then(
               ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                             "set"
                                          )
                                          .requires(source -> source.hasPermission(2)))
                                       .then(
                                          Commands.literal("mk")
                                             .then(
                                                Commands.argument("value", IntegerArgumentType.integer(1, 6))
                                                   .executes(ctx -> setMk((CommandSourceStack)ctx.getSource(), IntegerArgumentType.getInteger(ctx, "value")))
                                             )
                                       ))
                                    .then(
                                       Commands.literal("heatcap")
                                          .then(
                                             Commands.argument("value", IntegerArgumentType.integer(0, 10))
                                                .executes(ctx -> setTrack((CommandSourceStack)ctx.getSource(), 0, IntegerArgumentType.getInteger(ctx, "value")))
                                          )
                                    ))
                                 .then(
                                    Commands.literal("cool")
                                       .then(
                                          Commands.argument("value", IntegerArgumentType.integer(0, 10))
                                             .executes(ctx -> setTrack((CommandSourceStack)ctx.getSource(), 1, IntegerArgumentType.getInteger(ctx, "value")))
                                       )
                                 ))
                              .then(
                                 Commands.literal("fuel")
                                    .then(
                                       Commands.argument("value", IntegerArgumentType.integer(0, 10))
                                          .executes(ctx -> setTrack((CommandSourceStack)ctx.getSource(), 2, IntegerArgumentType.getInteger(ctx, "value")))
                                    )
                              ))
                           .then(
                              Commands.literal("all")
                                 .then(
                                    Commands.argument("level", IntegerArgumentType.integer(0, 10))
                                       .executes(ctx -> setAllTracks((CommandSourceStack)ctx.getSource(), IntegerArgumentType.getInteger(ctx, "level")))
                                 )
                           ))
                        .then(
                           Commands.literal("mileage")
                              .then(
                                 Commands.argument("km", DoubleArgumentType.doubleArg(0.0, 1000000.0))
                                    .executes(ctx -> setMileage((CommandSourceStack)ctx.getSource(), DoubleArgumentType.getDouble(ctx, "km")))
                              )
                        ))
                     .then(
                        Commands.literal("heat")
                           .then(
                              Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                 .executes(ctx -> setHeatPercent((CommandSourceStack)ctx.getSource(), IntegerArgumentType.getInteger(ctx, "percent")))
                           )
                     ))
                  .then(
                     Commands.literal("fuelpct")
                        .then(
                           Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                              .executes(ctx -> setFuelPercent((CommandSourceStack)ctx.getSource(), IntegerArgumentType.getInteger(ctx, "percent")))
                        )
                  )
            )
      );
   }

   private static int setSkip(CommandSourceStack source, String dim, boolean enabled) {
      if (!FxConfig.SPEC.isLoaded()) {
         source.sendFailure(Component.literal("config not loaded"));
         return 0;
      } else {
         String var3 = dim.toLowerCase(Locale.ROOT);
         switch (var3) {
            case "overworld":
               FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_OVERWORLD, enabled);
               break;
            case "nether":
               FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_NETHER, enabled);
               break;
            case "end":
               FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_END, enabled);
               break;
            case "all":
               FxConfig.setChunkSkipForAll(enabled);
               break;
            default:
               source.sendFailure(Component.literal("dimension must be overworld / nether / end / all"));
               return 0;
         }

         FxConfig.saveClient();
         reply(source, "chunk skip " + dim + " = " + (enabled ? "ON" : "OFF"));
         return 1;
      }
   }

   private static int setHeatPercent(CommandSourceStack source, int percent) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         ItemStack core = MachCoreData.wornCore(player);
         if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
         } else {
            double cap = SurvivalRules.heatCap(MachPlayerData.track(player, 0));
            MachCoreData.setHeat(core, cap * percent / 100.0);
            MachCoreData.setOffline(core, false);
            SurvivalNetwork.send(player);
            reply(source, "Heat set to " + percent + " % (" + String.format("%.1f / %.0f", MachCoreData.heat(core), cap) + ")");
            return 1;
         }
      }
   }

   private static int setFuelPercent(CommandSourceStack source, int percent) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         ItemStack core = MachCoreData.wornCore(player);
         if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
         } else {
            double tank = SurvivalRules.tankMax(MachPlayerData.track(player, 2));
            MachCoreData.setFuel(core, tank * percent / 100.0);
            SurvivalNetwork.send(player);
            reply(source, "Fuel set to " + percent + " % (" + String.format("%.1f / %.0f", MachCoreData.fuel(core), tank) + ")");
            return 1;
         }
      }
   }

   private static int setAllTracks(CommandSourceStack source, int level) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         MachPlayerData.setTrack(player, 0, level);
         MachPlayerData.setTrack(player, 1, level);
         MachPlayerData.setTrack(player, 2, level);
         reply(source, "All three lines set to " + level);
         return 1;
      }
   }

   private static int status(CommandSourceStack source) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         reply(source, "MK " + MachPlayerData.mk(player) + " / 6 | XP " + player.experienceLevel);
         reply(
            source,
            "Mode "
               + (player.isCreative() ? "CREATIVE (free rules, model paused)" : "SURVIVAL")
               + " | enabled "
               + SurvivalConfig.survivalEnabled()
               + " | core "
               + (MachCoreData.hasCore(player) ? "worn" : "none")
               + " | fallFlying "
               + player.isFallFlying()
         );
         reply(
            source,
            "Lines: heat cap "
               + MachPlayerData.track(player, 0)
               + ", cooling "
               + MachPlayerData.track(player, 1)
               + ", fuel tank "
               + MachPlayerData.track(player, 2)
         );
         reply(source, "Mileage " + String.format("%.2f", MachPlayerData.mileageKm(player)) + " km | logged " + MachPlayerData.flightTicks(player) + " ticks");
         SurvivalReports.Report report = SurvivalReports.get(player);
         reply(
            source, "Report " + (report == null ? "none" : "stage " + report.stage() + (report.flying() ? " flying" : "") + (report.hover() ? " hover" : ""))
         );
         ItemStack core = MachCoreData.wornCore(player);
         if (core.isEmpty()) {
            reply(source, "Core: not worn");
         } else {
            double tank = SurvivalRules.tankMax(MachPlayerData.track(player, 2));
            double cap = SurvivalRules.heatCap(MachPlayerData.track(player, 0));
            reply(
               source,
               "Core: fuel "
                  + String.format("%.1f", MachCoreData.fuel(core))
                  + " / "
                  + String.format("%.0f", tank)
                  + ", heat "
                  + String.format("%.1f", MachCoreData.heat(core))
                  + " / "
                  + String.format("%.0f", cap)
                  + (MachCoreData.offline(core) ? ", OFFLINE" : "")
            );
         }

         return 1;
      }
   }

   private static int charge(CommandSourceStack source) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         SurvivalFeedback result = SurvivalEngine.chargeFromInventory(player);
         if (!result.success()) {
            source.sendFailure(SurvivalEngine.message(result.english()));
            return 0;
         } else {
            reply(source, result.english());
            return 1;
         }
      }
   }

   private static int fill(CommandSourceStack source) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         ItemStack core = MachCoreData.wornCore(player);
         if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
         } else {
            MachCoreData.setFuel(core, SurvivalRules.tankMax(MachPlayerData.track(player, 2)));
            MachCoreData.setHeat(core, 0.0);
            MachCoreData.setOffline(core, false);
            reply(source, "Core force-refilled and cooled");
            return 1;
         }
      }
   }

   private static int upgradeMk(CommandSourceStack source) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         SurvivalEngine.UpgradeResult result = SurvivalEngine.upgradeMk(player);
         if (result.success()) {
            reply(source, result.feedback().english());
            return 1;
         } else {
            source.sendFailure(SurvivalEngine.message(result.feedback().english()));
            return 0;
         }
      }
   }

   private static int upgradeTrack(CommandSourceStack source, int track) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         SurvivalEngine.UpgradeResult result = SurvivalEngine.upgradeTrack(player, track);
         if (result.success()) {
            reply(source, result.feedback().english());
            return 1;
         } else {
            source.sendFailure(SurvivalEngine.message(result.feedback().english()));
            return 0;
         }
      }
   }

   private static int setMk(CommandSourceStack source, int value) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         MachPlayerData.setMk(player, value);
         reply(source, "MK set to " + value);
         return 1;
      }
   }

   private static int setTrack(CommandSourceStack source, int track, int value) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         MachPlayerData.setTrack(player, track, value);
         reply(source, SurvivalEngine.trackName(track) + " set to " + value);
         return 1;
      }
   }

   private static int setMileage(CommandSourceStack source, double km) {
      ServerPlayer player = player(source);
      if (player == null) {
         return 0;
      } else {
         double current = MachPlayerData.mileageKm(player);
         MachPlayerData.addMileageKm(player, Math.max(0.0, km - current));
         reply(source, String.format("Mileage set to %.1f km", km));
         return 1;
      }
   }

   private static ServerPlayer player(CommandSourceStack source) {
      try {
         return source.getPlayerOrException();
      } catch (Exception var2) {
         source.sendFailure(Component.literal("Project MACH: run this as a player"));
         return null;
      }
   }

   private static void reply(CommandSourceStack source, String text) {
      source.sendSuccess(() -> SurvivalEngine.message(text), false);
   }
}
