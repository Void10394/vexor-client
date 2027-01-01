package net.vexor.client.module.impl.render;

import com.example.client.mixin.AccessorBlockOverlayMultiPlayerGameMode;
import com.vexor.compat.Cols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.vexor.client.event.EventHandler;
import net.vexor.client.event.impl.Render3DEvent;
import net.vexor.client.gui.ThemeTint;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.setting.BooleanSetting;
import net.vexor.client.module.setting.ColorSetting;
import net.vexor.client.module.setting.ModeSetting;
import net.vexor.client.module.setting.NumberSetting;
import net.vexor.client.util.WorldSketch;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

@Environment(EnvType.CLIENT)
public final class BlockOverlayModule extends ClientModule {
   private static final String BOTH = "Both";
   private static final String OUTLINE = "Outline";
   private static final String FILL = "Fill";
   private static final String THEME = "Theme";
   private static final String GRADIENT = "Gradient";
   private static final String SOLID = "Solid";
   private static final String RAINBOW = "Rainbow";
   private static final float THEME_LIGHTEN = 0.55F;
   private static final float FADE_IN = 0.12F;
   private static final float FADE_OUT = 0.2F;
   private static final double SNAP_DISTANCE = 6.0;
   private static final float FLOW_SPEED = 0.35F;
   /** So viele Stuecke bekaeme ein ganzer Farbdurchlauf. Innerhalb eines Stuecks laeuft die Farbe stufenlos weiter. */
   private static final int PIECES_PER_CYCLE = 12;
   /** Oefter als alle 8 ms sieht man den Farbverlauf nicht wandern. */
   private static final long COLOR_NANOS = 8000000L;
   private static final double FILL_INFLATE = 0.002;
   private static final double LINE_LIFT = 0.004;
   private static final double GLOW_LIFT = 0.002;
   private final ModeSetting style = this.addSetting("style", new ModeSetting("Style", "Both", "Both", "Outline", "Fill"));
   private final ModeSetting colorMode = this.addSetting("color-mode", new ModeSetting("Color Mode", "Theme", "Theme", "Gradient", "Solid", "Rainbow"));
   private final ColorSetting color = this.addSetting("color", new ColorSetting("Color", -871878));
   private final ColorSetting secondColor = this.addSetting("second-color", new ColorSetting("Second Color", -6480));
   private final BooleanSetting flow = this.addSetting("flow", new BooleanSetting("Flow", true));
   private final NumberSetting fillOpacity = this.addSetting("fill-opacity", new NumberSetting("Fill Opacity", 20.0F, 2.0F, 60.0F).step(1.0F));
   private final NumberSetting width = this.addSetting("width", new NumberSetting("Width", 2.0F, 1.0F, 5.0F).step(0.5F));
   private final BooleanSetting glow = this.addSetting("glow", new BooleanSetting("Glow", true));
   private final BooleanSetting smooth = this.addSetting("smooth", new BooleanSetting("Smooth", true));
   private final NumberSetting smoothSpeed = this.addSetting("smooth-speed", new NumberSetting("Smooth Speed", 16.0F, 4.0F, 40.0F).step(1.0F));
   private final BooleanSetting miningProgress = this.addSetting("mining-progress", new BooleanSetting("Mining Progress", true));
   private final BooleanSetting faceOnly = this.addSetting("face-only", new BooleanSetting("Face Only", false));
   private final BooleanSetting seeThrough = this.addSetting("see-through", new BooleanSetting("See Through", false));
   private ClientLevel level;
   private BlockPos pos;
   private BlockState state;
   private BlockPos partner;
   private BlockState partnerState;
   private final List<double[]> edges = new ArrayList<>();
   private List<AABB> boxes = List.of();
   private AABB localBounds;
   private AABB goal;
   private AABB box;
   private Direction face;
   private AABB faceBox;
   private float presence;
   private float progress;
   private long lastFrame;
   private Vec3 eye;
   private double time;
   private float fade;
   private double ax;
   private double bx;
   private double ay;
   private double by;
   private double az;
   private double bz;
   private final WorldSketch sketch = new WorldSketch();
   /** Punkte entlang der Kanten: x, y, z im Block. runs sagt, wie viele Stuecke jede Kante hat (Punkte = Stuecke + 1). */
   private double[] points = new double[180];
   private int[] tints = new int[60];
   private double[] lifted = new double[360];
   private int[] runs = new int[12];
   private int runCount;
   private int pointCount;
   private long tintedAt;
   private boolean stale = true;

