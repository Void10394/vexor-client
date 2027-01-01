package net.vexor.client.module.impl.render.character;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface CharacterHolder {
   WornCharacter vexor$character();

   void vexor$setCharacter(WornCharacter var1);

   float vexor$seat();

   void vexor$setSeat(float var1);
}
