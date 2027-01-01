package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.MovingBlockFeatureRenderer;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Nimmt von einer Figur nur den Umriss an. Koerper, Ruestung, Schatten, Namen und Schmuck braucht die Maske von Glow ESP
 * nicht; vorher wurden sie trotzdem in jedem Bild ein zweites Mal berechnet und dann weggeworfen.
 */
@Environment(EnvType.CLIENT)
public final class OutlineStorage extends SubmitNodeStorage {
   private static final int FULL_BRIGHT = 15728880;

   @Override
   public SubmitNodeCollection order(int order) {
      return (SubmitNodeCollection)this.getSubmitsPerOrder().computeIfAbsent(order, key -> new Outlines(this.seeThrough()));
   }

   private static final class Outlines extends SubmitNodeCollection {
      private Outlines(TranslucentFeatureRenderPhase seeThrough) {
         super(false, seeThrough);
      }

      private static RenderType outlineOf(RenderType type) {
         return type.isOutline() ? type : type.outline().orElse(null);
      }

      @Override
      public <S> void submitModel(
         Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords, int tintedColor, UvMapping uvMapping, int outlineColor
      ) {
         RenderType type = outlineColor == 0 ? null : outlineOf(renderType);
         if (type != null) {
            this.outline
               .submit(new ModelFeatureRenderer.Submit<>(type, poseStack.last().copy(), model, state, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, outlineColor, uvMapping, null));
         }
      }

      @Override
      public void submitItem(
         PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType
      ) {
         if (outlineColor != 0) {
            this.outline
               .submit(
                  new ItemFeatureRenderer.Submit(
                     poseStack.last().copy(),
                     displayContext,
                     FULL_BRIGHT,
                     OverlayTexture.NO_OVERLAY,
                     outlineColor,
                     ItemStackRenderState.LayerRenderState.EMPTY_TINTS,
                     quads.all(),
                     ItemStackRenderState.FoilType.NONE
                  )
               );
         }
      }

      @Override
      public void submitBlockModel(
         PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> modelParts, int[] tintLayers, int lightCoords, int overlayCoords, int outlineColor
      ) {
         RenderType type = outlineColor == 0 ? null : outlineOf(renderType);
         if (type != null) {
            this.outline
               .submit(
                  new BlockModelFeatureRenderer.Submit(
                     poseStack.last().copy(), type, modelParts, BlockModelRenderState.EMPTY_TINTS, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, outlineColor, null
                  )
               );
         }
      }

      @Override
      public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor) {
         if (outlineColor != 0) {
            this.outline.submit(new MovingBlockFeatureRenderer.Submit(new Matrix4f(poseStack.last().pose()), movingBlockRenderState, outlineColor, false));
         }
      }

      @Override
      public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer) {
         if (renderType.isOutline()) {
            super.submitCustomGeometry(poseStack, renderType, customGeometryRenderer);
         }
      }

      @Override
      public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
      }

      @Override
      public void submitNameTag(PoseStack poseStack, Vec3 attachment, int offset, Component name, boolean seeThrough, int lightCoords, CameraRenderState camera) {
      }

      @Override
      public void submitText(
         PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode mode, int light, int color, int background, int outline
      ) {
      }

      @Override
      public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {
      }

      @Override
      public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
      }

      @Override
      public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
      }

      @Override
      public <S> void submitCrumblingOverlay(
         Model<? super S> model, S state, PoseStack poseStack, RenderType type, int light, int overlay, int color, ModelFeatureRenderer.CrumblingOverlay crumbling
      ) {
      }

      @Override
      public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean translucent) {
      }

      @Override
      public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {
      }

      @Override
      public void submitQuadParticleGroup(QuadParticleRenderState particles) {
      }

      @Override
      public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
      }
   }
}
