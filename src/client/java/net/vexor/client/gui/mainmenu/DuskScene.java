package net.vexor.client.gui.mainmenu;

import imgui.ImDrawList;
import net.vexor.client.gui.EgyptDraw;
import net.vexor.client.gui.ThemeImages;

public final class DuskScene {
   public static final float HORIZON = 0.72F;
   private static final String SKY_IMAGE = "/assets/vexor/textures/gui/menu/bg_sky.jpg";
   private static final String SUN_IMAGE = "/assets/vexor/textures/gui/menu/bg_sun.png";
   private static final String MID_IMAGE = "/assets/vexor/textures/gui/menu/bg_mid.png";
   private static final String NEAR_IMAGE = "/assets/vexor/textures/gui/menu/bg_near.png";
   private static final float CANVAS_W = 2880.0F;
   private static final float CANVAS_H = 1620.0F;
   private static final float SAFE_W = 2560.0F;
   private static final float SAFE_H = 1440.0F;
   private static final float CANVAS_HORIZON = 1127.0F;
   private static final float SUN_DISK = 0.3115F;
   private static final float SKY_DRIFT = 4.0F;
   private static final float MID_DRIFT = 14.0F;
   private static final float NEAR_DRIFT = 32.0F;
   private static final float WAVE_PERIOD = 10.0F;
   private static final float WAVE_FIRST = 1.0F;
   private static final float WAVE_LENGTH = 3.0F;
   private static final float[] LIGHT_U = new float[]{
      0.6698F,
      0.6775F,
      0.6851F,
      0.6927F,
      0.7003F,
      0.7079F,
      0.7156F,
      0.6642F,
      0.6737F,
      0.6832F,
      0.6927F,
      0.7022F,
      0.7117F,
      0.7212F,
      0.6586F,
      0.67F,
      0.6814F,
      0.6927F,
      0.7041F,
      0.7154F,
      0.7268F,
      0.653F,
      0.6662F,
      0.6795F,
      0.6927F,
      0.7059F,
      0.7192F,
      0.7324F,
      0.6474F,
      0.6625F,
      0.6776F,
      0.6927F,
      0.7078F,
      0.7229F,
      0.738F,
      0.6418F,
      0.6587F,
      0.6757F,
      0.6927F,
      0.7097F,
      0.7267F,
      0.7436F,
      0.7436F,
      0.7527F,
      0.7618F,
      0.7708F,
      0.7799F,
      0.789F,
      0.7981F,
      0.7369F,
      0.7482F,
      0.7595F,
      0.7708F,
      0.7821F,
      0.7934F,
      0.8047F,
      0.7302F,
      0.7438F,
      0.7573F,
      0.7708F,
      0.7844F,
      0.7979F,
      0.8114F,
      0.7236F,
      0.7393F,
      0.7551F,
      0.7708F,
      0.7866F,
      0.8023F,
      0.8181F,
      0.7169F,
      0.7349F,
      0.7529F,
      0.7708F,
      0.7888F,
      0.8068F,
      0.8248F,
      0.7102F,
      0.7304F,
      0.7506F,
      0.7708F,
      0.791F,
      0.8113F,
      0.8315F,
      0.8484F,
      0.8607F,
      0.8731F,
      0.8854F,
      0.8978F,
      0.9101F,
      0.9224F,
      0.8393F,
      0.8547F,
      0.87F,
      0.8854F,
      0.9008F,
      0.9162F,
      0.9315F,
      0.8302F,
      0.8486F,
      0.867F,
      0.8854F,
      0.9038F,
      0.9222F,
      0.9406F,
      0.8211F,
      0.8426F,
      0.864F,
      0.8854F,
      0.9068F,
      0.9283F,
      0.9497F,
      0.8121F,
      0.8365F,
      0.861F,
      0.8854F,
      0.9099F,
      0.9343F,
      0.9588F,
      0.803F,
      0.8304F,
      0.8579F,
      0.8854F,
      0.9129F,
      0.9404F,
      0.9679F,
      0.8854F,
      0.9509F,
      0.9603F,
      0.9697F,
      0.9792F,
      0.9886F,
      0.998F,
      1.0075F,
      0.9439F,
      0.9557F,
      0.9674F,
      0.9792F,
      0.9909F,
      1.0027F,
      1.0144F,
      0.937F,
      0.951F,
      0.9651F,
      0.9792F,
      0.9932F,
      1.0073F,
      1.0214F,
      0.93F,
      0.9464F,
      0.9628F,
      0.9792F,
      0.9956F,
      1.0119F,
      1.0283F,
      0.9231F,
      0.9418F,
      0.9605F,
      0.9792F,
      0.9979F,
      1.0166F,
      1.0353F,
      0.9161F,
      0.9371F,
      0.9581F,
      0.9792F,
      1.0002F,
      1.0212F,
      1.0422F,
      0.0101F,
      0.0206F,
      0.0311F,
      0.0417F,
      0.0522F,
      0.0627F,
      0.0732F,
      0.0024F,
      0.0155F,
      0.0286F,
      0.0417F,
      0.0548F,
      0.0679F,
      0.081F,
      -0.0054F,
      0.0103F,
      0.026F,
      0.0417F,
      0.0574F,
      0.0731F,
      0.0887F,
      -0.0132F,
      0.0051F,
      0.0234F,
      0.0417F,
      0.0599F,
      0.0782F,
      0.0965F,
      -0.0209F,
      -1.0E-4F,
      0.0208F,
      0.0417F,
      0.0625F,
      0.0834F,
      0.1042F,
      -0.0287F,
      -0.0052F,
      0.0182F,
      0.0417F,
      0.0651F,
      0.0886F,
      0.112F,
      0.1906F,
      0.178F,
      0.1655F,
      0.1529F,
      0.1404F,
      0.1278F,
      0.1153F,
      0.1027F,
      0.0902F,
      0.0776F,
      0.0651F,
      0.2157F,
      0.2282F,
      0.2408F,
      0.2533F,
      0.2659F,
      0.2784F,
      0.291F,
      0.3035F,
      0.316F,
      0.3286F,
      0.3412F,
      0.2406F,
      0.2485F,
      0.2564F,
      0.2643F,
      0.2722F,
      0.2801F,
      0.288F,
      0.7708F,
      0.7804F,
      0.7899F,
      0.7995F,
      0.809F,
      0.8186F,
      0.8281F,
      0.8377F,
      0.8472F,
      0.8568F,
      0.8663F,
      0.8759F,
      0.8854F,
      0.8854F,
      0.8948F,
      0.9042F,
      0.9135F,
      0.9229F,
      0.9323F,
      0.9417F,
      0.951F,
      0.9604F,
      0.9698F,
      0.9792F,
      0.6927F,
      0.7025F,
      0.7122F,
      0.722F,
      0.7318F,
      0.7415F,
      0.7513F,
      0.7611F,
      0.7708F,
      0.0417F,
      0.0484F,
      0.0551F,
      0.0618F,
      0.0684F,
      0.0751F,
      0.0819F,
      0.0885F
   };
   private static final float[] LIGHT_V = new float[]{
      0.5831F,
      0.5884F,
      0.5922F,
      0.5936F,
      0.5922F,
      0.5884F,
      0.5831F,
      0.648F,
      0.6532F,
      0.6571F,
      0.6585F,
      0.6571F,
      0.6532F,
      0.648F,
      0.7128F,
      0.718F,
      0.7219F,
      0.7233F,
      0.7219F,
      0.718F,
      0.7128F,
      0.7776F,
      0.7828F,
      0.7867F,
      0.7881F,
      0.7867F,
      0.7828F,
      0.7776F,
      0.8424F,
      0.8477F,
      0.8515F,
      0.8529F,
      0.8515F,
      0.8477F,
      0.8424F,
      0.8513F,
      0.8534F,
      0.8549F,
      0.8555F,
      0.8549F,
      0.8534F,
      0.8513F,
      0.5329F,
      0.5394F,
      0.5442F,
      0.5459F,
      0.5442F,
      0.5394F,
      0.5329F,
      0.6132F,
      0.6197F,
      0.6244F,
      0.6262F,
      0.6244F,
      0.6197F,
      0.6132F,
      0.6934F,
      0.6999F,
      0.7047F,
      0.7064F,
      0.7047F,
      0.6999F,
      0.6934F,
      0.7737F,
      0.7802F,
      0.7849F,
      0.7867F,
      0.7849F,
      0.7802F,
      0.7737F,
      0.8539F,
      0.8604F,
      0.8652F,
      0.8669F,
      0.8652F,
      0.8604F,
      0.8539F,
      0.8649F,
      0.8675F,
      0.8694F,
      0.8701F,
      0.8694F,
      0.8675F,
      0.8649F,
      0.3755F,
      0.385F,
      0.392F,
      0.3945F,
      0.392F,
      0.385F,
      0.3755F,
      0.4928F,
      0.5023F,
      0.5093F,
      0.5118F,
      0.5093F,
      0.5023F,
      0.4928F,
      0.6101F,
      0.6196F,
      0.6266F,
      0.6291F,
      0.6266F,
      0.6196F,
      0.6101F,
      0.7274F,
      0.7369F,
      0.7438F,
      0.7464F,
      0.7438F,
      0.7369F,
      0.7274F,
      0.8447F,
      0.8542F,
      0.8611F,
      0.8637F,
      0.8611F,
      0.8542F,
      0.8447F,
      0.8608F,
      0.8646F,
      0.8673F,
      0.8683F,
      0.8673F,
      0.8646F,
      0.8608F,
      0.1886F,
      0.5213F,
      0.5283F,
      0.5335F,
      0.5353F,
      0.5335F,
      0.5283F,
      0.5213F,
      0.6078F,
      0.6148F,
      0.6199F,
      0.6218F,
      0.6199F,
      0.6148F,
      0.6078F,
      0.6942F,
      0.7012F,
      0.7063F,
      0.7082F,
      0.7063F,
      0.7012F,
      0.6942F,
      0.7806F,
      0.7876F,
      0.7927F,
      0.7946F,
      0.7927F,
      0.7876F,
      0.7806F,
      0.867F,
      0.874F,
      0.8791F,
      0.881F,
      0.8791F,
      0.874F,
      0.867F,
      0.8789F,
      0.8817F,
      0.8837F,
      0.8844F,
      0.8837F,
      0.8817F,
      0.8789F,
      0.479F,
      0.4867F,
      0.4924F,
      0.4945F,
      0.4924F,
      0.4867F,
      0.479F,
      0.5747F,
      0.5824F,
      0.5881F,
      0.5902F,
      0.5881F,
      0.5824F,
      0.5747F,
      0.6704F,
      0.6781F,
      0.6838F,
      0.6858F,
      0.6838F,
      0.6781F,
      0.6704F,
      0.766F,
      0.7738F,
      0.7794F,
      0.7815F,
      0.7794F,
      0.7738F,
      0.766F,
      0.8617F,
      0.8695F,
      0.8751F,
      0.8772F,
      0.8751F,
      0.8695F,
      0.8617F,
      0.8749F,
      0.8779F,
      0.8802F,
      0.881F,
      0.8802F,
      0.8779F,
      0.8749F,
      0.6082F,
      0.6219F,
      0.6356F,
      0.6493F,
      0.6631F,
      0.6768F,
      0.6905F,
      0.7042F,
      0.7179F,
      0.7317F,
      0.7454F,
      0.6082F,
      0.6219F,
      0.6356F,
      0.6493F,
      0.6631F,
      0.6768F,
      0.6905F,
      0.7042F,
      0.7179F,
      0.7317F,
      0.7454F,
      0.7667F,
      0.7685F,
      0.7666F,
      0.7648F,
      0.7669F,
      0.7685F,
      0.7663F,
      0.5954F,
      0.609F,
      0.619F,
      0.6255F,
      0.6283F,
      0.6275F,
      0.6231F,
      0.6152F,
      0.6036F,
      0.5884F,
      0.5696F,
      0.5473F,
      0.5213F,
      0.5213F,
      0.5426F,
      0.5602F,
      0.5741F,
      0.5843F,
      0.5907F,
      0.5935F,
      0.5926F,
      0.588F,
      0.5796F,
      0.5676F,
      0.662F,
      0.6699F,
      0.6732F,
      0.6718F,
      0.6657F,
      0.6551F,
      0.6398F,
      0.6199F,
      0.5954F,
      0.5954F,
      0.6315F,
      0.6623F,
      0.6875F,
      0.7074F,
      0.7218F,
      0.7307F,
      0.7343F
   };
   private static final byte[] LIGHT_C = new byte[]{
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      -1,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      3,
      4,
      5,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      0,
      1,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      2,
      3,
      4,
      5,
      0,
      1,
      2,
      3
   };
   private static final int[] LIGHT_RGB = new int[]{-47556, -14276, -12131986, -11490561, -34606, -27086};
   private static final float WIN_U0 = 0.1224F;
   private static final float WIN_V0 = 0.74537F;
   private static final float WIN_U1 = 0.1901F;
   private static final float WIN_V1 = 0.85185F;
   private static final int FLAKES = 190;
   private static final float[] FLAKE_X = new float[190];
   private static final float[] FLAKE_Y = new float[190];
   private static final float[] FLAKE_Z = new float[190];
   private static final float[] FLAKE_P = new float[190];

