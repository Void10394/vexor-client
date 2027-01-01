package com.vexor.phone;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.phone.cam.Glow;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.gfx.PhoneModel;
import com.vexor.phone.gfx.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Das Handy von aussen gesehen: in der Hand der eigenen Figur.
 *
 * Es ist kein Gegenstand des Spiels. Der Client zeichnet Gehaeuse und Bildschirm selbst in die Hand; Inventar, Bewegung und
 * Haltung auf dem Server bleiben unberuehrt.
 */
public final class PhoneFigure {
   private static final Identifier CASE = Identifier.fromNamespaceAndPath("vexor", "textures/entity/vexor_phone.png");
   private static final Identifier SCREEN = Identifier.fromNamespaceAndPath("vexor", "dynamic/vexor_phone_screen");
   private static final int BRIGHT = 0xF000F0;
   /** Masse des Gehaeuses in Sechzehnteln eines Blocks, wie bei Modellen des Spiels. */
   private static final float X0 = 4.4F;
   private static final float X1 = 11.6F;
   private static final float Y0 = 0.45F;
   private static final float Y1 = 15.55F;
   private static final float Z0 = 7.6F;
   private static final float Z1 = 8.4F;
   /** Vier ineinander gesteckte Kaesten ergeben runde Ecken: seitlicher und senkrechter Einzug. */
   private static final float[][] STEPS = {{0.0F, 0.5F}, {0.18F, 0.24F}, {0.39F, 0.08F}, {0.6F, 0.01F}};
   /** Das Bild des Gehaeuses, siehe PhoneArt: Rueckseite, Vorderseite, Kante. */
   private static final float SHEET_W = 144.0F;
   private static final float SHEET_H = 128.0F;
   /** Selfie: der Arm streckt sich zur Kamera und verschwindet am Bildrand. Werte: nach unten, nach aussen. */
   private static final float[] REACH = {0.10F, 0.26F};
   private static LiveScreen live;

   private PhoneFigure() {
   }

   /** Der laufende Bildschirm als Textur des Spiels. Sie gehoert dem Handy, das Spiel darf sie nicht freigeben. */
   private static final class LiveScreen extends AbstractTexture {
      private final Tex screen;

      LiveScreen(Tex screen) {
         this.screen = screen;
         this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      }

      @Override
      public void close() {
      }

      @Override
      public GpuTexture getTexture() {
         return this.screen.texture();
      }

      @Override
      public GpuTextureView getTextureView() {
         return this.screen.view();
      }

      @Override
      public GpuSampler getSampler() {
         return this.sampler;
      }
   }

   private static boolean holds(int id) {
      Minecraft mc = Minecraft.getInstance();
      return Phone.mode() != Phone.Mode.AWAY && Phone.works() && mc.player != null && mc.player.getId() == id;
   }

   /** Die Hand mit dem Handy kann nichts anderes halten: was dort liegt, zeigt die eigene Figur so lange nicht. */
   public static void extract(Avatar entity, AvatarRenderState state) {
      if (!holds(entity.getId())) {
         return;
      }

      if (Lens.selfie()) {
         // Manche Mods zeigen den eigenen Namen an; ueber dem eigenen Selfie hat er nichts zu suchen.
         state.nameTag = null;
         state.lightCoords = Glow.lit(state.lightCoords);
      }

      if (Phone.rightHand()) {
         state.rightHandItemState.clear();
         state.rightHandItemStack = ItemStack.EMPTY;
         state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
      } else {
         state.leftHandItemState.clear();
         state.leftHandItemStack = ItemStack.EMPTY;
         state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
      }
   }

   /** Der Arm mit dem Handy zeigt nach vorn, damit die Figur auf den Bildschirm schaut. */
   public static void pose(AvatarRenderState state, ModelPart leftArm, ModelPart rightArm) {
      if (!holds(state.id)) {
         return;
      }

      boolean right = Phone.rightHand();
      ModelPart arm = right ? rightArm : leftArm;
      float side = right ? 1.0F : -1.0F;
      if (Lens.selfie()) {
         arm.xRot = -(float)Math.PI * 0.5F + (float)Math.toRadians(state.xRot) + REACH[0];
         arm.yRot = (float)Math.toRadians(state.yRot) + side * REACH[1];
         arm.zRot = 0.0F;
      } else if (state.swimAmount <= 0.0F) {
         boolean near = Phone.open();
         // Der Schwung des Gehens bleibt ein wenig drin, sonst wirkt der Arm festgeschraubt.
         arm.xRot = (near ? -1.22F : -0.92F) + arm.xRot * 0.12F;
         arm.yRot = side * -(near ? 0.42F : 0.3F);
         arm.zRot *= 0.3F;
      }
   }

