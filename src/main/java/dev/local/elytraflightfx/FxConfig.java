package dev.local.elytraflightfx;

import java.util.Objects;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.EnumValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FxConfig {
   public static final double KMH_PER_MPH = 1.609344;
   public static final ModConfigSpec SPEC;
   private static final int CURRENT_CONFIG_REVISION = 23;
   public static final BooleanValue ENABLE_SOUND;
   public static final BooleanValue ENABLE_FOV;
   public static final BooleanValue FOV_IN_FIRST_PERSON;
   public static final BooleanValue ENABLE_SHAKE;
   public static final BooleanValue ENABLE_FLIGHT_FEEL;
   public static final EnumValue<FxConfig.FlightControlMode> FLIGHT_CONTROL_MODE;
   public static final DoubleValue AIM_TURN_SENSITIVITY;
   public static final BooleanValue ENABLE_POST_FX;
   public static final BooleanValue ENABLE_SONIC_BOOM;
   public static final BooleanValue ENABLE_DEBUG;
   public static final DoubleValue ABSOLUTE_SPEED_LIMIT;
   public static final DoubleValue START_SPEED;
   public static final DoubleValue FULL_SPEED;
   public static final DoubleValue PUSH_FOV;
   public static final DoubleValue PUSH_BUZZ_DEG;
   public static final DoubleValue PUSH_BUZZ_FREQ;
   public static final DoubleValue MAX_FOV;
   public static final DoubleValue MAX_BUZZ_DEG;
   public static final DoubleValue MAX_BUZZ_FREQ;
   public static final DoubleValue OVERDRIVE_FOV;
   public static final DoubleValue OVERDRIVE_BUZZ_DEG;
   public static final DoubleValue OVERDRIVE_BUZZ_FREQ;
   public static final IntValue FOV_RELEASE_TICKS;
   public static final DoubleValue HOLE_RADIUS;
   public static final DoubleValue HOLE_FEATHER;
   public static final DoubleValue HOLE_MIN;
   public static final BooleanValue HOLE_SPHERE_ENABLED;
   public static final DoubleValue HOLE_SPHERE_RADIUS;
   public static final DoubleValue HOLE_SPHERE_FEATHER;
   public static final DoubleValue HOLE_SPHERE_MIN;
   public static final DoubleValue TAIL_SHARPNESS;
   public static final BooleanValue BLUE_FLAME;
   public static final IntValue THEME_COLOR;
   public static final IntValue THEME_TEXT_COLOR;
   public static final IntValue CONFIG_REVISION;
   public static final BooleanValue TELEMETRY_LOG;
   public static final DoubleValue EFFECT_OFFSET_X;
   public static final DoubleValue EFFECT_OFFSET_Y;
   public static final DoubleValue EFFECT_OFFSET_Z;
   public static final DoubleValue AURA_SIZE;
   public static final DoubleValue AURA_DENSITY;
   public static final DoubleValue DECEL_CLOUD_SIZE;
   public static final DoubleValue DECEL_CLOUD_VOLUME;
   public static final DoubleValue TAIL_LENGTH;
   public static final DoubleValue ABERRATION;
   public static final DoubleValue GRAIN;
   public static final DoubleValue ARC_INTENSITY;
   public static final DoubleValue CHARGE_FOV_PULL;
   public static final DoubleValue CHARGE_SHAKE;
   public static final DoubleValue FOCUS_ZOOM;
   public static final DoubleValue FOCUS_BLUR;
   public static final DoubleValue FOCUS_VIGNETTE;
   public static final DoubleValue FOCUS_HALO;
   public static final DoubleValue FOCUS_STAR_SIZE;
   public static final BooleanValue FOCUS_STAR_ENABLED;
   public static final DoubleValue FOCUS_STAR_X;
   public static final DoubleValue FOCUS_STAR_Y;
   public static final DoubleValue CHARGE_ORB_RADIUS;
   public static final DoubleValue CHARGE_ORB_VARIANCE;
   public static final BooleanValue HUD_ENGLISH;
   public static final DoubleValue FOCUS_STAR_Z;
   public static final IntValue IMPACT_TICKS;
   public static final BooleanValue IMPACT_INVERT;
   public static final BooleanValue ENABLE_FIRE;
   public static final BooleanValue ENABLE_AURA;
   public static final BooleanValue ENABLE_VAPOUR;
   public static final BooleanValue ENABLE_SPEED_LINES;
   public static final BooleanValue ENABLE_SHOCKWAVES;
   public static final BooleanValue ENABLE_ARCS;
   public static final BooleanValue FIRST_PERSON_CLEAN;
   public static final BooleanValue JETPACK_ENABLED;
   public static final BooleanValue ALWAYS_SHOW_DRIVE;
   public static final BooleanValue HIDE_HAND_FIRST_PERSON;
   public static final BooleanValue HIDE_CROSSHAIR_IN_FLIGHT;
   public static final BooleanValue ENABLE_CONTRAIL;
   public enum DriveLightMode { AUTO, NATIVE, ADAPTIVE, VANILLA }
   public static final BooleanValue DRIVE_LIGHT_ENABLED, DRIVE_OCCLUSION, DRIVE_LIGHT_DEBUG;
   public static final EnumValue<DriveLightMode> DRIVE_LIGHT_MODE;
   public static final IntValue DRIVE_LIGHT_RADIUS, DRIVE_MAX_LIGHTS, DRIVE_UPDATE_RATE;
   public static final DoubleValue DRIVE_SMOOTHING_TAU;

   public enum ThrusterMode { AUTO, RAW_GL, VANILLA_RENDERTYPE, DISABLED_WITH_PACK }
   public enum VaporMode { AUTO, FORCE_SHADER, VANILLA_RENDERTYPE, DISABLED_WITH_PACK }
   public enum VaporType { ENTITY_TRANSLUCENT, ENTITY_TRANSLUCENT_EMISSIVE, EYES }
   public static final EnumValue<ThrusterMode> THRUSTER_SHADER_PACK_MODE;
   public static final BooleanValue THRUSTER_LIMIT_DRAW_BUFFERS;
   public static final DoubleValue THRUSTER_SHADER_PACK_EXPOSURE;
   public static final DoubleValue THRUSTER_SHADER_PACK_GAMMA;
   public static final BooleanValue THRUSTER_DEBUG_LOG;
   public static final EnumValue<VaporMode> WING_VAPOR_SHADER_PACK_MODE;
   public static final EnumValue<VaporType> WING_VAPOR_IRIS_RENDER_TYPE;
   public static final IntValue WING_VAPOR_FALLBACK_LAYERS;
   public static final DoubleValue WING_VAPOR_FALLBACK_BRIGHTNESS;
   public static final DoubleValue WING_VAPOR_SHADER_PACK_BRIGHTNESS;
   public static final BooleanValue WING_VAPOR_DEBUG_LOG;
   public static final BooleanValue WING_VAPOR_ENABLED;
   public static final IntValue WING_VAPOR_LIFETIME_TICKS;
   public static final DoubleValue WING_VAPOR_SAMPLE_SPACING;
   public static final IntValue WING_VAPOR_MAX_POINTS;
   public static final DoubleValue WING_VAPOR_START_WIDTH;
   public static final DoubleValue WING_VAPOR_GROW_WIDTH;
   public static final DoubleValue WING_VAPOR_TIP_HALF_SPAN;
   public static final DoubleValue WING_VAPOR_TIP_FORWARD_OFFSET;
   public static final DoubleValue WING_VAPOR_TIP_UP_OFFSET;
   public static final DoubleValue WING_VAPOR_G_START;
   public static final DoubleValue WING_VAPOR_G_FULL;
   public static final DoubleValue WING_VAPOR_OMEGA_START;
   public static final DoubleValue WING_VAPOR_OMEGA_FULL;
   public static final DoubleValue WING_VAPOR_MIN_SPEED;
   public static final DoubleValue WING_VAPOR_FULL_SPEED;
   public static final DoubleValue WING_VAPOR_RISE_RATE;
   public static final DoubleValue WING_VAPOR_FALL_RATE;
   public static final DoubleValue WING_VAPOR_NOISE;
   public static final DoubleValue WING_VAPOR_SOFTNESS;
   public static final DoubleValue WING_VAPOR_STREAK_FREQUENCY;
   public static final DoubleValue WING_VAPOR_BRIGHTNESS;
   public static final DoubleValue WING_VAPOR_RENDER_DISTANCE;
   public static final DoubleValue CONTRAIL_LIFETIME_SECONDS;
   public static final DoubleValue CONTRAIL_WIDTH_SCALE;
   public static final DoubleValue CONTRAIL_START_GAP;
   public static final DoubleValue CONTRAIL_MIN_ALTITUDE;
   public static final DoubleValue CONTRAIL_MAX_ALTITUDE;
   public static final IntValue STAGE3_COOLDOWN;
   public static final IntValue STAGE3_CANCEL_COOLDOWN;
   public static final DoubleValue PUNCH_STAGE1;
   public static final DoubleValue PUNCH_STAGE2;
   public static final DoubleValue PUNCH_STAGE3;
   public static final DoubleValue PUNCH_CROSSING;
   public static final DoubleValue BOOM_VOLUME_STAGE1;
   public static final DoubleValue BOOM_VOLUME_STAGE2;
   public static final DoubleValue BOOM_VOLUME_CROSSING;
   public static final DoubleValue REMOTE_BOOM_VOLUME;
   public static final DoubleValue REMOTE_MASTER_VOLUME;
   public static final DoubleValue REMOTE_OD_VOLUME;
   public static final DoubleValue REMOTE_FLIGHT_VOLUME;
   public static final DoubleValue REMOTE_AIR_VOLUME;
   public static final DoubleValue REMOTE_SUB_VOLUME;
   public static final DoubleValue REMOTE_SUPER_VOLUME;
   public static final BooleanValue SOUND_PROBE;
   public static final DoubleValue VOLUME_COOLDOWN;
   public static final DoubleValue VOICE_VOLUME;
   public static final DoubleValue WIND_MIN_VOLUME;
   public static final DoubleValue WIND_MAX_VOLUME;
   public static final DoubleValue MASTER_VOLUME;
   public static final DoubleValue WIND_PUSH_VOLUME;
   public static final DoubleValue WIND_MAX_VOLUME_MULT;
   public static final DoubleValue WIND_OD_VOLUME_MULT;
   public static final DoubleValue BOOST_BOOM_VOLUME;
   public static final DoubleValue CROSSING_BOOM_VOLUME;
   public static final DoubleValue ALARM_VOLUME;
   public static final DoubleValue CRUISE_EDGE_VOLUME;
   public static final DoubleValue OD_IGNITION_VOLUME;
   public static final DoubleValue OD_EXIT_VOLUME;
   public static final DoubleValue COOLDOWN_VOLUME;
   public static final DoubleValue PANEL_VOLUME;
   public static final DoubleValue ENGINE_VOLUME;
   public static final DoubleValue JETPACK_BUILD_VOLUME;
   public static final ConfigValue<String> BIND_PANEL;
   public static final ConfigValue<String> BIND_BOOST;
   public static final ConfigValue<String> BIND_AUTOPILOT;
   public static final ConfigValue<String> BIND_SPEED_LOCK;
   public static final ConfigValue<String> BIND_CAM_NEAR;
   public static final ConfigValue<String> BIND_CAM_FAR;
   public static final DoubleValue HUD_OFFSET_X;
   public static final DoubleValue HUD_OFFSET_Y;
   public static final BooleanValue MILESTONE_SONIC_BARRIER;
   public static final BooleanValue MILESTONE_OVERDRIVE;
   public static final BooleanValue MILESTONE_BORDER_LEAP;
   public static final BooleanValue ENABLE_HUD;
   public static final EnumValue<FxConfig.SpeedUnit> SPEED_UNIT;
   public static final BooleanValue HUD_ONLY_IN_OVERDRIVE;
   public static final IntValue HUD_X;
   public static final IntValue HUD_Y;
   public static final BooleanValue HUD_BLINK;
   public static final EnumValue<FxConfig.UiStyle> UI_STYLE;
   public static final IntValue VANILLA_ACCENT_COLOR;
   public static final IntValue VANILLA_TEXT_COLOR;
   public static final DoubleValue MANEUVER_PITCH_RATE;
   public static final DoubleValue MANEUVER_YAW_RATE;
   public static final DoubleValue MANEUVER_ROLL_RATE;
   public static final DoubleValue MANEUVER_STICK_SENSITIVITY;
   public static final DoubleValue MANEUVER_ROLL_SENSITIVITY;
   public static final DoubleValue MANEUVER_ROLL_DEADZONE;
   public static final DoubleValue MANEUVER_PITCH_DEADZONE;
   public static final DoubleValue MANEUVER_STICK_CURVE;
   public static final DoubleValue MANEUVER_STICK_ATTACK;
   public static final DoubleValue MANEUVER_STICK_RELEASE;
   public static final DoubleValue MANEUVER_RATE_RESPONSE;
   public static final DoubleValue MANEUVER_RATE_DAMPING;
   public static final DoubleValue MANEUVER_CROSS_BAND;
   public static final DoubleValue MANEUVER_CROSS_MUTE;
   public static final BooleanValue MANEUVER_AXIS_EXCLUSIVE;
   public static final BooleanValue MANEUVER_HEAD_FREEZE_YAW;
   public static final DoubleValue MANEUVER_HEAD_PITCH_LIMIT;
   public static final BooleanValue MANEUVER_YSM_MODEL_FLIP;
   public static final BooleanValue MANEUVER_YSM_PRONE;
   public static final BooleanValue MANEUVER_YSM_MUTE_ANIM;
   public static final BooleanValue MANEUVER_YSM_NEUTRAL_GLIDE;
   public static final DoubleValue MANEUVER_VELOCITY_ALIGN;
   public static final DoubleValue MANEUVER_BRAKE_DECAY;
   public static final DoubleValue MANEUVER_BRAKE_LINEAR;
   public static final DoubleValue MANEUVER_CAMERA_SMOOTHING;
   public static final DoubleValue MANEUVER_CAMERA_ROLL_GAIN;
   public static final IntValue MANEUVER_HOVER_DOUBLE_TAP_TICKS;
   public static final DoubleValue MASS_KG;
   public static final DoubleValue GRAVITY_MS;
   public static final DoubleValue DRAG_AREA_M2;
   public static final DoubleValue THRUST_PUSH_N;
   public static final DoubleValue THRUST_MAX_N;
   public static final DoubleValue THRUST_OVERDRIVE_N;
   public static final BooleanValue ENABLE_SAFE_LANDING;
   public static final DoubleValue SAFE_LANDING_MARGIN;
   public static final BooleanValue ENABLE_CHUNK_SKIP;
   public static final DoubleValue CHUNK_SKIP_SPEED;
   public static final BooleanValue ENABLE_CHUNK_SKIP_OVERWORLD;
   public static final BooleanValue ENABLE_CHUNK_SKIP_NETHER;
   public static final BooleanValue ENABLE_CHUNK_SKIP_END;
   public static final DoubleValue CHUNK_SKIP_SPEED_OVERWORLD;
   public static final DoubleValue CHUNK_SKIP_SPEED_NETHER;
   public static final DoubleValue CHUNK_SKIP_SPEED_END;
   public static final IntValue SERVER_VIEW_DISTANCE;
   public static final BooleanValue ENABLE_LANDING_RITUAL;
   public static final IntValue LANDING_RITUAL_SECONDS;
   public static final BooleanValue PRELOAD_BEFORE_LANDING;
   public static final BooleanValue CATCH_CUE_SOUND;
   public static final BooleanValue CATCH_UP_WHEN_SLOW;
   public static final BooleanValue EARLY_SKIP_ON_LAG;
   public static final IntValue PRELOAD_PATCH_RADIUS;
   public static final IntValue FLIGHT_RENDER_DISTANCE;
   public static final BooleanValue TEST_SHRINK_CLIENT_RENDER_DISTANCE;
   public static final BooleanValue TEST_SHRINK_SERVER_VIEW_DISTANCE;
   public static final BooleanValue TEST_WRITE_DH_OVERDRAW;
   public static final BooleanValue TEST_BYPASS_RENDER_DISTANCE_REBUILD;
   public static final IntValue DRAG_DELAY_TICKS;
   public static final BooleanValue BORDER_DASH;
   public static final DoubleValue CAMERA_SHOULDER_DISTANCE;
   public static final DoubleValue CAMERA_SHOULDER_SIDE;
   public static final DoubleValue CAMERA_SHOULDER_HEIGHT;
   public static final DoubleValue CAMERA_CHASE_DISTANCE;
   public static final DoubleValue CAMERA_CHASE_HEIGHT;
   public static final DoubleValue CAMERA_CHASE_SMOOTH;
   public static final DoubleValue CAMERA_FLYBY_DISTANCE;
   public static final DoubleValue CAMERA_FLYBY_SECONDS;
   public static final DoubleValue CAMERA_FLYBY_SIDE;
   public static final DoubleValue CAMERA_FLYBY_HEIGHT;
   public static final DoubleValue CAMERA_FLYBY_SLOW;
   public static final DoubleValue CAMERA_ORBIT_DISTANCE;
   public static final DoubleValue OD_METEOR_SHAKE;
   public static final BooleanValue OD_SHAKE;
   public static final DoubleValue BURNOUT_FOV_BONUS;
   public static final BooleanValue ENABLE_PROBE;
   public static final IntValue PROBE_INTERVAL_TICKS;
   public static final IntValue PROBE_CONTEXT_TICKS;
   public static final DoubleValue STALL_SPEED;
   public static final DoubleValue STALL_SINK;
   public static final DoubleValue HOVER_SPEED;
   public static final DoubleValue CRUISE_LAUNCH_SPEED;
   public static final DoubleValue CRUISE_ACCEL;
   public static final DoubleValue CRUISE_MAX;
   public static final DoubleValue STAGE1_MIN;
   public static final DoubleValue STAGE2_MIN;
   public static final DoubleValue STAGE2_WIND_PITCH;
   public static final DoubleValue STAGE2_WIND_VOLUME;
   public static final DoubleValue STAGE2_WIND_CURVE;
   public static final IntValue STAGE2_WIND_DELAY;
   public static final DoubleValue BOOM_SHAKE_BONUS;
   public static final BooleanValue ENABLE_BOOM_RING;
   public static final BooleanValue ENABLE_TURN_ASSIST;
   public static final DoubleValue TURN_RATE;
   public static final DoubleValue TURN_SPEED_COST;
   public static final DoubleValue GLIDE_DAMPING_PCT;
   public static final DoubleValue STAGE3_MIN;
   public static final DoubleValue STAGE3_UNWIND;
   public static final DoubleValue STAGE3_ACCEL_KMH_PER_SEC;
   public static final DoubleValue STAGE3_FALLBACK_KMH_PER_SEC;
   public static final DoubleValue STAGE3_WIND_PITCH;
   public static final DoubleValue STAGE3_WIND_VOLUME;
   public static final IntValue STAGE3_WIND_DELAY;
   public static final DoubleValue STAGE3_BOOM_VOLUME;
   public static final IntValue STAGE3_DURATION;
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static volatile ModConfig clientConfig;
   private static volatile boolean migrationPending;
   private static int prefsRetryTicks;
   private static int prefsRetries;

   public static boolean chunkSkipEnabled(Level level) {
      if (!SPEC.isLoaded()) {
         return false;
      } else {
         if (level != null) {
            ResourceKey<Level> dim = level.dimension();
            if (dim == Level.OVERWORLD) {
               return (Boolean)ENABLE_CHUNK_SKIP_OVERWORLD.get();
            }

            if (dim == Level.NETHER) {
               return (Boolean)ENABLE_CHUNK_SKIP_NETHER.get();
            }

            if (dim == Level.END) {
               return (Boolean)ENABLE_CHUNK_SKIP_END.get();
            }
         }

         return (Boolean)ENABLE_CHUNK_SKIP.get();
      }
   }

   public static double chunkSkipSpeed(Level level) {
      if (!SPEC.isLoaded()) {
         return 40.0;
      } else {
         if (level != null) {
            ResourceKey<Level> dim = level.dimension();
            if (dim == Level.OVERWORLD) {
               return (Double)CHUNK_SKIP_SPEED_OVERWORLD.get();
            }

            if (dim == Level.NETHER) {
               return (Double)CHUNK_SKIP_SPEED_NETHER.get();
            }

            if (dim == Level.END) {
               return (Double)CHUNK_SKIP_SPEED_END.get();
            }
         }

         return (Double)CHUNK_SKIP_SPEED.get();
      }
   }

   public static void setChunkSkipForAll(boolean enabled) {
      setValue(ENABLE_CHUNK_SKIP, enabled);
      setValue(ENABLE_CHUNK_SKIP_OVERWORLD, enabled);
      setValue(ENABLE_CHUNK_SKIP_NETHER, enabled);
      setValue(ENABLE_CHUNK_SKIP_END, enabled);
   }

   private static void migrateDefaults() {
      if (SPEC.isLoaded()) {
         int revision = (Integer)CONFIG_REVISION.get();
         if (revision < 23) {
            try {
               if (revision < 2) {
                  applyDefault("thrustMaxN", THRUST_MAX_N, 9730.0);
                  applyDefault("dragAreaM2", DRAG_AREA_M2, 0.015);
               }

               if (revision < 3) {
                  applyDefault("dragAreaM2", DRAG_AREA_M2, 0.011);
                  applyDefault("thrustMaxN", THRUST_MAX_N, 7138.0);
                  applyDefault("stage3AccelKmhPerSec", STAGE3_ACCEL_KMH_PER_SEC, 2301.0);
                  applyDefault("stage3FallbackKmhPerSec", STAGE3_FALLBACK_KMH_PER_SEC, 2000.0);
                  applyDefault("brakeDecay", MANEUVER_BRAKE_DECAY, 0.985);
                  applyDefault("brakeLinear", MANEUVER_BRAKE_LINEAR, 0.01);
               }

               if (revision < 4) {
                  applyDefault("dragAreaM2", DRAG_AREA_M2, 0.011);
                  applyDefault("thrustMaxN", THRUST_MAX_N, 7138.0);
                  applyDefault("stage3AccelKmhPerSec", STAGE3_ACCEL_KMH_PER_SEC, 2301.0);
                  applyDefault("stage3FallbackKmhPerSec", STAGE3_FALLBACK_KMH_PER_SEC, 2000.0);
                  applyDefault("brakeDecay", MANEUVER_BRAKE_DECAY, 0.985);
                  applyDefault("brakeLinear", MANEUVER_BRAKE_LINEAR, 0.01);
               }

               if (revision < 5) {
                  applyDefault("stage3AccelKmhPerSec", STAGE3_ACCEL_KMH_PER_SEC, 2301.0);
               }

               if (revision < 6) {
                  applyDefault("stage3CooldownTicks", STAGE3_COOLDOWN, 600);
               }

               if (revision < 7) {
                  applyDefault("dragAreaM2", DRAG_AREA_M2, 0.003963);
                  applyDefault("thrustMaxN", THRUST_MAX_N, 7138.0);
               }

               if (revision < 8) {
                  applyDefault("cruiseMaxBlocksPerTick", CRUISE_MAX, 2.9167);
                  applyDefault("cruiseAccelBlocksPerTickSq", CRUISE_ACCEL, 0.007);
                  applyDefault("thrustPushN", THRUST_PUSH_N, 600.0);
               }

               if (revision < 9) {
                  applyDefault("cruiseMaxBlocksPerTick", CRUISE_MAX, 4.4444);
                  applyDefault("cruiseAccelBlocksPerTickSq", CRUISE_ACCEL, 0.0175);
                  applyDefault("thrustPushN", THRUST_PUSH_N, 1400.0);
               }

               if (revision < 10) {
                  applyDefault("testShrinkClientRenderDistance", TEST_SHRINK_CLIENT_RENDER_DISTANCE, true);
                  applyDefault("testShrinkServerViewDistance", TEST_SHRINK_SERVER_VIEW_DISTANCE, true);
                  applyDefault("testWriteDhOverdraw", TEST_WRITE_DH_OVERDRAW, true);
                  applyDefault("testBypassRenderDistanceRebuild", TEST_BYPASS_RENDER_DISTANCE_REBUILD, false);
               }

               if (revision < 11) {
                  applyDefault("testBypassRenderDistanceRebuild", TEST_BYPASS_RENDER_DISTANCE_REBUILD, true);
               }

               if (revision < 12 && (Integer)SERVER_VIEW_DISTANCE.get() == 6) {
                  SERVER_VIEW_DISTANCE.set(12);
                  LOG.info("[projectmach] ground server radius migrated from 6 to 12 (matches the render distance)");
               }

               if (revision < 13 && (Double)AIM_TURN_SENSITIVITY.get() == 0.6) {
                  AIM_TURN_SENSITIVITY.set(0.4);
                  LOG.info("[projectmach] AIM turn sensitivity migrated from 0.6 to 0.4");
               }

               if (revision < 14 && (Double)CONTRAIL_LIFETIME_SECONDS.get() == 12.0) {
                  CONTRAIL_LIFETIME_SECONDS.set(90.0);
                  LOG.info("[projectmach] contrail lifetime migrated from 12 s to 90 s");
               }

               if (revision < 15) {
                  if ((Double)CONTRAIL_LIFETIME_SECONDS.get() == 20.0) {
                     CONTRAIL_LIFETIME_SECONDS.set(90.0);
                     LOG.info("[projectmach] contrail lifetime migrated from the clamped 20 s to 90 s");
                  }

                  if ((Double)CONTRAIL_START_GAP.get() == 20.0) {
                     CONTRAIL_START_GAP.set(10.0);
                     LOG.info("[projectmach] contrail start gap migrated from 20 to 10 blocks");
                  }
               }

               if (revision < 16 && (Double)CONTRAIL_LIFETIME_SECONDS.get() == 90.0) {
                  CONTRAIL_LIFETIME_SECONDS.set(180.0);
                  LOG.info("[projectmach] contrail lifetime migrated from 90 s to 180 s");
               }

               if (revision < 17 && (Double)CONTRAIL_LIFETIME_SECONDS.get() == 180.0) {
                  CONTRAIL_LIFETIME_SECONDS.set(45.0);
                  LOG.info("[projectmach] contrail lifetime migrated from 180 s to 45 s (trail style)");
               }

               if (revision < 18 && (Double)CONTRAIL_MIN_ALTITUDE.get() == 5000.0) {
                  CONTRAIL_MIN_ALTITUDE.set(2000.0);
                  LOG.info("[projectmach] contrail minimum altitude migrated from 5000 to 2000");
               }

               if (revision < 21) {
                  applyDefault("hoverSpeedBlocksPerTick", HOVER_SPEED, 1.04);
               }

               if (revision < 19) {
                  applyDefault("thrustMaxN", THRUST_MAX_N, 5853.0);
                  applyDefault("dragAreaM2", DRAG_AREA_M2, 0.0032497);
               }

               if (revision < 22 && Math.abs((Double)VOICE_VOLUME.get() - 0.95) < 1.0E-6) {
                  VOICE_VOLUME.set(1.0);
                  LOG.info("[projectmach] voice volume migrated from 0.95 to 1.0");
               }

               if (revision < 23) {
                  applyDefault("stage3CooldownTicks", STAGE3_COOLDOWN, 1200);
               }

               CONFIG_REVISION.set(23);
               SPEC.save();
               LOG.info("[projectmach] config migrated from revision {} to {}", revision, 23);
            } catch (Throwable var2) {
               LOG.warn("[projectmach] config migration failed: {}", var2.toString());
            }
         }
      }
   }

   private static <T> void applyDefault(String key, ConfigValue<T> value, T target) {
      T current = (T)value.get();
      if (!Objects.equals(current, target)) {
         setValue(value, target);
         LOG.info("[projectmach] config migration: {} {} -> {}", new Object[]{key, current, target});
      }
   }

   public static <T> boolean setValue(ConfigValue<T> value, T newValue) {
      try {
         value.set(newValue);
         return true;
      } catch (Throwable var3) {
         LOG.warn("[projectmach] config value not persisted (the second game client may hold the file): {}", var3.toString());
         return false;
      }
   }

   public static void onModConfigLoaded(ModConfigEvent event) {
      ModConfig config = event.getConfig();
      if (config.getType() == Type.CLIENT) {
         clientConfig = config;
         migrationPending = true;
      }
   }

   public static void tickMigration() {
      try {
         tickMigrationInternal();
      } catch (Throwable var1) {
         LOG.warn("[projectmach] config migration / preference tick failed: {}", var1.toString());
      }
   }

   private static void tickMigrationInternal() {
      if (prefsRetryTicks > 0) {
         prefsRetryTicks--;
         if (prefsRetryTicks == 0 && SPEC.isLoaded() && prefsRetries < 5) {
            prefsRetries++;

            boolean ok;
            try {
               ok = FxPrefs.restore();
            } catch (Throwable var3) {
               LOG.warn("[projectmach] preference restore retry failed: {}", var3.toString());
               ok = false;
            }

            if (!ok && prefsRetries < 5) {
               prefsRetryTicks = 60;
            }
         }
      }

      if (migrationPending && SPEC.isLoaded()) {
         migrationPending = false;
         migrateDefaults();

         boolean okx;
         try {
            okx = FxPrefs.restore();
         } catch (Throwable var2) {
            LOG.warn("[projectmach] preference restore failed: {}", var2.toString());
            okx = false;
         }

         if (!okx) {
            prefsRetries = 1;
            prefsRetryTicks = 60;
         }
      }
   }

   public static boolean saveClient() {
      ModConfig config = clientConfig;
      if (config == null) {
         return true;
      } else {
         try {
            SPEC.save();
            return true;
         } catch (Throwable var2) {
            LOG.warn("[projectmach] client config save failed (the second game client may hold the file): {}", var2.toString());
            return false;
         }
      }
   }

   public static boolean usingMph() {
      return SPEC.isLoaded() && SPEED_UNIT.get() == FxConfig.SpeedUnit.MPH;
   }

   public static FxConfig.UiStyle uiStyle() {
      return SPEC.isLoaded() ? (FxConfig.UiStyle)UI_STYLE.get() : FxConfig.UiStyle.MACH;
   }

   public static boolean vanillaUi() {
      return uiStyle() == FxConfig.UiStyle.VANILLA;
   }

   public static void setUiStyle(FxConfig.UiStyle style) {
      if (SPEC.isLoaded() && style != null && style != UI_STYLE.get()) {
         setValue(UI_STYLE, style);
         saveClient();

         try {
            FxPrefs.capture("uiStyle");
         } catch (Throwable var2) {
         }
      }
   }

   public static double displaySpeed(double kmh) {
      return usingMph() ? kmh / 1.609344 : kmh;
   }

   public static String speedUnitLabel() {
      return usingMph() ? "mph" : "km/h";
   }

   public static String speedUnitChip() {
      return usingMph() ? "MPH" : "KPH";
   }

   private FxConfig() {
   }

   static {
      Builder b = new Builder();
      b.comment("Elytra Flight FX - client side effects").push("general");
      ENABLE_SOUND = b.comment("Play the wind loop sound while an overdrive stage is burning.").define("enableSound", true);
      ENABLE_FOV = b.comment("Stretch the FOV with speed.").define("enableFov", true);
      FOV_IN_FIRST_PERSON = b.comment("Also stretch the FOV in first person. Off keeps the cockpit view flat.").define("fovInFirstPerson", false);
      FLIGHT_CONTROL_MODE = b.comment(
            "Flight controls: AIM aims the flight vector with the mouse (old feel); MANEUVER is aircraft style, mouse pitch + roll, A/D yaw."
         )
         .defineEnum("flightControlMode", FxConfig.FlightControlMode.REALISTIC);
      ENABLE_FLIGHT_FEEL = b.comment("Aircraft style control feel: limited turn rate with inertia and an automatic visual bank into turns.")
         .define("enableFlightFeel", true);
      AIM_TURN_SENSITIVITY = b.comment(
            "AIM mode mouse look multiplier. 1.0 is the normal Minecraft camera sensitivity; 0.4 is the tuned default: the nose turns calmly enough that the hull model and the effects follow."
         )
         .defineInRange("aimTurnSensitivity", 0.4, 0.1, 2.0);
      ENABLE_SHAKE = b.comment("Camera buzz that grows with speed.").define("enableCameraShake", true);
      ENABLE_POST_FX = b.comment("Our own sonic_boom post chain (chromatic aberration + screen buzz).").define("enablePostFx", true);
      ENABLE_SONIC_BOOM = b.comment("Play a sonic boom on every overdrive ignition.").define("enableSonicBoom", true);
      ENABLE_DEBUG = b.comment("Log speed / stage changes (for debugging).").define("enableDebugLog", false);
      ABSOLUTE_SPEED_LIMIT = b.comment(
            "Backstop speed limit in blocks per tick, on top of every stage ceiling. The physics fix lives in the turn assist (it no longer zeroes the angle of attack), so this only catches anything genuinely out of control: a runaway would otherwise choke the integrated server with chunk loading. It sits far above normal flight, dives included. 200 blocks per tick is 10 Mach."
         )
         .defineInRange("absoluteSpeedLimitBlocksPerTick", 200.0, 40.0, 600.0);
      b.pop();
      b.comment("Speed window used by PUSH, also the default ramp for MAX.").push("speed");
      START_SPEED = b.comment("Speed where PUSH effects start.").defineInRange("startSpeed", 5.0, 0.1, 60.0);
      FULL_SPEED = b.comment("Speed where PUSH effects reach full strength.").defineInRange("fullSpeed", 15.0, 0.2, 80.0);
      b.pop();
      b.comment(
            "Flight physics in real units: a 45 kg pilot, Earth gravity and quadratic aerodynamic drag. The drag area decides the character: a small area gives a big dive advantage but slow acceleration, a large area climbs fast but dives flat. Each phase's top speed is not set here - it falls out of its thrust against that drag."
         )
         .push("physics");
      MASS_KG = b.comment("Pilot mass in kilograms. Everything else is a force, so this converts thrust into acceleration.")
         .defineInRange("massKg", 45.0, 10.0, 200.0);
      GRAVITY_MS = b.comment("Gravity in metres per second squared. 9.81 is Earth. This is what makes dives gain speed and climbs lose it.")
         .defineInRange("gravityMs", 9.81, 0.0, 40.0);
      DRAG_AREA_M2 = b.comment(
            "Aerodynamic drag area (Cd x A) in square metres. Small is a needle: big dive advantage but slow acceleration. Large gives quick acceleration and almost no dive gain. Top speeds stay put if you scale thrust and area together. 0.0032497 with 5853 N settles level flight at Mach 5 (6174 km/h) with a 18% softer acceleration than the old 7138 N."
         )
         .defineInRange("dragAreaM2", 0.0032497, 5.0E-4, 0.2);
      THRUST_PUSH_N = b.comment(
            "PUSH thrust in newtons. Top speed separates as sqrt(thrust / drag). 1400 still settles far above the Mach 0.99 ceiling at the default drag area, and the ramp from cruise to that ceiling is about ten seconds - the old 3155 N did it in five, which read as a shove, and 600 N took half a minute."
         )
         .defineInRange("thrustPushN", 1400.0, 20.0, 20000.0);
      THRUST_MAX_N = b.comment(
            "MAX thrust in newtons. 5853 settles level flight at Mach 5 (6174 km/h) with the default drag area; this value alone is the low speed acceleration. 7138 (the old default) reached the envelope too quickly, so thrust and drag were scaled together by 0.82."
         )
         .defineInRange("thrustMaxN", 5853.0, 20.0, 40000.0);
      THRUST_OVERDRIVE_N = b.comment(
            "OVERDRIVE thrust in newtons. 13250 settles level flight at about 3 Mach with the default drag area; push it higher to see how far it really goes."
         )
         .defineInRange("thrustOverdriveN", 45761.0, 20.0, 120000.0);
      ENABLE_SAFE_LANDING = b.comment(
            "Safe landing (single player): force generate the chunk under the player when it is missing and lift them back above the surface. Off by default."
         )
         .define("enableSafeLanding", false);
      SAFE_LANDING_MARGIN = b.comment("How far above the surface safe landing places the player, in blocks.").defineInRange("safeLandingMargin", 1.0, 0.0, 8.0);
      STALL_SPEED = b.comment(
            "Glide speed in blocks per tick. Above it the wings carry the aircraft and level flight holds altitude; below it the aircraft sinks, gently, the way vanilla elytra does. 0.5 is 36 km/h."
         )
         .defineInRange("stallSpeedBlocksPerTick", 0.5, 0.1, 10.0);
      STALL_SINK = b.comment(
            "Sink rate at a standstill, blocks per tick. 0.2 is 4 blocks per second (about 14 km/h), close to a slow vanilla elytra descent. It ramps in as the speed falls."
         )
         .defineInRange("stallSinkBlocksPerTick", 0.2, 0.0, 1.0);
      HOVER_SPEED = b.comment(
            "Hover flight speed in blocks per tick: plain creative flight behaviour with the yaw-only stick. 1.04 is 75 km/h; holding sprint goes to 120 km/h."
         )
         .defineInRange("hoverSpeedBlocksPerTick", 1.04, 0.05, 4.0);
      CRUISE_LAUNCH_SPEED = b.comment(
            "Forward speed the aircraft launches with when the hover state turns into cruise, blocks per tick. 1.04 is 75 km/h, exactly the hover speed: cruise starts where hover left off and lets its own engine accelerate from there, instead of snapping straight to 216 km/h the way the old 3.0 launch did."
         )
         .defineInRange("cruiseLaunchSpeedBlocksPerTick", 1.04, 0.5, 15.0);
      b.pop();
      b.comment(
            "Chunk streaming cannot follow the aircraft at MAX and above: several chunks are crossed per tick, and a chunk that has not arrived yet has no collision, so the flight drops through the terrain. The terrain that does arrive late can also arrive around the aircraft and trap it."
         )
         .push("chunkSkip");
      ENABLE_CHUNK_SKIP = b.comment(
            "High speed chunk skip. Above the threshold speed the aircraft ignores terrain collision entirely, so a missing chunk and late terrain can neither drop it through the world nor stop it dead. Below the threshold the chunk under the player is generated and the aircraft is lifted onto the surface if it ended up inside terrain. Generation uses the integrated server, so it is single player only; in multiplayer only the collision part applies."
         )
         .define("enableChunkSkip", true);
      CHUNK_SKIP_SPEED = b.comment(
            "Ceiling of the adaptive chunk skip threshold, in blocks per tick of HORIZONTAL speed: vertical motion does not cross chunks, so a vertical dive keeps normal collision and is caught by the ground. The real threshold starts at 12 and learns: it drops just under the horizontal speed where the server started to struggle and climbs back while the server comfortably keeps up. This value only caps that learning. The threshold never limits the aircraft speed; it only decides when terrain collision is dropped."
         )
         .defineInRange("chunkSkipSpeedBlocksPerTick", 40.0, 7.0, 100.0);
      ENABLE_CHUNK_SKIP_OVERWORLD = b.comment(
            "Chunk skip in the overworld. Auto selected by dimension: the overworld, nether and end each read their own switch and speed ceiling."
         )
         .define("enableChunkSkipOverworld", true);
      ENABLE_CHUNK_SKIP_NETHER = b.comment("Chunk skip in the nether (the roof travel route).").define("enableChunkSkipNether", true);
      ENABLE_CHUNK_SKIP_END = b.comment("Chunk skip in the end.").define("enableChunkSkipEnd", true);
      CHUNK_SKIP_SPEED_OVERWORLD = b.comment(
            "Overworld chunk skip threshold ceiling, blocks per tick of horizontal speed (7 to 100). Lower = drop collision earlier."
         )
         .defineInRange("chunkSkipSpeedOverworld", 40.0, 7.0, 100.0);
      CHUNK_SKIP_SPEED_NETHER = b.comment("Nether chunk skip threshold ceiling, blocks per tick of horizontal speed (7 to 100).")
         .defineInRange("chunkSkipSpeedNether", 40.0, 7.0, 100.0);
      CHUNK_SKIP_SPEED_END = b.comment("End chunk skip threshold ceiling, blocks per tick of horizontal speed (7 to 100).")
         .defineInRange("chunkSkipSpeedEnd", 40.0, 7.0, 100.0);
      SERVER_VIEW_DISTANCE = b.comment(
            "Fixed server chunk tracking radius for the whole session, 2 to 32. The mod used to resize the server view distance around every landing to keep the re-anchor cheap, but every runtime resize re-checks all loaded chunks and unloads thousands of them - that was the landing hitch. A fixed radius avoids that. Default: 12, the vanilla render distance, so the ground chunk coverage always matches what the client renders and wearing the unit cannot change the player's visible render distance. Lowering it cuts the chunks the server has to track (6 is 169 chunks, 12 is 625), but the mod then also lowers the client render distance to the same value - otherwise the shaders leave a see-through band between the last vanilla chunk and the first LOD. The stored value is only used when Distant Horizons is present: without DH the mod always uses the vanilla 12. Applied on the next world join."
         )
         .defineInRange("serverViewDistance", 12, 2, 32);
      ENABLE_LANDING_RITUAL = b.comment(
            "Landing load ritual. During a descent the mod computes the predicted landing point and pre-generates exactly one chunk there, just enough to catch the aircraft before it reaches missing terrain. The rest of the terrain is not touched until the aircraft is down; after touchdown a countdown is shown and only then the load starts, so the hitch is expected instead of surprising. Off: the old behaviour that starts prefetching during the descent and loads right after landing without a countdown."
         )
         .define("enableLandingRitual", true);
      LANDING_RITUAL_SECONDS = b.comment(
            "Seconds the landing load waits after being caught. 0 (default) loads immediately, which makes an already generated area appear almost instantly; 1 to 10 shows a countdown in the HUD first so the hitch is expected."
         )
         .defineInRange("landingRitualDelaySeconds", 0, 0, 10);
      PRELOAD_BEFORE_LANDING = b.comment(
            "Option B, off by default. On: pull the landing terrain in during the descent so the real ground is visible before the touchdown, at the cost of a 0.5 to 1.2 second client stall per chunk delivery in this mod pack (Distant Horizons + shaders). Off: the flight is completely smooth, the aircraft is caught by a temporary floor and the terrain loads right after the catch."
         )
         .define("preloadTerrainBeforeLanding", false);
      CATCH_CUE_SOUND = b.comment(
            "Play a soft chime when the temporary landing floor catches the aircraft, so the short terrain load reads as intended instead of as falling into nothing."
         )
         .define("catchCueSound", true);
      CATCH_UP_WHEN_SLOW = b.comment(
            "Once the horizontal speed stays below the skip threshold for about two seconds, re-anchor the server player and restore the configured view distance so chunk loading catches up while still in the air. That one re-anchor is a chunk tracking update (a short hitch). Off keeps the gate closed until landing."
         )
         .define("catchUpWhenSlow", true);
      EARLY_SKIP_ON_LAG = b.comment(
            "Enter the chunk skip as soon as the integrated server is measurably behind (the last server tick took over ~70 ms) or the terrain under/ahead of the aircraft is missing, instead of waiting for the 8 blocks/tick speed gate. This is what stops the server from chasing the aircraft and generating chunks along the whole path on heavy terrain (JJT). The early entry needs the aircraft at least 20 blocks above the client heightmap (unknown height counts as safe) and is suppressed during a descending landing approach. Trade-off: collision is dropped from roughly 2 blocks/tick upward while the server cannot keep up."
         )
         .define("earlySkipWhenServerBehind", true);
      PRELOAD_PATCH_RADIUS = b.comment(
            "Radius of the landing patch the manual preload key prepares, in chunks: 1 is 3x3, 2 is 5x5, 3 is 7x7. A bigger patch catches more reliably but takes longer to prepare."
         )
         .defineInRange("preloadPatchRadius", 2, 1, 4);
      BORDER_DASH = b.comment(
            "Border dash (experiment): an overdrive locks the current heading and altitude and solves its own acceleration so the burn ends at the world border. Real flight, no teleport - the coordinates fly past. Off by default: the normal overdrive envelope is used instead."
         )
         .define("borderDash", false);
      DRAG_DELAY_TICKS = b.comment(
            "How many ticks the natural drag stays off after the forward key is released. 40 = 2 s: letting go of W keeps the current speed for two seconds before drag eats it again. 20 ticks = 1 s."
         )
         .defineInRange("dragDelayTicks", 40, 0, 400);
      FLIGHT_RENDER_DISTANCE = b.comment(
            "Client render distance used while flying in chunk skip mode. Shader packs compose Distant Horizons only beyond the vanilla render distance, so this also sets how close the DH terrain starts. 2 removes the player centred see-through bubble completely; raise it if the view looks too foggy, but the bubble can come back."
         )
         .defineInRange("flightRenderDistance", 2, 1, 8);
      TEST_SHRINK_CLIENT_RENDER_DISTANCE = b.comment(
            "TEMPORARY bisect switch for the chunk skip entry hitch. False: the client render distance is not shrunk to flightRenderDistance while the flight chunk gate is closed, which also skips the LevelRenderer.allChanged() rebuild. Default true is the current behaviour; turn it off, fly once and compare the hitch, then turn it back on. The camera near field may show the DH see-through bubble while it is off."
         )
         .define("testShrinkClientRenderDistance", true);
      TEST_SHRINK_SERVER_VIEW_DISTANCE = b.comment(
            "TEMPORARY bisect switch for the chunk skip entry hitch. False: starting a chunk skip does not shrink the server chunk tracking radius to 2; it stays at serverViewDistance, so the landing re-anchor has to stream that radius. Default true is the current behaviour."
         )
         .define("testShrinkServerViewDistance", true);
      TEST_WRITE_DH_OVERDRAW = b.comment(
            "TEMPORARY bisect switch for the chunk skip entry hitch. False: the mod stops rewriting Distant Horizons' overdrawPrevention and restores the player's own DH value. Default true is the current behaviour (DH LODs are pulled right up to the camera while the gate is closed)."
         )
         .define("testWriteDhOverdraw", true);
      TEST_BYPASS_RENDER_DISTANCE_REBUILD = b.comment(
            "TEMPORARY test switch for the chunk skip entry hitch. True: the client render distance is changed by writing the option value and LevelRenderer.lastViewDistance directly, which skips LevelRenderer.allChanged() and its full chunk renderer rebuild. Off is vanilla behaviour. Side effect: far chunks are not unloaded or recycled immediately and the picture can flicker; test only."
         )
         .define("testBypassRenderDistanceRebuild", true);
      b.comment("Camera feature: the cycle key (default C) switches between off, shoulder, chase, flyby and orbit.").push("camera");
      CAMERA_SHOULDER_DISTANCE = b.defineInRange("camShoulderDistance", 4.0, 1.0, 12.0);
      CAMERA_SHOULDER_SIDE = b.defineInRange("camShoulderSide", 1.1, -4.0, 4.0);
      CAMERA_SHOULDER_HEIGHT = b.defineInRange("camShoulderHeight", 0.7, -3.0, 3.0);
      CAMERA_CHASE_DISTANCE = b.defineInRange("camChaseDistance", 7.0, 2.0, 20.0);
      CAMERA_CHASE_HEIGHT = b.defineInRange("camChaseHeight", 2.0, 0.0, 10.0);
      CAMERA_CHASE_SMOOTH = b.defineInRange("camChaseSmooth", 0.35, 0.0, 1.0);
      CAMERA_FLYBY_DISTANCE = b.defineInRange("camFlybyDistance", 40.0, 10.0, 160.0);
      CAMERA_FLYBY_SECONDS = b.defineInRange("camFlybySecondsV2", 5.0, 0.5, 12.0);
      CAMERA_FLYBY_SIDE = b.defineInRange("camFlybySide", 24.0, -80.0, 80.0);
      CAMERA_FLYBY_HEIGHT = b.defineInRange("camFlybyHeight", 6.0, 0.0, 40.0);
      CAMERA_FLYBY_SLOW = b.defineInRange("camFlybySlow", 0.97, 0.5, 0.999);
      CAMERA_ORBIT_DISTANCE = b.defineInRange("camOrbitDistance", 6.0, 2.0, 24.0);
      OD_METEOR_SHAKE = b.comment(
            "OVERDRIVE meteor shake: how many blocks the meteor head and its cross star jitter at high frequency while the burn runs. 0 turns it off. This is the effect itself shaking, on top of the camera buzz."
         )
         .defineInRange("odMeteorShake", 0.6, 0.0, 5.0);
      OD_SHAKE = b.comment(
            "OVERDRIVE shake master switch: camera buzz, ignition punch and the meteor's own shaking. Off since 1.0.0; the individual values are kept so it can be switched back on."
         )
         .define("odShake", false);
      BURNOUT_FOV_BONUS = b.comment(
            "Extra FOV multiplier at the middle of the five second glide back to the MAX ceiling after OVERDRIVE. 0.06 is a slight widening; 0 keeps the old curve."
         )
         .defineInRange("burnoutFovBonus", 0.06, 0.0, 1.0);
      b.pop();
      b.pop();
      b.comment(
            "Data probe: a JSONL flight recorder under logs/mach-probe, one file per launch. It is diagnostics only and never changes a value the game reads back. Samples carry the flight state, the client and server chunk state, the collision chain and the integrated server timings; events cover stage changes, chunk skip transitions and the sonic boom; marks (automatic rules plus the probe key, default F8) add a full snapshot with the recent samples."
         )
         .push("probe");
      ENABLE_PROBE = b.comment(
            "Write the probe file. On by default while the mod is under development; turn it off for normal play once the diagnostics are not needed."
         )
         .define("enableProbe", true);
      PROBE_INTERVAL_TICKS = b.comment(
            "Ticks between two sample rows. 4 is 0.2 s, fine grained enough to see a single collision or chunk gap, and a few MB per hour."
         )
         .defineInRange("probeIntervalTicks", 4, 1, 40);
      PROBE_CONTEXT_TICKS = b.comment(
            "How many ticks of samples a mark carries as context. 100 is 5 s. Marks are written by the automatic rules and by the probe key."
         )
         .defineInRange("probeContextTicks", 100, 20, 600);
      b.pop();
      b.comment("Cruise engine: the weak extra push available before PUSH is lit.").push("cruise");
      CRUISE_ACCEL = b.comment(
            "Cruise thrust in blocks per tick squared. The weak push available before PUSH is lit: linear acceleration up to cruiseMax. 0.0175 is the only place cruise thrust is applied now, so it walks from a hover launch to the 320 km/h ceiling in about ten seconds."
         )
         .defineInRange("cruiseAccelBlocksPerTickSq", 0.0175, 0.0, 0.25);
      CRUISE_MAX = b.comment(
            "Cruise speed cap in blocks per tick. 4.4444 is 320 km/h, a relaxed but usable cruise. The cruise engine never pushes past it, and cruise never lights PUSH on its own."
         )
         .defineInRange("cruiseMaxBlocksPerTick", 4.4444, 1.0, 20.0);
      b.pop();
      b.comment(
            "Maneuver flight: the aircraft style control feel of the REALISTIC control mode. Every value is read on the tick it is used, so moving a slider changes the feel immediately; the config screen shows pilot units (deg/s, deg, %, 1/s) while this file stores tick units."
         )
         .push("maneuver");
      MANEUVER_PITCH_RATE = b.comment("Max body pitch rate in radians per tick. 0.09 is about 103 deg/s.").defineInRange("maxPitchRate", 0.09, 0.01, 0.3);
      MANEUVER_YAW_RATE = b.comment("Max body yaw rate in radians per tick. 0.032 is about 37 deg/s.").defineInRange("maxYawRate", 0.032, 0.003, 0.15);
      MANEUVER_ROLL_RATE = b.comment("Max body roll rate in radians per tick. 0.15 is about 172 deg/s.").defineInRange("maxRollRate", 0.15, 0.02, 0.4);
      MANEUVER_STICK_SENSITIVITY = b.comment(
            "Mouse travel (degrees per tick) that counts as one unit of stick deflection. 0.22 means about 4.5 degrees of travel reaches full stick."
         )
         .defineInRange("stickSensitivity", 0.22, 0.03, 1.0);
      MANEUVER_ROLL_SENSITIVITY = b.comment(
            "Extra multiplier on the roll stick only, so roll can be made heavier or lighter than pitch without touching the rate limits."
         )
         .defineInRange("rollSensitivity", 1.0, 0.1, 3.0);
      MANEUVER_ROLL_DEADZONE = b.comment("Roll input deadzone in degrees of mouse travel per tick.").defineInRange("rollDeadzoneDegrees", 0.45, 0.0, 3.0);
      MANEUVER_PITCH_DEADZONE = b.comment("Pitch input deadzone in degrees of mouse travel per tick.").defineInRange("pitchDeadzoneDegrees", 0.4, 0.0, 3.0);
      MANEUVER_STICK_CURVE = b.comment("Stick response exponent. 1.0 is linear; higher values make small movements gentler and the middle of the range finer.")
         .defineInRange("stickCurve", 1.35, 1.0, 3.0);
      MANEUVER_STICK_ATTACK = b.comment("Fraction of the target stick position reached per tick while pushing away from centre. 1.0 is instant.")
         .defineInRange("stickAttack", 0.5, 0.05, 1.0);
      MANEUVER_STICK_RELEASE = b.comment("Fraction of the target stick position reached per tick while returning to centre.")
         .defineInRange("stickRelease", 0.22, 0.05, 1.0);
      MANEUVER_RATE_RESPONSE = b.comment("How quickly the body rate chases the commanded rate, per tick. Higher is snappier, lower is heavier.")
         .defineInRange("rateResponse", 0.32, 0.05, 1.0);
      MANEUVER_RATE_DAMPING = b.comment(
            "Body rate damping multiplier applied per tick on an axis with no input. 1.0 keeps the rate, lower values settle faster."
         )
         .defineInRange("rateDamping", 0.96, 0.8, 1.0);
      MANEUVER_CROSS_BAND = b.comment(
            "Half width of the cross axis gating band. Inside the band both axes pass through; towards the edges the smaller axis is muted."
         )
         .defineInRange("crossDeadzoneBand", 0.1, 0.0, 0.5);
      MANEUVER_CROSS_MUTE = b.comment("How strongly the smaller axis is muted at the edge of the gating band.")
         .defineInRange("crossDeadzoneMute", 0.96, 0.0, 1.0);
      MANEUVER_AXIS_EXCLUSIVE = b.comment(
            "Axis mutual exclusion: with this on only the stronger of pitch and roll is passed through, so the two axes can never fight each other. Off keeps the softer gating band above (both axes pass near the cross, the weaker one is muted towards the edges)."
         )
         .define("axisExclusive", false);
      MANEUVER_HEAD_FREEZE_YAW = b.comment(
            "With this on the rendered head keeps looking along the body in the realistic takeover: the yaw/pitch steering no longer turns the head left and right."
         )
         .define("maneuverHeadFreezeYaw", true);
      MANEUVER_HEAD_PITCH_LIMIT = b.comment(
            "Maximum head pitch in degrees while flying realistically. The head animation used to slam into the up/down stops; 90 disables the limit."
         )
         .defineInRange("maneuverHeadPitchLimit", 25.0, 0.0, 90.0);
      MANEUVER_YSM_MODEL_FLIP = b.comment(
            "Flip the third person model orientation by 180 degrees when Yes Steve Model is installed. YSM custom models are modelled facing the opposite way from the vanilla player model, so without this the pilot's face points at the camera in the back view."
         )
         .define("ysmModelFlip", true);
      MANEUVER_YSM_PRONE = b.comment(
            "With the YSM glide animations muted the model keeps its idle standing pose. This tips it 90 degrees forward so the pilot lies prone along the flight direction instead of standing in mid air."
         )
         .define("ysmPronePose", true);
      MANEUVER_YSM_MUTE_ANIM = b.comment(
            "Mute Yes Steve Model's glide / jump animation conditions while the unit is flying. Off keeps the model's own elytra flight pose (the reactive lean/turn animations are part of that pose); on replaces it with the idle pose plus the prone tip above."
         )
         .define("ysmMuteGlideAnim", false);
      MANEUVER_YSM_NEUTRAL_GLIDE = b.comment(
            "Pin YSM's glide pose variables (head yaw, head pitch, elytra_rot_z) to neutral while the unit is flying. Keeps the elytra flight pose but removes the extra side lean and the climb/dive pitch built out of those variables."
         )
         .define("ysmNeutralGlideVars", true);
      MANEUVER_VELOCITY_ALIGN = b.comment(
            "Fraction per tick the velocity vector is pulled towards the nose. 0 keeps the momentum, 1 makes the aircraft fly exactly where it points."
         )
         .defineInRange("velocityAlign", 0.2, 0.0, 1.0);
      MANEUVER_BRAKE_DECAY = b.comment("Air brake (S) exponential decay per tick.").defineInRange("brakeDecay", 0.985, 0.5, 1.0);
      MANEUVER_BRAKE_LINEAR = b.comment("Air brake (S) constant speed loss per tick, on top of the decay.").defineInRange("brakeLinear", 0.01, 0.0, 0.5);
      MANEUVER_CAMERA_SMOOTHING = b.comment(
            "Camera attitude smoothing in 1/s. 16 is the tuned baseline; lower is floatier, higher locks the camera to the attitude more directly."
         )
         .defineInRange("cameraSmoothing", 16.0, 2.0, 60.0);
      MANEUVER_CAMERA_ROLL_GAIN = b.comment("How much of the aircraft roll the camera takes. 1.0 is the full roll, 0 keeps the horizon flat.")
         .defineInRange("cameraRollGain", 1.0, 0.0, 1.5);
      MANEUVER_HOVER_DOUBLE_TAP_TICKS = b.comment("Max ticks between the two jump presses that make the hover gesture. 6 ticks is 0.3 s.")
         .defineInRange("hoverDoubleTapTicks", 6, 2, 20);
      b.pop();
      b.comment(
            "Per stage visual response. Each phase owns its FOV stretch and camera buzz, and both ramp across that phase's own speed envelope, so custom speed ceilings keep working without the old Mach-anchored keyframes."
         )
         .push("stagefx");
      PUSH_FOV = b.comment("PUSH FOV multiplier at the top of its envelope. 1.0 leaves the view alone.").defineInRange("pushFov", 1.45, 1.0, 4.0);
      PUSH_BUZZ_DEG = b.comment("PUSH camera buzz amplitude in degrees at the top of its envelope.").defineInRange("pushBuzzDegrees", 0.5, 0.0, 20.0);
      PUSH_BUZZ_FREQ = b.comment(
            "PUSH buzz frequency multiplier. Do not take this far below 1.5: a slow buzz reads as a stutter or dropped frames rather than as a shake."
         )
         .defineInRange("pushBuzzFrequency", 1.7, 0.1, 10.0);
      MAX_FOV = b.comment("MAX FOV multiplier at the top of its envelope.").defineInRange("maxFov", 1.75, 1.0, 4.0);
      MAX_BUZZ_DEG = b.comment("MAX camera buzz amplitude in degrees at the top of its envelope.").defineInRange("maxBuzzDegrees", 0.83, 0.0, 20.0);
      MAX_BUZZ_FREQ = b.comment("MAX buzz frequency multiplier.").defineInRange("maxBuzzFrequency", 1.7, 0.1, 10.0);
      OVERDRIVE_FOV = b.comment(
            "OVERDRIVE FOV multiplier at the top of its envelope. Past roughly 2.4 the projected view approaches 180 degrees and starts to fold, so the handler clips it just below."
         )
         .defineInRange("overdriveFov", 2.1, 1.0, 4.0);
      OVERDRIVE_BUZZ_DEG = b.comment("OVERDRIVE camera buzz amplitude in degrees at the top of its envelope.")
         .defineInRange("overdriveBuzzDegrees", 1.6, 0.0, 20.0);
      OVERDRIVE_BUZZ_FREQ = b.comment("OVERDRIVE buzz frequency multiplier.").defineInRange("overdriveBuzzFrequency", 2.22, 0.1, 10.0);
      FOV_RELEASE_TICKS = b.comment(
            "How long the FOV takes to ease back after OVERDRIVE ends, in ticks. The move starts on the first tick and is front loaded, so 24 means about a second and a bit end to end. 0 snaps instantly."
         )
         .defineInRange("fovReleaseTicks", 24, 0, 400);
      b.pop();
      b.comment(
            "Cockpit window. In first person the fire and the condensation wrap around the camera, and the middle of the screen is exactly where they are densest. These carve one feathered hole out of the centre instead of thinning the whole effect, so the plume still frames the view but stops covering it. The hole is only applied in first person."
         )
         .push("cockpit");
      HOLE_RADIUS = b.comment("Radius of the clear window, in half screen heights. 0.34 is roughly the middle third of the screen. 0 turns the window off.")
         .defineInRange("holeRadius", 0.34, 0.0, 3.0);
      HOLE_FEATHER = b.comment("Width of the soft edge around the window. Bigger is a gentler transition.").defineInRange("holeFeather", 0.36, 0.01, 3.0);
      HOLE_MIN = b.comment(
            "How much of the effect survives in the very centre. 0.15 keeps a faint haze so the middle is clear but not empty; 0 is a fully clean window; 1 disables the cut."
         )
         .defineInRange("holeMinDensity", 0.15, 0.0, 1.0);
      HOLE_SPHERE_ENABLED = b.comment(
            "Carve a spherical window through the OVERDRIVE fireball around the pilot, so the model shows through the flame in third person. The flame still wraps the body, it is just thinner inside that ball. Only the OVERDRIVE fireball gets it: the transonic clouds and the MAX aura are left alone."
         )
         .define("sphereWindow", true);
      HOLE_SPHERE_RADIUS = b.comment(
            "Radius of that ball, in blocks. A Steve is 1.8 tall and 0.6 wide, so 0.90 only just covers the body; 1.45 opens a visible window around it with room to spare."
         )
         .defineInRange("sphereRadius", 1.45, 0.1, 6.0);
      HOLE_SPHERE_FEATHER = b.comment("Thickness of the soft rim around the ball. Bigger blends the window into the fire more gently.")
         .defineInRange("sphereFeather", 0.25, 0.01, 4.0);
      HOLE_SPHERE_MIN = b.comment("How much fire survives inside the ball. 0.30 is a see through haze, 0.45 keeps more heat, 1.0 disables the cut.")
         .defineInRange("sphereMinDensity", 0.3, 0.0, 1.0);
      b.pop();
      b.comment("OVERDRIVE meteor look: how the trail tapers.").push("trail");
      TAIL_SHARPNESS = b.comment(
            "Exponent of the tail taper. The old 2.35 left a blunt stub behind the aircraft; 4.2 keeps the body fat and then collapses into a needle point. Higher is sharper and effectively shorter."
         )
         .defineInRange("tailSharpness", 4.2, 0.5, 24.0);
      BLUE_FLAME = b.comment(
            "Blue variant of the OVERDRIVE flame. The heat ramp is the same, only the colours shade towards a cold plasma, and the head glow turns cold with it."
         )
         .define("blueFlame", false);
      TELEMETRY_LOG = b.comment(
            "Write one line per tick to logs/elytra-telemetry.csv: speed, throttle key, stage, ceiling and the velocity vector. Used to measure the boost response; off in normal play."
         )
         .define("telemetryLog", false);
      THEME_COLOR = b.comment(
            "Theme colour as a packed 0xRRGGBB integer. This is the main colour: the flame, the lightning, the glare, the darkening overlay and the blue family of the HUD are all derived from it. Default 0x5AA0FF is the blue the effects were tuned against; 0xFF8A2A is the orange set."
         )
         .defineInRange("themeColor", 5939455, 0, 16777215);
      THEME_TEXT_COLOR = b.comment(
            "Text colour as a packed 0xRRGGBB integer. The HUD palette has two base colours: the main theme colour above drives the blue accents and every effect, while this one drives the white / near neutral readouts (speed, altitude and friends). It does not touch the flame or the other effects. Default 0xFFFFFF is the white the HUD was authored with."
         )
         .defineInRange("themeTextColor", 16777215, 0, 16777215);
      TAIL_LENGTH = b.comment("Length multiplier for the fire trail, so the sharper tail can still reach back.").defineInRange("tailLength", 1.15, 0.1, 6.0);
      ABERRATION = b.comment("Radial chromatic aberration strength in OVERDRIVE. 0 disables it.").defineInRange("aberrationStrength", 1.0, 0.0, 8.0);
      GRAIN = b.comment(
            "Film grain over the OVERDRIVE picture, applied in the same pass as the aberration. 0 disables it, 0.05 is a light print texture, higher gets noisy."
         )
         .defineInRange("grainStrength", 0.05, 0.0, 1.0);
      AURA_SIZE = b.comment("Size multiplier for the subsonic and PUSH/MAX airflow flame around the aircraft. 1.0 is the tuned default.")
         .defineInRange("auraSize", 1.0, 0.1, 6.0);
      EFFECT_OFFSET_X = b.comment("Horizontal offset of the supersonic airflow and the thermal barrier heat flow, in blocks. Shared by both effects.")
         .defineInRange("effectOffsetX", 0.0, -4.0, 4.0);
      EFFECT_OFFSET_Y = b.comment("Vertical offset of the supersonic airflow and the thermal barrier heat flow, in blocks. Shared by both effects.")
         .defineInRange("effectOffsetY", 0.0, -4.0, 4.0);
      EFFECT_OFFSET_Z = b.comment("Depth offset of the supersonic airflow and the thermal barrier heat flow, in blocks. Shared by both effects.")
         .defineInRange("effectOffsetZ", 0.0, -4.0, 4.0);
      AURA_DENSITY = b.comment("Opacity multiplier for that airflow flame. Higher is a thicker sheet of air.").defineInRange("auraDensity", 1.0, 0.0, 8.0);
      DECEL_CLOUD_SIZE = b.comment(
            "Size multiplier for the two condensation puffs thrown while OVERDRIVE decelerates. 1.0 is the tuned default (0.50 then 0.30 of a standard crossing cloud)."
         )
         .defineInRange("decelCloudSize", 1.0, 0.05, 6.0);
      DECEL_CLOUD_VOLUME = b.comment("Volume multiplier for the two low pitched boom sounds that go with those puffs. 0 silences the deceleration puffs only.")
         .defineInRange("decelPuffVolume", 1.0, 0.0, 8.0);
      b.pop();
      b.comment("OVERDRIVE countdown: the three seconds of charge before the burst.").push("countdown");
      ARC_INTENSITY = b.comment("Brightness of the blue electric arcs crawling around the pilot. 0 turns them off.")
         .defineInRange("arcIntensity", 1.0, 0.0, 6.0);
      CHARGE_FOV_PULL = b.comment("How much the FOV is pulled in by the end of the countdown. 0.45 is a strong inhale; 0 disables it.")
         .defineInRange("fovPullDuringCharge", 0.45, 0.0, 0.95);
      CHARGE_SHAKE = b.comment(
            "How hard the screen buzzes during the countdown. The buzz climbs with the square of the charge progress, so the last second tears hardest. 1.0 is the tuned default; 0 keeps the countdown completely steady."
         )
         .defineInRange("chargeShakeStrength", 1.0, 0.0, 8.0);
      FOCUS_ZOOM = b.comment(
            "Zoom of the countdown close up. 1.12 pulls the view in by 12 percent on top of the FOV pull, which is what makes it read as a shot of the pilot."
         )
         .defineInRange("focusZoom", 1.12, 1.0, 3.0);
      FOCUS_BLUR = b.comment("Edge defocus during the countdown. Sharp in the middle, soft at the edges.").defineInRange("focusBlur", 1.0, 0.0, 8.0);
      FOCUS_VIGNETTE = b.comment("Vignette darkness during the countdown, centred on the pilot rather than the screen centre. 0 disables it.")
         .defineInRange("focusVignette", 0.62, 0.0, 1.0);
      FOCUS_HALO = b.comment("Soft glow hugging the pilot during the countdown, so the eye is pulled to the character instead of the middle of the frame.")
         .defineInRange("focusHalo", 0.55, 0.0, 6.0);
      FOCUS_STAR_SIZE = b.comment("Size of the charge star. Smaller values make it bigger.").defineInRange("focusStarSize", 0.63, 0.05, 8.0);
      FOCUS_STAR_ENABLED = b.comment("Draw the star burst during the countdown.").define("focusStarEnabled", true);
      FOCUS_STAR_X = b.comment(
            "Star burst sideways offset in blocks. Positive is the pilot's right. The offsets are body relative, so they follow the pilot as they turn; use them to line the star up with a custom skin."
         )
         .defineInRange("focusStarOffsetX", 0.0, -6.0, 6.0);
      FOCUS_STAR_Y = b.comment(
            "Charge star height offset in blocks from the pilot's position. 0.90 is the centre of the body; lower values drop it towards the feet."
         )
         .defineInRange("focusStarOffsetY", 0.9, -6.0, 6.0);
      FOCUS_STAR_Z = b.comment("Star burst forward offset in blocks along the facing direction. Negative pushes it behind the pilot.")
         .defineInRange("focusStarOffsetZ", 0.0, -6.0, 6.0);
      CHARGE_ORB_RADIUS = b.comment(
            "Starting radius of the charge orbs, in blocks. They have to start well outside the view, so 9 is the smallest that reads as the whole screen closing in."
         )
         .defineInRange("chargeOrbRadius", 9.0, 1.0, 64.0);
      CHARGE_ORB_VARIANCE = b.comment("How much the starting radius varies between orbs, in blocks. 0 makes every orb identical.")
         .defineInRange("chargeOrbVariance", 4.5, 0.0, 32.0);
      HUD_ENGLISH = b.comment(
            "HUD language. On: English tags (READY / CHARGING / OVERDRIVE / COOLDOWN). Off: Chinese. Only the in game readout is affected, not this config screen."
         )
         .define("hudEnglish", true);
      IMPACT_TICKS = b.comment("How long the black and white frame stays up, in ticks (20 = 1 second).").defineInRange("impactTicks", 22, 1, 120);
      IMPACT_INVERT = b.comment(
            "Alternate the polarity of the impact frame every other frame: black lines on white, then white lines on black. This is what the manga flash does, and it is what makes it read as a blinding flash. Turn it off if the strobe is uncomfortable."
         )
         .define("impactInvert", true);
      STAGE3_COOLDOWN = b.comment("Cooldown of the overload after it burns out, in ticks. 1200 is 60 s; 20 ticks = 1 s, 0 removes the wait entirely.")
         .defineInRange("stage3CooldownTicks", 1200, 0, 6000);
      STAGE3_CANCEL_COOLDOWN = b.comment("Shortened cooldown when OVERDRIVE is aborted by hand instead of running its timer out. 100 is 5 s.")
         .defineInRange("stage3CancelCooldownTicks", 100, 0, 6000);
      b.pop();
      b.comment("One shot camera punch on every ignition, in degrees of buzz amplitude.").push("impact");
      PUNCH_STAGE1 = b.comment("Punch when PUSH ignites.").defineInRange("punchDegreesStage1", 2.5, 0.0, 40.0);
      PUNCH_STAGE2 = b.comment("Punch when MAX ignites (the manual boost).").defineInRange("punchDegreesStage2", 5.0, 0.0, 40.0);
      PUNCH_STAGE3 = b.comment("Punch at the OVERDRIVE ignition, after the countdown ends.").defineInRange("punchDegreesStage3", 12.0, 0.0, 60.0);
      PUNCH_CROSSING = b.comment("Punch when the aircraft breaks Mach 1 on its own, without a boost.")
         .defineInRange("punchDegreesMach1Crossing", 2.25, 0.0, 40.0);
      b.pop();
      b.comment("Sound volumes. Values above 1 are allowed and are the point.").push("sound");
      WIND_MIN_VOLUME = b.comment("Wind volume at the stage floor (just after ignition).").defineInRange("windMinVolume", 0.75, 0.0, 8.0);
      WIND_MAX_VOLUME = b.comment("Wind volume at the stage ceiling. Interpolated linearly between the two.").defineInRange("windMaxVolume", 1.8, 0.0, 8.0);
      BOOM_VOLUME_STAGE1 = b.comment("Volume of the PUSH ignition boom.").defineInRange("boomVolumeStage1", 2.0, 0.0, 40.0);
      BOOM_VOLUME_STAGE2 = b.comment("Volume of the MAX ignition boom.").defineInRange("boomVolumeStage2", 6.0, 0.0, 40.0);
      BOOM_VOLUME_CROSSING = b.comment("Volume of the plain Mach 1 sonic boom.").defineInRange("boomVolumeMach1Crossing", 2.2, 0.0, 40.0);
      REMOTE_BOOM_VOLUME = b.comment("Volume of another player's supersonic fly-by boom.").defineInRange("remoteBoomVolume", 1.0, 0.0, 4.0);
      REMOTE_MASTER_VOLUME = b.comment(
            "Master volume of all third person (observer side) sounds of other players: their flight loops and the boost / boom cues. The individual third person sliders and this master multiply each other."
         )
         .defineInRange("remoteMasterVolume", 1.0, 0.0, 4.0);
      REMOTE_OD_VOLUME = b.comment("Volume of another player's OVERDRIVE pass (audible to 50 km).").defineInRange("remoteOdVolume", 1.0, 0.0, 4.0);
      REMOTE_FLIGHT_VOLUME = b.comment("Volume of the continuous flight loop of other players.").defineInRange("remoteFlightVolume", 1.0, 0.0, 4.0);
      REMOTE_AIR_VOLUME = b.comment("Third person airflow (cruise) volume multiplier.").defineInRange("remoteAirVolume", 1.0, 0.0, 4.0);
      REMOTE_SUB_VOLUME = b.comment("Third person subsonic flight volume multiplier.").defineInRange("remoteSubVolume", 1.0, 0.0, 4.0);
      REMOTE_SUPER_VOLUME = b.comment("Third person supersonic flight volume multiplier.").defineInRange("remoteSuperVolume", 1.0, 0.0, 4.0);
      SOUND_PROBE = b.comment("Log a sound probe line every second (sound diagnostics).").define("soundProbe", true);
      VOLUME_COOLDOWN = b.comment("Volume of the chime played when the OVERDRIVE cooldown finishes.").defineInRange("volumeCooldownReady", 0.95, 0.0, 8.0);
      MASTER_VOLUME = b.comment("Master volume for the mod's effects and cockpit sounds. 1.0 keeps the tuned levels.")
         .defineInRange("masterVolume", 1.0, 0.0, 4.0);
      WIND_PUSH_VOLUME = b.comment("Wind loop volume multiplier in PUSH.").defineInRange("windPushVolume", 1.0, 0.0, 4.0);
      WIND_MAX_VOLUME_MULT = b.comment("Wind loop volume multiplier in MAX.").defineInRange("windMaxVolumeMult", 1.0, 0.0, 4.0);
      WIND_OD_VOLUME_MULT = b.comment("Wind loop volume multiplier in OVERDRIVE.").defineInRange("windOverdriveVolume", 1.0, 0.0, 4.0);
      BOOST_BOOM_VOLUME = b.comment("Volume of the PUSH to MAX boost boom.").defineInRange("boostBoomVolume", 1.0, 0.0, 4.0);
      CROSSING_BOOM_VOLUME = b.comment("Volume of the plain Mach 1 sonic boom.").defineInRange("crossingBoomVolume", 1.0, 0.0, 4.0);
      ALARM_VOLUME = b.comment("Volume of the warning beeps (overheat alarm and friends).").defineInRange("alarmVolume", 1.0, 0.0, 4.0);
      CRUISE_EDGE_VOLUME = b.comment("Volume of the two-beep cue played entering / leaving the powered band.").defineInRange("cruiseEdgeVolume", 1.0, 0.0, 4.0);
      OD_IGNITION_VOLUME = b.comment("Volume of the OVERDRIVE ignition boom.").defineInRange("overdriveIgnitionVolume", 1.0, 0.0, 4.0);
      OD_EXIT_VOLUME = b.comment("Volume of the OVERDRIVE exit flash explosion (the bright flash that ends the burn).")
         .defineInRange("overdriveExitVolume", 1.0, 0.0, 4.0);
      COOLDOWN_VOLUME = b.comment("Volume of the overdrive cooldown-finished chime.").defineInRange("cooldownReadyVolume", 1.0, 0.0, 4.0);
      PANEL_VOLUME = b.comment("Volume of the control panel UI sounds.").defineInRange("panelUiVolume", 1.0, 0.0, 4.0);
      ENGINE_VOLUME = b.comment("Volume of the thruster jet engine: the cruise bed, the spool up/down transition piece and the boost burst.")
         .defineInRange("engineVolume", 1.0, 0.0, 4.0);
      JETPACK_BUILD_VOLUME = b.comment(
            "Volume of the thruster shell build / stow servo sounds: the noise the backpack makes when it materialises and when it folds away."
         )
         .defineInRange("jetpackBuildVolume", 1.0, 0.0, 4.0);
      VOICE_VOLUME = b.comment("Playback volume of the cockpit voice callouts. 1.0 is the baked asset level; values above 1 push the voices further forward.")
         .defineInRange("voiceVolume", 1.0, 0.0, 6.0);
      b.pop();
      b.comment(
            "Custom hotkeys. Format: S:k82 single key, C:k29+k82 combination held together, M:k82x3@250 three presses inside 250 ms; empty means unbound. k<code> is a GLFW key code, m<button> a mouse button."
         )
         .push("hotkeys");
      BIND_PANEL = b.comment("Control panel key (default R).").define("bindPanel", "S:k82");
      BIND_BOOST = b.comment("Thruster BOOST key (default V).").define("bindBoost", "S:k86");
      BIND_AUTOPILOT = b.comment("Autopilot toggle. Unbound by default.").define("bindAutopilot", "");
      BIND_SPEED_LOCK = b.comment("Speed lock toggle. Unbound by default.").define("bindSpeedLock", "");
      BIND_CAM_NEAR = b.comment("Camera distance, zoom in (default left bracket).").define("bindCameraNear", "S:k91");
      BIND_CAM_FAR = b.comment("Camera distance, zoom out (default right bracket).").define("bindCameraFar", "S:k93");
      b.pop();
      b.comment("Stage floors, wind and turn behaviour for the powered phases.").push("overdrive");
      STAGE1_MIN = b.comment("PUSH ignition kick / speed floor.").defineInRange("stage1Min", 5.0, 0.0, 60.0);
      STAGE2_MIN = b.comment("MAX ignition kick / speed floor.").defineInRange("stage2Min", 10.0, 0.0, 80.0);
      STAGE2_WIND_PITCH = b.comment("Extra wind pitch in MAX.").defineInRange("stage2WindPitchBonus", 0.35, 0.0, 4.0);
      STAGE2_WIND_VOLUME = b.comment("Wind volume multiplier in MAX.").defineInRange("stage2WindVolumeMultiplier", 0.75, 0.0, 8.0);
      STAGE2_WIND_CURVE = b.comment(
            "Loudness curve of the supersonic airflow: the wind at Mach 1 stays exactly where it is now (that is the floor) and this adds up to the given factor at the top of the envelope, so the faster you fly the louder the air gets. 0 = flat, 1 = twice as loud at the ceiling, 2 = three times."
         )
         .defineInRange("stage2WindSpeedCurve", 1.0, 0.0, 4.0);
      STAGE2_WIND_DELAY = b.comment("Ticks to wait after the MAX boom before the wind fades in. 20 ticks = 1 s. Gives the boom an empty pocket to land in.")
         .defineInRange("stage2WindDelayTicks", 36, 0, 400);
      BOOM_SHAKE_BONUS = b.comment(
            "Extra camera buzz in degrees right at the boom, decaying over about half a second. MAX uses the full value, PUSH half of it."
         )
         .defineInRange("boomShakeBonus", 5.0, 0.0, 40.0);
      ENABLE_BOOM_RING = b.comment("Draw the expanding shockwave ring on screen when a boom fires.").define("enableBoomRing", true);
      ENABLE_TURN_ASSIST = b.comment("While a stage is burning, steer the velocity towards where you are looking.").define("enableTurnAssist", true);
      TURN_RATE = b.comment("Steering speed in degrees per tick while a stage is burning. 180 would be instant; 12 is a hard jet turn.")
         .defineInRange("turnRatePerTick", 12.0, 1.0, 180.0);
      TURN_SPEED_COST = b.comment("Fraction of speed lost when turning a full 180 degrees. 0 disables the cost.")
         .defineInRange("turnSpeedCost", 0.18, 0.0, 1.0);
      GLIDE_DAMPING_PCT = b.comment(
            "Global glide damping: percent of speed lost per second while a stage burns with the throttle released. Vanilla elytra physics already bleeds speed on its own. 0 adds nothing; negative values are glide assist and let the aircraft hang onto its speed."
         )
         .defineInRange("glideDampingPercentPerSecond", 0.0, -20.0, 40.0);
      b.push("stage3");
      STAGE3_MIN = b.comment("OVERDRIVE ignition kick / speed floor.").defineInRange("stage3Min", 30.0, 0.0, 160.0);
      STAGE3_UNWIND = b.comment(
            "How much the envelope target falls per tick after OVERDRIVE burns out. 0.22 is about 6 s from Mach 3 down to the MAX cruise ceiling."
         )
         .defineInRange("stage3UnwindPerTick", 0.22, 0.01, 4.0);
      STAGE3_ACCEL_KMH_PER_SEC = b.comment(
            "OVERDRIVE boost in km/h per second of boost. The burnout speed is the ignition speed (2.05 Mach) plus this value times the burn time (15 s with the default 360 tick duration minus the 3 s charge). Handy stops: 325 = 6 Mach, 2301 = 30 Mach (default), 8063 = 100 Mach. Raise it and the burnout speed rises linearly."
         )
         .defineInRange("stage3AccelKmhPerSec", 2301.0, 325.0, 8063.0);
      STAGE3_FALLBACK_KMH_PER_SEC = b.comment(
            "Linear fall back to the MAX ceiling after the overload, in km/h per second. 720 walks a 10000 km/h burnout down to 3 Mach (3704 km/h) in about 9 s instead of the quadratic drag cliff that stopped the aircraft in a couple of seconds."
         )
         .defineInRange("stage3FallbackKmhPerSec", 2000.0, 20.0, 4000.0);
      STAGE3_BOOM_VOLUME = b.comment("Volume of the OVERDRIVE boom. Values above 1 are allowed and are the point.")
         .defineInRange("stage3BoomVolume", 12.0, 0.0, 40.0);
      STAGE3_DURATION = b.comment(
            "How long OVERDRIVE lasts before it falls back to MAX, in ticks. Default 360 = 3 s countdown + 10 s of wind (until the alarm ends), then it drops to MAX. 20 ticks = 1 s."
         )
         .defineInRange("stage3DurationTicks", 360, 20, 4800);
      STAGE3_WIND_PITCH = b.comment("Extra wind pitch in OVERDRIVE.").defineInRange("stage3WindPitchBonus", 0.6, 0.0, 6.0);
      STAGE3_WIND_VOLUME = b.comment("Volume of the OVERDRIVE wind track (absolute, values above 1 are allowed).")
         .defineInRange("stage3WindVolume", 40.0, 0.0, 160.0);
      STAGE3_WIND_DELAY = b.comment("Ticks to wait after the OVERDRIVE boom before the wind fades in.").defineInRange("stage3WindDelayTicks", 45, 0, 600);
      b.pop();
      b.pop();
      b.push("hud");
      ENABLE_HUD = b.comment("Show the speed / Mach / altitude readout.").define("enableHud", true);
      HUD_OFFSET_X = b.comment("Instrument panel horizontal offset in 854x480 HUD units (positive moves it right).").defineInRange("hudOffsetX", 0.0, -300.0, 300.0);
      HUD_OFFSET_Y = b.comment("Instrument panel vertical offset in 854x480 HUD units (positive moves it down).").defineInRange("hudOffsetY", 0.0, -300.0, 300.0);
      MILESTONE_SONIC_BARRIER = b.comment("Internal: the sound barrier milestone has already been granted.").define("milestoneSonicBarrier", false);
      MILESTONE_OVERDRIVE = b.comment("Internal: the overdrive milestone has already been granted.").define("milestoneOverdrive", false);
      MILESTONE_BORDER_LEAP = b.comment("Internal: the border leap milestone has already been granted.").define("milestoneBorderLeap", false);
      HUD_ONLY_IN_OVERDRIVE = b.comment("Only show the readout while an overdrive stage is burning.").define("hudOnlyInOverdrive", false);
      SPEED_UNIT = b.comment("Speed unit for the HUD and the flight log: KPH (km/h) or MPH.").defineEnum("speedUnit", FxConfig.SpeedUnit.KPH);
      HUD_X = b.comment("Readout X offset in pixels.").defineInRange("hudX", 6, 0, 4000);
      HUD_Y = b.comment("Readout Y offset in pixels (positive = lower).").defineInRange("hudY", 0, -400, 4000);
      HUD_BLINK = b.comment("Blink the readout when the speed approaches the stage ceiling.").define("blinkNearTopSpeed", true);
      UI_STYLE = b.comment(
            "Skin of the in-game interfaces: MACH is the authored white panel and HUD design; VANILLA is a Minecraft style skin (flat grey container, square beveled frames, no glow, shorter fades) with exactly the same pages, buttons, values and HUD readouts. The control panel also carries a style switch in its top right corner and the first run setup asks once, so this value can be changed in game."
         )
         .defineEnum("uiStyle", FxConfig.UiStyle.MACH);
      VANILLA_ACCENT_COLOR = b.comment(
            "Vanilla skin accent colour as a packed 0xRRGGBB integer: gauge fills, the stick dot, active states and the panel accents. Edited by the control panel colour row while the vanilla skin is selected. It does not affect the MACH skin or any world effect."
         )
         .defineInRange("vanillaAccentColor", 8191100, 0, 16777215);
      VANILLA_TEXT_COLOR = b.comment(
            "Vanilla skin text colour as a packed 0xRRGGBB integer: the HUD readouts and the panel text. Edited by the control panel colour row while the vanilla skin is selected."
         )
         .defineInRange("vanillaTextColor", 16777215, 0, 16777215);
      b.pop();
      b.comment("Per effect switches. Turn one off to isolate what the others are doing.").push("effects");
      ENABLE_FIRE = b.comment("OVERDRIVE fire trail: the big flame of the overload.").define("enableFire", true);
      JETPACK_ENABLED = b.comment(
            "Show the Mach drive shell on the pilot's back. The afterburner works independently."
         )
         .define("enableJetpack", true);
      ALWAYS_SHOW_DRIVE = b.comment("Keep the drive visible while equipped, including before takeoff. Requires enableJetpack.")
         .define("alwaysShowDrive", false);
      ENABLE_AURA = b.comment(
            "Supersonic aura: the small flame that trails the aircraft once it is past Mach 1, before the OVERDRIVE fireball. This is a different effect from the speed lines."
         )
         .define("enableSupersonicAura", true);
      ENABLE_VAPOUR = b.comment("Sonic boom condensation cloud: the funnel thrown at the Mach 1 crossing and at the OVERDRIVE ignition.")
         .define("enableVapour", true);
      ENABLE_SPEED_LINES = b.comment("Speed lines: the streaks racing past the camera at speed.").define("enableSpeedLines", true);
      ENABLE_SHOCKWAVES = b.comment("Shockwave rings thrown by each ignition.").define("enableShockwaves", true);
      ENABLE_ARCS = b.comment("Blue electric arcs during the countdown.").define("enableArcs", true);
      FIRST_PERSON_CLEAN = b.comment(
            "In first person, skip the countdown vignette and the pilot halo so the cockpit view stays clean. The stars and the black and white hit still play."
         )
         .define("cleanFirstPersonCountdown", true);
      HIDE_HAND_FIRST_PERSON = b.comment(
            "Hide the first person hand while the aircraft is flying. Off keeps the hand visible (still decoupled from the view angles)."
         )
         .define("hideHandInFirstPerson", true);
      HIDE_CROSSHAIR_IN_FLIGHT = b.comment("Hide the vanilla crosshair while the aircraft is flying or hovering.").define("hideCrosshairInFlight", true);
      ENABLE_CONTRAIL = b.comment(
            "Contrail: the long cloud of condensation the aircraft leaves hanging in the world. Our own world space geometry, so it stays visible no matter which chunks are loaded and no matter how close the render distance is."
         )
         .define("enableContrail", true);
      CONTRAIL_LIFETIME_SECONDS = b.comment(
            "How many seconds one contrail segment hangs in the world before it dissolves. Larger = the trail lingers longer and stretches further behind the aircraft."
         )
         .defineInRange("contrailLifetimeSeconds", 45.0, 20.0, 300.0);
      CONTRAIL_WIDTH_SCALE = b.comment("Contrail cloud width multiplier. 1.0 is the tuned look; raise it for a fatter cloud, lower it for a thin vapour line.")
         .defineInRange("contrailWidthScale", 1.0, 0.3, 3.0);
      CONTRAIL_START_GAP = b.comment(
            "How many blocks behind the aircraft the visible cloud starts. A real contrail only shows a little way behind the engine, so the trail should not touch the model."
         )
         .defineInRange("contrailStartGap", 10.0, 0.0, 80.0);
      CONTRAIL_MIN_ALTITUDE = b.comment(
            "Contrails only condense in cold high air. No new cloud is created below this radar altitude (the RALT number in the HUD); a trail already in the air keeps hanging until it ages out."
         )
         .defineInRange("contrailMinAltitude", 2000.0, 0.0, 20000.0);
      CONTRAIL_MAX_ALTITUDE = b.comment(
            "Contrails stop condensing above this radar altitude too: 20000 blocks (20 km) by default. Same rule as the lower bound - a trail already in the air keeps hanging until it ages out."
         )
         .defineInRange("contrailMaxAltitude", 20000.0, 0.0, 200000.0);
      b.pop();
      b.comment("Lighting for the non-emissive drive shell only.").push("driveLighting");
      DRIVE_LIGHT_ENABLED = b.comment("Disable to use vanilla packed entity light.").define("enabled", true);
      DRIVE_LIGHT_MODE = b.comment("AUTO prefers the entity layer under shaders. ADAPTIVE uses independent world probes.")
         .defineEnum("mode", DriveLightMode.AUTO);
      DRIVE_LIGHT_RADIUS = b.defineInRange("localLightRadius", 12, 4, 16);
      DRIVE_MAX_LIGHTS = b.defineInRange("maxLights", 6, 1, 8);
      DRIVE_OCCLUSION = b.comment("Test walls and pilot in independent mode.").define("occlusionEnabled", true);
      DRIVE_UPDATE_RATE = b.comment("Target probe rate per second (quantized to ticks).").defineInRange("updateRate", 5, 5, 10);
      DRIVE_SMOOTHING_TAU = b.comment("Exponential response time in seconds.").defineInRange("smoothingTau", 0.15, 0.05, 0.6);
      DRIVE_LIGHT_DEBUG = b.define("debugLighting", false);
      b.pop();
      b.comment("Optional Iris integration. Without an active shader pack the original paths are used.").push("irisCompat");
      THRUSTER_SHADER_PACK_MODE = b.comment("AUTO keeps the ray-marched flame. VANILLA_RENDERTYPE uses the simplified textured mesh and quads.")
         .defineEnum("thrusterShaderPackMode", ThrusterMode.AUTO);
      THRUSTER_LIMIT_DRAW_BUFFERS = b.comment("Limit raw effects, including forced vapor shader, to color attachment zero. Disable for A/B diagnosis only.")
         .define("thrusterLimitDrawBuffers", true);
      THRUSTER_SHADER_PACK_EXPOSURE = b.comment("Raw RGB multiplier before gamma. Compare 1, 2 and 3.")
         .defineInRange("thrusterShaderPackExposure", 1.0, 0.0, 8.0);
      THRUSTER_SHADER_PACK_GAMMA = b.comment("Raw output gamma. 1 preserves the original transfer.")
         .defineInRange("thrusterShaderPackGamma", 1.0, 0.25, 4.0);
      THRUSTER_DEBUG_LOG = b.comment("Log framebuffer and sampled depth status on changes.")
         .define("thrusterDebugLog", false);
      WING_VAPOR_SHADER_PACK_MODE = b.comment("AUTO uses vanilla RenderType when a pack is active.")
         .defineEnum("wingVaporShaderPackMode", VaporMode.AUTO);
      WING_VAPOR_IRIS_RENDER_TYPE = b.comment("Shader pack path. EYES is additive.")
         .defineEnum("wingVaporIrisRenderType", VaporType.ENTITY_TRANSLUCENT);
      WING_VAPOR_FALLBACK_LAYERS = b.comment("Number of textured layers.")
         .defineInRange("wingVaporFallbackLayers", 3, 2, 3);
      WING_VAPOR_FALLBACK_BRIGHTNESS = b.comment("Tint multiplier of the textured layers.")
         .defineInRange("wingVaporFallbackBrightness", 1.0, 0.0, 3.0);
      WING_VAPOR_SHADER_PACK_BRIGHTNESS = b.comment("Extra brightness for FORCE_SHADER only.")
         .defineInRange("wingVaporShaderPackBrightness", 1.0, 0.0, 8.0);
      WING_VAPOR_DEBUG_LOG = b.comment("Log wing render path changes.")
         .define("wingVaporDebugLog", false);
      b.pop();
      b.comment("Local wingtip condensation during high-G manoeuvres.").push("wingVapor");
      WING_VAPOR_ENABLED = b.comment("Enable local wingtip condensation during manoeuvres.")
         .define("wingVaporEnabled", true);
      WING_VAPOR_LIFETIME_TICKS = b.comment("Time in ticks before a wingtip trail sample completely evaporates.")
         .defineInRange("wingVaporLifetimeTicks", 100, 5, 600);
      WING_VAPOR_SAMPLE_SPACING = b.comment("Distance in blocks between new wingtip samples.")
         .defineInRange("wingVaporSampleSpacing", 0.5, 0.1, 5.0);
      WING_VAPOR_MAX_POINTS = b.comment("Maximum stored samples per wing. Older samples are thinned first.")
         .defineInRange("wingVaporMaxPoints", 192, 16, 1024);
      WING_VAPOR_START_WIDTH = b.comment("Initial ribbon half-width in blocks.")
         .defineInRange("wingVaporStartWidth", 0.06, 0.005, 1.0);
      WING_VAPOR_GROW_WIDTH = b.comment("Additional half-width in blocks at the end of the trail lifetime.")
         .defineInRange("wingVaporGrowWidth", 0.9, 0.0, 5.0);
      WING_VAPOR_TIP_HALF_SPAN = b.comment("Distance in blocks from the centreline to each wingtip.")
         .defineInRange("wingVaporTipHalfSpan", 1.1, 0.05, 10.0);
      WING_VAPOR_TIP_FORWARD_OFFSET = b.comment("Wingtip offset in blocks along the direction of flight.")
         .defineInRange("wingVaporTipForwardOffset", 0.0, -10.0, 10.0);
      WING_VAPOR_TIP_UP_OFFSET = b.comment("Wingtip offset in blocks along the aircraft up axis.")
         .defineInRange("wingVaporTipUpOffset", 0.0, -10.0, 10.0);
      WING_VAPOR_G_START = b.comment("Transverse acceleration in G where condensation begins.")
         .defineInRange("wingVaporGStart", 2.0, 0.0, 500.0);
      WING_VAPOR_G_FULL = b.comment("Transverse acceleration in G for full condensation. Set above GStart.")
         .defineInRange("wingVaporGFull", 6.0, 0.1, 1000.0);
      WING_VAPOR_OMEGA_START = b.comment("Angular speed in radians per tick where condensation begins.")
         .defineInRange("wingVaporOmegaStart", 0.025, 0.0, 1.0);
      WING_VAPOR_OMEGA_FULL = b.comment("Angular speed in radians per tick for full condensation. Set above OmegaStart.")
         .defineInRange("wingVaporOmegaFull", 0.085, 0.001, 2.0);
      WING_VAPOR_MIN_SPEED = b.comment("Minimum flight speed in blocks per tick for wingtip vapour.")
         .defineInRange("wingVaporMinSpeed", 0.6, 0.0, 200.0);
      WING_VAPOR_FULL_SPEED = b.comment("Speed in blocks per tick for full strength. Set above MinSpeed.")
         .defineInRange("wingVaporFullSpeed", 1.5, 0.01, 400.0);
      WING_VAPOR_RISE_RATE = b.comment("Fraction of the remaining intensity increase applied each tick.")
         .defineInRange("wingVaporRiseRate", 0.48, 0.01, 1.0);
      WING_VAPOR_FALL_RATE = b.comment("Fraction of the remaining intensity decrease applied each tick.")
         .defineInRange("wingVaporFallRate", 0.16, 0.01, 1.0);
      WING_VAPOR_NOISE = b.comment("Turbulence of ageing wingtip trails.")
         .defineInRange("wingVaporNoise", 1.0, 0.0, 3.0);
      WING_VAPOR_SOFTNESS = b.comment("Softness of wingtip trail edges.")
         .defineInRange("wingVaporSoftness", 1.0, 0.1, 3.0);
      WING_VAPOR_STREAK_FREQUENCY = b.comment("Longitudinal noise frequency multiplier.")
         .defineInRange("wingVaporStreakFrequency", 1.0, 0.05, 5.0);
      WING_VAPOR_BRIGHTNESS = b.comment("Wingtip vapour brightness multiplier.")
         .defineInRange("wingVaporBrightness", 1.0, 0.0, 2.0);
      WING_VAPOR_RENDER_DISTANCE = b.comment("Maximum camera distance in blocks for wingtip trail rendering.")
         .defineInRange("wingVaporRenderDistance", 256.0, 8.0, 2048.0);
      b.pop();
      b.comment("Internal: bumped whenever the mod migrates defaults, so an old config file follows the new envelope without the player deleting it.")
         .push("internal");
      CONFIG_REVISION = b.comment(
            "Configuration revision. On start the mod rewrites only the defaults it changed in a newer revision (logged), and leaves every other key - including your own edits - untouched. Do not edit by hand."
         )
         .defineInRange("configRevision", 23, 0, 100000);
      b.pop();
      SPEC = b.build();
   }

   public static enum FlightControlMode {
      POINT,
      REALISTIC;
   }

   public static enum SpeedUnit {
      KPH,
      MPH;
   }

   public static enum UiStyle {
      MACH,
      VANILLA;
   }
}
