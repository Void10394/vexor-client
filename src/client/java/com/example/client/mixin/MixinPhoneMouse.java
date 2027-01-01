package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vexor.phone.Phone;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wer sich mit der Handykamera umsieht, loest mit der Maus aus und zoomt mit dem Rad; geschlagen wird dabei nichts. */
@Environment(EnvType.CLIENT)
@Mixin(value = MouseHandler.class, priority = 900)
public abstract class MixinPhoneMouse {
   @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
   private void vexor$phoneButton(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
      if (Phone.mouse(info.button(), action == 1)) {
         ci.cancel();
      }
   }

   @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
   private void vexor$phoneWheel(long handle, double x, double y, CallbackInfo ci) {
      if (Phone.wheel((float)y)) {
         ci.cancel();
      }
   }

   /** Bei grossem Zoom dreht die Maus feiner, sonst springt das Bild. */
   @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
   private void vexor$phoneTurn(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
      double fine = Lens.turning();
      original.call(player, yaw * fine, pitch * fine);
   }
}
