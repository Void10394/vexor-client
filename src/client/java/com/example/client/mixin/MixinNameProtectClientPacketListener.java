package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.misc.NameProtectModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(ClientPacketListener.class)
public abstract class MixinNameProtectClientPacketListener {
   @Inject(method = "handlePlayerInfoUpdate", at = @At("TAIL"))
   private void vexor$nameProtectPlayerList(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
      try {
         this.vexor$nameProtectPlayerList$vb(packet, ci);
      } catch (Throwable var4) {
         Diag.report(var4, "MixinNameProtectClientPacketListener.vexor$nameProtectPlayerList");
      }
   }

   @ModifyExpressionValue(
      method = "handlePlayerCombatKill",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/game/ClientboundPlayerCombatKillPacket;message()Lnet/minecraft/network/chat/Component;"
      )
   )
   private Component vexor$nameProtectDeathMessage(Component message) {
      return NameProtectModule.protect(message);
   }

   private void vexor$nameProtectPlayerList$vb(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
      Diag.hit("MixinNameProtectClientPacketListener.vexor$nameProtectPlayerList");
      NameProtectModule.onPlayerInfoApplied(packet);
   }
}
