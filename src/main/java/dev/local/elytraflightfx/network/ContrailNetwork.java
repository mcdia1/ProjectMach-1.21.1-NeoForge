package dev.local.elytraflightfx.network;

import dev.local.elytraflightfx.client.ClientContrailSync;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ContrailNetwork {
   private static final String VERSION = "17";
   public static final int PEER_OP_HELLO = 0;
   public static final int PEER_OP_ANCHOR = 1;
   public static final int PEER_OP_CHUNK_PUSH = 2;
   public static final int PEER_OP_CHUNK_PREPARE = 3;
   public static final int PEER_OP_CHUNK_FORCE = 4;
   public static final int PEER_OP_CHUNK_UNFORCE = 5;
   public static final int PEER_OP_CHUNK_STATUS = 6;
   public static final int PEER_OP_CHUNK_DISK = 7;
   public static final int PEER_OP_SURFACE = 8;
   public static final int PEER_OP_ROTATION = 9;
   public static final int PEER_OP_CLEAR_GLIDE = 10;
   public static final int PEER_OP_CACHE_RADIUS = 11;
   public static final int PEER_OP_STATUS = 12;
   public static final int PEER_OP_PROTECT = 13;
   public static final int PEER_OP_RESUME = 14;
   public static final int PEER_OP_SURFACE_RESCUE = 15;
   public static final int PEER_STATUS_FAIL = 0;
   public static final int PEER_STATUS_OK = 1;
   public static final int FXE_VAPOUR = 1;
   public static final int HEAD_FLAG_REALISTIC = 1;
   public static final int HEAD_FLAG_FALL_FLYING = 2;
   public static final int HEAD_FLAG_HOVER = 4;
   public static final int FX_UNIT = 1;
   public static final int FX_BURNER = 2;
   public static final int FX_OVERDRIVE = 4;
   public static final int FX_COUNTDOWN = 8;
   public static final int FX_JETPACK = 16;

   public static void register(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar(VERSION);
      registrar.playToServer(C2SSamples.TYPE, StreamCodec.ofMember(C2SSamples::encode, C2SSamples::decode), C2SSamples::handle);
      registrar.playToClient(S2CSamples.TYPE, StreamCodec.ofMember(S2CSamples::encode, S2CSamples::decode), S2CSamples::handle);
      registrar.playToServer(C2SHead.TYPE, StreamCodec.ofMember(C2SHead::encode, C2SHead::decode), C2SHead::handle);
      registrar.playToClient(S2CHead.TYPE, StreamCodec.ofMember(S2CHead::encode, S2CHead::decode), S2CHead::handle);
      registrar.playToServer(C2SFxEvent.TYPE, StreamCodec.ofMember(C2SFxEvent::encode, C2SFxEvent::decode), C2SFxEvent::handle);
      registrar.playToClient(S2CFxEvent.TYPE, StreamCodec.ofMember(S2CFxEvent::encode, S2CFxEvent::decode), S2CFxEvent::handle);
      registrar.playToServer(C2SSonicBoom.TYPE, StreamCodec.ofMember(C2SSonicBoom::encode, C2SSonicBoom::decode), C2SSonicBoom::handle);
      registrar.playToClient(S2CSonicBoom.TYPE, StreamCodec.ofMember(S2CSonicBoom::encode, S2CSonicBoom::decode), S2CSonicBoom::handle);
      registrar.playToServer(C2SAudioCue.TYPE, StreamCodec.ofMember(C2SAudioCue::encode, C2SAudioCue::decode), C2SAudioCue::handle);
      registrar.playToClient(S2CAudioCue.TYPE, StreamCodec.ofMember(S2CAudioCue::encode, S2CAudioCue::decode), S2CAudioCue::handle);
      registrar.playToServer(C2SPeerRequest.TYPE, StreamCodec.ofMember(C2SPeerRequest::encode, C2SPeerRequest::decode), C2SPeerRequest::handle);
      registrar.playToClient(S2CPeerReply.TYPE, StreamCodec.ofMember(S2CPeerReply::encode, S2CPeerReply::decode), S2CPeerReply::handle);
      registrar.playToServer(C2SPathHeights.TYPE, StreamCodec.ofMember(C2SPathHeights::encode, C2SPathHeights::decode), C2SPathHeights::handle);
      registrar.playToClient(S2CPathHeights.TYPE, StreamCodec.ofMember(S2CPathHeights::encode, S2CPathHeights::decode), S2CPathHeights::handle);
   }

   public static void sendPeerRequest(int seq, int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
      PacketDistributor.sendToServer(new ContrailNetwork.C2SPeerRequest(seq, op, x, y, z, yaw, pitch, a, b));
   }

   public static void sendPeerReply(ServerPlayer to, int seq, int op, int status, int i1, int i2, int i3) {
      if (to != null) {
         try {
            PacketDistributor.sendToPlayer(to, new ContrailNetwork.S2CPeerReply(seq, op, status, i1, i2, i3));
         } catch (Throwable var8) {
         }
      }
   }

   public static void requestPathHeights(int[] xs, int[] zs) {
      if (xs != null && zs != null && xs.length != 0) {
         PacketDistributor.sendToServer(new ContrailNetwork.C2SPathHeights(xs, zs));
      }
   }

   public static void sendPathHeights(ServerPlayer to, int[] xs, int[] zs, int[] hs) {
      if (to != null && xs != null && zs != null && hs != null && xs.length != 0) {
         try {
            PacketDistributor.sendToPlayer(to, new ContrailNetwork.S2CPathHeights(xs, zs, hs));
         } catch (Throwable var5) {
         }
      }
   }

   public static void sendPeerHello(ServerPlayer to, boolean allowed, int worldHash) {
      sendPeerReply(to, 0, 0, allowed ? 1 : 0, worldHash, 0, 0);
   }

   public static void sendSonicBoom(double x, double y, double z, float speed) {
      PacketDistributor.sendToServer(new ContrailNetwork.C2SSonicBoom(x, y, z, speed));
   }

   public static void sendAudioCue(int kind, double x, double y, double z) {
      PacketDistributor.sendToServer(new ContrailNetwork.C2SAudioCue(kind, x, y, z));
   }

   public static void sendFxEvent(int type, double x, double y, double z, float ax, float ay, float az, float a, float b, float c) {
      PacketDistributor.sendToServer(new ContrailNetwork.C2SFxEvent(type, x, y, z, ax, ay, az, a, b, c));
   }

   public static void sendHead(
      UUID playerId,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      float qx,
      float qy,
      float qz,
      float qw,
      int flags,
      int fxFlags,
      int stage,
      float throttle,
      float plume,
      float reveal,
      float countdownProgress,
      float odElapsed,
      float odScale,
      float odCamDist
   ) {
      PacketDistributor.sendToServer(
         new ContrailNetwork.C2SHead(
            playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags, fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist
         )
      );
   }

   public static void sendSamples(float[] points, float[] ages, int count) {
      if (count > 0) {
         PacketDistributor.sendToServer(new ContrailNetwork.C2SSamples(count, points, ages));
      }
   }

   private static void writePoints(FriendlyByteBuf buf, int count, float[] points, float[] ages) {
      buf.writeVarInt(count);

      for (int i = 0; i < count; i++) {
         buf.writeFloat(points[i * 3]);
         buf.writeFloat(points[i * 3 + 1]);
         buf.writeFloat(points[i * 3 + 2]);
         buf.writeFloat(ages == null ? 0.0F : ages[i]);
      }
   }

   private static ContrailNetwork.Batch readPoints(FriendlyByteBuf buf) {
      int count = Math.max(0, Math.min(2048, buf.readVarInt()));
      float[] points = new float[count * 3];
      float[] ages = new float[count];

      for (int i = 0; i < count; i++) {
         points[i * 3] = buf.readFloat();
         points[i * 3 + 1] = buf.readFloat();
         points[i * 3 + 2] = buf.readFloat();
         ages[i] = buf.readFloat();
      }

      return new ContrailNetwork.Batch(points, ages, count);
   }

   private ContrailNetwork() {
   }

   private static final class Batch {
      final float[] points;
      final float[] ages;
      final int count;

      Batch(float[] points, float[] ages, int count) {
         this.points = points;
         this.ages = ages;
         this.count = count;
      }
   }

   public static final class C2SAudioCue implements CustomPacketPayload {
      public static final Type<C2SAudioCue> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2saudiocue"));

      @Override
      public Type<C2SAudioCue> type() {
         return TYPE;
      }

      private final int kind;
      private final double x;
      private final double y;
      private final double z;

      public C2SAudioCue(int kind, double x, double y, double z) {
         this.kind = kind;
         this.x = x;
         this.y = y;
         this.z = z;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeByte(this.kind);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
      }

      public static ContrailNetwork.C2SAudioCue decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.C2SAudioCue(buf.readByte() & 255, buf.readDouble(), buf.readDouble(), buf.readDouble());
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            ServerLevel level = from.serverLevel();
            ContrailNetwork.S2CAudioCue forwarded = new ContrailNetwork.S2CAudioCue(from.getId(), this.kind, this.x, this.y, this.z);

            for (ServerPlayer other : level.players()) {
               if (other != from) {
                  try {
                     PacketDistributor.sendToPlayer(other, forwarded);
                  } catch (Throwable var9) {
                  }
               }
            }
         }
      }
   }

   public static final class C2SFxEvent implements CustomPacketPayload {
      public static final Type<C2SFxEvent> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2sfxevent"));

      @Override
      public Type<C2SFxEvent> type() {
         return TYPE;
      }

      private final int type;
      private final double x;
      private final double y;
      private final double z;
      private final float ax;
      private final float ay;
      private final float az;
      private final float a;
      private final float b;
      private final float c;

      public C2SFxEvent(int type, double x, double y, double z, float ax, float ay, float az, float a, float b, float c) {
         this.type = type;
         this.x = x;
         this.y = y;
         this.z = z;
         this.ax = ax;
         this.ay = ay;
         this.az = az;
         this.a = a;
         this.b = b;
         this.c = c;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeByte(this.type);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.ax);
         buf.writeFloat(this.ay);
         buf.writeFloat(this.az);
         buf.writeFloat(this.a);
         buf.writeFloat(this.b);
         buf.writeFloat(this.c);
      }

      public static ContrailNetwork.C2SFxEvent decode(FriendlyByteBuf buf) {
         int type = buf.readByte() & 255;
         double x = buf.readDouble();
         double y = buf.readDouble();
         double z = buf.readDouble();
         float ax = buf.readFloat();
         float ay = buf.readFloat();
         float az = buf.readFloat();
         float a = buf.readFloat();
         float b = buf.readFloat();
         float c = buf.readFloat();
         return new ContrailNetwork.C2SFxEvent(type, x, y, z, ax, ay, az, a, b, c);
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            ServerLevel level = from.serverLevel();
            ContrailNetwork.S2CFxEvent forwarded = new ContrailNetwork.S2CFxEvent(
               from.getId(), this.type, this.x, this.y, this.z, this.ax, this.ay, this.az, this.a, this.b, this.c
            );

            for (ServerPlayer other : level.players()) {
               if (other != from) {
                  try {
                     PacketDistributor.sendToPlayer(other, forwarded);
                  } catch (Throwable var9) {
                  }
               }
            }
         }
      }
   }

   public static final class C2SHead implements CustomPacketPayload {
      public static final Type<C2SHead> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2shead"));

      @Override
      public Type<C2SHead> type() {
         return TYPE;
      }

      private final UUID playerId;
      private final double x;
      private final double y;
      private final double z;
      private final float yaw;
      private final float pitch;
      private final float qx;
      private final float qy;
      private final float qz;
      private final float qw;
      private final int flags;
      private final int fxFlags;
      private final int stage;
      private final float throttle;
      private final float plume;
      private final float reveal;
      private final float countdownProgress;
      private final float odElapsed;
      private final float odScale;
      private final float odCamDist;

      public C2SHead(
         UUID playerId,
         double x,
         double y,
         double z,
         float yaw,
         float pitch,
         float qx,
         float qy,
         float qz,
         float qw,
         int flags,
         int fxFlags,
         int stage,
         float throttle,
         float plume,
         float reveal,
         float countdownProgress,
         float odElapsed,
         float odScale,
         float odCamDist
      ) {
         this.playerId = playerId;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.qx = qx;
         this.qy = qy;
         this.qz = qz;
         this.qw = qw;
         this.flags = flags;
         this.fxFlags = fxFlags;
         this.stage = stage;
         this.throttle = throttle;
         this.plume = plume;
         this.reveal = reveal;
         this.countdownProgress = countdownProgress;
         this.odElapsed = odElapsed;
         this.odScale = odScale;
         this.odCamDist = odCamDist;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeUUID(this.playerId);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.yaw);
         buf.writeFloat(this.pitch);
         buf.writeFloat(this.qx);
         buf.writeFloat(this.qy);
         buf.writeFloat(this.qz);
         buf.writeFloat(this.qw);
         buf.writeByte(this.flags);
         buf.writeByte(this.fxFlags);
         buf.writeByte(this.stage);
         buf.writeFloat(this.throttle);
         buf.writeFloat(this.plume);
         buf.writeFloat(this.reveal);
         buf.writeFloat(this.countdownProgress);
         buf.writeFloat(this.odElapsed);
         buf.writeFloat(this.odScale);
         buf.writeFloat(this.odCamDist);
      }

      public static ContrailNetwork.C2SHead decode(FriendlyByteBuf buf) {
         UUID playerId = buf.readUUID();
         double x = buf.readDouble();
         double y = buf.readDouble();
         double z = buf.readDouble();
         float yaw = buf.readFloat();
         float pitch = buf.readFloat();
         float qx = buf.readFloat();
         float qy = buf.readFloat();
         float qz = buf.readFloat();
         float qw = buf.readFloat();
         int flags = buf.readByte() & 255;
         int fxFlags = buf.readByte() & 255;
         int stage = buf.readByte() & 255;
         float throttle = buf.readFloat();
         float plume = buf.readFloat();
         float reveal = buf.readFloat();
         float countdownProgress = buf.readFloat();
         float odElapsed = buf.readFloat();
         float odScale = buf.readFloat();
         float odCamDist = buf.readFloat();
         return new ContrailNetwork.C2SHead(
            playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags, fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist
         );
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            ServerLevel level = from.serverLevel();
            ContrailNetwork.S2CHead forwarded = new ContrailNetwork.S2CHead(
               from.getId(),
               this.playerId,
               this.x,
               this.y,
               this.z,
               this.yaw,
               this.pitch,
               this.qx,
               this.qy,
               this.qz,
               this.qw,
               this.flags,
               this.fxFlags,
               this.stage,
               this.throttle,
               this.plume,
               this.reveal,
               this.countdownProgress,
               this.odElapsed,
               this.odScale,
               this.odCamDist
            );

            for (ServerPlayer other : level.players()) {
               if (other != from) {
                  try {
                     PacketDistributor.sendToPlayer(other, forwarded);
                  } catch (Throwable var9) {
                  }
               }
            }
         }
      }
   }

   public static final class C2SPathHeights implements CustomPacketPayload {
      public static final Type<C2SPathHeights> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2spathheights"));

      @Override
      public Type<C2SPathHeights> type() {
         return TYPE;
      }

      private final int count;
      private final int[] xs;
      private final int[] zs;

      public C2SPathHeights(int[] xs, int[] zs) {
         this.count = Math.min(xs.length, zs.length);
         this.xs = Arrays.copyOf(xs, this.count);
         this.zs = Arrays.copyOf(zs, this.count);
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.count);

         for (int i = 0; i < this.count; i++) {
            buf.writeVarInt(this.xs[i]);
            buf.writeVarInt(this.zs[i]);
         }
      }

      public static ContrailNetwork.C2SPathHeights decode(FriendlyByteBuf buf) {
         int count = Math.min(32, Math.max(0, buf.readVarInt()));
         int[] xs = new int[count];
         int[] zs = new int[count];

         for (int i = 0; i < count; i++) {
            xs[i] = buf.readVarInt();
            zs[i] = buf.readVarInt();
         }

         return new ContrailNetwork.C2SPathHeights(xs, zs);
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            PeerBridgeServer.handlePathHeights(from, this.xs, this.zs);
         }
      }
   }

   public static final class C2SPeerRequest implements CustomPacketPayload {
      public static final Type<C2SPeerRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2speerrequest"));

      @Override
      public Type<C2SPeerRequest> type() {
         return TYPE;
      }

      private final int seq;
      private final int op;
      private final double x;
      private final double y;
      private final double z;
      private final float yaw;
      private final float pitch;
      private final int a;
      private final int b;

      public C2SPeerRequest(int seq, int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
         this.seq = seq;
         this.op = op;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.a = a;
         this.b = b;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.seq);
         buf.writeByte(this.op);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.yaw);
         buf.writeFloat(this.pitch);
         buf.writeVarInt(this.a);
         buf.writeVarInt(this.b);
      }

      public static ContrailNetwork.C2SPeerRequest decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.C2SPeerRequest(
            buf.readVarInt(),
            buf.readByte() & 255,
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readVarInt(),
            buf.readVarInt()
         );
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            PeerBridgeServer.handleRequest(from, this.seq, this.op, this.x, this.y, this.z, this.yaw, this.pitch, this.a, this.b);
         }
      }
   }

   public static final class C2SSamples implements CustomPacketPayload {
      public static final Type<C2SSamples> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2ssamples"));

      @Override
      public Type<C2SSamples> type() {
         return TYPE;
      }

      private final int count;
      private final float[] points;
      private final float[] ages;

      public C2SSamples(int count, float[] points, float[] ages) {
         this.count = count;
         this.points = points;
         this.ages = ages;
      }

      public void encode(FriendlyByteBuf buf) {
         ContrailNetwork.writePoints(buf, this.count, this.points, this.ages);
      }

      public static ContrailNetwork.C2SSamples decode(FriendlyByteBuf buf) {
         ContrailNetwork.Batch batch = ContrailNetwork.readPoints(buf);
         return new ContrailNetwork.C2SSamples(batch.count, batch.points, batch.ages);
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null && this.count > 0) {
            ServerLevel level = from.serverLevel();
            ContrailNetwork.S2CSamples forwarded = new ContrailNetwork.S2CSamples(from.getId(), this.count, this.points, this.ages);

            for (ServerPlayer other : level.players()) {
               if (other != from) {
                  try {
                     PacketDistributor.sendToPlayer(other, forwarded);
                  } catch (Throwable var9) {
                  }
               }
            }
         }
      }
   }

   public static final class C2SSonicBoom implements CustomPacketPayload {
      public static final Type<C2SSonicBoom> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/c2ssonicboom"));

      @Override
      public Type<C2SSonicBoom> type() {
         return TYPE;
      }

      private final double x;
      private final double y;
      private final double z;
      private final float speed;

      public C2SSonicBoom(double x, double y, double z, float speed) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.speed = speed;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.speed);
      }

      public static ContrailNetwork.C2SSonicBoom decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.C2SSonicBoom(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
      }

      public void handle(IPayloadContext context) {

         ServerPlayer from = (ServerPlayer) context.player();
         if (from != null) {
            ServerLevel level = from.serverLevel();
            ContrailNetwork.S2CSonicBoom forwarded = new ContrailNetwork.S2CSonicBoom(from.getId(), this.x, this.y, this.z, this.speed);

            for (ServerPlayer other : level.players()) {
               if (other != from) {
                  try {
                     PacketDistributor.sendToPlayer(other, forwarded);
                  } catch (Throwable var9) {
                  }
               }
            }
         }
      }
   }

   public static final class S2CAudioCue implements CustomPacketPayload {
      public static final Type<S2CAudioCue> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2caudiocue"));

      @Override
      public Type<S2CAudioCue> type() {
         return TYPE;
      }

      private final int senderId;
      private final int kind;
      private final double x;
      private final double y;
      private final double z;

      public S2CAudioCue(int senderId, int kind, double x, double y, double z) {
         this.senderId = senderId;
         this.kind = kind;
         this.x = x;
         this.y = y;
         this.z = z;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.senderId);
         buf.writeByte(this.kind);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
      }

      public static ContrailNetwork.S2CAudioCue decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.S2CAudioCue(buf.readVarInt(), buf.readByte() & 255, buf.readDouble(), buf.readDouble(), buf.readDouble());
      }

      public void handle(IPayloadContext context) {

         int fs = this.senderId;
         int fk = this.kind;
         double fx = this.x;
         double fy = this.y;
         double fz = this.z;
         ClientContrailSync.acceptAudioCue(fs, fk, fx, fy, fz);
      }
   }

   public static final class S2CFxEvent implements CustomPacketPayload {
      public static final Type<S2CFxEvent> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2cfxevent"));

      @Override
      public Type<S2CFxEvent> type() {
         return TYPE;
      }

      private final int senderId;
      private final int type;
      private final double x;
      private final double y;
      private final double z;
      private final float ax;
      private final float ay;
      private final float az;
      private final float a;
      private final float b;
      private final float c;

      public S2CFxEvent(int senderId, int type, double x, double y, double z, float ax, float ay, float az, float a, float b, float c) {
         this.senderId = senderId;
         this.type = type;
         this.x = x;
         this.y = y;
         this.z = z;
         this.ax = ax;
         this.ay = ay;
         this.az = az;
         this.a = a;
         this.b = b;
         this.c = c;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.senderId);
         buf.writeByte(this.type);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.ax);
         buf.writeFloat(this.ay);
         buf.writeFloat(this.az);
         buf.writeFloat(this.a);
         buf.writeFloat(this.b);
         buf.writeFloat(this.c);
      }

      public static ContrailNetwork.S2CFxEvent decode(FriendlyByteBuf buf) {
         int senderId = buf.readVarInt();
         int type = buf.readByte() & 255;
         double x = buf.readDouble();
         double y = buf.readDouble();
         double z = buf.readDouble();
         float ax = buf.readFloat();
         float ay = buf.readFloat();
         float az = buf.readFloat();
         float a = buf.readFloat();
         float b = buf.readFloat();
         float c = buf.readFloat();
         return new ContrailNetwork.S2CFxEvent(senderId, type, x, y, z, ax, ay, az, a, b, c);
      }

      public void handle(IPayloadContext context) {

         int fsender = this.senderId;
         int ftype = this.type;
         double fx = this.x;
         double fy = this.y;
         double fz = this.z;
         float fax = this.ax;
         float fay = this.ay;
         float faz = this.az;
         float fa = this.a;
         float fb = this.b;
         float fc = this.c;
         ClientContrailSync.acceptFxEvent(fsender, ftype, fx, fy, fz, fax, fay, faz, fa, fb, fc);
      }
   }

   public static final class S2CHead implements CustomPacketPayload {
      public static final Type<S2CHead> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2chead"));

      @Override
      public Type<S2CHead> type() {
         return TYPE;
      }

      private final int senderId;
      private final UUID playerId;
      private final double x;
      private final double y;
      private final double z;
      private final float yaw;
      private final float pitch;
      private final float qx;
      private final float qy;
      private final float qz;
      private final float qw;
      private final int flags;
      private final int fxFlags;
      private final int stage;
      private final float throttle;
      private final float plume;
      private final float reveal;
      private final float countdownProgress;
      private final float odElapsed;
      private final float odScale;
      private final float odCamDist;

      public S2CHead(
         int senderId,
         UUID playerId,
         double x,
         double y,
         double z,
         float yaw,
         float pitch,
         float qx,
         float qy,
         float qz,
         float qw,
         int flags,
         int fxFlags,
         int stage,
         float throttle,
         float plume,
         float reveal,
         float countdownProgress,
         float odElapsed,
         float odScale,
         float odCamDist
      ) {
         this.senderId = senderId;
         this.playerId = playerId;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.qx = qx;
         this.qy = qy;
         this.qz = qz;
         this.qw = qw;
         this.flags = flags;
         this.fxFlags = fxFlags;
         this.stage = stage;
         this.throttle = throttle;
         this.plume = plume;
         this.reveal = reveal;
         this.countdownProgress = countdownProgress;
         this.odElapsed = odElapsed;
         this.odScale = odScale;
         this.odCamDist = odCamDist;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.senderId);
         buf.writeUUID(this.playerId);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.yaw);
         buf.writeFloat(this.pitch);
         buf.writeFloat(this.qx);
         buf.writeFloat(this.qy);
         buf.writeFloat(this.qz);
         buf.writeFloat(this.qw);
         buf.writeByte(this.flags);
         buf.writeByte(this.fxFlags);
         buf.writeByte(this.stage);
         buf.writeFloat(this.throttle);
         buf.writeFloat(this.plume);
         buf.writeFloat(this.reveal);
         buf.writeFloat(this.countdownProgress);
         buf.writeFloat(this.odElapsed);
         buf.writeFloat(this.odScale);
         buf.writeFloat(this.odCamDist);
      }

      public static ContrailNetwork.S2CHead decode(FriendlyByteBuf buf) {
         int senderId = buf.readVarInt();
         UUID playerId = buf.readUUID();
         double x = buf.readDouble();
         double y = buf.readDouble();
         double z = buf.readDouble();
         float yaw = buf.readFloat();
         float pitch = buf.readFloat();
         float qx = buf.readFloat();
         float qy = buf.readFloat();
         float qz = buf.readFloat();
         float qw = buf.readFloat();
         int flags = buf.readByte() & 255;
         int fxFlags = buf.readByte() & 255;
         int stage = buf.readByte() & 255;
         float throttle = buf.readFloat();
         float plume = buf.readFloat();
         float reveal = buf.readFloat();
         float countdownProgress = buf.readFloat();
         float odElapsed = buf.readFloat();
         float odScale = buf.readFloat();
         float odCamDist = buf.readFloat();
         return new ContrailNetwork.S2CHead(
            senderId,
            playerId,
            x,
            y,
            z,
            yaw,
            pitch,
            qx,
            qy,
            qz,
            qw,
            flags,
            fxFlags,
            stage,
            throttle,
            plume,
            reveal,
            countdownProgress,
            odElapsed,
            odScale,
            odCamDist
         );
      }

      public void handle(IPayloadContext context) {

         float fqx = this.qx;
         float fqy = this.qy;
         float fqz = this.qz;
         float fqw = this.qw;
         int fflags = this.flags;
         int ffxFlags = this.fxFlags;
         int fstage = this.stage;
         float fthrottle = this.throttle;
         float fplume = this.plume;
         float freveal = this.reveal;
         float fcd = this.countdownProgress;
         float fodElapsed = this.odElapsed;
         float fodScale = this.odScale;
         float fodCamDist = this.odCamDist;
         ClientContrailSync.acceptHead(
               this.senderId,
               this.playerId,
               this.x,
               this.y,
               this.z,
               this.yaw,
               this.pitch,
               fqx,
               fqy,
               fqz,
               fqw,
               fflags,
               ffxFlags,
               fstage,
               fthrottle,
               fplume,
               freveal,
               fcd,
               fodElapsed,
               fodScale,
               fodCamDist
            );
      }
   }

   public static final class S2CPathHeights implements CustomPacketPayload {
      public static final Type<S2CPathHeights> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2cpathheights"));

      @Override
      public Type<S2CPathHeights> type() {
         return TYPE;
      }

      private final int count;
      private final int[] xs;
      private final int[] zs;
      private final int[] hs;

      public S2CPathHeights(int[] xs, int[] zs, int[] hs) {
         this.count = Math.min(Math.min(xs.length, zs.length), hs.length);
         this.xs = Arrays.copyOf(xs, this.count);
         this.zs = Arrays.copyOf(zs, this.count);
         this.hs = Arrays.copyOf(hs, this.count);
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.count);

         for (int i = 0; i < this.count; i++) {
            buf.writeVarInt(this.xs[i]);
            buf.writeVarInt(this.zs[i]);
            buf.writeVarInt(this.hs[i]);
         }
      }

      public static ContrailNetwork.S2CPathHeights decode(FriendlyByteBuf buf) {
         int count = Math.min(32, Math.max(0, buf.readVarInt()));
         int[] xs = new int[count];
         int[] zs = new int[count];
         int[] hs = new int[count];

         for (int i = 0; i < count; i++) {
            xs[i] = buf.readVarInt();
            zs[i] = buf.readVarInt();
            hs[i] = buf.readVarInt();
         }

         return new ContrailNetwork.S2CPathHeights(xs, zs, hs);
      }

      public void handle(IPayloadContext context) {

         int[] fxs = this.xs;
         int[] fzs = this.zs;
         int[] fhs = this.hs;
         ClientContrailSync.acceptPathHeights(fxs, fzs, fhs);
      }
   }

   public static final class S2CPeerReply implements CustomPacketPayload {
      public static final Type<S2CPeerReply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2cpeerreply"));

      @Override
      public Type<S2CPeerReply> type() {
         return TYPE;
      }

      private final int seq;
      private final int op;
      private final int status;
      private final int i1;
      private final int i2;
      private final int i3;

      public S2CPeerReply(int seq, int op, int status, int i1, int i2, int i3) {
         this.seq = seq;
         this.op = op;
         this.status = status;
         this.i1 = i1;
         this.i2 = i2;
         this.i3 = i3;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.seq);
         buf.writeByte(this.op);
         buf.writeByte(this.status);
         buf.writeVarInt(this.i1);
         buf.writeVarInt(this.i2);
         buf.writeVarInt(this.i3);
      }

      public static ContrailNetwork.S2CPeerReply decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.S2CPeerReply(buf.readVarInt(), buf.readByte() & 255, buf.readByte() & 255, buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
      }

      public void handle(IPayloadContext context) {

         int fseq = this.seq;
         int fop = this.op;
         int fstatus = this.status;
         int fi1 = this.i1;
         int fi2 = this.i2;
         int fi3 = this.i3;
         ClientContrailSync.acceptPeerReply(fseq, fop, fstatus, fi1, fi2, fi3);
      }
   }

   public static final class S2CSamples implements CustomPacketPayload {
      public static final Type<S2CSamples> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2csamples"));

      @Override
      public Type<S2CSamples> type() {
         return TYPE;
      }

      private final int senderId;
      private final int count;
      private final float[] points;
      private final float[] ages;

      public S2CSamples(int senderId, int count, float[] points, float[] ages) {
         this.senderId = senderId;
         this.count = count;
         this.points = points;
         this.ages = ages;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.senderId);
         ContrailNetwork.writePoints(buf, this.count, this.points, this.ages);
      }

      public static ContrailNetwork.S2CSamples decode(FriendlyByteBuf buf) {
         int senderId = buf.readVarInt();
         ContrailNetwork.Batch batch = ContrailNetwork.readPoints(buf);
         return new ContrailNetwork.S2CSamples(senderId, batch.count, batch.points, batch.ages);
      }

      public void handle(IPayloadContext context) {

         ClientContrailSync.accept(this.senderId, this.points, this.ages, this.count);
      }
   }

   public static final class S2CSonicBoom implements CustomPacketPayload {
      public static final Type<S2CSonicBoom> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "contrail/s2csonicboom"));

      @Override
      public Type<S2CSonicBoom> type() {
         return TYPE;
      }

      private final int senderId;
      private final double x;
      private final double y;
      private final double z;
      private final float speed;

      public S2CSonicBoom(int senderId, double x, double y, double z, float speed) {
         this.senderId = senderId;
         this.x = x;
         this.y = y;
         this.z = z;
         this.speed = speed;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.senderId);
         buf.writeDouble(this.x);
         buf.writeDouble(this.y);
         buf.writeDouble(this.z);
         buf.writeFloat(this.speed);
      }

      public static ContrailNetwork.S2CSonicBoom decode(FriendlyByteBuf buf) {
         return new ContrailNetwork.S2CSonicBoom(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
      }

      public void handle(IPayloadContext context) {

         int fsender = this.senderId;
         double fx = this.x;
         double fy = this.y;
         double fz = this.z;
         float fspeed = this.speed;
         ClientContrailSync.acceptSonicBoom(fsender, fx, fy, fz, fspeed);
      }
   }
}
