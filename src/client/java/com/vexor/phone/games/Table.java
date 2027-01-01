package com.vexor.phone.games;

import com.vexor.phone.gfx.Mesh;
import org.joml.Vector3f;

/** Buehne, auf die man schraeg von oben schaut: ein Brett oder ein Feld bei y = 0, seine Mitte im Ursprung. */
class Table extends Front {
   final float wide;
   final float high;

   Table(String label, float wide, float high) {
      super(label, wide, high);
      this.wide = wide;
      this.high = high;
   }

   /**
    * @param yaw 0 = Blick von +z her, 180 = von der anderen Seite
    * @param lift Blickwinkel ueber dem Boden in Grad
    * @param shift so viele Punkte liegt der angesehene Punkt unter der Bildmitte
    */
   void camera(float yaw, float lift, float away, float fov, float lookX, float lookY, float lookZ, float shift) {
      double a = Math.toRadians(yaw);
      double b = Math.toRadians(lift);
      this.fov = fov;
      this.target.set(lookX, lookY, lookZ);
      this.eye.set(lookX + (float)(Math.sin(a) * Math.cos(b)) * away, lookY + (float)Math.sin(b) * away, lookZ + (float)(Math.cos(a) * Math.cos(b)) * away);
      this.slideX = 0.0F;
      this.slideY = -2.0F * shift / this.high * this.reach();
      this.detail = 12.0F / away;
      this.begin();
   }

   private float reach() {
      return (float)Math.tan(Math.toRadians(this.fov * 0.5F));
   }

   /** Punkt im Raum zu Punkten auf dem Bildschirm. */
   float[] spot(float x, float y, float z) {
      Vector3f p = this.view.transformPosition(x, y, z, new Vector3f());
      float t = this.reach();
      float nx = p.x / -p.z / (t * this.wide / this.high);
      float ny = (p.y / -p.z + this.slideY) / t;
      return new float[]{(nx + 1.0F) * 0.5F * this.wide, (1.0F - ny) * 0.5F * this.high};
   }

   Vector3f ray(float px, float py) {
      float t = this.reach();
      float sx = (px / this.wide * 2.0F - 1.0F) * t * this.wide / this.high;
      float sy = (1.0F - py / this.high * 2.0F) * t - this.slideY;
      Vector3f ahead = new Vector3f(this.target).sub(this.eye).normalize();
      return ahead.add(this.right.x * sx + this.up.x * sy, this.right.y * sx + this.up.y * sy, this.right.z * sx + this.up.z * sy).normalize();
   }

   /** Punkt auf dem Boden unter dem Zeiger: x und z; null, wenn der Blick darueber hinweggeht. */
   float[] floor(float px, float py) {
      Vector3f d = this.ray(px, py);
      if (d.y > -1.0E-3F) {
         return null;
      }

      float k = -this.eye.y / d.y;
      return new float[]{this.eye.x + d.x * k, this.eye.z + d.z * k};
   }

   /** Ring oder Scheibe flach am Boden, halb durchsichtig. */
   void disc(float x, float y, float z, float r0, float r1, int parts, int color) {
      Mesh m = this.light;
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.HALO, 1.0F);
      for (int i = 0; i < parts; i++) {
         double a = Math.PI * 2.0 * i / parts;
         double b = Math.PI * 2.0 * (i + 1) / parts;
         m.corner(x + (float)Math.cos(a) * r0, y, z + (float)Math.sin(a) * r0);
         m.corner(x + (float)Math.cos(b) * r0, y, z + (float)Math.sin(b) * r0);
         m.corner(x + (float)Math.cos(b) * r1, y, z + (float)Math.sin(b) * r1);
         m.corner(x + (float)Math.cos(a) * r1, y, z + (float)Math.sin(a) * r1);
      }
   }

   /** Rechteck flach am Boden, halb durchsichtig. */
   void veil(float x0, float z0, float x1, float z1, float y, int color) {
      Mesh m = this.light;
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.HALO, 1.0F);
      m.corner(x0, y, z0);
      m.corner(x0, y, z1);
      m.corner(x1, y, z1);
      m.corner(x1, y, z0);
   }
}
