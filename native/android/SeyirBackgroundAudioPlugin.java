package __PACKAGE__;

import android.content.Intent;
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
        service.putExtra("title", videoTitle == null ? "Seyir" : videoTitle);
        service.putExtra("artist", artist == null ? "Seyir" : artist);
        service.putExtra("artwork", artwork == null ? "" : artwork);
        service.putExtra("mimeType", mimeType == null ? "" : mimeType);
        service.putExtra("candidates", call.getString("candidates") == null ? "[]" : call.getString("candidates"));
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) getContext().startForegroundService(service);
            else getContext().startService(service);
            Intent activity = new Intent(getContext(), SeyirPlayerActivity.class);
            activity.putExtra("title", videoTitle == null ? "Seyir" : videoTitle);
            activity.putExtra("candidates", call.getString("candidates") == null ? "[]" : call.getString("candidates"));
            activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(activity);
            call.resolve();
        } catch (Exception error) {
            call.reject("Yerel Media3 oynatıcı başlatılamadı: " + error.getMessage());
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
