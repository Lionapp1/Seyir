package __PACKAGE__;

import android.content.Intent;
import android.os.Build;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;

@CapacitorPlugin(name = "SeyirBackgroundAudio")
public class SeyirBackgroundAudioPlugin extends Plugin {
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
        intent.putExtra("title", call.getString("title", "Seyir"));
        intent.putExtra("artist", call.getString("artist", "Şimdi dinleniyor"));
        intent.putExtra("artwork", call.getString("artwork", ""));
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
        intent.putExtra("position", call.getLong("position", 0L));
        getContext().startService(intent);
        call.resolve();
    }

    private void send(String action) {
        Intent intent = new Intent(getContext(), SeyirMediaService.class);
        intent.setAction(action);
        getContext().startService(intent);
    }
}
