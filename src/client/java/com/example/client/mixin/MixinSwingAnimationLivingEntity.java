package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.vexor.compat.Guard;
import net.vexor.client.module.impl.render.SwingAnimationModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(LivingEntity.class)
public abstract class MixinSwingAnimationLivingEntity {
   private static final String SWING_METHOD = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z";

   @ModifyExpressionValue(
      method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getModifiedSwingDuration(Lnet/minecraft/world/item/component/SwingAnimation;)I"
      )
   )
   private int vexor$swingTempo(int var1) {
      SwingAnimationModule var2 = SwingAnimationModule.active;
      return var2 != null && (Object)this == Minecraft.getInstance().player ? var2.swingTicks(var1) : var1;
   }

   @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("RETURN"))
   private void vexor$latchSwing(InteractionHand var1, SwingAnimation var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      try {
         this.vexor$latchSwing$vb(var1, var2, var3, var4);
      } catch (Throwable var6) {
         Guard.report(var6, "MixinSwingAnimationLivingEntity.vexor$latchSwing");
      }
   }

   private void vexor$latchSwing$vb(InteractionHand var1, SwingAnimation var2, boolean var3, CallbackInfoReturnable var4) {
      SwingAnimationModule var5 = SwingAnimationModule.active;
      if ((Boolean)var4.getReturnValue() && var5 != null && (Object)this == Minecraft.getInstance().player) {
         var5.latch();
      }
   }
}
