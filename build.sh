#!/bin/bash
set -eu
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
bt="$sdk/build-tools/36.0.0"
jar="$sdk/platforms/android-36/android.jar"
export PATH="$JAVA_HOME/bin:$PATH"
b=$(mktemp -d "${TMPDIR:-/tmp}/mellow.XXXXXXXX")
mkdir -p "$b/res/drawable" "$b/assets" "$b/classes"
if [ -f Aster.apk ]; then cp Aster.apk "$b/previous.apk"; fi
cp icon.xml "$b/res/drawable/"
mkdir -p "$b/res/drawable-nodpi"
cp aster-icon.png "$b/res/drawable-nodpi/hutao.png"
cp directory-index.json hls.light.min.js HLS-LICENSE.txt first.json covers.json catalog.json bangumi.gz sources.tsv together.js viewer.js mirrors.json "$b/assets/"
"$bt/aapt2" compile --dir "$b/res" -o "$b/res.zip"
"$bt/aapt2" link --manifest AndroidManifest.xml -I "$jar" -A "$b/assets" -o "$b/base.apk" "$b/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -d "$b/classes" MainActivity.java Playback.java Series.java IndexJob.java SeasonView.java SourceLinks.java AsterPlayer.java Updates.java Delta.java ApkProvider.java
"$bt/d8" --lib "$jar" --min-api 26 --output "$b" "$b"/classes/app/hutaoking/mellow/*.class
(cd "$b"; zip -q base.apk classes.dex)
"$bt/zipalign" -f 4 "$b/base.apk" "$b/aligned.apk"
keys="${MELLOW_KEYS:-$HOME/.android/mellow-signing}"
umask 077
mkdir -p "$keys"
if [ ! -f "$keys/app.p12" ]; then
  openssl rand -hex 32 > "$keys/password"
  keytool -genkeypair -keystore "$keys/app.p12" -alias mellow -storepass:file "$keys/password" -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Mellow Android'
fi
"$bt/apksigner" sign --ks "$keys/app.p12" --ks-pass "file:$keys/password" --out "$PWD/../Aster.apk" "$b/aligned.apk"
"$bt/apksigner" verify --verbose ../Aster.apk
python3 delta.py "$b/previous.apk" ../Aster.apk
cp ../Aster.apk Aster.apk
"$bt/aapt" dump badging ../Aster.apk | head -10
