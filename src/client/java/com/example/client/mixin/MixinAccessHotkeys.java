package com.example.client.mixin;

import com.vexor.access.Access;
import java.util.List;
import net.vexor.client.gui.HudRenderer;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Die Hotkey-Liste zeigt nur Funktionen, die gerade freigeschaltet sind. */
@Mixin(value = HudRenderer.class, remap = false)
public abstract class MixinAccessHotkeys {
   @Redirect(method = "hotkeyLinesFor", at = @At(value = "INVOKE", target = "Lnet/vexor/client/module/ModuleRegistry;all()Ljava/util/List;"), remap = false)
   private List<ClientModule> vexor$allowedHotkeys() {
      return ModuleRegistry.all().stream().filter(Access::allows).toList();
   }
}