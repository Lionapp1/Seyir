package __PACKAGE__;
import android.app.Activity;
import android.content.ComponentName;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import com.google.common.util.concurrent.ListenableFuture;

public class SeyirPlayerActivity extends Activity {
    private PlayerView playerView;
    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;
    private JSONArray candidates = new JSONArray();
    private String title = "Seyir";
    private TextView status;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        title = getIntent().getStringExtra("title") == null ? "Seyir" : getIntent().getStringExtra("title");
        try { candidates = new JSONArray(getIntent().getStringExtra("candidates") == null ? "[]" : getIntent().getStringExtra("candidates")); } catch (Exception ignored) {}
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setKeepContentOnPlayerReset(true);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setControllerAutoShow(true);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));
        top.setBackgroundColor(0x99000000);
        ImageButton close = new ImageButton(this);
        close.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        close.setBackgroundColor(Color.TRANSPARENT);
        close.setColorFilter(Color.WHITE);
        top.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
        close.setOnClickListener(v -> finish());
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setMaxLines(1);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f);
        hp.leftMargin = dp(8);
        top.addView(heading, hp);
        ImageButton quality = new ImageButton(this);
        quality.setImageResource(android.R.drawable.ic_menu_manage);
        quality.setBackgroundColor(Color.TRANSPARENT);
        quality.setColorFilter(Color.WHITE);
        top.addView(quality, new LinearLayout.LayoutParams(dp(44), dp(44)));
        quality.setOnClickListener(v -> showQualityMenu(v));
        root.addView(top, new FrameLayout.LayoutParams(-1, dp(60), Gravity.TOP));
        status = new TextView(this);
        status.setText("Video hazırlanıyor…");
        status.setTextColor(Color.WHITE);
        status.setTextSize(13);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM));
        setContentView(root);

        SessionToken token = new SessionToken(this, new ComponentName(this, SeyirMediaService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                playerView.setPlayer(controller);
                status.setVisibility(View.GONE);
                controller.addListener(new Player.Listener() {
                    @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                        status.setVisibility(View.VISIBLE);
                        status.setText("Oynatma hatası: " + error.getErrorCodeName());
                    }
                    @Override public void onPlaybackStateChanged(int state) {
                        if (state == Player.STATE_BUFFERING) { status.setVisibility(View.VISIBLE); status.setText("Video yükleniyor…"); }
                        else if (state == Player.STATE_READY || state == Player.STATE_ENDED) status.setVisibility(View.GONE);
                    }
                });
            } catch (Exception error) {
                status.setVisibility(View.VISIBLE);
                status.setText("Medya oturumu bağlanamadı.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void showQualityMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (candidates.length() == 0) menu.getMenu().add("Kalite bilgisi mevcut değil").setEnabled(false);
        for (int i = 0; i < candidates.length(); i++) {
            JSONObject entry = candidates.optJSONObject(i);
            if (entry == null) continue;
            final int index = i;
            menu.getMenu().add(entry.optString("quality", "Akış " + (i + 1))).setOnMenuItemClickListener(item -> { switchQuality(index); return true; });
        }
        menu.show();
    }

    private void switchQuality(int index) {
        if (controller == null || index < 0 || index >= candidates.length()) return;
        JSONObject entry = candidates.optJSONObject(index);
        if (entry == null) return;
        String url = entry.optString("url", "");
        if (url.isEmpty()) return;
        long position = Math.max(0L, controller.getCurrentPosition());
        boolean wasPlaying = controller.getPlayWhenReady();
        String mime = entry.optString("mimeType", "").split(";", 2)[0].trim().toLowerCase(java.util.Locale.ROOT);
        if (!mime.equals("video/mp4") && !mime.equals("video/webm") && !mime.equals("video/3gpp") && !mime.equals("video/quicktime") && !mime.equals("application/vnd.apple.mpegurl") && !mime.equals("application/x-mpegurl") && !mime.equals("application/dash+xml")) mime = "";
        if (mime.isEmpty()) {
            String lower = url.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".m3u8")) mime = "application/vnd.apple.mpegurl";
            else if (lower.contains(".mpd")) mime = "application/dash+xml";
            else if (lower.contains(".webm")) mime = "video/webm";
            else if (lower.contains(".mp4") || lower.contains(".m4v")) mime = "video/mp4";
        }
        MediaItem item = new MediaItem.Builder().setUri(Uri.parse(url)).setMimeType(mime.isEmpty() ? null : mime).build();
        controller.setMediaItem(item, position);
        controller.prepare();
        controller.setPlayWhenReady(wasPlaying);
        status.setVisibility(View.VISIBLE);
        status.setText("Kalite değiştiriliyor…");
    }

    @Override protected void onDestroy() {
        if (playerView != null) playerView.setPlayer(null);
        if (controllerFuture != null) MediaController.releaseFuture(controllerFuture);
        controller = null;
        super.onDestroy();
    }
}
