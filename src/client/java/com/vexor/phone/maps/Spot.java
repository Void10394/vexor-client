package com.vexor.phone.maps;

/** Ein Ort auf der Karte. Er gilt nur in seiner Welt und Dimension. */
public final class Spot {
   public final int x;
   public final int z;
   public final String name;
   /** Schluessel der Welt samt Dimension, siehe {@link Atlas#world}. */
   public final String world;

   public Spot(int x, int z, String name, String world) {
      this.x = x;
      this.z = z;
      this.name = name == null ? "" : name;
      this.world = world;
   }

   public boolean here() {
      return this.world.equals(Atlas.world());
   }

   public String place() {
      return this.x + " / " + this.z;
   }

   public String title() {
      return this.name.isBlank() ? this.place() : this.name;
   }
}