   public BlockOverlayModule() {
      super("block-overlay", "Block Overlay", "A smooth, animated outline and fill on the block you look at.", ModuleCategory.VISUALS);
      this.color.visibleWhen(() -> !this.colorMode.is("Theme"));
      this.secondColor.visibleWhen(() -> this.colorMode.is("Gradient"));
      this.flow.visibleWhen(() -> !this.colorMode.is("Solid"));
      this.fillOpacity.visibleWhen(() -> !this.style.is("Outline"));
      this.width.visibleWhen(() -> !this.style.is("Fill"));
      this.glow.visibleWhen(() -> !this.style.is("Fill"));
      this.smoothSpeed.visibleWhen(this.smooth::get);
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         if (mc.level != this.level) {
            this.reset();
            this.level = mc.level;
         }

         long now = System.nanoTime();
         float dt = this.lastFrame == 0L ? 0.0F : Math.min((float)(now - this.lastFrame) / 1.0E9F, 0.1F);
         this.lastFrame = now;
         BlockHitResult hit = target(mc);
         if (hit != null && this.adopt(mc, hit)) {
            if (this.box != null && !(this.presence < 0.02F) && this.smooth.get() && !(this.box.getCenter().distanceTo(this.goal.getCenter()) > 6.0)) {
               this.box = lerp(this.box, this.goal, 1.0F - (float)Math.exp(-this.smoothSpeed.get() * dt));
            } else {
               this.box = this.goal;
            }

            this.presence = Math.min(1.0F, this.presence + dt / 0.12F);
         } else {
            hit = null;
            this.presence = Math.max(0.0F, this.presence - dt / 0.2F);
            if (this.presence == 0.0F) {
               this.reset();
               this.level = mc.level;
               return;
            }
         }

         if (this.box != null) {
            this.updateProgress(mc, dt, hit != null);
            this.eye = mc.gameRenderer.mainCamera().position();
            this.time = now % 3600000000000L / 1.0E9;
            this.draw();
         }
      } else {
         this.reset();
      }
   }

   private static BlockHitResult target(Minecraft mc) {
      if (!(mc.hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.isInside())) {
         return null;
      } else {
         if (!Cols.shouldOutline()) {
            return null;
         }

         BlockPos at = hit.getBlockPos();
         return !mc.level.getBlockState(at).isAir() && mc.level.getWorldBorder().isWithinBounds(at) ? hit : null;
      }
   }

   private boolean adopt(Minecraft mc, BlockHitResult hit) {
      ClientLevel world = mc.level;
      BlockPos at = hit.getBlockPos();
      BlockPos other = partner(world, at, world.getBlockState(at));
      BlockPos ref = other != null && other.compareTo(at) < 0 ? other : at;
      BlockPos second = other == null ? null : (ref.equals(at) ? other : at);
      BlockState refState = world.getBlockState(ref);
      BlockState secondState = second == null ? null : world.getBlockState(second);
      if (!ref.equals(this.pos) || refState != this.state || secondState != this.partnerState) {
         Entity viewer = mc.getCameraEntity();
         CollisionContext context = viewer == null ? CollisionContext.empty() : CollisionContext.of(viewer);
         VoxelShape shape = refState.getShape(world, ref, context);
         if (second != null) {
            shape = Shapes.or(shape, secondState.getShape(world, second, context).move(second.subtract(ref)));
         }

         shape = shape.optimize();
         if (shape.isEmpty()) {
            return false;
         }

         if (!ref.equals(this.pos)) {
            this.progress = 0.0F;
         }

         this.pos = ref;
         this.state = refState;
         this.partner = second;
         this.partnerState = secondState;
         this.edges.clear();
         this.stale = true;
         shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> this.edges.add(new double[]{x0, y0, z0, x1, y1, z1}));
         this.boxes = shape.toAabbs();
         this.localBounds = shape.bounds();
         this.goal = this.localBounds.move(ref);
      }

      this.face = hit.getDirection();
      this.faceBox = this.boxOnFace(hit.getLocation().subtract(this.pos.getX(), this.pos.getY(), this.pos.getZ()));
      return true;
   }

   private static BlockPos partner(ClientLevel world, BlockPos at, BlockState state) {
      BlockPos other = null;
      if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
         other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? at.above() : at.below();
      } else if (state.getBlock() instanceof BedBlock) {
         other = at.relative(BedBlock.getConnectedDirection(state));
      } else if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
         other = ChestBlock.getConnectedBlockPos(at, state);
      }

      return other != null && world.getBlockState(other).is(state.getBlock()) ? other : null;
   }

   private AABB boxOnFace(Vec3 local) {
      double e = 0.001;

      for (AABB b : this.boxes) {
         boolean onPlane = switch (this.face) {
            case EAST -> Math.abs(local.x - b.maxX) < e;
            case WEST -> Math.abs(local.x - b.minX) < e;
            case UP -> Math.abs(local.y - b.maxY) < e;
            case DOWN -> Math.abs(local.y - b.minY) < e;
            case SOUTH -> Math.abs(local.z - b.maxZ) < e;
            case NORTH -> Math.abs(local.z - b.minZ) < e;
            default -> throw new MatchException(null, null);
         };
         if (onPlane && b.inflate(e).contains(local)) {
            return b;
         }
      }

      return this.localBounds;
   }

   private void updateProgress(Minecraft mc, float dt, boolean targeted) {
      float want = 0.0F;
      MultiPlayerGameMode gameMode = mc.gameMode;
      if (targeted && this.miningProgress.get() && gameMode != null && gameMode.isDestroying()) {
         AccessorBlockOverlayMultiPlayerGameMode mining = (AccessorBlockOverlayMultiPlayerGameMode)gameMode;
         BlockPos breaking = mining.vexor$blockOverlayDestroyPos();
         if (breaking != null && (breaking.equals(this.pos) || breaking.equals(this.partner))) {
            want = Mth.clamp(mining.vexor$blockOverlayDestroyProgress(), 0.0F, 1.0F);
         }
      }

      this.progress = this.progress + (want - this.progress) * (1.0F - (float)Math.exp(-18.0F * dt));
   }

   private void reset() {
      this.level = null;
      this.pos = null;
      this.state = null;
      this.partner = null;
      this.partnerState = null;
      this.edges.clear();
      this.boxes = List.of();
      this.localBounds = null;
      this.goal = null;
      this.box = null;
      this.face = null;
      this.faceBox = null;
      this.presence = 0.0F;
      this.progress = 0.0F;
      this.lastFrame = 0L;
      this.stale = true;
   }

   private void draw() {
      this.sketch.begin();
      this.fade = this.presence * this.presence * (3.0F - 2.0F * this.presence);
      double pop = 0.94 + 0.06 * this.fade;
      double[] x = axis(this.box.minX, this.box.maxX, this.goal.minX, this.goal.maxX, this.pos.getX() - this.goal.minX, pop);
      double[] y = axis(this.box.minY, this.box.maxY, this.goal.minY, this.goal.maxY, this.pos.getY() - this.goal.minY, pop);
      double[] z = axis(this.box.minZ, this.box.maxZ, this.goal.minZ, this.goal.maxZ, this.pos.getZ() - this.goal.minZ, pop);
      this.ax = x[0];
      this.bx = x[1];
      this.ay = y[0];
      this.by = y[1];
      this.az = z[0];
      this.bz = z[1];
      boolean lines = !this.style.is("Fill");
      boolean fill = !this.style.is("Outline");
      float fillAlpha = this.fillOpacity.get() / 100.0F;
      if (fill) {
         if (this.faceOnly.get()) {
            this.faceFill(this.faceBox, this.face, fillAlpha, 0.002);
         } else {
            for (AABB b : this.boxes) {
               this.boxFill(b, fillAlpha, 0.002);
            }
         }
      }

      if (this.progress > 0.01F) {
         this.progressFill(Math.min(0.45F, fillAlpha * 1.4F + 0.16F));
      }

      if (lines) {
         long now = System.nanoTime();
         if (this.faceOnly.get()) {
            this.split(faceEdges(this.faceBox, this.face));
            this.stale = true;
         } else if (this.stale || now - this.tintedAt >= COLOR_NANOS) {
            this.split(this.edges);
            this.tintedAt = now;
            this.stale = false;
         }

         this.outline();
      }

      this.sketch.submit();
   }

   private static double[] axis(double boxMin, double boxMax, double goalMin, double goalMax, double offset, double pop) {
      double goalSize = goalMax - goalMin;
      double scale = goalSize > 1.0E-6 ? (boxMax - boxMin) / goalSize : 1.0;
      double centre = (boxMin + boxMax) * 0.5;
      double a = centre * (1.0 - pop) + (boxMin + offset * scale) * pop;
      return new double[]{a, scale * pop};
   }

   /** Teilt die Kanten dort, wo die Farbe wechselt, und faerbt die Punkte. */
   private void split(List<double[]> list) {
      boolean varies = !this.colorMode.is("Solid");
      this.runCount = 0;
      this.pointCount = 0;

      for (double[] e : list) {
         int n = varies ? Mth.clamp((int)Math.ceil(Math.abs(this.along(e[3], e[4], e[5]) - this.along(e[0], e[1], e[2])) * PIECES_PER_CYCLE - 1.0E-6), 1, 8) : 1;
         if (this.runCount == this.runs.length) {
            this.runs = Arrays.copyOf(this.runs, this.runCount * 2);
         }

         if (this.pointCount + n + 1 > this.tints.length) {
            int room = Math.max(this.tints.length * 2, this.pointCount + n + 1);
            this.tints = Arrays.copyOf(this.tints, room);
            this.points = Arrays.copyOf(this.points, room * 3);
            this.lifted = new double[room * 6];
         }

         this.runs[this.runCount++] = n;

         for (int i = 0; i <= n; i++) {
            double t = (double)i / n;
            double x = Mth.lerp(t, e[0], e[3]);
            double y = Mth.lerp(t, e[1], e[4]);
            double z = Mth.lerp(t, e[2], e[5]);
            int p = this.pointCount * 3;
            this.points[p] = x;
            this.points[p + 1] = y;
            this.points[p + 2] = z;
            this.tints[this.pointCount++] = this.colorAt(x, y, z);
         }
      }
   }

   private void outline() {
      // Ein wenig zum Auge hin gerueckt, sonst flimmern die Linien mit dem Block.
      for (int i = 0; i < this.pointCount; i++) {
         double x = this.ax + this.bx * this.points[i * 3];
         double y = this.ay + this.by * this.points[i * 3 + 1];
         double z = this.az + this.bz * this.points[i * 3 + 2];
         double ex = this.eye.x - x;
         double ey = this.eye.y - y;
         double ez = this.eye.z - z;
         double length = Math.sqrt(ex * ex + ey * ey + ez * ez);
         double unit = length < 1.0E-6 ? 0.0 : 1.0 / length;
         int out = i * 6;
         this.lifted[out] = x + ex * unit * GLOW_LIFT;
         this.lifted[out + 1] = y + ey * unit * GLOW_LIFT;
         this.lifted[out + 2] = z + ez * unit * GLOW_LIFT;
         this.lifted[out + 3] = x + ex * unit * LINE_LIFT;
         this.lifted[out + 4] = y + ey * unit * LINE_LIFT;
         this.lifted[out + 5] = z + ez * unit * LINE_LIFT;
      }

      float w = this.width.get();
      if (this.glow.get()) {
         this.strokes(0, 0.34F * this.fade, w + 3.0F, 0.13F * this.fade, w + 8.0F);
      }

      this.strokes(3, this.fade, w, 0.0F, 0.0F);
   }

   /** Alle Kanten in einer Hoehe (0 = Leuchten, 3 = Linie), auf Wunsch mit einer zweiten, breiteren Linie darueber. */
   private void strokes(int height, float alpha, float width, float outerAlpha, float outerWidth) {
      boolean through = this.seeThrough.get();
      double[] at = this.lifted;
      int p = 0;

      for (int run = 0; run < this.runCount; run++) {
         for (int end = p + this.runs[run]; p < end; p++) {
            int i = p * 6 + height;
            this.stroke(at, i, this.tints[p], this.tints[p + 1], alpha, width, through);
            if (outerWidth > 0.0F) {
               this.stroke(at, i, this.tints[p], this.tints[p + 1], outerAlpha, outerWidth, through);
            }
         }

         p++;
      }
   }

   private void stroke(double[] at, int i, int from, int to, float alpha, float width, boolean through) {
      from = ARGB.multiplyAlpha(from, alpha);
      to = ARGB.multiplyAlpha(to, alpha);
      if (through) {
         Gizmos.line(new Vec3(at[i], at[i + 1], at[i + 2]), new Vec3(at[i + 6], at[i + 7], at[i + 8]), ARGB.srgbLerp(0.5F, from, to), width).setAlwaysOnTop();
      } else {
         this.sketch.line(at[i], at[i + 1], at[i + 2], at[i + 6], at[i + 7], at[i + 8], from, to, width);
      }
   }
   private void boxFill(AABB b, float alpha, double inflate) {
      for (Direction d : Direction.values()) {
         this.faceFill(b, d, alpha, inflate);
      }
   }

   private void faceFill(AABB b, Direction d, float alpha, double inflate) {
      double x0 = this.ax + this.bx * b.minX - inflate;
      double y0 = this.ay + this.by * b.minY - inflate;
      double z0 = this.az + this.bz * b.minZ - inflate;
      double x1 = this.ax + this.bx * b.maxX + inflate;
      double y1 = this.ay + this.by * b.maxY + inflate;
      double z1 = this.az + this.bz * b.maxZ + inflate;
      Vec3 centre = faceCentre(b, d);
      int c = this.colorAt(centre.x, centre.y, centre.z);
      int argb = Mth.clamp(Math.round(alpha * this.fade * 255.0F), 0, 255) << 24 | c & 16777215;
      if (this.seeThrough.get()) {
         Gizmos.rect(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), d, GizmoStyle.fill(argb)).setAlwaysOnTop();
      } else {
         switch (d) {
            case DOWN -> this.sketch.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, argb);
            case UP -> this.sketch.quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, argb);
            case NORTH -> this.sketch.quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, argb);
            case SOUTH -> this.sketch.quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, argb);
            case WEST -> this.sketch.quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, argb);
            case EAST -> this.sketch.quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, argb);
         }
      }
   }

   private void progressFill(float alpha) {
      double inflate = 0.004;
      if (this.faceOnly.get()) {
         AABB b = this.faceBox;
         AABB part = this.face.getAxis() == Axis.Y
            ? b.deflate(b.getXsize() * (1.0F - this.progress) * 0.5, 0.0, b.getZsize() * (1.0F - this.progress) * 0.5)
            : new AABB(b.minX, b.minY, b.minZ, b.maxX, b.minY + b.getYsize() * this.progress, b.maxZ);
         this.faceFill(part, this.face, alpha, inflate);
      } else {
         double top = this.localBounds.minY + this.localBounds.getYsize() * this.progress;

         for (AABB b : this.boxes) {
            if (!(b.minY >= top)) {
               this.boxFill(new AABB(b.minX, b.minY, b.minZ, b.maxX, Math.min(b.maxY, top), b.maxZ), alpha, inflate);
            }
         }
      }
   }

   private int colorAt(double lx, double ly, double lz) {
      boolean themed = this.colorMode.is("Theme");
      int base = themed ? CosmeticAccent.argb() : ThemeTint.world(this.color.argb());
      if (this.colorMode.is("Solid")) {
         return base;
      } else {
         double u = this.along(lx, ly, lz);
         double shift = this.flow.get() ? this.time * 0.35F : 0.0;
         if (this.colorMode.is("Rainbow")) {
            double hue = u * 0.5 - shift;
            return ThemeTint.world(base & 0xFF000000 | Mth.hsvToRgb((float)(hue - Math.floor(hue)), 0.65F, 1.0F) & 16777215);
         } else {
            double k = this.flow.get() ? 0.5 - 0.5 * Math.cos((Math.PI * 2) * (u - shift)) : u;
            int second = themed ? ARGB.srgbLerp(0.55F, base, -1) : ThemeTint.world(this.secondColor.argb());
            return ARGB.srgbLerp((float)k, base, second);
         }
      }
   }

   /** Lage im Farbverlauf: 0 in der einen Ecke des Blocks, 1 in der gegenueberliegenden. */
   private double along(double lx, double ly, double lz) {
      AABB b = this.localBounds;
      return (norm(lx, b.minX, b.maxX) + norm(ly, b.minY, b.maxY) + norm(lz, b.minZ, b.maxZ)) / 3.0;
   }

   private static double norm(double v, double min, double max) {
      return max - min < 1.0E-6 ? 0.5 : (v - min) / (max - min);
   }

   private static Vec3 faceCentre(AABB b, Direction d) {
      Vec3 c = b.getCenter();

      return switch (d) {
         case EAST -> new Vec3(b.maxX, c.y, c.z);
         case WEST -> new Vec3(b.minX, c.y, c.z);
         case UP -> new Vec3(c.x, b.maxY, c.z);
         case DOWN -> new Vec3(c.x, b.minY, c.z);
         case SOUTH -> new Vec3(c.x, c.y, b.maxZ);
         case NORTH -> new Vec3(c.x, c.y, b.minZ);
         default -> throw new MatchException(null, null);
      };
   }

   private static List<double[]> faceEdges(AABB b, Direction d) {
      double[][] c = switch (d.getAxis()) {
         case X -> {
            double x = d == Direction.EAST ? b.maxX : b.minX;
            yield new double[][]{{x, b.minY, b.minZ}, {x, b.maxY, b.minZ}, {x, b.maxY, b.maxZ}, {x, b.minY, b.maxZ}};
         }
         case Y -> {
            double y = d == Direction.UP ? b.maxY : b.minY;
            yield new double[][]{{b.minX, y, b.minZ}, {b.maxX, y, b.minZ}, {b.maxX, y, b.maxZ}, {b.minX, y, b.maxZ}};
         }
         case Z -> {
            double z = d == Direction.SOUTH ? b.maxZ : b.minZ;
            yield new double[][]{{b.minX, b.minY, z}, {b.maxX, b.minY, z}, {b.maxX, b.maxY, z}, {b.minX, b.maxY, z}};
         }
         default -> throw new MatchException(null, null);
      };
      List<double[]> edges = new ArrayList<>(4);

      for (int i = 0; i < 4; i++) {
         double[] p = c[i];
         double[] q = c[(i + 1) % 4];
         edges.add(new double[]{p[0], p[1], p[2], q[0], q[1], q[2]});
      }

      return edges;
   }

   private static AABB lerp(AABB from, AABB to, float k) {
      return new AABB(
         Mth.lerp(k, from.minX, to.minX),
         Mth.lerp(k, from.minY, to.minY),
         Mth.lerp(k, from.minZ, to.minZ),
         Mth.lerp(k, from.maxX, to.maxX),
         Mth.lerp(k, from.maxY, to.maxY),
         Mth.lerp(k, from.maxZ, to.maxZ)
      );
   }
}
