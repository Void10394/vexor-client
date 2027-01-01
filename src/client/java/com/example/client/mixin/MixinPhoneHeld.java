package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.phone.PhoneFigure;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Von aussen gesehen haelt die eigene Figur das Vexor Phone; gezeichnet wird es an derselben Stelle wie sonst Gegenstaende. */
@Environment(EnvType.CLIENT)
@Mixin(ItemInHandLayer.class)
public abstract class MixinPhoneHeld<S extends ArmedEntityRenderState, M extends EntityModel<S> & ArmedModel<S>> extends RenderLayer<S, M> {
   private MixinPhoneHeld(RenderLayerParent<S, M> parent) {
      super(parent);
   }

   @Inject(
      method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;FF)V",
      at = @At("TAIL")
   )
   private void vexor$phoneHeld(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot, CallbackInfo ci) {
      PhoneFigure.draw(this.getParentModel(), state, pose, collector, light);
   }
}
