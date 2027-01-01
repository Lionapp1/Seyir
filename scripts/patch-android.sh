#!/usr/bin/env bash
set -euo pipefail

APP_DIR="android/app"
MANIFEST="$APP_DIR/src/main/AndroidManifest.xml"
GRADLE="$APP_DIR/build.gradle"
MAIN_ACTIVITY="$(find "$APP_DIR/src/main/java" -name 'MainActivity.java' -o -name 'MainActivity.kt' | head -n 1)"

if [[ -z "$MAIN_ACTIVITY" || ! -f "$MANIFEST" || ! -f "$GRADLE" ]]; then
  echo "Capacitor Android projesi bulunamadı." >&2
  exit 1
fi

if [[ "$MAIN_ACTIVITY" == *.kt ]]; then
  echo "Beklenmeyen Kotlin MainActivity; Java tabanlı Capacitor projesi bekleniyordu." >&2
  exit 1
fi

PACKAGE_NAME="$(sed -n 's/^package[[:space:]]\+\([^;]*\);/\1/p' "$MAIN_ACTIVITY" | head -n 1)"
if [[ -z "$PACKAGE_NAME" ]]; then
  echo "MainActivity paket adı okunamadı." >&2
  exit 1
fi

JAVA_DIR="$(dirname "$MAIN_ACTIVITY")"
mkdir -p "$JAVA_DIR"
sed "s/__PACKAGE__/$PACKAGE_NAME/g" native/android/SeyirBackgroundAudioPlugin.java > "$JAVA_DIR/SeyirBackgroundAudioPlugin.java"
sed "s/__PACKAGE__/$PACKAGE_NAME/g" native/android/SeyirMediaService.java > "$JAVA_DIR/SeyirMediaService.java"

cat > "$MAIN_ACTIVITY" <<EOF
package $PACKAGE_NAME;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SeyirBackgroundAudioPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
EOF

if ! grep -q 'androidx.media3:media3-exoplayer' "$GRADLE"; then
  sed -i '/dependencies[[:space:]]*{/a\    implementation "androidx.media3:media3-exoplayer:1.6.1"\n    implementation "androidx.media3:media3-session:1.6.1"' "$GRADLE"
fi

if ! grep -q 'android.permission.FOREGROUND_SERVICE' "$MANIFEST"; then
  sed -i '/<application/i\    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />\n    <uses-permission android:name="android.permission.WAKE_LOCK" />\n    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />' "$MANIFEST"
fi

if ! grep -q 'SeyirMediaService' "$MANIFEST"; then
  sed -i '/<application/a\        <service android:name=".SeyirMediaService" android:exported="true" android:foregroundServiceType="mediaPlayback">\n            <intent-filter>\n                <action android:name="androidx.media3.session.MediaSessionService" />\n            </intent-filter>\n        </service>' "$MANIFEST"
fi

echo "Seyir medya servisi Android projesine eklendi."
