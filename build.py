"""Offline build with Android SDK 36, JDK 17+ and Python 3."""
import os, secrets, subprocess, zipfile, tempfile
from pathlib import Path
os.chdir(Path(__file__).resolve().parent)
sdk = Path(os.environ["ANDROID_HOME"])
exe = ".exe" if os.name == "nt" else ""
bt = sdk/"build-tools"/"36.0.0"
platform = sdk/"platforms"/"android-36"
android = platform/"android.jar"
def run(*args):
    subprocess.run(list(map(str,args)),check=True)
with tempfile.TemporaryDirectory(dir=".") as tmp:
    d=Path(tmp)
    classes=d/"classes"
    classes.mkdir()
    run(bt/("aidl"+exe),"-p"+str(platform/"framework.aidl"),Path("lib/org/openintents/openpgp/IOpenPgpService2.aidl"),d/"IOpenPgpService2.java")
    run("javac","-encoding","UTF-8","-source","8","-target","8","-bootclasspath",str(android)+os.pathsep+str(bt/"core-lambda-stubs.jar"),"-d",classes,*Path("src").glob("*.java"),*Path("lib").glob("*.java"),d/"IOpenPgpService2.java")
    run("jar","cf",d/"in.jar","-C",classes,".")
    run("java","-cp",bt/"lib/d8.jar","com.android.tools.r8.D8","--min-api","26","--lib",android,"--output",d,d/"in.jar")
    run(bt/("aapt2"+exe),"compile","--dir","res","-o",d/"res.zip")
    run(bt/("aapt2"+exe),"link","-I",android,"--manifest","AndroidManifest.xml","-o",d/"raw.apk",d/"res.zip")
    with zipfile.ZipFile(d/"raw.apk","a") as z:
        z.write(d/"classes.dex","classes.dex")
        z.write("lib/LICENSE","assets/openpgp-api-LICENSE")
    run(bt/("zipalign"+exe),"4",d/"raw.apk",d/"aligned.apk")
    key=Path("private.p12")
    password=Path("private.pass")
    if os.environ.get("GITHUB_ACTIONS") and not (key.is_file() and password.is_file()):
        raise SystemExit("Missing release signing material")
    if not key.exists():
        password.write_text(secrets.token_hex(24),encoding="ascii")
        run("keytool","-genkeypair","-keystore",key,"-storepass:file",password,"-alias","selectpgp","-keyalg","RSA","-keysize","3072","-validity","10000","-dname","CN=SelectPGP")
    signer=["java","-jar",bt/"lib/apksigner.jar"]
    run(*signer,"sign","--ks",key,"--ks-pass","file:private.pass","--v4-signing-enabled","false","--out","SelectPGP.apk",d/"aligned.apk")
    run(*signer,"verify","--verbose","SelectPGP.apk")

