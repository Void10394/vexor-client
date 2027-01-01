package net.vexor.client.module.impl.render.character;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

@Environment(EnvType.CLIENT)
public final class CharacterLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
   public CharacterLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
      super(parent);
   }

   public void submit(PoseStack var1, SubmitNodeCollector var2, int var3, AvatarRenderState var4, float var5, float var6) {
      try {
         this.submit$vg2(var1, var2, var3, var4, var5, var6);
      } catch (Throwable var8) {
         Diag.report(var8, "CharacterLayer.submit");
      }
   }

   private void submit$vg2(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
      WornCharacter worn = CharacterModule.worn(state);
      if (worn != null && (!state.isInvisible || !state.isInvisibleToPlayer)) {
         CharacterRenderer.submit(worn, (PlayerModel)this.getParentModel(), poseStack, collector, light, state);
      }
   }

   public static boolean firstPersonHand(PlayerModel var0, PoseStack var1, SubmitNodeCollector var2, int var3, ModelPart var4) {
      try {
         return firstPersonHand$vg2(var0, var1, var2, var3, var4);
      } catch (Throwable var6) {
         Diag.report(var6, "CharacterLayer.firstPersonHand");
         return false;
      }
   }

   private static boolean firstPersonHand$vg2(PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector, int light, ModelPart arm) {
      return CharacterRenderer.firstPersonHand(model, poseStack, collector, light, arm);
   }

   public static boolean translateToHand(PlayerModel var0, AvatarRenderState var1, HumanoidArm var2, PoseStack var3) {
      try {
         return translateToHand$vg2(var0, var1, var2, var3);
      } catch (Throwable var5) {
         Diag.report(var5, "CharacterLayer.translateToHand");
         return false;
      }
   }

   private static boolean translateToHand$vg2(PlayerModel model, AvatarRenderState state, HumanoidArm arm, PoseStack poseStack) {
      return CharacterRenderer.translateToHand(model, state, arm, poseStack);
   }
}
