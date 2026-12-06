import sys, zipfile, shutil
src, dex = sys.argv[1], sys.argv[2]
tmp = src + ".tmp"
shutil.copyfile(src, tmp)
with zipfile.ZipFile(tmp, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(dex, "classes.dex")
shutil.move(tmp, src)
print("classes.dex added")
