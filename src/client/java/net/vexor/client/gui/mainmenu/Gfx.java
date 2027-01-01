package net.vexor.client.gui.mainmenu;

public interface Gfx {
   void line(float var1, float var2, float var3, float var4, int var5, float var6, float var7);

   void rect(float var1, float var2, float var3, float var4, int var5, float var6, float var7, float var8);

   void rectFill(float var1, float var2, float var3, float var4, int var5, float var6, float var7);

   void rectGrad(float var1, float var2, float var3, float var4, int var5, int var6, int var7, int var8, float var9);

   void circleFill(float var1, float var2, float var3, int var4, float var5);

   void circle(float var1, float var2, float var3, int var4, float var5, float var6);

   void tri(float var1, float var2, float var3, float var4, float var5, float var6, int var7, float var8);

   void quad(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, int var9, float var10);

   void text(boolean var1, float var2, float var3, float var4, int var5, float var6, String var7);

   float textWidth(boolean var1, float var2, String var3);
}