   private DuskScene() {
   }

   public static float horizon(float var0) {
      return var0 * 0.72F;
   }

   public static void draw(
      ImDrawList var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10
   ) {
      float var11 = Math.max(var1 / 2560.0F, var2 / 1440.0F);
      float var12 = (var1 - 2880.0F * var11) * 0.5F;
      float var13 = var5 - 1127.0F * var11;
      if (!layer(var0, "/assets/vexor/textures/gui/menu/bg_sky.jpg", var12, var13, var11, 4.0F, var9, var10)) {
         sky(var0, var1, var2, var5);
      }

      sun(var0, var6, var7, var8, var3, var4);
      layer(var0, "/assets/vexor/textures/gui/menu/bg_mid.png", var12, var13, var11, 14.0F, var9, var10);
      boolean var14 = layer(var0, "/assets/vexor/textures/gui/menu/bg_near.png", var12, var13, var11, 32.0F, var9, var10);
      if (var14) {
         float var15 = var12 - var9 * 32.0F * var11;
         float var16 = var13 - var10 * 32.0F * 0.5F * var11;
         float var17 = 2880.0F * var11;
         float var18 = 1620.0F * var11;
         twinkle(var0, var15, var16, var17, var18, var4);
         smoke(var0, var15 + 0.279F * var17, var16 + 0.58F * var18, var17, var4);
         person(var0, var15, var16, var17, var18, var4);
      }

      snow(var0, var1, var2, var11, var4, var9, var10);
      vignette(var0, var1, var2);
   }

