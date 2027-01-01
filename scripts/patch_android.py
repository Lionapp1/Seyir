from pathlib import Path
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

for name in ("SeyirBackgroundAudioPlugin.java", "SeyirMediaService.java"):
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
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(0);
        registerPlugin(SeyirBackgroundAudioPlugin.class);
        super.onCreate(savedInstanceState);
    }}
}}
""", encoding="utf-8")

gradle_text = gradle.read_text(encoding="utf-8")
if "androidx.media3:media3-exoplayer" not in gradle_text:
    gradle_text, count = re.subn(
        r"(dependencies\s*\{)",
        r'\1\n    implementation "androidx.media3:media3-exoplayer:1.6.1"\n    implementation "androidx.media3:media3-exoplayer-hls:1.6.1"\n    implementation "androidx.media3:media3-session:1.6.1"',
        gradle_text,
        count=1,
    )
    if count != 1:
        raise SystemExit("Android Gradle dependencies bloğu bulunamadı.")
    gradle.write_text(gradle_text, encoding="utf-8")

if "androidx.media3:media3-exoplayer-hls" not in gradle_text:
    gradle_text, count = re.subn(
        r"(dependencies\s*\{)",
        r'\1\n    implementation "androidx.media3:media3-exoplayer-hls:1.6.1"',
        gradle_text,
        count=1,
    )
    if count != 1:
        raise SystemExit("Android Gradle dependencies bloğu bulunamadı (HLS).")
    gradle.write_text(gradle_text, encoding="utf-8")

manifest_text = manifest.read_text(encoding="utf-8")
for permission in (
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
    "android.permission.WAKE_LOCK",
    "android.permission.POST_NOTIFICATIONS",
):
    if f'android:name="{permission}"' not in manifest_text:
        line = f'    <uses-permission android:name="{permission}" />\n'
        manifest_text = re.sub(r"(?=<application\b)", lambda match, value=line: value, manifest_text, count=1)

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
print("Seyir Media3 servisi, koyu sistem durum çubuğu ve gezinme çubuğu hazır.")
