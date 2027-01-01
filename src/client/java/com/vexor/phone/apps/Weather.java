package com.vexor.phone.apps;

import com.vexor.phone.ui.Tx;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * Das Wetter dort, wo der Spieler steht, als Momentaufnahme. Alles steht schon in der Welt auf diesem Rechner: niemand wird
 * gefragt, nichts wird verschickt. Eine Vorhersage gibt es nur in der eigenen Welt, denn dort macht derselbe Rechner das Wetter.
 */
final class Weather {
   enum Kind {
      CLEAR, CLOUDS, RAIN, SNOW, STORM, NETHER, VOID
   }

   static final int DAY = 24000;
   /** Dann steht die Sonne genau am Horizont. */
   static final int SUNSET = 12786;
   static final int SUNRISE = 23216;
   private static final int WARMEST = 8500;
   /** So lange haelt jedes neue Wetter mindestens; ein Gewitter kann kuerzer sein. */
   private static final int KEEPS = 12000;
   private static final int STORM_KEEPS = 3600;
   /** Schneehoehe: nirgends oder ueberall. */
   static final int NEVER = Integer.MAX_VALUE;
   static final int EVERYWHERE = Integer.MIN_VALUE;
   /** Grundtemperatur einer Landschaft und die Grad an einem warmen Nachmittag. */
   private static final float[][] SCALE = {
      {-0.7F, -20.0F}, {-0.5F, -15.0F}, {-0.2F, -9.0F}, {0.0F, -4.0F}, {0.15F, 1.0F}, {0.25F, 6.0F}, {0.5F, 14.0F}, {0.7F, 20.0F},
      {0.8F, 23.0F}, {0.95F, 28.0F}, {1.2F, 32.0F}, {2.0F, 41.0F}
   };
   private static Weather now;

   final Kind kind;
   /** Name der Landschaft in der Sprache des Spiels. */
   final String place;
   /** Wie stark es regnet und gewittert, 0 bis 1, fuer weiche Uebergaenge. */
   final float wet;
   final float storm;
   /** Gibt es hier ueberhaupt Himmel und Wetter? */
   final boolean sky;
   /** Tageszeit, 0 = 6 Uhr morgens. */
   final int tick;
   final long day;
   /** Ticks der Uhr je Sekunde; 0 = die Zeit steht. */
   final float pace;
   /** Ticks der Welt je Sekunde. */
   private final float beat;
   final float degrees;
   final float high;
   final float low;
   /** Ab dieser Hoehe faellt hier Schnee statt Regen. */
   final int snowFrom;
   final int height;
   final boolean dry;
   private final boolean cold;
   private final float middle;
   private final float swing;
   /** Die eigene Welt: Vorhersage moeglich. */
   private final boolean own;
   private final boolean moves;
   private final int clear;
   private final int rainTime;
   private final int thunderTime;
   private final boolean raining;
   private final boolean thundering;

   /** Die letzte Aufnahme, oder null ohne Welt. */
   static Weather now() {
      if (now == null) {
         read();
      }

      return now;
   }

   static void read() {
      Minecraft mc = Minecraft.getInstance();
      now = mc.level == null || mc.player == null ? null : new Weather(mc.level, mc.player.blockPosition(), mc.getSingleplayerServer());
   }

   private Weather(ClientLevel level, BlockPos at, IntegratedServer server) {
      this.sky = level.canHaveWeather();
      this.height = at.getY();
      if (this.sky) {
         // Wer unter der Erde ist, sieht das Wetter ueber sich.
         at = at.atY(Math.max(at.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ())));
      }

