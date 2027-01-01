"""patchjar.py in.jar classesdir out.jar [extra-dir-for-resources]
Replaces every top-level class compiled into classesdir (and all its inner classes) in the jar.
Since the Vulkan version the sources need the redirect in GlRedirect.java. It runs here, so that every build gets it, also
the one of the Discord bot. Running it twice does no harm."""
import os, re, subprocess, sys, zipfile
src, cdir, out = sys.argv[1:4]
res = sys.argv[4] if len(sys.argv) > 4 else None
if os.path.exists(os.path.join(cdir, 'com', 'vexor', 'vk', 'VGl.class')):
    fix = os.path.dirname(os.path.dirname(os.path.abspath(src)))
    with open(os.path.join(fix, 'cp-game.txt'), encoding='utf-8-sig') as game:
        asm = [p for p in game.read().strip().split(';') if re.search(r'[\\/]asm(-commons|-tree)?-[\d.]+\.jar$', p)]
    tool = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'GlRedirect.java')
    print('--- GL-Umleitung', flush=True)
    subprocess.run(['java', '-cp', ';'.join(asm), tool, src, cdir], check=True)
new = {}
for root, _, files in os.walk(cdir):
    for f in files:
        p = os.path.join(root, f)
        new[os.path.relpath(p, cdir).replace('\\', '/')] = p
if res:
    for root, _, files in os.walk(res):
        for f in files:
            p = os.path.join(root, f)
            new[os.path.relpath(p, res).replace('\\', '/')] = p
tops = {n[:-6].split('$')[0] for n in new if n.endswith('.class')}
gone = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(src))), 'patch', 'remove.txt')
if os.path.exists(gone):
    with open(gone, encoding='utf-8-sig') as names:
        tops |= {n.strip() for n in names if n.strip() and not n.startswith('#')} - {n[:-6].split('$')[0] for n in new if n.endswith('.class')}
removed = 0
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(out + '.tmp', 'w', zipfile.ZIP_DEFLATED) as zo:
    for info in zi.infolist():
        n = info.filename
        if n.endswith('.class') and n[:-6].split('$')[0] in tops:
            removed += 1
            continue
        if n in new:
            continue
        zo.writestr(info, zi.read(n))
    for n, p in sorted(new.items()):
        zo.write(p, n)
os.replace(out + '.tmp', out)
print('removed', removed, 'added', len(new), 'tops', len(tops))
