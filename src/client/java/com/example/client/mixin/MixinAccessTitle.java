package com.example.client.mixin;

import com.vexor.access.VexorTag;
import com.vexor.compat.Diag;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Normales Hauptmenue (FREE): kleiner VEXOR-Knopf oben links, sonst bleibt alles wie in Minecraft. */
@Environment(EnvType.CLIENT)
@Mixin(TitleScreen.class)
public abstract class MixinAccessTitle extends Screen {
   protected MixinAccessTitle(Component title) {
      super(title);
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void vexor$tag(CallbackInfo ci) {
      try {
         Diag.hit("MixinAccessTitle.vexor$tag");
         this.addRenderableWidget(new VexorTag(6, 6, false));
         this.addRenderableWidget(new VexorTag(84, 6, true));
      } catch (Throwable t) {
         Diag.report(t, "MixinAccessTitle.vexor$tag");
      }
   }
}