   private static boolean layer(ImDrawList var0, String var1, float var2, float var3, float var4, float var5, float var6, float var7) {
      ThemeImages.Texture var8 = MenuTextures.original(var1);
      if (var8 == null) {
         return false;
      }

      float var9 = var2 - var6 * var5 * var4;
      float var10 = var3 - var7 * var5 * 0.5F * var4;
      var0.addImage(var8.id(), var9, var10, var9 + 2880.0F * var4, var10 + 1620.0F * var4);
      return true;
   }

   private static void sky(ImDrawList var0, float var1, float var2, float var3) {
      var0.addRectFilledMultiColor(
         0.0F, 0.0F, var1, var3, EgyptDraw.col(-16447201, 1.0F), EgyptDraw.col(-16447201, 1.0F), EgyptDraw.col(-12947306, 1.0F), EgyptDraw.col(-12947306, 1.0F)
      );
      var0.addRectFilled(0.0F, var3, var1, var2, EgyptDraw.col(-12947306, 1.0F));
   }

   private static void sun(ImDrawList var0, float var1, float var2, float var3, float var4, float var5) {
      ThemeImages.Texture var6 = MenuTextures.original("/assets/vexor/textures/gui/menu/bg_sun.png");
      if (var6 == null) {
         EgyptDraw.sunDisk(var0, var1, var2, var3, var5 * 0.03F, var4, 1.0F);
      } else {
         float var7 = var3 / 0.3115F * 0.5F;
         float var8 = 0.965F + 0.035F * (float)Math.sin(var5 * 0.8F);
         var0.addImage(var6.id(), var1 - var7, var2 - var7, var1 + var7, var2 + var7, 0.0F, 0.0F, 1.0F, 1.0F, EgyptDraw.col(-1, var8));
      }
   }

