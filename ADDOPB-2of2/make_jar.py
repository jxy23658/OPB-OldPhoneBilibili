import os, sys, zipfile
src, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for dp, dn, fn in os.walk(src):
        for f in fn:
            if f.endswith(".class"):
                p = os.path.join(dp, f)
                z.write(p, os.path.relpath(p, src).replace(os.sep, "/"))
print("jar written", out)