      Holder<Biome> holder = level.getBiome(at);
      Biome biome = holder.value();
      int sea = level.getSeaLevel();
      this.place = name(holder);
      this.dry = !biome.hasPrecipitation();
      this.cold = !this.dry && biome.coldEnoughToSnow(at, sea);
      this.wet = this.sky ? level.getRainLevel(1.0F) : 0.0F;
      this.storm = this.sky ? level.getThunderLevel(1.0F) : 0.0F;
      if (this.sky) {
         this.kind = level.isRaining() ? this.falling(level.isThundering()) : Kind.CLEAR;
      } else {
         this.kind = level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, at) ? Kind.NETHER : Kind.VOID;
      }

      ClockInstance clock = null;
      Optional<? extends Holder<net.minecraft.world.clock.WorldClock>> own = level.dimensionType().defaultClock();
      if (own.isPresent()) {
         clock = level.clockManager().getInstance(own.get());
      }

      long total = clock == null ? 6000L : clock.totalTicks();
      this.tick = (int)Math.floorMod(total, (long)DAY);
      this.day = Math.floorDiv(total, (long)DAY);
      this.beat = level.tickRateManager().runsNormally() ? level.tickRateManager().tickrate() : 0.0F;
      this.pace = clock == null || clock.isPaused() || level.dimensionType().hasFixedTime() ? 0.0F : this.beat * clock.rate();

      float base = biome.getBaseTemperature();
      float warm = degrees(base - Math.max(0, at.getY() - sea - 17) * 0.00125F);
      this.swing = !this.sky ? 0.0F : this.dry ? 10.0F : 4.5F;
      this.middle = warm - this.swing;
      boolean pours = this.wet > 0.2F;
      this.degrees = this.degreesAt(this.tick, pours);
      this.high = this.degreesAt(WARMEST, pours);
      this.low = this.degreesAt(WARMEST + DAY / 2, pours);
      int from = sea + 18 + Math.round((base - 0.15F) * 800.0F);
      this.snowFrom = this.dry ? NEVER : base < 0.15F ? EVERYWHERE : from > level.getMaxY() ? NEVER : from;

      WeatherData data = server == null ? null : server.getWeatherData();
      this.own = data != null;
      this.moves = data != null && server.overworld().getGameRules().get(GameRules.ADVANCE_WEATHER);
      this.clear = data == null ? 0 : data.getClearWeatherTime();
      this.rainTime = data == null ? 0 : data.getRainTime();
      this.thunderTime = data == null ? 0 : data.getThunderTime();
      this.raining = data != null && data.isRaining();
      this.thundering = data != null && data.isThundering();
   }

   private static String name(Holder<Biome> holder) {
      Identifier id = holder.unwrapKey().map(k -> k.identifier()).orElse(null);
      if (id == null) {
         return Tx.t("Unknown place", "Unbekannter Ort");
      }

      String key = id.toLanguageKey("biome");
      if (Language.getInstance().has(key)) {
         return Language.getInstance().getOrDefault(key, id.getPath());
      }

      // Landschaft aus einer Mod ohne Uebersetzung: aus "red_hills" wird "Red Hills".
      StringBuilder s = new StringBuilder();
      for (String word : id.getPath().substring(id.getPath().lastIndexOf('/') + 1).split("_")) {
         if (!word.isEmpty()) {
            s.append(s.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
         }
      }

      return s.toString();
   }

   private static float degrees(float base) {
      int i = 1;
      while (i < SCALE.length - 1 && base > SCALE[i][0]) {
         i++;
      }

      float[] a = SCALE[i - 1];
      float[] b = SCALE[i];
      return Math.max(-30.0F, Math.min(50.0F, a[1] + (b[1] - a[1]) * (base - a[0]) / (b[0] - a[0])));
   }

   /** Was hier vom Himmel kommt, wenn es irgendwo in der Welt regnet. */
   private Kind falling(boolean storm) {
      return this.dry ? Kind.CLOUDS : this.cold ? Kind.SNOW : storm ? Kind.STORM : Kind.RAIN;
   }

   /** Grad zu einer Tageszeit. Wo Schnee faellt, bleibt es bei hoechstens 0, sonst darueber: genau diese Grenze kennt das Spiel. */
   float degreesAt(int tick, boolean pours) {
      float v = this.middle + this.swing * (float)Math.cos((tick - WARMEST) * Math.PI * 2.0 / DAY) - (pours && !this.dry ? 3.0F : 0.0F);
      if (!this.sky || this.dry) {
         return v;
      }

      return this.cold ? Math.min(v, 0.0F) : Math.max(v, 1.0F);
   }

   boolean night() {
      return nightAt(this.tick);
   }

   static boolean nightAt(int tick) {
      int t = Math.floorMod(tick, DAY);
      return t >= SUNSET && t < SUNRISE;
   }

   /** 0 = Vollmond, 4 = Neumond. */
   int moon() {
      return (int)Math.floorMod(this.day, 8L);
   }

   // ------------------------------------------------------------ Vorhersage

   /** Steht das kommende Wetter fest? */
   boolean known() {
      return this.own && this.moves && this.sky && this.pace > 0.0F;
   }

   /** Das Wetter in so vielen Ticks der Uhr; null, wenn es noch niemand weiss. */
   Kind ahead(int ticks) {
      if (ticks <= 0) {
         return this.kind;
      }

      if (!this.known()) {
         return null;
      }

      long t = Math.round(ticks * (double)this.beat / this.pace);
      Boolean pours = later(t, this.clear, this.rainTime, this.raining, KEEPS);
      if (pours == null) {
         return null;
      }

      return pours ? this.falling(Boolean.TRUE.equals(later(t, this.clear, this.thunderTime, this.thundering, STORM_KEEPS))) : Kind.CLEAR;
   }

   /** Rechnet nach, was das Spiel selbst tut: jede Lage laeuft ab, dann wechselt sie und haelt wieder eine Mindestzeit. */
   private static Boolean later(long t, int clear, int left, boolean on, int keeps) {
      if (clear > 0) {
         // Nach verordnetem Schoenwetter schaltet das Spiel sofort um.
         return t < clear ? Boolean.FALSE : t < clear + keeps ? Boolean.TRUE : null;
      }

      if (left <= 0) {
         return t < (on ? keeps : KEEPS) ? on : null;
      }

      return t < left ? Boolean.valueOf(on) : t < left + (on ? KEEPS : keeps) ? Boolean.valueOf(!on) : null;
   }

   /** Ein Satz dazu, wie es weitergeht. */
   String outlook() {
      if (!this.own) {
         return Tx.t("Only the server knows when it will rain here.", "Wann es hier regnet, weiß nur der Server.");
      }

      if (!this.moves) {
         return Tx.t("In this world the weather stays as it is.", "In dieser Welt bleibt das Wetter, wie es ist.");
      }

      long left = this.clear > 0 ? this.clear : this.rainTime;
      if (left <= 0L || this.beat <= 0.0F) {
         return Tx.t("The weather is changing right now.", "Das Wetter ändert sich gerade.");
      }

      String in = span(left / this.beat);
      if (this.raining && this.clear <= 0) {
         return this.dry
            ? Tx.t("The clouds clear up in " + in + ".", "In " + in + " ziehen die Wolken ab.")
            : this.cold ? Tx.t("It stops snowing in " + in + ".", "In " + in + " hört es auf zu schneien.") : Tx.t("The rain stops in " + in + ".", "In " + in + " hört der Regen auf.");
      }

      return this.dry
         ? Tx.t("Clouds come up in " + in + ".", "In " + in + " ziehen Wolken auf.")
         : this.cold ? Tx.t("The next snow comes in " + in + ".", "In " + in + " fängt es an zu schneien.") : Tx.t("The next rain comes in " + in + ".", "In " + in + " fängt es an zu regnen.");
   }

   String condition() {
      return switch (this.kind) {
         case CLEAR -> this.night() ? Tx.t("Clear night", "Klare Nacht") : Tx.t("Sunny", "Sonnig");
         case CLOUDS -> Tx.t("Cloudy", "Bewölkt");
         case RAIN -> Tx.t("Rain", "Regen");
         case SNOW -> Tx.t("Snow", "Schneefall");
         case STORM -> Tx.t("Thunderstorm", "Gewitter");
         case NETHER -> Tx.t("Scorching hot", "Glühend heiß");
         case VOID -> Tx.t("No weather", "Kein Wetter");
      };
   }

   // ------------------------------------------------------------ Zeiten

   /** Echte Sekunden, bis die Uhr der Welt diese Tageszeit zeigt. */
   float until(int tick) {
      return Math.floorMod(tick - this.tick, DAY) / this.pace;
   }

   /** Uhrzeit in der Welt; der Tag beginnt mit 6 Uhr. */
   static String clock(int tick) {
      int t = Math.floorMod(tick + 6000, DAY);
      return String.format(Locale.ROOT, "%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
   }

   static String span(float seconds) {
      int s = Math.round(seconds);
      if (s < 90) {
         return s + (s == 1 ? Tx.t(" second", " Sekunde") : Tx.t(" seconds", " Sekunden"));
      }

      int m = Math.round(seconds / 60.0F);
      return m < 90 ? m + Tx.t(" minutes", " Minuten") : m / 60 + Tx.t(" h ", " Std. ") + m % 60 + Tx.t(" min", " Min.");
   }

   String moonName() {
      return switch (this.moon()) {
         case 0 -> Tx.t("Full moon", "Vollmond");
         case 1 -> Tx.t("Waning gibbous", "Abnehmender Mond");
         case 2 -> Tx.t("Third quarter", "Abnehmender Halbmond");
         case 3 -> Tx.t("Waning crescent", "Abnehmende Sichel");
         case 4 -> Tx.t("New moon", "Neumond");
         case 5 -> Tx.t("Waxing crescent", "Zunehmende Sichel");
         case 6 -> Tx.t("First quarter", "Zunehmender Halbmond");
         default -> Tx.t("Waxing gibbous", "Zunehmender Mond");
      };
   }
}
