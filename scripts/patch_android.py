from pathlib import Path
import os
import re

root = Path.cwd()
app = root / "android" / "app"
manifest = app / "src" / "main" / "AndroidManifest.xml"
gradle = app / "build.gradle"
java_root = app / "src" / "main" / "java"
main_activity = next(java_root.rglob("MainActivity.java"), None)

if main_activity is None or not manifest.exists() or not gradle.exists():
    raise SystemExit("Capacitor Android projesi bulunamadı.")

source = main_activity.read_text(encoding="utf-8")
match = re.search(r"^\s*package\s+([\w.]+)\s*;", source, re.MULTILINE)
package_name = match.group(1) if match else ".".join(main_activity.parent.relative_to(java_root).parts)
if not package_name:
    raise SystemExit("MainActivity paket adı dosya yolundan da belirlenemedi.")
target_dir = main_activity.parent

for name in ("SeyirBackgroundAudioPlugin.java", "SeyirMediaService.java", "SeyirPlayerActivity.java"):
    template = (root / "native" / "android" / name).read_text(encoding="utf-8")
    (target_dir / name).write_text(template.replace("__PACKAGE__", package_name), encoding="utf-8")

main_activity.write_text(f"""package {package_name};

import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {{
    @Override
    public void onCreate(Bundle savedInstanceState) {{
        registerPlugin(SeyirBackgroundAudioPlugin.class);
        super.onCreate(savedInstanceState);
        // Apply after BridgeActivity initialization so its defaults cannot
        // repaint the Android system bars with a light background.
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(0);
    }}
}}
""", encoding="utf-8")

gradle_text = gradle.read_text(encoding="utf-8")
version_code = os.environ.get("SEYIR_VERSION_CODE", "").strip()
version_name = os.environ.get("SEYIR_VERSION_NAME", "").strip()
if version_code:
    if not version_code.isdigit():
        raise SystemExit("SEYIR_VERSION_CODE sayısal olmalıdır.")
    gradle_text, count = re.subn(r"versionCode\s+\d+", "versionCode " + version_code, gradle_text, count=1)
    if count != 1:
        raise SystemExit("Android versionCode alanı bulunamadı.")
if version_name:
    gradle_text, count = re.subn(r'versionName\s+["\'][^"\']+["\']', 'versionName "' + version_name + '"', gradle_text, count=1)
    if count != 1:
        raise SystemExit("Android versionName alanı bulunamadı.")
media3_dependencies = {
    "media3-exoplayer": "androidx.media3:media3-exoplayer:1.6.1",
    "media3-exoplayer-hls": "androidx.media3:media3-exoplayer-hls:1.6.1",
    "media3-exoplayer-dash": "androidx.media3:media3-exoplayer-dash:1.6.1",
    "media3-ui": "androidx.media3:media3-ui:1.6.1",
    "media3-session": "androidx.media3:media3-session:1.6.1",
}
for artifact, coordinate in media3_dependencies.items():
    pattern = r'implementation\s+["\']androidx\.media3:' + re.escape(artifact) + r':[^"\']+["\']'
    if re.search(pattern, gradle_text):
        gradle_text = re.sub(pattern, 'implementation "' + coordinate + '"', gradle_text)
    else:
        gradle_text, count = re.subn(
            r"(dependencies\s*\{)",
            r'\1\n    implementation "' + coordinate + r'"',
            gradle_text,
            count=1,
        )
        if count != 1:
            raise SystemExit("Android Gradle dependencies bloğu bulunamadı: " + artifact)
# Always sign debug APKs with the single keystore restored from the Actions cache.
# Capacitor's generated project may otherwise use a project-local debug.keystore,
# which changes between clean CI runners and makes Android reject in-place updates.
android_open = re.search(r"android\s*\{", gradle_text)
if not android_open:
    raise SystemExit("Android Gradle android bloğu bulunamadı.")
