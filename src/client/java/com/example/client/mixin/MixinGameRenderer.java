package com.example.client.mixin;

import com.vexor.compat.Backend;
import com.vexor.compat.Diag;
import com.vexor.vk.VkImGui;
import net.vexor.client.imgui.ImGuiManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public abstract class MixinGameRenderer {
   private static boolean vexor$overlayBroken;

   /** Das fertige Bild wird gleich in den Bildschirm kopiert, danach waere die Oberflaeche unsichtbar. */
   @Inject(
      method = "renderFrame",
      at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=swapchainBlit")
   )
   private void vexor$beforeBlit(boolean var1, CallbackInfo var2) {
      if (Backend.device() && VkImGui.usable()) {
         try {
            ImGuiManager.getInstance().renderIfActive();
         } catch (Throwable var4) {
            VkImGui.fail(var4);
         }
      }
   }

   /** Nur mit -Dvexor.oldgl=true: die Oberflaeche wird direkt in den Bildschirmpuffer gezeichnet. */
   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V"))
   private void vexor$beforeSwap(boolean var1, CallbackInfo var2) {
      Diag.hit("MixinGameRenderer.vexor$beforeSwap");
      if (!vexor$overlayBroken && !Backend.device()) {
         try {
            ImGuiManager.getInstance().renderIfActive();
         } catch (Throwable var4) {
            vexor$overlayBroken = true;
            System.err.println("[Vexor] Overlay-/ImGui-Rendering auf 26.3 fehlgeschlagen und deaktiviert:");
            var4.printStackTrace();
         }
      }
   }
}