   /** Zeichnet das Handy in die Hand der eigenen Figur. */
   public static <S extends ArmedEntityRenderState> void draw(ArmedModel<S> model, S state, PoseStack pose, SubmitNodeCollector collector, int light) {
      // Bei einem Selfie ist das Handy die Kamera, es kann nicht selbst im Bild sein.
      if (!(state instanceof AvatarRenderState avatar) || !holds(avatar.id) || Lens.selfie()) {
         return;
      }

      boolean right = Phone.rightHand();
      float side = right ? 1.0F : -1.0F;
      pose.pushPose();
      model.translateToHand(state, right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, pose);
      pose.rotateDegrees(Axis.XP, -90.0F);
      pose.rotateDegrees(Axis.YP, 180.0F);
      pose.translate(side * 0.4F / 16.0F, 6.4F / 16.0F, -10.4F / 16.0F);
      pose.scale(0.52F, 0.52F, 0.52F);
      pose.translate(-0.5F, -0.5F, -0.5F);
      collector.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(CASE), (at, out) -> body(at, out, light));
      Tex screen = Phone.os.screen();
      if (screen != null) {
         if (live == null || live.screen != screen) {
            live = new LiveScreen(screen);
            Minecraft.getInstance().getTextureManager().register(SCREEN, live);
         }

         collector.submitCustomGeometry(pose, RenderTypes.text(SCREEN), PhoneFigure::screen);
      }

