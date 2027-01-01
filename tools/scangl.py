"""Lists every OpenGL reference in the class files of a jar, read from the constant pools.

usage: python -I scangl.py <jar>
"""
import struct
import sys
import zipfile
from collections import defaultdict

PREFIXES = ("org/lwjgl/opengl/", "com/mojang/renderpearl/backend/opengl/", "imgui/gl3/")


def refs(data):
    count = struct.unpack_from(">H", data, 8)[0]
    pos, i = 10, 1
    utf, cls, nat, mem = {}, {}, {}, []
    while i < count:
        tag = data[pos]
        if tag == 1:
            n = struct.unpack_from(">H", data, pos + 1)[0]
            utf[i] = data[pos + 3:pos + 3 + n].decode("utf-8", "replace")
            pos += 3 + n
        elif tag in (3, 4):
            pos += 5
        elif tag in (5, 6):
            pos += 9
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            if tag == 7:
                cls[i] = struct.unpack_from(">H", data, pos + 1)[0]
            pos += 3
        elif tag in (9, 10, 11):
            mem.append(struct.unpack_from(">HH", data, pos + 1))
            pos += 5
        elif tag == 12:
            nat[i] = struct.unpack_from(">HH", data, pos + 1)
            pos += 5
        elif tag in (17, 18):
            pos += 5
        elif tag == 15:
            pos += 4
        else:
            raise ValueError("tag %d" % tag)
        i += 1
    out = set()
    for c, n in mem:
        owner = utf.get(cls.get(c), "")
        if owner.startswith(PREFIXES):
            name, desc = nat[n]
            out.add("%s.%s%s" % (owner, utf[name], utf[desc]))
    for c in cls.values():
        if utf.get(c, "").startswith(PREFIXES):
            out.add("class " + utf[c])
    return out


by_ref = defaultdict(set)
with zipfile.ZipFile(sys.argv[1]) as z:
    for name in z.namelist():
        if name.endswith(".class"):
            for r in refs(z.read(name)):
                by_ref[r].add(name[:-6].rsplit("/", 1)[-1])
for r in sorted(by_ref):
    print(r, "<-", ", ".join(sorted(by_ref[r])))
