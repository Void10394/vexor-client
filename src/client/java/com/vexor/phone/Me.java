package com.vexor.phone;

import com.mojang.authlib.GameProfile;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Tx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** Der eigene Skin und die Skins der anderen. Das Spiel laedt und verwaltet sie, hier wird nur nachgeschlagen. */
public final class Me {
   private static final Map<UUID, Supplier<PlayerSkin>> OTHERS = new HashMap<>();
   private static Supplier<PlayerSkin> own;

   private Me() {
   }

   public static String name() {
      return Minecraft.getInstance().getUser().getName();
   }

   public static UUID uuid() {
      return Minecraft.getInstance().getUser().getProfileId();
   }

   /** Wo der Spieler gerade ist. Der Name aus der Serverliste, nie die Adresse: die gehoert nicht in jede Bildschirmaufnahme. */
   public static String place() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return Tx.t("Main menu", "Hauptmenü");
      }

      if (mc.getSingleplayerServer() != null) {
         return mc.getSingleplayerServer().getWorldData().getLevelName();
      }

      var server = mc.getCurrentServer();
      return server == null || server.name == null || server.name.isBlank() ? Tx.t("Multiplayer", "Mehrspieler") : server.name;
   }

   /** Jede Sekunde in einer Welt. */
   static void count() {
      String today = java.time.LocalDate.now().toString();
      if (!today.equals(Data.text(Data.section(Data.here, "played"), "day", ""))) {
         Data.putHere("played", "day", today);
         Data.putHere("played", "seconds", 0L);
      }

      seconds = Data.number(Data.section(Data.here, "played"), "seconds", 0L) + ++unsaved;
      if (unsaved >= 60) {
         unsaved = 0;
         Data.putHere("played", "seconds", seconds);
      }
   }

   private static int unsaved;
   private static long seconds;

   public static String played() {
      long min = seconds / 60L;
      String time = min < 60L ? min + Tx.t(" min", " Min.") : min / 60L + Tx.t("h ", " Std. ") + min % 60L + Tx.t("m", " Min.");
      return Tx.t("Today: ", "Heute: ") + time;
   }

   public static PlayerSkin skin() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         return mc.player.getSkin();
      }

      if (own == null) {
         own = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
      }

      return own.get();
   }

   /** Skin eines Spielers; bis er geladen ist, der Standardskin zu seiner Kennung. */
   public static PlayerSkin skin(UUID uuid, String name) {
      if (uuid == null) {
         return DefaultPlayerSkin.getDefaultSkin();
      }

      Minecraft mc = Minecraft.getInstance();
      if (uuid.equals(uuid())) {
         return skin();
      }

      if (mc.getConnection() != null && mc.getConnection().getPlayerInfo(uuid) != null) {
         return mc.getConnection().getPlayerInfo(uuid).getSkin();
      }

      return OTHERS.computeIfAbsent(uuid, id -> {
         PlayerSkin[] loaded = {DefaultPlayerSkin.get(id)};
         // Der Server liefert nur Name und Kennung. Den Skin holt das Spiel mit dem vollstaendigen Profil von Mojang.
         java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            var result = mc.services().sessionService().fetchProfile(id, true);
            return result == null ? null : result.profile();
         }, net.minecraft.util.Util.ioPool()).thenCompose(p -> {
            GameProfile profile = p;
            return profile == null ? java.util.concurrent.CompletableFuture.completedFuture(java.util.Optional.<PlayerSkin>empty()) : mc.getSkinManager().get(profile);
         }).thenAccept(s -> s.ifPresent(skin -> loaded[0] = skin)).exceptionally(e -> null);
         return () -> loaded[0];
      }).get();
   }

   public static Tex texture(PlayerSkin skin) {
      return Tex.game(skin.body().texturePath());
   }

   public static boolean slim(PlayerSkin skin) {
      return skin.model() == PlayerModelType.SLIM;
   }
}