   private static void twinkle(ImDrawList var0, float var1, float var2, float var3, float var4, float var5) {
      float var6 = var3 / 1920.0F;

      for (int var7 = 0; var7 < LIGHT_U.length; var7++) {
         byte var8 = LIGHT_C[var7];
         float var9 = var1 + LIGHT_U[var7] * var3;
         float var10 = var2 + LIGHT_V[var7] * var4;
         float var11 = var5 * (var8 < 0 ? 1.4F : 2.3F) + var7 * 1.713F;
         float var12 = 0.5F + 0.5F * (float)Math.sin(var11);
         if (var8 < 0) {
            var0.addCircleFilled(var9, var10, var6 * (22.0F + 8.0F * var12), EgyptDraw.col(-6496, 0.1F + 0.1F * var12));
            var0.addCircleFilled(var9, var10, var6 * 9.0F, EgyptDraw.col(-2868, 0.25F + 0.25F * var12));
         } else {
            int var13 = LIGHT_RGB[var8];
            var0.addCircleFilled(var9, var10, var6 * (9.5F + 2.5F * var12), EgyptDraw.col(var13, 0.1F + 0.28F * var12));
            var0.addCircleFilled(var9, var10, var6 * 3.0F, EgyptDraw.col(-1, 0.15F + 0.55F * var12));
         }
      }
   }

