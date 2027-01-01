package com.example.client.mixin;

import com.vexor.compat.Guard;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.misc.SlowSwingModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity {
   @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
   private void vexor$modifySwingDuration(SwingAnimation var1, CallbackInfoReturnable<Integer> var2) {
      try {
         this.vexor$modifySwingDuration$vb(var1, var2);
      } catch (Throwable var4) {
         Guard.report(var4, "MixinLivingEntity.vexor$modifySwingDuration");
      }
   }

   private void vexor$modifySwingDuration$vb(SwingAnimation var1, CallbackInfoReturnable var2) {
      SlowSwingModule var3 = ModuleRegistry.get(SlowSwingModule.class);
      if (var3 != null && var3.isEnabled() && (Object)this == Minecraft.getInstance().player) {
         var2.setReturnValue(var3.getModifiedSwingDuration((Integer)var2.getReturnValue()));
      }
   }
}
