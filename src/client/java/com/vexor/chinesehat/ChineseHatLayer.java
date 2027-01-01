package com.vexor.chinesehat;

import com.example.client.mixin.AccessorRenderTypeFactory;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.fpsoverview.FrameClock;
import java.util.Arrays;
import net.vexor.client.module.impl.render.OutlineStorage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Chinese straw hat in red: a smooth, rounded conical crown with a woven texture, a flat brim with a gold edge and a gold
 * knob at the tip. The weave texture is grey, so the vertex colour sets the red.
 *
 * Alle Huete eines Bildes werden gesammelt und in einem Rutsch geschrieben: der hinterste zuerst, weit entfernte mit
 * weniger Flaechen. Der Render-Typ sortiert deshalb nicht mehr selbst (das kostete bei vielen Spielern am meisten).
 */
@Environment(EnvType.CLIENT)
public final class ChineseHatLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
   private static final Identifier WEAVE = Identifier.fromNamespaceAndPath("vexor", "textures/cosmetic/chinese_hat_weave.png");
   private static final RenderType TYPE = AccessorRenderTypeFactory.vexor$create(
      "vexor_straw_hat",
      RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT)
         .setOitPipelines(RenderPipelines.OIT_ENTITY)
         .withTexture("Sampler0", WEAVE)
         .useLightmap()
         .useOverlay()
         .createRenderSetup()
   );
   /** Stufen und der Radius in Pixeln, ab dem sie gelten: der Unterschied bleibt damit unter einem Pixel. */
   private static final HatMesh[] MESHES = {new HatMesh(36, 6, 12), new HatMesh(24, 4, 6), new HatMesh(18, 3, 4), new HatMesh(12, 2, 0)};
   private static final float[] RADIUS_PX = {110.0F, 60.0F, 26.0F};
   private static Batch open;
   private static Batch spare;

   public ChineseHatLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
      super(parent);
   }

   public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
      // Die Umriss-Maske von Glow ESP zeigt den Hut nicht, dort waere er nur Rechenzeit.
      if (!ChineseHatModule.isOn() || state.isInvisible || collector instanceof OutlineStorage) {
         return;
      }

      PlayerModel model = (PlayerModel)this.getParentModel();
      poseStack.pushPose();
      model.root().translateAndRotate(poseStack);
      model.getHead().translateAndRotate(poseStack);
      Batch batch = open;
      if (batch == null || batch.target != collector || batch.frame != FrameClock.frame) {
         batch = spare != null ? spare : new Batch();
         spare = null;
         batch.start(collector);
         open = batch;
         collector.submitCustomGeometry(poseStack, TYPE, batch);
      }

      batch.add(poseStack.last(), light);
      poseStack.popPose();
   }

   /** Pixel je Block in einem Block Entfernung; so stimmen die Stufen auch bei Zoom und kleinem Fenster. */
   private static float pixelsPerBlock() {
      Minecraft mc = Minecraft.getInstance();
      float focal = Math.abs(mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.projectionMatrix.m11());
      return (focal > 0.1F && focal < 1000.0F ? focal : 1.5F) * mc.getWindow().getHeight() / 2.0F;
   }

   /** Die Huete eines Bildes fuer ein Ziel; gezeichnet wird alles beim ersten Aufruf. */
   private static final class Batch implements SubmitNodeCollector.CustomGeometryRenderer {
      /** 12 Werte Lage, 9 Werte Normalen, Entfernung im Quadrat, Sortierwert. */
      private static final int SIZE = 23;
      private static final int DISTANCE = 21;
      private static final int KEY = 22;
      private SubmitNodeCollector target;
      private int frame;
      private int count;
      private float[] data = new float[SIZE * 8];
      private int[] light = new int[8];
      private int[] order = new int[8];

      private void start(SubmitNodeCollector target) {
         this.target = target;
         this.frame = FrameClock.frame;
         this.count = 0;
      }

      private void add(PoseStack.Pose pose, int light) {
         int hat = this.count++;
         if (hat == this.light.length) {
            this.data = Arrays.copyOf(this.data, this.data.length * 2);
            this.light = Arrays.copyOf(this.light, hat * 2);
            this.order = new int[hat * 2];
         }

         int o = hat * SIZE;
         float[] d = this.data;
         Matrix4f m = pose.pose();
         d[o] = m.m00();
         d[o + 1] = m.m01();
         d[o + 2] = m.m02();
         d[o + 3] = m.m10();
         d[o + 4] = m.m11();
         d[o + 5] = m.m12();
         d[o + 6] = m.m20();
         d[o + 7] = m.m21();
         d[o + 8] = m.m22();
         d[o + 9] = m.m30();
         d[o + 10] = m.m31();
         d[o + 11] = m.m32();
         Matrix3f n = pose.normal();
         // Bei gleichmaessiger Groesse reicht eine Laenge fuer alle drei Achsen.
         float length = (float)Math.sqrt(n.m00() * n.m00() + n.m01() * n.m01() + n.m02() * n.m02());
         float unit = length > 1.0E-6F ? 1.0F / length : 1.0F;
         d[o + 12] = n.m00() * unit;
         d[o + 13] = n.m01() * unit;
         d[o + 14] = n.m02() * unit;
         d[o + 15] = n.m10() * unit;
         d[o + 16] = n.m11() * unit;
         d[o + 17] = n.m12() * unit;
         d[o + 18] = n.m20() * unit;
         d[o + 19] = n.m21() * unit;
         d[o + 20] = n.m22() * unit;
         this.light[hat] = light;
      }

      @Override
      public void render(PoseStack.Pose pose, VertexConsumer out) {
         if (this.target == null) {
            return;
         }

         try {
            boolean flat = RenderSystem.getProjectionType() == ProjectionType.ORTHOGRAPHIC;
            this.sort(flat);
            float pixels = flat ? 0.0F : pixelsPerBlock();
            int[] rgb = ChineseHatModule.strawRgb();
            float[] d = this.data;

            for (int i = 0; i < this.count; i++) {
               int hat = this.order[i];
               int o = hat * SIZE;
               if (flat) {
                  // Im Inventar wird ohne Perspektive gezeichnet: der Betrachter steht unendlich weit vorne.
                  MESHES[0].draw(out, d, o, this.light[hat], d[o + 9], d[o + 10], d[o + 11] + 1.0E5F, rgb);
               } else {
                  MESHES[level(d, o, pixels)].draw(out, d, o, this.light[hat], 0.0F, 0.0F, 0.0F, rgb);
               }
            }
         } finally {
            this.target = null;
            if (open == this) {
               open = null;
            }

            spare = this;
         }
      }

      private static int level(float[] d, int o, float pixels) {
         float scale = (float)Math.sqrt(d[o] * d[o] + d[o + 1] * d[o + 1] + d[o + 2] * d[o + 2]);
         float radius = HatMesh.BRIM_R * scale * pixels / Math.max((float)Math.sqrt(d[o + DISTANCE]), 0.1F);

         for (int i = 0; i < RADIUS_PX.length; i++) {
            if (radius >= RADIUS_PX[i]) {
               return i;
            }
         }

         return RADIUS_PX.length;
      }

      /** Hinten zuerst, weil die Huete durchscheinen. Bei wenigen Dutzend genuegt Einfuegen. */
      private void sort(boolean flat) {
         float[] d = this.data;
         for (int i = 0; i < this.count; i++) {
            int o = i * SIZE;
            float distance = d[o + 9] * d[o + 9] + d[o + 10] * d[o + 10] + d[o + 11] * d[o + 11];
            float key = flat ? -d[o + 11] : distance;
            d[o + DISTANCE] = distance;
            d[o + KEY] = key;
            int at = i;
            while (at > 0 && d[this.order[at - 1] * SIZE + KEY] < key) {
               this.order[at] = this.order[at - 1];
               at--;
            }

            this.order[at] = i;
         }
      }
   }
}