   private static void smoke(ImDrawList var0, float var1, float var2, float var3, float var4) {
      float var5 = var3 / 1920.0F;

      for (int var6 = 0; var6 < 6; var6++) {
         float var7 = (var4 * 0.18F + var6 / 6.0F) % 1.0F;
         float var8 = var1 + var5 * (var7 * 40.0F + 9.0F * (float)Math.sin(var4 * 0.7F + var6 * 2.0F));
         float var9 = var2 - var5 * var7 * 130.0F;
         float var10 = var5 * (7.0F + 20.0F * var7);
         var0.addCircleFilled(var8, var9, var10, EgyptDraw.col(-3616026, 0.26F * (1.0F - var7)));
      }
   }

   private static float waveAmount(float var0) {
      float var1 = (var0 - 1.0F) % 10.0F;
      if (!(var0 < 1.0F) && !(var1 < 0.0F) && !(var1 > 3.0F)) {
         float var2 = Math.min(1.0F, var1 / 0.35F);
         float var3 = Math.min(1.0F, (3.0F - var1) / 0.35F);
         float var4 = Math.min(var2, var3);
         return var4 * var4 * (3.0F - 2.0F * var4);
      } else {
         return 0.0F;
      }
   }

   private static void person(ImDrawList var0, float var1, float var2, float var3, float var4, float var5) {
      float var6 = var1 + 0.1224F * var3;
      float var7 = var1 + 0.1901F * var3;
      float var8 = var2 + 0.74537F * var4;
      float var9 = var2 + 0.85185F * var4;
      float var10 = var3 / 1920.0F;
      float var11 = (var6 + var7) * 0.5F - 12.0F * var10;
      var0.pushClipRect(var6, var8, var7, var9, true);
      int var12 = EgyptDraw.col(-5072654, 1.0F);
      int var13 = EgyptDraw.col(-3659718, 1.0F);
      int var14 = EgyptDraw.col(-7464406, 1.0F);
      int var15 = EgyptDraw.col(-328449, 1.0F);
      float var16 = var9 + 2.0F * var10;
      var0.addCircleFilled(var11, var16 + 6.0F * var10, 33.0F * var10, var13);
      var0.addCircleFilled(var11 + 12.0F * var10, var16 + 8.0F * var10, 22.0F * var10, EgyptDraw.col(-3659718, 0.0F));
      var0.addRectFilled(var11 - 30.0F * var10, var16 - 12.0F * var10, var11 + 30.0F * var10, var16 - 7.0F * var10, var15);
      float var17 = waveAmount(var5);
      float var18 = var11 + 26.0F * var10;
      float var19 = var16 - 18.0F * var10;
      float var20 = 1.75F;
      float var21 = -1.05F + 0.5F * (float)Math.sin(var5 * 13.0F);
      float var22 = var20 + (var21 - var20) * var17;
      float var23 = 26.0F * var10;
      float var24 = 24.0F * var10;
      float var25 = var18 + var23 * (float)Math.cos(var22 * 0.6F - 0.2F * var17);
      float var26 = var19 + var23 * (float)Math.sin(var22 * 0.6F - 0.2F * var17);
      float var27 = var25 + var24 * (float)Math.cos(var22);
      float var28 = var26 + var24 * (float)Math.sin(var22);
      var0.addLine(var18, var19, var25, var26, var13, 13.0F * var10);
      var0.addLine(var25, var26, var27, var28, var13, 11.0F * var10);
      var0.addCircleFilled(var27, var28, 7.5F * var10, var12);
      float var29 = var11;
      float var30 = var16 - 40.0F * var10;
      var0.addCircleFilled(var29, var30, 19.0F * var10, var12);
      var0.addCircleFilled(var29 - 7.0F * var10, var30 - 1.0F * var10, 2.2F * var10, EgyptDraw.col(-14016998, 1.0F));
      var0.addCircleFilled(var29 + 7.0F * var10, var30 - 1.0F * var10, 2.2F * var10, EgyptDraw.col(-14016998, 1.0F));
      var0.addCircleFilled(var29 - 11.0F * var10, var30 + 6.0F * var10, 3.4F * var10, EgyptDraw.col(-29556, 0.45F));
      var0.addCircleFilled(var29 + 11.0F * var10, var30 + 6.0F * var10, 3.4F * var10, EgyptDraw.col(-29556, 0.45F));
      float var31 = var17 > 0.0F ? 3.2F : 2.0F;
      var0.addLine(var29 - 5.0F * var10, var30 + 8.0F * var10, var29, var30 + (8.0F + var31) * var10, EgyptDraw.col(-8770516, 1.0F), 1.8F * var10);
      var0.addLine(var29, var30 + (8.0F + var31) * var10, var29 + 5.0F * var10, var30 + 8.0F * var10, EgyptDraw.col(-8770516, 1.0F), 1.8F * var10);
      var0.addTriangleFilled(
         var29 - 19.0F * var10,
         var30 - 9.0F * var10,
         var29 + 19.0F * var10,
         var30 - 9.0F * var10,
         var29 + 15.0F * var10,
         var30 - 42.0F * var10,
         EgyptDraw.col(-2744273, 1.0F)
      );
      var0.addTriangleFilled(
         var29 + 15.0F * var10,
         var30 - 42.0F * var10,
         var29 + 19.0F * var10,
         var30 - 9.0F * var10,
         var29 + 2.0F * var10,
         var30 - 9.0F * var10,
         EgyptDraw.col(-5763041, 1.0F)
      );
      var0.addRectFilled(var29 - 21.0F * var10, var30 - 13.0F * var10, var29 + 21.0F * var10, var30 - 6.0F * var10, var15, 3.0F * var10);
      var0.addCircleFilled(var29 + 15.0F * var10, var30 - 42.0F * var10, 5.0F * var10, var15);
      var0.popClipRect();
      var0.addRectFilled(var6, var8, var7, var9, EgyptDraw.col(-19366, 0.07F));
      float var32 = (var6 + var7) * 0.5F;
      float var33 = (var8 + var9) * 0.5F;
      int var34 = EgyptDraw.col(-1120558, 1.0F);
      var0.addLine(var32, var8, var32, var9, var34, 4.0F * var10);
      var0.addLine(var6, var33 + 18.0F * var10, var7, var33 + 18.0F * var10, var34, 4.0F * var10);
   }

