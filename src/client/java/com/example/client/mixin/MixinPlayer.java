package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.event.impl.PlayerAttackEntityEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Player.class)
public abstract class MixinPlayer {
   @Inject(method = "attack", at = @At("HEAD"))
   private void vexor$onAttack(Entity target, CallbackInfo ci) {
      try {
         this.vexor$onAttack$vb(target, ci);
      } catch (Throwable var4) {
         Diag.report(var4, "MixinPlayer.vexor$onAttack");
      }
   }

   private void vexor$onAttack$vb(Entity target, CallbackInfo ci) {
      Diag.hit("MixinPlayer.vexor$onAttack");
      if ((Object)this == Minecraft.getInstance().player) {
         PlayerAttackEntityEvent.dispatch(target);
      }
   }
}