debug_signing = """
    signingConfigs {
        seyirStableDebug {
            storeFile file(System.getenv("HOME") + "/.android/debug.keystore")
            storePassword "android"
            keyAlias "androiddebugkey"
            keyPassword "android"
        }
    }
"""
gradle_text = gradle_text[:android_open.end()] + debug_signing + gradle_text[android_open.end():]
build_types = re.search(r"buildTypes\s*\{", gradle_text)
if not build_types:
    gradle_text, count = re.subn(
        r"(android\s*\{)",
        r'\1\n    buildTypes { debug { signingConfig signingConfigs.seyirStableDebug } }',
        gradle_text,
        count=1,
    )
    if count != 1:
        raise SystemExit("Android buildTypes bloğu oluşturulamadı.")
else:
    gradle_text = gradle_text[:build_types.end()] + """
        debug {
            signingConfig signingConfigs.seyirStableDebug
        }
""" + gradle_text[build_types.end():]
gradle.write_text(gradle_text, encoding="utf-8")

# Seyir launcher icon: Android 8+ adaptive icon with a custom vector foreground.
res = app / "src" / "main" / "res"
(res / "drawable").mkdir(parents=True, exist_ok=True)
(res / "values").mkdir(parents=True, exist_ok=True)
(res / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
(res / "values" / "seyir_colors.xml").write_text("""<resources><color name="seyir_icon_bg">#171B3B</color></resources>""", encoding="utf-8")
(res / "drawable" / "ic_launcher_foreground.xml").write_text("""<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"><path android:fillColor="#FFFFFFFF" android:pathData="M39,24 C27,17 15,26 15,39 L15,69 C15,82 29,90 40,83 L88,57 C96,53 96,43 88,38 L39,24 Z" android:fillAlpha="0.0"/><path android:fillColor="#FFFFFFFF" android:pathData="M37,23 C29,18 19,24 19,34 L19,74 C19,84 29,90 38,84 L86,58 C94,54 94,44 86,40 L37,23 Z"/></vector>""", encoding="utf-8")
adaptive = """<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@color/seyir_icon_bg"/><foreground android:drawable="@drawable/ic_launcher_foreground"/></adaptive-icon>"""
(res / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(adaptive, encoding="utf-8")
(res / "mipmap-anydpi-v26" / "ic_launcher_round.xml").write_text(adaptive, encoding="utf-8")

manifest_text = manifest.read_text(encoding="utf-8")
app_match = re.search(r"<application\\b([^>]*)>", manifest_text)
if app_match:
    attrs = app_match.group(1)
    if "android:icon=" not in attrs:
        attrs += ' android:icon="@mipmap/ic_launcher"'
    if "android:roundIcon=" not in attrs:
        attrs += ' android:roundIcon="@mipmap/ic_launcher_round"'
    manifest_text = manifest_text[:app_match.start()] + "<application" + attrs + ">" + manifest_text[app_match.end():]
for permission in (
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
    "android.permission.WAKE_LOCK",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.REQUEST_INSTALL_PACKAGES",
):
    if f'android:name="{permission}"' not in manifest_text:
        line = f'    <uses-permission android:name="{permission}" />\n'
        manifest_text = re.sub(r"(?=<application\b)", lambda match, value=line: value, manifest_text, count=1)

if "SeyirPlayerActivity" not in manifest_text:
    activity = """        <activity
            android:name=".SeyirPlayerActivity"
            android:exported="false"
            android:resizeableActivity="true"
            android:configChanges="keyboard|keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode"
            android:supportsPictureInPicture="true"
            android:theme="@android:style/Theme.Material.NoActionBar" />
"""
    manifest_text = re.sub(r"(<application\b[^>]*>)", r"\1\n" + activity, manifest_text, count=1)

if "SeyirMediaService" not in manifest_text:
    service = """        <service
            android:name=".SeyirMediaService"
            android:exported="true"
            android:foregroundServiceType="mediaPlayback">
            <intent-filter>
                <action android:name="androidx.media3.session.MediaSessionService" />
            </intent-filter>
        </service>
"""
    manifest_text = re.sub(r"(<application\b[^>]*>)", r"\1\n" + service, manifest_text, count=1)

manifest.write_text(manifest_text, encoding="utf-8")
print("Seyir Media3 video/ses servisi ve yerel oynatıcı hazır.")
