package __PACKAGE__;

import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.database.Cursor;
import android.app.DownloadManager;
import android.provider.Settings;
import android.os.Environment;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.View;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import androidx.core.content.ContextCompat;

@CapacitorPlugin(name = "SeyirBackgroundAudio")
public class SeyirBackgroundAudioPlugin extends Plugin {
    @PluginMethod
    public void setSystemBars(PluginCall call) {
        Boolean light = call.getBoolean("light", false);
        getActivity().runOnUiThread(() -> {
            int flags = getActivity().getWindow().getDecorView().getSystemUiVisibility();
            if (Boolean.TRUE.equals(light)) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                getActivity().getWindow().setStatusBarColor(Color.WHITE);
                getActivity().getWindow().setNavigationBarColor(Color.WHITE);
                if (Build.VERSION.SDK_INT >= 28) getActivity().getWindow().setNavigationBarDividerColor(Color.rgb(230, 232, 238));
            } else {
                flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                getActivity().getWindow().setStatusBarColor(Color.BLACK);
                getActivity().getWindow().setNavigationBarColor(Color.BLACK);
                if (Build.VERSION.SDK_INT >= 28) getActivity().getWindow().setNavigationBarDividerColor(Color.rgb(32, 32, 32));
            }
            if (Build.VERSION.SDK_INT >= 29) {
                getActivity().getWindow().setNavigationBarContrastEnforced(false);
                getActivity().getWindow().setStatusBarContrastEnforced(false);
            }
            getActivity().getWindow().getDecorView().setSystemUiVisibility(flags);
        });
        call.resolve();
    }


    @PluginMethod
    public void openUrl(PluginCall call) {
        String url = call.getString("url");
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            call.reject("Geçerli bir indirme adresi bulunamadı.");
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (Exception error) {
            call.reject("İndirme bağlantısı açılamadı: " + error.getMessage());
        }
    }

    @PluginMethod
    public void playVideo(PluginCall call) {
        String url = call.getString("url");
        if (url == null || url.trim().isEmpty()) { call.reject("Video akışı adresi bulunamadı."); return; }
        Intent service = new Intent(getContext(), SeyirMediaService.class);
        service.setAction(SeyirMediaService.ACTION_PLAY);
        String videoTitle = call.getString("title");
        String artist = call.getString("artist");
        String artwork = call.getString("artwork");
        String mimeType = call.getString("mimeType");
        service.putExtra("url", url);
        service.putExtra("videoId", call.getString("videoId") == null ? "" : call.getString("videoId"));
        service.putExtra("title", videoTitle == null ? "Seyir" : videoTitle);
        service.putExtra("artist", artist == null ? "Seyir" : artist);
        service.putExtra("artwork", artwork == null ? "" : artwork);
        service.putExtra("mimeType", mimeType == null ? "" : mimeType);
        service.putExtra("candidates", call.getString("candidates") == null ? "[]" : call.getString("candidates"));
        service.putExtra("queue", call.getString("queue") == null ? "[]" : call.getString("queue"));
        service.putExtra("index", call.getInt("index", 0));
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable timeout = () -> {
            SeyirMediaService.setPlaybackCallback(null);
            getContext().stopService(new Intent(getContext(), SeyirMediaService.class));
            SeyirPlayerActivity.closeAfterPlaybackFailure();
            call.reject("Video 25 saniye içinde başlatılamadı. Diğer kaynak denenebilir.");
        };
        SeyirMediaService.setPlaybackCallback(new SeyirMediaService.PlaybackCallback() {
            @Override public void onReady() {
                handler.removeCallbacks(timeout);
                getActivity().runOnUiThread(call::resolve);
            }
            @Override public void onError(String message) {
                handler.removeCallbacks(timeout);
                getActivity().runOnUiThread(() -> {
                    getContext().stopService(new Intent(getContext(), SeyirMediaService.class));
                    SeyirPlayerActivity.closeAfterPlaybackFailure();
                    call.reject(message);
                });
            }
        });
        handler.postDelayed(timeout, 25000);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) getContext().startForegroundService(service);
            else getContext().startService(service);
            Intent activity = new Intent(getContext(), SeyirPlayerActivity.class);
            activity.putExtra("title", videoTitle == null ? "Seyir" : videoTitle);
            activity.putExtra("videoId", call.getString("videoId") == null ? "" : call.getString("videoId"));
            activity.putExtra("candidates", call.getString("candidates") == null ? "[]" : call.getString("candidates"));
            activity.putExtra("queue", call.getString("queue") == null ? "[]" : call.getString("queue"));
            activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (!SeyirPlayerActivity.isOpen()) getContext().startActivity(activity);
        } catch (Exception error) {
            handler.removeCallbacks(timeout);
            SeyirMediaService.setPlaybackCallback(null);
            call.reject("Yerel Media3 oynatıcı başlatılamadı: " + error.getMessage());
        }
    }

    @PluginMethod
    public void installUpdate(PluginCall call) {
        String url = call.getString("url");
        if (url == null || !url.startsWith("https://")) {
            call.reject("Güvenli APK indirme adresi bulunamadı.");
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && !getContext().getPackageManager().canRequestPackageInstalls()) {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getContext().getPackageName()));
                settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(settings);
                call.reject("Android ayarlarında Seyir için 'Bu kaynaktan uygulama yüklemeye izin ver' seçeneğini açıp güncellemeyi yeniden başlat.");
                return;
            }
            DownloadManager manager = (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("Seyir güncellemesi");
            request.setDescription("Yeni sürüm indiriliyor…");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalFilesDir(getContext(), Environment.DIRECTORY_DOWNLOADS, "seyir-update.apk");
            final long downloadId = manager.enqueue(request);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context context, Intent intent) {
                    if (!DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())
                            || intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != downloadId) return;
                    try { context.unregisterReceiver(this); } catch (Exception ignored) {}
                    Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(downloadId));
                    if (cursor == null) return;
                    try {
                        if (cursor.moveToFirst()
                                && cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL) {
                            Uri apkUri = manager.getUriForDownloadedFile(downloadId);
                            if (apkUri == null) throw new IllegalStateException("İndirilen APK dosyası bulunamadı.");
                            Intent install = new Intent(Intent.ACTION_VIEW);
                            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
                            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            context.startActivity(install);
                        }
                    } catch (Exception error) {
                        android.util.Log.e("SeyirUpdater", "APK installation handoff failed", error);
                    } finally {
                        cursor.close();
                    }
                }
            };
            ContextCompat.registerReceiver(getContext(), receiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    ContextCompat.RECEIVER_EXPORTED);
            call.resolve();
        } catch (Exception error) {
            call.reject("Güncelleme indirilemedi: " + error.getMessage());
        }
    }

    @PluginMethod
    public void play(PluginCall call) {
        String url = call.getString("url");
        if (url == null || url.trim().isEmpty()) {
            call.reject("Ses akışı adresi bulunamadı.");
            return;
        }
        Intent intent = new Intent(getContext(), SeyirMediaService.class);
        intent.setAction(SeyirMediaService.ACTION_PLAY);
        intent.putExtra("url", url);
        intent.putExtra("title", call.getString("title") == null ? "Seyir" : call.getString("title"));
        intent.putExtra("artist", call.getString("artist") == null ? "Şimdi dinleniyor" : call.getString("artist"));
        intent.putExtra("artwork", call.getString("artwork") == null ? "" : call.getString("artwork"));
        intent.putExtra("mimeType", call.getString("mimeType") == null ? "" : call.getString("mimeType"));
        intent.putExtra("queue", call.getString("queue"));
        Integer queueIndex = call.getInt("index");
        intent.putExtra("index", queueIndex == null ? 0 : queueIndex);
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable timeout = () -> {
            SeyirMediaService.setPlaybackCallback(null);
            call.reject("Ses akışı 20 saniye içinde hazır olmadı. Kaynak sunucu yanıt vermiyor olabilir.");
        };
        SeyirMediaService.setPlaybackCallback(new SeyirMediaService.PlaybackCallback() {
            @Override public void onReady() {
                handler.removeCallbacks(timeout);
                getActivity().runOnUiThread(call::resolve);
            }
            @Override public void onError(String message) {
                handler.removeCallbacks(timeout);
                getActivity().runOnUiThread(() -> call.reject(message));
            }
        });
        handler.postDelayed(timeout, 20000);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getContext().startForegroundService(intent);
            } else {
                getContext().startService(intent);
            }
        } catch (Exception error) {
            handler.removeCallbacks(timeout);
            SeyirMediaService.setPlaybackCallback(null);
            call.reject("Arka plan medya servisi başlatılamadı: " + error.getMessage());
        }
    }

    @PluginMethod
    public void pause(PluginCall call) {
        send(SeyirMediaService.ACTION_PAUSE);
        call.resolve();
    }

    @PluginMethod
    public void resume(PluginCall call) {
        send(SeyirMediaService.ACTION_RESUME);
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        send(SeyirMediaService.ACTION_STOP);
        call.resolve();
    }

    @PluginMethod
    public void seek(PluginCall call) {
        Intent intent = new Intent(getContext(), SeyirMediaService.class);
        intent.setAction(SeyirMediaService.ACTION_SEEK);
        Long position = call.getLong("position");
        intent.putExtra("position", position == null ? 0L : position);
        getContext().startService(intent);
        call.resolve();
    }

    private void send(String action) {
        Intent intent = new Intent(getContext(), SeyirMediaService.class);
        intent.setAction(action);
        getContext().startService(intent);
    }
}
