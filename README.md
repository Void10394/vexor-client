# Vexor Client

Client mod for **Minecraft 26.3** (Fabric), with its own menu, HUD, visual settings and the **Vexor Phone**:
a smartphone you open with a key (default `Y`, which is `Z` on German and Swiss keyboards). It is a function, not an item.

Website: https://vexorclient.pages.dev | Discord: https://discord.gg/VWUdSrxcJd

## No cheats

Since build 92 there are no cheats in this mod. It does not aim, attack, move or click for you, and it does not change
the packets Minecraft sends. What is left is looks, FPS settings, HUD and the phone.

- Auto Reconnect joins the last server again. Chat Shortcuts send a message you wrote yourself when you press its key.
- Full Bright makes dark places brighter. Some servers do not allow that, so check the rules of your server.
- Nobody can promise that every server and every anti-cheat accepts a mod.

## What the mod sends

| What | When |
| --- | --- |
| Question for the newest build number | once per start, nothing is downloaded or installed |
| VIP+ check | only after you connected Discord in the menu |
| Error reports | off unless you turn on "Error Reports" in the menu |
| Phone account, messages, calls | only if you use the phone with an account |

## State of this source code

- The original source of the older parts was not available for this version. Code in `net.vexor` and `com.example` was therefore
  **recovered from the finished mod with a decompiler**. It is readable, but names and comments are partly lost.
- **This repository does not build with one command.**
  The decompiler lost the body of ten small callbacks in `ThemeImages`, `AutoReconnectModule` and `CharacterCache`
  (calls to `lambda$...$vg`). Everything else compiles against Minecraft 26.3, Fabric API, ImGui and LWJGL tinyfd.
  The real builds compile the changed classes and put them into the existing mod file.
  The scripts for that are in `tools/` (`build-vk.ps1`, `patchjar.py`, `GlRedirect.java`).
  They expect JDK 25, Python 3, a base jar and the Minecraft libraries in a local folder.

## Left out on purpose

| What | Why |
| --- | --- |
| Characters "CJ" and "Neighbor" | origin of the 3D models is unclear |
| `vexor-brain.properties`, phone server address | contain private server data; see `vexor-brain.properties.example` |
| ImGui jars | available from https://github.com/SpaiR/imgui-java (version 1.90.0) |

## License

[GPL-3.0-only](LICENSE), see also [NOTICE.txt](NOTICE.txt). If you pass on the mod or a changed version, you have to keep this
license and the credits and offer the source code too. The fonts have their own licenses, see `src/main/resources/assets/vexor/fonts`.

Based on a GPL-3.0 licensed client by 4ldenz, modified by Vexor. Last change: 1 January 2027.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

---

**Kurz auf Deutsch:** Der Code ist zum Lesen und Mitmachen da. Seit Build 92 sind keine Cheats mehr enthalten. Er laesst sich noch nicht mit einem einzigen Befehl bauen. Zugangsdaten sind nicht enthalten.
