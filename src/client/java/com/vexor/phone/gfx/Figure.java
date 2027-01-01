package com.vexor.phone.gfx;

/**
 * Spielerfigur aus einem Minecraft-Skin. Einheit = ein Skin-Punkt, Fuesse bei y = 0, Blick nach +z.
 * Winkel in Grad; positiv schwingt ein Arm oder Bein nach vorn.
 */
public final class Figure {
   public float rightArm;
   public float leftArm;
   public float rightArmOut;
   public float leftArmOut;
   public float rightLeg;
   public float leftLeg;
   public float headYaw;
   public float headPitch;
   public float bodyLean;
   public int tint = -1;
   public float glow;

   public Figure rest() {
      this.rightArm = 0.0F;
      this.leftArm = 0.0F;
      this.rightArmOut = 0.0F;
      this.leftArmOut = 0.0F;
      this.rightLeg = 0.0F;
      this.leftLeg = 0.0F;
      this.headYaw = 0.0F;
      this.headPitch = 0.0F;
      this.bodyLean = 0.0F;
      this.tint = -1;
      this.glow = 0.0F;
      return this;
   }

   public void draw(Mesh m, Tex skin, boolean slim) {
      m.texture(skin);
      this.limb(m, -2.0F, 12.0F, this.rightLeg, 0.0F, -4.0F, -12.0F, 4, 0, 16, 0, 32);
      this.limb(m, 2.0F, 12.0F, this.leftLeg, 0.0F, 0.0F, -12.0F, 4, 16, 48, 0, 48);
      m.push();
      m.pose.translate(0.0F, 12.0F, 0.0F).rotateX((float)Math.toRadians(this.bodyLean)).translate(0.0F, -12.0F, 0.0F);
      m.skinBox(-4.0F, 12.0F, -2.0F, 8, 12, 4, 16, 16, 0.0F, this.tint, this.glow);
      m.skinBox(-4.0F, 12.0F, -2.0F, 8, 12, 4, 16, 32, 0.25F, this.tint, this.glow);
      int w = slim ? 3 : 4;
      this.arm(m, -5.0F, this.rightArm, -this.rightArmOut, slim ? -7.0F : -8.0F, w, 40, 16, 40, 32);
      this.arm(m, 5.0F, this.leftArm, this.leftArmOut, 4.0F, w, 32, 48, 48, 48);
      m.push();
      m.pose.translate(0.0F, 24.0F, 0.0F).rotateY((float)Math.toRadians(this.headYaw)).rotateX((float)Math.toRadians(this.headPitch));
      m.skinBox(-4.0F, 0.0F, -4.0F, 8, 8, 8, 0, 0, 0.0F, this.tint, this.glow);
      m.skinBox(-4.0F, 0.0F, -4.0F, 8, 8, 8, 32, 0, 0.5F, this.tint, this.glow);
      m.pop();
      m.pop();
   }

   private void limb(Mesh m, float px, float py, float swing, float out, float x, float down, int w, int tu, int tv, int ou, int ov) {
      m.push();
      m.pose.translate(px, py, 0.0F).rotateX((float)Math.toRadians(-swing));
      m.skinBox(x - px, down, -2.0F, w, 12, 4, tu, tv, 0.0F, this.tint, this.glow);
      m.skinBox(x - px, down, -2.0F, w, 12, 4, ou, ov, 0.25F, this.tint, this.glow);
      m.pop();
   }

   private void arm(Mesh m, float px, float swing, float out, float x, int w, int tu, int tv, int ou, int ov) {
      m.push();
      m.pose.translate(px, 22.0F, 0.0F).rotateZ((float)Math.toRadians(out)).rotateX((float)Math.toRadians(-swing));
      m.skinBox(x - px, -10.0F, -2.0F, w, 12, 4, tu, tv, 0.0F, this.tint, this.glow);
      m.skinBox(x - px, -10.0F, -2.0F, w, 12, 4, ou, ov, 0.25F, this.tint, this.glow);
      m.pop();
   }

   /** Nur ein Arm fuer die eigene Ansicht: Schulter bei y = 0, die Hand zeigt nach oben. */
   public static void ownArm(Mesh m, Tex skin, boolean slim, boolean right, boolean sleeve) {
      m.texture(skin);
      int w = slim ? 3 : 4;
      m.push();
      // Auf den Kopf gestellt: im Skin liegt die Hand unten.
      m.pose.rotateZ((float)Math.PI);
      m.skinBox(-w * 0.5F, -12.0F, -2.0F, w, 12, 4, right ? 40 : 32, right ? 16 : 48, 0.0F, -1, 0.0F);
      if (sleeve) {
         m.skinBox(-w * 0.5F, -12.0F, -2.0F, w, 12, 4, right ? 40 : 48, right ? 32 : 48, 0.25F, -1, 0.0F);
      }

      m.pop();
   }
}
