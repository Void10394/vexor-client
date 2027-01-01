package com.example.client.mixin;

import com.vexor.compat.Diag;
import io.netty.channel.ChannelHandlerContext;
import java.util.function.BooleanSupplier;
import net.vexor.client.event.impl.PacketReceiveEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Liest empfangene Pakete nur mit, fuer Anzeigen wie den Totem-Geist. Gesendete Pakete fasst Vexor nirgends an. */
@Environment(EnvType.CLIENT)
@Mixin(Connection.class)
public abstract class MixinClientConnection {
   @Unique
   private final BooleanSupplier vexor$connectionActive = this::isConnected;

   @Shadow
   public abstract boolean isConnected();

   @Shadow
   public abstract PacketFlow getReceiving();

   @Inject(method = "channelRead0", at = @At("HEAD"))
   private void vexor$onPacketReceive(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
      try {
         this.vexor$onPacketReceive$vb(ctx, packet, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinClientConnection.vexor$onPacketReceive");
      }
   }

   private void vexor$onPacketReceive$vb(ChannelHandlerContext ctx, Packet packet, CallbackInfo ci) {
      Diag.hit("MixinClientConnection.vexor$onPacketReceive");
      if (this.getReceiving() == PacketFlow.CLIENTBOUND) {
         PacketReceiveEvent.dispatchAsync(packet, this.vexor$connectionActive);
      }
   }

}
