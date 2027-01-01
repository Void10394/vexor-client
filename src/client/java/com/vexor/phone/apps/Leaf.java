package com.vexor.phone.apps;

import com.vexor.phone.ui.Ui;

/** Eine Seite mit Spielern oder ihren Beitraegen. Instacraft und „Players" stapeln dieselben Seiten uebereinander. */
interface Leaf {
   void draw(Ui ui, Place place);

   /** Die App, in der die Seiten liegen, und was sie ihnen gemeinsam gibt. */
   interface Place {
      void open(Leaf page);

      boolean back();

      Comments comments();

      Viewer viewer();
   }
}
