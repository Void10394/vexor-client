package com.vexor.phone.ui;

/** Wert, der seinem Ziel ohne Ueberschwingen folgt und dabei seinen Schwung behaelt. */
public final class Spring {
   public float pos;
   public float speed;

   public Spring() {
   }

   public Spring(float at) {
      this.pos = at;
   }

   public void jump(float at) {
      this.pos = at;
      this.speed = 0.0F;
   }

   /** @param pace hoeher = schneller; 12 braucht etwa eine halbe Sekunde, 24 eine viertel */
   public float step(float target, float pace, float dt) {
      float x = this.pos - target;
      float fall = (float)Math.exp(-pace * dt);
      float t = (this.speed + pace * x) * dt;
      this.speed = (this.speed - pace * t) * fall;
      this.pos = target + (x + t) * fall;
      return this.pos;
   }

   public boolean near(float target, float tolerance) {
      return Math.abs(this.pos - target) < tolerance && Math.abs(this.speed) < tolerance * 12.0F;
   }
}
