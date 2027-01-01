package com.example.client.mixin;

import com.vexor.access.VexorTag;
import com.vexor.compat.Diag;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pausenmenue: VEXOR-Knopf oben links, in FREE und VIP+. */
@Environment(EnvType.CLIENT)
@Mixin(PauseScreen.class)
public abstract class MixinAccessPause extends Screen {
   protected MixinAccessPause(Component title) {
      super(title);
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void vexor$tag(CallbackInfo ci) {
      try {
         Diag.hit("MixinAccessPause.vexor$tag");
         if (((PauseScreen)(Object)this).showsPauseMenu()) {
            this.addRenderableWidget(new VexorTag(6, 6, false));
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinAccessPause.vexor$tag");
      }
   }
}