   private static void snow(ImDrawList var0, float var1, float var2, float var3, float var4, float var5, float var6) {
      for (int var7 = 0; var7 < 190; var7++) {
         float var8 = FLAKE_Z[var7];
         float var9 = 0.035F + 0.1F * var8;
         float var10 = (FLAKE_Y[var7] + var4 * var9) % 1.0F;
         float var11 = (float)Math.sin(var4 * (0.5F + var8 * 0.6F) + FLAKE_P[var7]) * (0.012F + 0.02F * var8);
         float var12 = (FLAKE_X[var7] + var11 + var4 * 0.004F * (0.4F + var8)) % 1.0F;
         float var13 = var12 * var1 - var5 * (6.0F + 38.0F * var8) * var3;
         float var14 = var10 * (var2 + 20.0F) - 10.0F - var6 * (3.0F + 18.0F * var8) * var3;
         if (var13 < -10.0F) {
            var13 += var1 + 20.0F;
         }

         if (var13 > var1 + 10.0F) {
            var13 -= var1 + 20.0F;
         }

         float var15 = (1.1F + 2.6F * var8) * Math.max(0.6F, var3 * 1.15F);
         float var16 = 0.35F + 0.55F * var8;
         var0.addCircleFilled(var13, var14, var15 * 1.9F, EgyptDraw.col(-2298881, 0.1F * var16));
         var0.addCircleFilled(var13, var14, var15, EgyptDraw.col(-1, var16));
      }
   }

