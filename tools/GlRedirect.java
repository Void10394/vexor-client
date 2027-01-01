import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

/**
 * Redirects every direct OpenGL call of the mod's UI classes to com.vexor.vk.VGl, and calls that 26.3 removed (file
 * dialogs, opening links and folders) to their replacements.
 *
 * usage: java -cp asm...;asm-commons... GlRedirect.java base.jar classesDir
 * A class that exists in classesDir (freshly compiled) wins over the one in base.jar. Changed classes are written to
 * classesDir together with their inner classes, because patchjar.py replaces a class only as a whole family.
 */
public class GlRedirect {
   static final String SHIM = "com/vexor/vk/VGl";
   static final String GL_TEXTURE = "com/mojang/renderpearl/backend/opengl/GlTexture";
   static final String TEXTURE = "com/mojang/renderpearl/api/textures/GpuTexture";
   static final Set<String> GL = Set.of(
      "org/lwjgl/opengl/GL11", "org/lwjgl/opengl/GL13", "org/lwjgl/opengl/GL15", "org/lwjgl/opengl/GL30",
      "com/mojang/renderpearl/backend/opengl/GlStateManager"
   );
   /** The HUD draws only the overlays that sit still on the screen, WorldLabels draws the others in every frame. */
   static final String HUD = "net/vexor/client/gui/HudRenderer";
   static final String OVERLAY = "net/vexor/client/module/HudOverlayProvider";
   static final String LABELS = "com/vexor/vk/WorldLabels";
   /** No longer shipped with the game; the bridge offers the same two calls through SDL. */
   static final String TINYFD = "org/lwjgl/util/tinyfd/TinyFileDialogs";
   static final String DIALOGS = "com/vexor/compat/FileDialogBridge";
   /** Lost its open... methods in 26.3; Cols has static ones that take the old receiver as first argument. */
   static final String OS = "net/minecraft/util/Util$OS";
   static final String OPENER = "com/vexor/compat/Cols";
   /** Registers the menu key as 344, GLFW's number for the right Shift key. 26.3 uses SDL scancodes, where that is 229. */
   static final String MOD = "net/vexor/client/VexorClientMod";
   static final int OLD_RIGHT_SHIFT = 344;
   static final int RIGHT_SHIFT = 229;
   /** Runs on the GL backend only. */
   static final Set<String> SKIP = Set.of("imgui/gl3/VexorGl3", "com/example/client/mixin/MixinGlDevice", SHIM);

   static int hits;

   public static void main(String[] args) throws Exception {
      Path out = Path.of(args[1]);
      TreeMap<String, Integer> changed = new TreeMap<>();

      try (ZipFile zip = new ZipFile(args[0])) {
         Enumeration<? extends ZipEntry> all = zip.entries();

         while (all.hasMoreElements()) {
            String entry = all.nextElement().getName();
            if (entry.endsWith(".class")) {
               String name = entry.substring(0, entry.length() - 6);
               Path compiled = out.resolve(entry);
               byte[] before = Files.exists(compiled) ? Files.readAllBytes(compiled) : read(zip, entry);
               if (!SKIP.contains(name)) {
                  hits = 0;
                  byte[] after = redirect(before);
                  if (hits > 0) {
                     Files.createDirectories(compiled.getParent());
                     Files.write(compiled, after);
                     changed.put(name, hits);
                  }
               }
            }
         }

         for (String name : changed.keySet()) {
            String top = name.split("\\$")[0];
            all = zip.entries();

            while (all.hasMoreElements()) {
               String entry = all.nextElement().getName();
               Path target = out.resolve(entry);
               if (entry.endsWith(".class") && (entry.equals(top + ".class") || entry.startsWith(top + "$")) && !Files.exists(target)) {
                  Files.createDirectories(target.getParent());
                  Files.write(target, read(zip, entry));
               }
            }
         }
      }

      changed.forEach((name, count) -> System.out.println(count + "\t" + name));
   }

   static byte[] read(ZipFile zip, String entry) throws Exception {
      try (InputStream in = zip.getInputStream(zip.getEntry(entry))) {
         return in.readAllBytes();
      }
   }

   static byte[] redirect(byte[] code) {
      ClassReader reader = new ClassReader(code);
      ClassWriter writer = new ClassWriter(0);
      ClassVisitor remap = new ClassRemapper(writer, new SimpleRemapper(Opcodes.ASM9, java.util.Map.of(GL_TEXTURE, TEXTURE)));
      reader.accept(new ClassVisitor(Opcodes.ASM9, remap) {
         @Override
         public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, desc, signature, exceptions)) {
               @Override
               public void visitIntInsn(int opcode, int operand) {
                  if (reader.getClassName().equals(MOD) && opcode == Opcodes.SIPUSH && operand == OLD_RIGHT_SHIFT) {
                     hits++;
                     super.visitIntInsn(opcode, RIGHT_SHIFT);
                  } else {
                     super.visitIntInsn(opcode, operand);
                  }
               }

               @Override
               public void visitMethodInsn(int opcode, String owner, String method, String md, boolean itf) {
                  if (reader.getClassName().equals(HUD) && owner.equals(OVERLAY) && method.equals("renderHudOverlay")) {
                     hits++;
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, LABELS, "fixed", "(L" + OVERLAY + ";" + md.substring(1), false);
                  } else if (GL.contains(owner)) {
                     hits++;
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, SHIM, method, md, false);
                  } else if (owner.equals(TINYFD)) {
                     hits++;
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, DIALOGS, method, md, false);
                  } else if (owner.equals(OS) && (method.equals("openUri") && md.startsWith("(Ljava/lang/String;") || method.equals("openPath"))) {
                     hits++;
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, OPENER, method, "(Ljava/lang/Object;" + md.substring(1), false);
                  } else if (owner.equals(GL_TEXTURE)) {
                     hits++;
                     if (method.equals("glId")) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, SHIM, "glId", "(L" + TEXTURE + ";)I", false);
                     } else {
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, TEXTURE, method, md, true);
                     }
                  } else {
                     super.visitMethodInsn(opcode, owner, method, md, itf);
                  }
               }
            };
         }
      }, 0);
      return writer.toByteArray();
   }
}
