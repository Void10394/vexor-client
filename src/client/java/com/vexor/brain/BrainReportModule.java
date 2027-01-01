package com.vexor.brain;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Properties;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.setting.BooleanSetting;

public class BrainReportModule extends ClientModule {
   private final BooleanSetting deleteData;
   private static final Properties DEFAULTS = loadDefaults();
   private final Properties defaults;
   private BrainCore core;

   public BrainReportModule() {
      super(
         "ai-reports",
         "Error Reports",
         "Off unless you turn it on. Then it sends your player name, a shortened hash of your UUID, tick times, memory use and where errors happened in Vexor to the Vexor developer. Never chats, passwords, server addresses or coordinates. 'Delete my data' erases it again.",
         ModuleCategory.MISC
      );
      this.deleteData = this.addSetting(new BooleanSetting("Delete my data", false));
      this.defaults = DEFAULTS;
   }

   @Override
   public boolean enabledByDefault() {
      return false;
   }

   @Override
   protected void onEnable() {
      try {
         BrainCore.Env env = new BrainCore.Env() {
            @Override
            public String server() {
               return BrainReportModule.this.pick("server");
            }

            @Override
            public String key() {
               return BrainReportModule.this.pick("key");
            }

            @Override
            public String name() {
               return BrainReportModule.vip("sessionName");
            }

            @Override
            public String uuid() {
               return BrainReportModule.vip("sessionUuid");
            }

            @Override
            public String version() {
               int b = UpdateNotice.localBuild();
               return b > 0 ? "vexor-brain-2 b" + b : "vexor-brain-2";
            }
         };
         this.core = new BrainCore(env, 60L);
         this.core.start();
         this.on(TickEvent.TYPE, e -> this.onTick());
      } catch (Throwable t) {
         this.core = null;
      }
   }

   @Override
   protected void onDisable() {
      try {
         if (this.core != null) {
            this.core.stop();
         }
      } catch (Throwable ignored) {
      }

      this.core = null;
   }

   private void onTick() {
      BrainCore c = this.core;
      if (c != null) {
         c.tick();
         if (this.deleteData.get()) {
            this.deleteData.set(false);
            Thread t = new Thread(c::deleteMyData, "vexor-brain-delete");
            t.setDaemon(true);
            t.start();
         }
      }
   }

   private String pick(String key) {
      return this.defaults.getProperty(key, "").trim();
   }

   private static Properties loadDefaults() {
      Properties p = new Properties();

      try (InputStream in = BrainReportModule.class.getResourceAsStream("/vexor-brain.properties")) {
         if (in != null) {
            p.load(in);
         }
      } catch (Throwable ignored) {
      }

      return p;
   }

   private static String vip(String method) {
      try {
         Class<?> c = Class.forName("com.vexor.vip.VipState");
         Method m = c.getDeclaredMethod(method);
         m.setAccessible(true);
         Object v = m.invoke(null);
         return v == null ? null : v.toString();
      } catch (Throwable t) {
         return null;
      }
   }
}
