package com.example.client.mixin;

import com.vexor.phone.cam.Lens;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sodium rechnet im Hintergrund aus, welche Chunks zu sehen sind, und merkt sich das Ergebnis fuer das naechste Bild. Zeichnet
 * dazwischen die Kamera des Handys, duerfen die beiden sich nicht vermischen: eine Liste fuer den schmalen Blick des Handys
 * liesse im Fenster am Rand Chunks fehlen, und eine fuer das Fenster passt nicht zu einem Selfie, das nach hinten schaut.
 *
 * Darum rechnet nur das Fenster, und die Handykamera nimmt davon die Listen, die rundherum gelten. Ohne Sodium tut dies nichts.
 */
@Pseudo
@Environment(EnvType.CLIENT)
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
public abstract class MixinPhoneSodium {
   @Shadow
   @Final
   private Map<Object, Object> cullResults;

   @Inject(method = "scheduleAsyncWork", at = @At("HEAD"), cancellable = true, remap = false)
   private void vexor$phoneNoTask(CallbackInfo ci) {
      if (Lens.big()) {
         ci.cancel();
      }
   }

   @Inject(method = "consumeCullTaskResults", at = @At("TAIL"), remap = false)
   private void vexor$phoneNoNarrowList(CallbackInfo ci) {
      if (Lens.big()) {
         this.cullResults.keySet().removeIf(type -> "LOCAL".equals(type.toString()));
      }
   }
}