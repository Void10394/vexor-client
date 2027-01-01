package com.example.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(LoadingOverlay.class)
public interface AccessorLoadingOverlay {
   @Accessor("currentProgress")
   float vexor$getProgress();

   @Accessor("fadeOutStart")
   long vexor$getFadeOutStart();

   @Accessor("fadeInStart")
   long vexor$getFadeInStart();

   @Accessor("fadeIn")
   boolean vexor$isFadeIn();
}
