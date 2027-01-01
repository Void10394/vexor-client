package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.OutlineCopies;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Environment(EnvType.CLIENT)
@Mixin(PoseStack.Pose.class)
public abstract class MixinPoseOutline implements OutlineCopies.Source {
   @Unique
   private OutlineCopies.Range vexor$range;

   @Override
   public OutlineCopies.Range vexor$range() {
      return this.vexor$range;
   }

   @Override
   public void vexor$range(OutlineCopies.Range range) {
      this.vexor$range = range;
   }
}