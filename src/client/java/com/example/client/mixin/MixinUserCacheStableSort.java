package com.example.client.mixin;

import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Crash-Fix "Comparison method violates its general contract!" (CachedUserNameToIdResolver.save).
 *
 * Vanilla sortiert die Profile nach lastAccess, waehrend andere Threads (Spielerkoepfe, Tab-Liste,
 * ResolvableProfile) genau diesen Wert gleichzeitig aendern. Je mehr Spieler, desto oefter -> TimSort wirft.
 * Fix 1: lastAccess wird einmal als Schnappschuss gelesen, dann wird nur der Schnappschuss sortiert.
 * Fix 2: save() wird gebuendelt (max. einmal alle 2 s, ein einziger Thread) statt bei jedem neuen Namen
 *        die Datei zu schreiben -> keine parallelen Schreibzugriffe, weniger Arbeit bei vielen Spielern.
 */
@Mixin(CachedUserNameToIdResolver.class)
public abstract class MixinUserCacheStableSort {
   @Unique
   private static final ScheduledExecutorService VEXOR$SAVER = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Vexor-UserCache-Save");
      t.setDaemon(true);
      return t;
   });
   @Unique
   private static final ThreadLocal<Boolean> VEXOR$DIRECT = ThreadLocal.withInitial(() -> Boolean.FALSE);
   @Unique
   private final AtomicBoolean vexor$savePending = new AtomicBoolean();

   @Redirect(
      method = "getTopMRUProfiles",
      at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;sorted(Ljava/util/Comparator;)Ljava/util/stream/Stream;")
   )
   private Stream<Object> vexor$snapshotSort(Stream<Object> stream, Comparator<Object> ignored) {
      Object[] items = stream.toArray();
      long[] keys = new long[items.length];
      for (int i = 0; i < items.length; i++) {
         keys[i] = items[i] instanceof AccessorUserCacheProfileInfo info ? info.vexor$lastAccess() : Long.MIN_VALUE;
      }
      Integer[] order = new Integer[items.length];
      for (int i = 0; i < order.length; i++) {
         order[i] = i;
      }
      // keys aendern sich nicht mehr -> Vergleich ist konsistent, kein Vertragsbruch moeglich
      Arrays.sort(order, (a, b) -> Long.compare(keys[b], keys[a]));
      return Arrays.stream(order).map(i -> items[i]);
   }

   @Inject(method = "save", at = @At("HEAD"), cancellable = true)
   private void vexor$coalesceSave(CallbackInfo ci) {
      if (VEXOR$DIRECT.get()) {
         return;
      }
      ci.cancel();
      if (this.vexor$savePending.compareAndSet(false, true)) {
         VEXOR$SAVER.schedule(this::vexor$runSave, 2L, TimeUnit.SECONDS);
      }
   }

   @Unique
   private void vexor$runSave() {
      this.vexor$savePending.set(false);
      VEXOR$DIRECT.set(Boolean.TRUE);
      try {
         ((CachedUserNameToIdResolver)(Object)this).save();
      } catch (Throwable ignored) {
         // Usercache ist nur ein Cache; ein verpasstes Speichern ist harmlos
      } finally {
         VEXOR$DIRECT.set(Boolean.FALSE);
      }
   }
}
