package __PACKAGE__;

import android.content.Intent;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.graphics.Color;
import android.view.View;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import com.getcapacitor.PermissionState;

@CapacitorPlugin(name = "SeyirBackgroundAudio", permissions = {@Permission(alias = "notifications", strings = {Manifest.permission.POST_NOTIFICATIONS})})
public class SeyirBackgroundAudioPlugin extends Plugin {
    @PluginMethod
    public void requestNotifications(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33 || getContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            call.resolve();
            return;
        }
        requestPermissionForAlias("notifications", call, "notificationPermissionResult");
    }

    @PermissionCallback
    private void notificationPermissionResult(PluginCall call) {
        // Media-session playback is allowed even when ordinary notifications are denied.
        // Keep audio playback available; Android may still surface media controls via the session.
        call.resolve();
    }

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
        intent.putExtra("queue", call.getString("queue"));
        Integer queueIndex = call.getInt("index");
        intent.putExtra("index", queueIndex == null ? 0 : queueIndex);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getContext().startForegroundService(intent);
        } else {
            getContext().startService(intent);
        }
        call.resolve();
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