   private static void vignette(ImDrawList var0, float var1, float var2) {
      int var3 = EgyptDraw.col(-16644849, 0.55F);
      int var4 = EgyptDraw.col(132367, 0.0F);
      float var5 = Math.min(var1, var2) * 0.3F;
      var0.addRectFilledMultiColor(0.0F, 0.0F, var1, var5, var3, var3, var4, var4);
      var0.addRectFilledMultiColor(0.0F, var2 - var5, var1, var2, var4, var4, var3, var3);
      var0.addRectFilledMultiColor(0.0F, 0.0F, var5, var2, var3, var4, var4, var3);
      var0.addRectFilledMultiColor(var1 - var5, 0.0F, var1, var2, var4, var3, var3, var4);
   }

   public static void veil(ImDrawList var0, float var1, float var2, float var3) {
      var0.addRectFilled(0.0F, 0.0F, var1, var2, EgyptDraw.col(-16446948, var3));
   }

   static {
      long var0 = -7046029254386353131L;

      for (int var2 = 0; var2 < 190; var2++) {
         long var3 = var0 * 6364136223846793005L + 1442695040888963407L;
         FLAKE_X[var2] = (float)(var3 >>> 33 & 1048575L) / 1048575.0F;
         long var4 = var3 * 6364136223846793005L + 1442695040888963407L;
         FLAKE_Y[var2] = (float)(var4 >>> 33 & 1048575L) / 1048575.0F;
         long var5 = var4 * 6364136223846793005L + 1442695040888963407L;
         FLAKE_Z[var2] = (float)(var5 >>> 33 & 1048575L) / 1048575.0F;
         var0 = var5 * 6364136223846793005L + 1442695040888963407L;
         FLAKE_P[var2] = (float)(var0 >>> 33 & 1048575L) / 1048575.0F * (float) (Math.PI * 2);
      }
   }
}
