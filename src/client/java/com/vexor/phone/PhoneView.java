package com.vexor.phone;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.vexor.compat.Compat;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Figure;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.PhoneModel;
import com.vexor.phone.gfx.Scene;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Spring;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/**
 * Das Handy in der eigenen Ansicht: Lage und Bewegung, Licht der Umgebung, Hand und Bild.
 *
 * Gezeichnet wird auf ein eigenes Ziel mit doppelter Aufloesung und erst danach ueber das fertige Spielbild gelegt. So kommt
 * nichts anderem im Spiel in die Quere: keine Shaderpacks, keine Hand-Effekte, keine Oberflaeche. Steckt das Handy in der
 * Tasche, wird hier nichts gerechnet.
 */
public final class PhoneView {
   private static final float FOV = 38.0F;
   private static final float TAN = (float)Math.tan(Math.toRadians(FOV * 0.5));
   private static final Vector4f EMPTY = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
   /** Gehaeusefarben: Rahmen, Rueckseite. */
   public static final int[][] BODIES = {{0xB5AEA3, 0x8F897F}, {0x55565B, 0x26272B}, {0xE6E7EA, 0xDCDEE2}, {0xD0B08E, 0xB7987A}, {0x7A67B8, 0x3A2C72}, {0x5C708F, 0x31425C}};

   private final Os os;
   private final Scene scene = new Scene("body");
   private final Canvas sheet = new Canvas("sheet");
   private final Mesh display = new Mesh();
   private final Mesh arm = new Mesh();
   private Mesh body;
   private int bodyColor = -1;
   private Tex target;
   private long smallSince;
   /** 0 = in der Tasche, 1 = draussen. */
   private final Spring out = new Spring(0.0F);
   /** 0 = seitlich gehalten, 1 = vor dem Gesicht. */
   private final Spring open = new Spring(0.0F);
   private final Spring turn = new Spring(0.0F);
   private final Spring side = new Spring(-1.0F);
   private final Spring tiltX = new Spring();
   private final Spring tiltY = new Spring();
   private final Spring swayX = new Spring();
   private final Spring swayY = new Spring();
   private final Spring shake = new Spring();
   private float lastYaw = Float.NaN;
   private float lastPitch;
   private float sinceDraw = 1.0F;
   private float shakeTime;
   private final Vector3f light = new Vector3f(1.0F);
   private final Matrix4f grip = new Matrix4f();
   private final Matrix4f model = new Matrix4f();
   private final Matrix4f inverse = new Matrix4f();
   private float aspect = 1.78F;
   private float mouseX;
   private float mouseY;

   PhoneView(Os os) {
      this.os = os;
   }

   /** Ist gerade irgendetwas vom Handy zu sehen? */
   boolean visible() {
      return Phone.mode() != Phone.Mode.AWAY || this.out.pos > 0.004F;
   }

   public float out() {
      return this.out.pos;
   }

   /** Liegt es (fast) ganz vor dem Gesicht? Dann verschwinden die Haende des Spiels. */
   boolean close() {
      return this.open.pos > 0.5F && this.out.pos > 0.3F;
   }

   /** Handy haelt die rechte Seite des Bildes besetzt. */
   boolean onRight() {
      return this.side.pos > 0.0F;
   }

   void rumble(float strength) {
      this.shake.speed += strength;
   }

   /** Mauszeiger von -1 bis 1, y nach oben. */
   void mouse(float x, float y) {
      this.mouseX = x;
      this.mouseY = y;
   }

   /** Trifft der Mausstrahl das Handy? Liefert die Stelle auf dem Bildschirm in Punkten, oder null ausserhalb des Gehaeuses. */
   Vector3f hit(float x, float y) {
      Vector3f from = this.inverse.transformPosition(new Vector3f(0.0F, 0.0F, 0.0F));
      Vector3f to = this.inverse.transformPosition(new Vector3f(x * TAN * this.aspect * 100.0F, y * TAN * 100.0F, -100.0F));
      Vector3f dir = to.sub(from);
      if (Math.abs(dir.z) < 1.0E-5F) {
         return null;
      }

      float t = (PhoneModel.SCREEN_Z - from.z) / dir.z;
      float px = from.x + dir.x * t;
      float py = from.y + dir.y * t;
      if (t < 0.0F || Math.abs(px) > PhoneModel.WIDTH * 0.5F + 2.0F || Math.abs(py) > PhoneModel.HEIGHT * 0.5F + 2.0F) {
         return null;
      }

      return new Vector3f((px / PhoneModel.SCREEN_W + 0.5F) * Canvas.W, (0.5F - py / PhoneModel.SCREEN_H) * Canvas.H, 0.0F);
   }

