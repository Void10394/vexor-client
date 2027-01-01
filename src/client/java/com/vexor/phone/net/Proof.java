package com.vexor.phone.net;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

/**
 * Beweist dem Vexor-Server, dass hinter dem Konto wirklich dieser Minecraft-Spieler steht. Dafuer unterschreibt das Spiel eine
 * Zufallszahl mit dem Schluessel, den es auch fuer Chatnachrichten hat. Zugangsdaten verlassen den PC dabei nicht.
 */
final class Proof {
   private static boolean tried;

   private Proof() {
   }

   /** @param then bekommt den Ausweis oder null, wenn das Minecraft-Konto keinen hat (offline, Testspiel) */
   static void sign(String nonce, String name, Consumer<JsonObject> then) {
      Minecraft.getInstance().getProfileKeyPairManager().prepareKeyPair().handleAsync((pair, e) -> {
         JsonObject cert = null;

         try {
            if (pair != null && pair.isPresent() && pair.get().publicKey().data().expiresAt().isAfter(Instant.now())) {
               cert = make(pair.get(), nonce, name);
            }
         } catch (Exception x) {
            Data.LOG.info("[Vexor] Handy: kein Ausweis vom Minecraft-Konto: {}", x.toString());
         }

         JsonObject out = cert;
         Cloud.game(() -> then.accept(out));
         return null;
      });
   }

   private static JsonObject make(ProfileKeyPair pair, String nonce, String name) throws GeneralSecurityException {
      ProfilePublicKey.Data d = pair.publicKey().data();
      Signature s = Signature.getInstance("SHA256withRSA");
      s.initSign(pair.privateKey());
      s.update(("vexor-phone|" + nonce + "|" + name.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
      Base64.Encoder b = Base64.getEncoder();
      return Cloud.body(
         "uuid", Me.uuid().toString(),
         "until", d.expiresAt().toEpochMilli(),
         "key", b.encodeToString(d.key().getEncoded()),
         "sig", b.encodeToString(d.keySignature()),
         "proof", b.encodeToString(s.sign()),
         "nonce", nonce
      );
   }

   /** Nach dem Verbinden: haelt Namen und Skin aktuell und holt einen fehlenden Beweis einmal je Spielstart nach. */
   static void offer() {
      Social.Self me = Social.me;
      String uuid = Me.uuid().toString();
      if (!uuid.equals(me.minecraft) || !Me.name().equals(me.minecraftName)) {
         Cloud.ask("me.set", Cloud.body("mc", uuid, "mcn", Me.name()), (ok, no) -> {
            if (ok != null) {
               Social.self(ok.getAsJsonObject());
            }
         });
      }

      if (me.proven && uuid.equals(me.minecraft) || tried) {
         return;
      }

      tried = true;
      Cloud.ask("me.nonce", null, (ok, no) -> {
         if (ok != null) {
            sign(Data.text(ok.getAsJsonObject(), "nonce", ""), Social.me.name, cert -> {
               if (cert != null) {
                  Cloud.ask("me.prove", Cloud.body("cert", cert, "mcn", Me.name()), (self, why) -> {
                     if (self != null) {
                        Social.self(self.getAsJsonObject());
                     }
                  });
               }
            });
         }
      });
   }
}
