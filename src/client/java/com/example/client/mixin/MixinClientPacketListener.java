package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.event.impl.PacketAppliedEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener {
   @Inject(method = "handleLogin", at = @At("TAIL"))
   private void vexor$afterLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
      try {
         this.vexor$afterLogin$vb(packet, ci);
      } catch (Throwable var4) {
         Diag.report(var4, "MixinClientPacketListener.vexor$afterLogin");
      }
   }

   private void vexor$afterLogin$vb(ClientboundLoginPacket packet, CallbackInfo ci) {
      Diag.hit("MixinClientPacketListener.vexor$afterLogin");
      PacketAppliedEvent.dispatch(packet);
   }

}