   // ------------------------------------------------------------ Bild fuer Bild

   /** Rechnet Lage und Licht weiter und zeichnet das Handy auf das Spielbild. */
   void frame(float dt) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = Compat.getMainRenderTarget(mc);
      this.aspect = main.width / (float)main.height;
      this.move(mc, dt);
      Phone.Mode mode = Phone.mode();
      this.sinceDraw += dt;
      if (this.sinceDraw >= (mode == Phone.Mode.OPEN ? 1.0F / 145.0F : 1.0F / 60.0F)) {
         this.os.draw(Math.min(0.1F, this.sinceDraw));
         this.sinceDraw = 0.0F;
      }

      if (this.os.screen() == null) {
         return;
      }

      boolean seen = mode == Phone.Mode.OPEN || this.close() || mc.options.getCameraType().isFirstPerson() && !Compat.hideGui(mc.options);
      if (seen) {
         this.light(mc, dt);
         this.pose(mc);
         this.render(mc, main);
      }
   }

   private void move(Minecraft mc, float dt) {
      Phone.Mode mode = Phone.mode();
      boolean away = mode == Phone.Mode.AWAY;
      if (away && this.out.pos < 0.02F) {
         this.open.jump(0.0F);
      }

      if (!away && this.out.pos < 0.02F) {
         // Kommt frisch aus der Tasche: gleich auf der richtigen Seite.
         this.side.jump(Phone.rightHand() ? 1.0F : -1.0F);
         this.turn.jump(this.os.landscape() ? 1.0F : 0.0F);
      }

      this.out.step(away ? 0.0F : 1.0F, away ? 13.0F : 11.5F, dt);
      this.open.step(mode == Phone.Mode.OPEN ? 1.0F : 0.0F, 12.0F, dt);
      this.turn.step(this.os.landscape() ? 1.0F : 0.0F, 13.0F, dt);
      this.side.step(Phone.rightHand() ? 1.0F : -1.0F, 9.0F, dt);
      float reach = mode == Phone.Mode.OPEN && !Phone.aiming() ? 1.0F : 0.0F;
      this.tiltX.step(this.mouseX * reach, 9.0F, dt);
      this.tiltY.step(this.mouseY * reach, 9.0F, dt);
      this.shake.step(0.0F, 7.0F, dt);
      this.shakeTime += dt;
      LocalPlayer p = mc.player;
      if (p != null) {
         float yaw = p.getYRot();
         float pitch = p.getXRot();
         if (!Float.isNaN(this.lastYaw)) {
            // Das Handy haengt dem Blick nach und schwingt zurueck.
            this.swayX.speed += Math.max(-60.0F, Math.min(60.0F, yaw - this.lastYaw)) * 7.0F;
            this.swayY.speed += Math.max(-60.0F, Math.min(60.0F, pitch - this.lastPitch)) * 7.0F;
         }

         this.lastYaw = yaw;
         this.lastPitch = pitch;
      } else {
         this.lastYaw = Float.NaN;
      }

      this.swayX.step(0.0F, 10.0F, dt);
      this.swayY.step(0.0F, 10.0F, dt);
      this.swayX.pos = Math.max(-26.0F, Math.min(26.0F, this.swayX.pos));
      this.swayY.pos = Math.max(-18.0F, Math.min(18.0F, this.swayY.pos));
   }

   private static float mix(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private void pose(Minecraft mc) {
      float s = this.side.pos;
      float o = this.open.pos;
      float w = this.out.pos;
      float t = this.turn.pos;
      // Vor dem Gesicht: so nah, dass es das Bild gut fuellt, quer wie hoch, auch in schmalen Fenstern.
      float high = mix(PhoneModel.HEIGHT / 0.925F, PhoneModel.WIDTH / 0.70F, t);
      float wide = mix(PhoneModel.WIDTH / 0.92F, PhoneModel.HEIGHT / 0.86F, t) / this.aspect;
      float near = Math.max(high, wide) / (2.0F * TAN);
      // Seitlich in der Hand: gut halb so hoch wie das Bild, gross genug zum Lesen, und das Fadenkreuz bleibt frei.
      float held = mix(520.0F, 330.0F, Prefs.size);

      float edge = held * TAN * this.aspect;
      float x = mix(s * (edge - held * 0.29F - t * 34.0F), 0.0F, o);
      float y = mix(-held * TAN * 0.30F, 0.0F, o);
      float z = -mix(held, near, o);
      float yaw = mix(-s * 19.0F, 0.0F, o);
      float pitch = mix(-7.0F, 0.0F, o);
      float roll = mix(-s * 5.5F, 0.0F, o);
      // Tasche: unten neben dem Koerper, nach vorn gekippt.
      float gone = 1.0F - w;
      x += s * 46.0F * gone;
      y -= (held * TAN * 1.35F + 40.0F) * gone;
      pitch -= 52.0F * gone;
      roll += s * 24.0F * gone;
      yaw -= s * 14.0F * gone;
      // Schritte: gleiche Bewegung wie die Hand des Spiels, nur ruhiger.
      CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
      if (mc.level != null && mc.options.bobView().get() && camera.entityRenderState.isPlayer) {
         float d = camera.entityRenderState.backwardsInterpolatedWalkDistance * (float)Math.PI;
         float bob = camera.entityRenderState.bob * (1.0F - 0.86F * o);
         x += (float)Math.sin(d) * bob * 62.0F;
         y -= (float)Math.abs(Math.cos(d) * bob) * 74.0F;
         roll += (float)Math.sin(d) * bob * 15.0F;
      }

      float calm = 1.0F - 0.75F * o;
      x -= this.swayX.pos * calm;
      y += this.swayY.pos * calm;
      yaw += this.swayX.pos * 0.35F * calm + this.tiltX.pos * 3.4F * o;
      pitch += this.swayY.pos * 0.25F * calm - this.tiltY.pos * 2.4F * o;
      float breathe = (float)(System.nanoTime() % 6_283_185_307L / 1.0E9);
      y += (float)Math.sin(breathe) * 0.9F * (1.0F - 0.6F * o);
      roll += (float)Math.sin(breathe) * 0.35F * (1.0F - 0.8F * o);
      float buzz = this.shake.pos * (float)Math.sin(this.shakeTime * 95.0F);
      x += buzz;
      roll += buzz * 0.5F;
      this.grip.identity().translate(x, y, z).rotateY(rad(yaw)).rotateX(rad(pitch)).rotateZ(rad(roll));
      this.model.set(this.grip).rotateZ(rad(90.0F * t));
      this.model.invert(this.inverse);
   }

   private static float rad(float degrees) {
      return (float)Math.toRadians(degrees);
   }

   // ------------------------------------------------------------ Licht

   /** Dieselbe Rechnung wie die Lichtkarte des Spiels, an der Stelle des Spielers. */
   private void light(Minecraft mc, float dt) {
      LocalPlayer p = mc.player;
      if (p == null || mc.level == null) {
         this.light.set(1.0F);
         return;
      }

      LightmapRenderState m = mc.gameRenderer.gameRenderState().lightmapRenderState;
      int packed = mc.getEntityRenderDispatcher().getPackedLightCoords(p, 1.0F);
      float block = LightCoordsUtil.block(packed) / 15.0F;
      float sky = LightCoordsUtil.sky(packed) / 15.0F;
      float blockLight = curve(block) * m.blockFactor;
      float skyLight = curve(sky) * m.skyFactor;
      float near = 0.9F * (2.0F * block - 1.0F) * (2.0F * block - 1.0F);
      Vector3f c = new Vector3f(
         channel(m, 0, near, blockLight, skyLight), channel(m, 1, near, blockLight, skyLight), channel(m, 2, near, blockLight, skyLight)
      );
      float boss = m.bossOverlayWorldDarkening;
      c.mul(mix(1.0F, 0.7F, boss), mix(1.0F, 0.6F, boss), mix(1.0F, 0.6F, boss));
      c.sub(m.darknessEffectScale, m.darknessEffectScale, m.darknessEffectScale);
      c.set(clamp(c.x), clamp(c.y), clamp(c.z));
      float most = Math.max(c.x, Math.max(c.y, c.z));
      if (most > 1.0E-3F) {
         float inv = 1.0F - most;
         float lifted = (1.0F - inv * inv * inv * inv) / most;
         // Ohne obere Grenze, wie im Spiel: Helligkeits-Mods stellen weit mehr als 100 % ein.
         c.mul(mix(1.0F, lifted, m.brightness));
         c.set(clamp(c.x), clamp(c.y), clamp(c.z));
      }

      // Ganz schwarz wird es nie: der eigene Bildschirm beleuchtet Rahmen und Hand ein wenig.
      float own = 0.15F + 0.07F * Prefs.brightness;
      c.set(Math.max(own, c.x), Math.max(own, c.y), Math.max(own * 1.08F, c.z));
      this.light.lerp(c, 1.0F - (float)Math.exp(-dt * 9.0F));
   }

   private static float channel(LightmapRenderState m, int i, float near, float block, float sky) {
      float ambient = Math.max(get(m.ambientColor, i), get(m.nightVisionColor, i) * m.nightVisionEffectIntensity);
      return ambient + get(m.skyLightColor, i) * sky + mix(get(m.blockLightTint, i), 1.0F, near) * block;
   }

   private static float get(Vector3fc v, int i) {
      return v.get(i);
   }

   private static float curve(float level) {
      return level / (4.0F - 3.0F * level);
   }

   private static float clamp(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   // ------------------------------------------------------------ Hand

   /** Lage des Arms: Handende gegen die Handymitte (x nach aussen, y, z), Neigung nach aussen, nach vorn, Drehung um sich selbst. */
   private static final float[] ARM = {20.0F, -54.0F, -66.0F, 32.0F, -34.0F, -78.0F};
   private final Matrix4f armPose = new Matrix4f();

   /** Der eckige Arm des Spiels mit dem eigenen Skin, gehalten wie eine Karte in einer Hand: er kommt von unten und endet hinter dem Handy. */
   private boolean arm(LocalPlayer p) {
      this.arm.clear();
      if (p == null || p.isInvisible()) {
         return false;
      }

      PlayerSkin skin = p.getSkin();
      Tex texture = Me.texture(skin);
      if (texture == null) {
         return false;
      }

      boolean right = this.side.pos > 0.0F;
      float s = right ? 1.0F : -1.0F;
      float t = this.turn.pos;
      float unit = 15.5F;
      Mesh m = this.arm;
      m.texture(texture);
      float[] a = ARM;
      // Quer gehalten wandert die Hand an das kurze Ende.
      m.pose
         .translate(s * (a[0] + 40.5F * t), a[1] + 34.0F * t, a[2])
         .rotateZ(rad(s * a[3]))
         .rotateX(rad(a[4]))
         .rotateY(rad(s * a[5]))
         .scale(unit)
         .translate(0.0F, -12.0F, 0.0F);
      this.grip.mul(m.pose, this.armPose);
      Figure.ownArm(m, texture, Me.slim(skin), right, p.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE));
      return true;
   }

   // ------------------------------------------------------------ Bild

   private void render(Minecraft mc, RenderTarget main) {
      int width = main.width;
      int height = main.height;
      boolean hand = this.arm(mc.player);
      // Welcher Ausschnitt des Bildes wird gebraucht?
      float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
      float w = PhoneModel.WIDTH * 0.5F + 2.0F;
      float h = PhoneModel.HEIGHT * 0.5F + 2.0F;
      this.bounds(box, this.model, -w, -h, w, h, -8.0F, 5.0F, width, height);
      float[] phone = box.clone();
      if (hand) {
         this.bounds(box, this.armPose, -2.3F, 0.0F, 2.3F, 12.3F, -2.3F, 2.3F, width, height);
      }

      int x0 = Math.max(0, (int)Math.floor(box[0]) - 2);
      int y0 = Math.max(0, (int)Math.floor(box[1]) - 2);
      int x1 = Math.min(width, (int)Math.ceil(box[2]) + 2);
      int y1 = Math.min(height, (int)Math.ceil(box[3]) + 2);
      if (x1 - x0 < 2 || y1 - y0 < 2) {
         return;
      }

      int fine = height > 1700 ? 1 : 2;
      this.fit((x1 - x0) * fine, (y1 - y0) * fine);
      float rw = this.target.width / (float)fine;
      float rh = this.target.height / (float)fine;
      if (this.body == null || this.bodyColor != Prefs.body) {
         if (this.body != null) {
            this.body.close();
         }

         this.bodyColor = Prefs.body;
         int[] colors = BODIES[Math.floorMod(this.bodyColor, BODIES.length)];
         this.body = PhoneModel.body(colors[0], colors[1]);
      }

      Matrix4f crop = new Matrix4f()
         .m00(width / rw)
         .m11(height / rh)
         .m30((width - 2.0F * x0 - rw) / rw)
         .m31((rh - height + 2.0F * y0) / rh);
      Scene.perspective(this.scene.projection, FOV, this.aspect, 20.0F, 2400.0F);
      crop.mul(this.scene.projection, this.scene.projection);
      Vector3f l = this.light;
      this.scene.light.set(l.x, l.y, l.z, 1.0F);
      this.scene.ambient.set(l.x * 0.56F, l.y * 0.56F, l.z * 0.58F, 1.0F);
      this.scene.sun.set(-0.42F, 0.78F, 0.46F, 0.52F);
      this.scene.extra.set(0.0F, 1.0F, PhoneModel.SCREEN_RADIUS / PhoneModel.SCREEN_W, PhoneModel.SCREEN_H / PhoneModel.SCREEN_W);
      this.display.clear();
      float shine = 0.42F + 0.58F * Prefs.brightness;
      PhoneModel.screen(this.display, shine * Math.min(1.0F, this.out.pos * 1.6F));
      this.scene.add(this.body, this.model, null);
      this.scene.add(this.display, this.model, this.os.screen());
      if (hand) {
         this.scene.add(this.arm, this.grip, null);
      }

      this.scene.render(this.target, EMPTY);
      Canvas c = this.sheet;
      c.begin(main.getColorTextureView(), width, height, 1.0F);
      float o = this.open.pos * this.out.pos;
      if (o > 0.05F) {
         float pw = phone[2] - phone[0];
         float ph = phone[3] - phone[1];
         c.shadow(phone[0], phone[1] + ph * 0.012F, pw, ph, pw * 0.09F, ph * 0.055F, Math.round(118.0F * o) << 24);
      }

      c.layer(this.target, x0, y0, rw, rh, 0.0F, -1);
      c.end(null);
   }

   /** Erweitert das Feld um einen Quader, so wie er auf dem Bildschirm liegt. */
   private void bounds(float[] box, Matrix4f m, float x0, float y0, float x1, float y1, float z0, float z1, int width, int height) {
      Vector3f v = new Vector3f();

      for (int i = 0; i < 8; i++) {
         m.transformPosition((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1, v);
         float depth = Math.max(20.0F, -v.z);
         float px = (v.x / (depth * TAN * this.aspect) * 0.5F + 0.5F) * width;
         float py = (0.5F - v.y / (depth * TAN) * 0.5F) * height;
         box[0] = Math.min(box[0], px);
         box[1] = Math.min(box[1], py);
         box[2] = Math.max(box[2], px);
         box[3] = Math.max(box[3], py);
      }
   }

   /** Haelt ein passendes Ziel bereit; gross genug, aber nicht dauerhaft viel zu gross. */
   private void fit(int w, int h) {
      long now = System.nanoTime();
      boolean small = this.target == null || this.target.width < w || this.target.height < h;
      boolean waste = !small && (long)this.target.width * this.target.height > (long)(w + 256) * (h + 256) * 2L;
      if (!waste) {
         this.smallSince = now;
      }

      if (small || now - this.smallSince > 2_000_000_000L) {
         int tw = (w + 127) / 128 * 128;
         int th = (h + 127) / 128 * 128;
         if (this.target != null) {
            if (small) {
               // Beim Wachsen nicht zwischen zwei Formen hin und her springen.
               tw = Math.max(tw, this.target.width);
               th = Math.max(th, this.target.height);
            }

            this.target.close();
         }

         this.target = Tex.target("phone", tw, th, true);
         this.smallSince = now;
      }
   }

   /** Nach dem Wegstecken: gibt den Grafikspeicher des grossen Ziels frei. */
   void rest() {
      if (this.target != null) {
         this.target.close();
         this.target = null;
      }
   }

   static boolean leftHanded() {
      return Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
   }
}
