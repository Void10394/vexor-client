package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vexor.compat.Cols;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Environment(EnvType.CLIENT)
@Mixin(WaterFogEnvironment.class)
public abstract class MixinPinkWaterFog {
   @ModifyReturnValue(method = "getBaseColor", at = @At("RETURN"))
   private Vector3fc vexor$pinkWaterFog(Vector3fc var1) {
      return Cols.waterFog(var1);
   }
}
