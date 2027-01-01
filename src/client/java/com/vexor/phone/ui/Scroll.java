package com.vexor.phone.ui;

/** Rollbarer Bereich mit Schwung und weichem Anschlag. Mit {@link #page} rastet er seitenweise ein. */
public final class Scroll {
   public float pos;
   float velocity;
   float limit;
   /** Seitenhoehe oder 0. */
   public float page;
   /** Ziel einer angestossenen Bewegung, NaN = keine. */
   float goal = Float.NaN;
   boolean held;

   public Scroll() {
   }

   public Scroll(float page) {
      this.page = page;
   }

   public void top() {
      this.pos = 0.0F;
      this.velocity = 0.0F;
      this.goal = Float.NaN;
   }

   public void to(float at) {
      this.goal = at;
      this.velocity = 0.0F;
   }

   public void jump(float at) {
      this.pos = at;
      this.velocity = 0.0F;
      this.goal = Float.NaN;
   }

   public void bottom() {
      this.to(this.limit);
   }

   /** Weiter oben kam etwas dazu oder weg: was zu sehen ist, bleibt an seinem Platz. */
   public void shift(float by) {
      this.pos += by;
      if (!Float.isNaN(this.goal)) {
         this.goal += by;
      }
   }

   public boolean atBottom() {
      return this.pos >= this.limit - 24.0F;
   }

   public int index() {
      return this.page <= 0.0F ? 0 : Math.max(0, Math.round((Float.isNaN(this.goal) ? this.pos : this.goal) / this.page));
   }

   public boolean moving() {
      return this.held || Math.abs(this.velocity) > 4.0F || !Float.isNaN(this.goal);
   }

   void drag(float dy) {
      this.goal = Float.NaN;
      boolean over = this.pos < 0.0F || this.pos > this.limit;
      this.pos -= over ? dy * 0.4F : dy;
   }

   void release(float speed) {
      this.held = false;
      if (this.page > 0.0F) {
         float at = this.pos / this.page;
         int target = Math.round(at + Math.max(-0.95F, Math.min(0.95F, -speed / 900.0F)));
         int now = (int)Math.floor(at + 0.5F);
         target = Math.max(now - 1, Math.min(now + 1, target));
         this.goal = Math.max(0.0F, Math.min(this.limit, target * this.page));
         this.velocity = 0.0F;
      } else {
         this.velocity = Math.abs(speed) < 30.0F ? 0.0F : -speed;
      }
   }

   void wheel(float steps) {
      if (this.page > 0.0F) {
         float from = Float.isNaN(this.goal) ? this.pos : this.goal;
         this.goal = Math.max(0.0F, Math.min(this.limit, (Math.round(from / this.page) - Math.signum(steps)) * this.page));
      } else {
         float from = Float.isNaN(this.goal) ? this.pos : this.goal;
         this.goal = Math.max(0.0F, Math.min(this.limit, from - steps * 92.0F));
         this.velocity = 0.0F;
      }
   }

   /** Dorthin rollt es gerade, sonst dort steht es. */
   public float aim() {
      return Float.isNaN(this.goal) ? this.pos : this.goal;
   }

   /** Ein Bild weiter (1) oder zurueck (-1); ein Stueck vom alten bleibt stehen, damit man den Anschluss findet. */
   void page(int by, float room) {
      this.toward(this.page > 0.0F ? (Math.round(this.aim() / this.page) + by) * this.page : this.aim() + by * room * 0.8F);
   }

   /** Rollt dorthin, aber nie ueber Anfang oder Ende hinaus. */
   public void toward(float at) {
      this.to(Math.max(0.0F, Math.min(this.limit, at)));
   }

   void step(float limit, float dt) {
      this.limit = Math.max(0.0F, limit);
      if (this.held) {
         return;
      }

      if (!Float.isNaN(this.goal)) {
         this.pos += (this.goal - this.pos) * (1.0F - (float)Math.exp(-dt * 15.0F));
         if (Math.abs(this.goal - this.pos) < 0.3F) {
            this.pos = this.goal;
            this.goal = Float.NaN;
         }

         return;
      }

      this.pos += this.velocity * dt;
      this.velocity *= (float)Math.exp(-dt * 3.2F);
      if (Math.abs(this.velocity) < 4.0F) {
         this.velocity = 0.0F;
      }

      float back = this.pos < 0.0F ? 0.0F : Math.min(this.pos, this.limit);
      if (back != this.pos) {
         this.velocity *= (float)Math.exp(-dt * 18.0F);
         this.pos += (back - this.pos) * (1.0F - (float)Math.exp(-dt * 13.0F));
         if (Math.abs(back - this.pos) < 0.3F) {
            this.pos = back;
         }
      }
   }
}