      pose.popPose();
   }

   // ------------------------------------------------------------ Gehaeuse

   private static int ink;

   /** Farbe des Gehaeuses aus den Einstellungen; das Bild selbst ist hellgrau. */
   private static int ink(int part) {
      int c = PhoneView.BODIES[Math.floorMod(Prefs.body, PhoneView.BODIES.length)][part];
      int r = Math.min(255, (c >> 16 & 255) * 6 / 5);
      int g = Math.min(255, (c >> 8 & 255) * 6 / 5);
      int b = Math.min(255, (c & 255) * 6 / 5);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static void body(PoseStack.Pose pose, VertexConsumer out, int light) {
      ink = ink(0);
      for (float[] s : STEPS) {
         float x0 = X0 + s[0];
         float x1 = X1 - s[0];
         float y0 = Y0 + s[1];
         float y1 = Y1 - s[1];
         east(pose, out, light, x1, y0, y1, Z0, Z1, 128.0F, 0.0F, 130.0F, 16.0F);
         west(pose, out, light, x0, y0, y1, Z0, Z1, 136.0F, 0.0F, 138.0F, 16.0F);
         up(pose, out, light, x0, x1, y1, Z0, Z1, 128.0F, 3.0F, 144.0F, 5.0F);
         down(pose, out, light, x0, x1, y0, Z0, Z1, 128.0F, 13.0F, 144.0F, 15.0F);
      }

      south(pose, out, light, X0, X1, Y0, Y1, Z1 + 0.01F, 64.0F, 0.0F, 128.0F, 128.0F);
      ink = ink(1);
      north(pose, out, light, X0, X1, Y0, Y1, Z0 - 0.01F, 0.0F, 0.0F, 64.0F, 128.0F);
      // Kamerafeld, von hinten gesehen oben links: 33 x 30 mm, 5 mm vom linken und 6 mm vom oberen Rand.
      float w = X1 - X0;
      float h = Y1 - Y0;
      float x1 = X0 + w * (1.0F - 5.0F / 76.0F);
      float x0 = X0 + w * (1.0F - 38.0F / 76.0F);
      float y1 = Y0 + h * (1.0F - 6.0F / 159.4F);
      float y0 = Y0 + h * (1.0F - 36.0F / 159.4F);
      float z0 = Z0 - 0.34F;
      north(pose, out, light, x0, x1, y0, y1, z0, 64.0F * 5.0F / 76.0F, 128.0F * 6.0F / 159.4F, 64.0F * 38.0F / 76.0F, 128.0F * 36.0F / 159.4F);
      east(pose, out, light, x1, y0, y1, z0, Z0, 128.0F, 4.0F, 129.0F, 8.0F);
      west(pose, out, light, x0, y0, y1, z0, Z0, 128.0F, 4.0F, 129.0F, 8.0F);
      up(pose, out, light, x0, x1, y1, z0, Z0, 128.0F, 4.0F, 134.0F, 5.0F);
      down(pose, out, light, x0, x1, y0, z0, Z0, 128.0F, 14.0F, 134.0F, 15.0F);
   }

   // Jede Flaeche beginnt, von aussen gesehen, oben links und laeuft gegen den Uhrzeigersinn.

   private static void south(PoseStack.Pose p, VertexConsumer out, int light, float x0, float x1, float y0, float y1, float z, float u0, float v0, float u1, float v1) {
      point(p, out, light, x0, y1, z, u0, v0, 0.0F, 0.0F, 1.0F);
      point(p, out, light, x0, y0, z, u0, v1, 0.0F, 0.0F, 1.0F);
      point(p, out, light, x1, y0, z, u1, v1, 0.0F, 0.0F, 1.0F);
      point(p, out, light, x1, y1, z, u1, v0, 0.0F, 0.0F, 1.0F);
   }

   private static void north(PoseStack.Pose p, VertexConsumer out, int light, float x0, float x1, float y0, float y1, float z, float u0, float v0, float u1, float v1) {
      point(p, out, light, x1, y1, z, u0, v0, 0.0F, 0.0F, -1.0F);
      point(p, out, light, x1, y0, z, u0, v1, 0.0F, 0.0F, -1.0F);
      point(p, out, light, x0, y0, z, u1, v1, 0.0F, 0.0F, -1.0F);
      point(p, out, light, x0, y1, z, u1, v0, 0.0F, 0.0F, -1.0F);
   }

   private static void east(PoseStack.Pose p, VertexConsumer out, int light, float x, float y0, float y1, float z0, float z1, float u0, float v0, float u1, float v1) {
      point(p, out, light, x, y1, z1, u0, v0, 1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y0, z1, u0, v1, 1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y0, z0, u1, v1, 1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y1, z0, u1, v0, 1.0F, 0.0F, 0.0F);
   }

   private static void west(PoseStack.Pose p, VertexConsumer out, int light, float x, float y0, float y1, float z0, float z1, float u0, float v0, float u1, float v1) {
      point(p, out, light, x, y1, z0, u0, v0, -1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y0, z0, u0, v1, -1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y0, z1, u1, v1, -1.0F, 0.0F, 0.0F);
      point(p, out, light, x, y1, z1, u1, v0, -1.0F, 0.0F, 0.0F);
   }

   private static void up(PoseStack.Pose p, VertexConsumer out, int light, float x0, float x1, float y, float z0, float z1, float u0, float v0, float u1, float v1) {
      point(p, out, light, x0, y, z0, u0, v0, 0.0F, 1.0F, 0.0F);
      point(p, out, light, x0, y, z1, u0, v1, 0.0F, 1.0F, 0.0F);
      point(p, out, light, x1, y, z1, u1, v1, 0.0F, 1.0F, 0.0F);
      point(p, out, light, x1, y, z0, u1, v0, 0.0F, 1.0F, 0.0F);
   }

   private static void down(PoseStack.Pose p, VertexConsumer out, int light, float x0, float x1, float y, float z0, float z1, float u0, float v0, float u1, float v1) {
      point(p, out, light, x0, y, z1, u0, v0, 0.0F, -1.0F, 0.0F);
      point(p, out, light, x0, y, z0, u0, v1, 0.0F, -1.0F, 0.0F);
      point(p, out, light, x1, y, z0, u1, v1, 0.0F, -1.0F, 0.0F);
      point(p, out, light, x1, y, z1, u1, v0, 0.0F, -1.0F, 0.0F);
   }

   private static void point(PoseStack.Pose p, VertexConsumer out, int light, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
      out.addVertex(p, x / 16.0F, y / 16.0F, z / 16.0F)
         .setColor(ink)
         .setUv(u / SHEET_W, v / SHEET_H)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(light)
         .setNormal(p, nx, ny, nz);
   }

   // ------------------------------------------------------------ Bildschirm

   private static void screen(PoseStack.Pose pose, VertexConsumer out) {
      // Streifen statt eines Rechtecks: so bleiben die runden Ecken des Gehaeuses frei.
      strip(pose, out, 0.0F, 0.028F, 0.972F);
      strip(pose, out, 0.018F, 0.008F, 0.028F);
      strip(pose, out, 0.018F, 0.972F, 0.992F);
      strip(pose, out, 0.034F, 0.002F, 0.008F);
      strip(pose, out, 0.034F, 0.992F, 0.998F);
   }

   private static void strip(PoseStack.Pose pose, VertexConsumer out, float inset, float from, float to) {
      float width = (X1 - X0) * PhoneModel.SCREEN_W / PhoneModel.WIDTH;
      float height = (X1 - X0) * PhoneModel.SCREEN_H / PhoneModel.WIDTH;
      float x0 = (8.0F - width * 0.5F + width * inset) / 16.0F;
      float x1 = (8.0F + width * 0.5F - width * inset) / 16.0F;
      float y1 = (8.0F + height * 0.5F - height * from) / 16.0F;
      float y0 = (8.0F + height * 0.5F - height * to) / 16.0F;
      float z = 8.45F / 16.0F;
      // Das Ziel steht auf dem Kopf: v zaehlt darin von unten.
      corner(pose, out, x0, y1, z, inset, 1.0F - from);
      corner(pose, out, x0, y0, z, inset, 1.0F - to);
      corner(pose, out, x1, y0, z, 1.0F - inset, 1.0F - to);
      corner(pose, out, x1, y1, z, 1.0F - inset, 1.0F - from);
   }

   private static void corner(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v) {
      out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setLight(BRIGHT);
   }
}
