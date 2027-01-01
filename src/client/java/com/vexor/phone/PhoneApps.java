package com.vexor.phone;

import com.vexor.phone.apps.CalcApp;
import com.vexor.phone.apps.CallsApp;
import com.vexor.phone.apps.CameraApp;
import com.vexor.phone.apps.ClipsApp;
import com.vexor.phone.apps.InstaApp;
import com.vexor.phone.apps.MessagesApp;
import com.vexor.phone.apps.MusicApp;
import com.vexor.phone.apps.NotesApp;
import com.vexor.phone.apps.PhotosApp;
import com.vexor.phone.apps.SettingsApp;
import com.vexor.phone.apps.SiteApp;
import com.vexor.phone.apps.StoreApp;
import com.vexor.phone.apps.WeatherApp;
import com.vexor.phone.apps.WebApp;
import com.vexor.phone.games.BrewbladeApp;
import com.vexor.phone.games.ChessApp;
import com.vexor.phone.games.GolemTossApp;
import com.vexor.phone.games.HighwayHenApp;
import com.vexor.phone.games.OrefuseApp;
import com.vexor.phone.games.RiftkeepApp;
import com.vexor.phone.games.SkyhopApp;
import com.vexor.phone.games.UpshaftApp;
import com.vexor.phone.games.VoidwayApp;
import com.vexor.phone.gfx.Stamp;
import com.vexor.phone.maps.MapsApp;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Os;

/** Alle Apps des Handys, in der Reihenfolge der Startseite. */
public final class PhoneApps {
   public static final CallsApp PHONE = new CallsApp(false);
   public static final CallsApp CALLS = new CallsApp(true);
   public static final MessagesApp MESSAGES = new MessagesApp();
   public static final CameraApp CAMERA = new CameraApp();
   public static final WeatherApp WEATHER = new WeatherApp();
   public static final MapsApp MAPS = new MapsApp();
   public static final PhotosApp PHOTOS = new PhotosApp();
   public static final WebApp WEB = new WebApp();
   public static final SiteApp YOUTUBE = new SiteApp(
      "youtube",
      "YouTube",
      "https://m.youtube.com/",
      true,
      0.5F,
      new String[]{
         "Watch real YouTube videos on your phone, even while you walk around. Use it with or without your own account.",
         "Schau echte YouTube-Videos auf deinem Handy, sogar während du herumläufst. Mit oder ohne eigenes Konto."
      },
      new String[]{"It works without one too.", "Es geht auch ohne."}
   );
   public static final InstaApp INSTA = new InstaApp();
   public static final ClipsApp CLIPS = new ClipsApp();
   public static final SiteApp SNAP = new SiteApp(
      "snap",
      "Snapchat",
      // Die Startseite zeigt schmalen Fenstern keine Anmeldung. Hier geht es fuer Fremde zur Anmeldung und fuer Angemeldete gleich weiter zu den Chats.
      "https://accounts.snapchat.com/accounts/sso?client_id=web-calling-corp--prod&referrer=https%3A%2F%2Fwww.snapchat.com%2Fweb",
      false,
      1.0F,
      new String[]{
         "Chat with your Snapchat friends and send snaps with your phone's camera. Sign in on Snapchat's own page with your account.",
         "Schreib mit deinen Snapchat-Freunden und schick Snaps mit der Kamera vom Handy. Melde dich auf der Seite von Snapchat mit deinem Konto an."
      },
      new String[]{"You need one to chat with your friends.", "Du brauchst eins, um mit deinen Freunden zu schreiben."}
   ).snaps();
   public static final MusicApp MUSIC = new MusicApp();
   public static final VoidwayApp VOIDWAY = new VoidwayApp();
   public static final SkyhopApp SKYHOP = new SkyhopApp();
   public static final OrefuseApp OREFUSE = new OrefuseApp();
   public static final UpshaftApp UPSHAFT = new UpshaftApp();
   public static final BrewbladeApp BREWBLADE = new BrewbladeApp();
   public static final HighwayHenApp HEN = new HighwayHenApp();
   public static final GolemTossApp GOLEMTOSS = new GolemTossApp();
   public static final ChessApp CHESS = new ChessApp();
   public static final RiftkeepApp RIFTKEEP = new RiftkeepApp();
   public static final NotesApp NOTES = new NotesApp();
   public static final CalcApp CALC = new CalcApp();
   public static final StoreApp STORE = new StoreApp();
   public static final SettingsApp SETTINGS = new SettingsApp();

   private PhoneApps() {
   }

   static void register(Os os) {
      os.register(PHONE);
      os.register(CALLS);
      os.register(MESSAGES);
      os.register(CAMERA);
      os.register(WEATHER);
      os.register(MAPS);
      os.register(PHOTOS);
      os.register(WEB);
      os.register(INSTA);
      os.register(YOUTUBE);
      os.register(CLIPS);
      os.register(SNAP);
      os.register(MUSIC);
      os.register(VOIDWAY);
      os.register(SKYHOP);
      os.register(OREFUSE);
      os.register(UPSHAFT);
      os.register(BREWBLADE);
      os.register(HEN);
      os.register(GOLEMTOSS);
      os.register(CHESS);
      os.register(RIFTKEEP);
      os.register(NOTES);
      os.register(CALC);
      os.register(STORE);
      os.register(SETTINGS);
      os.lives.add(CallsApp.LIVE);
      os.lives.add(MUSIC.pill);
      os.player = MUSIC;
      os.outlook = WEATHER;
      for (App app : os.all()) {
         // Fuer Startseite und App Store schon gemalt, bevor jemand das Handy oeffnet.
         Stamp.ask(app.id, 124);
         Stamp.ask(app.id, 120);
      }
   }
}
