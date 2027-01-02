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
import android.widget.ImageView;
import android.graphics.BitmapFactory;
import java.net.URL;
import java.net.HttpURLConnection;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.content.SharedPreferences;
import android.app.PictureInPictureParams;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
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
    private static volatile boolean active = false;
    private static volatile SeyirPlayerActivity currentActivity;
    public static boolean isOpen() { return active; }
    public static void closeAfterPlaybackFailure() {
        SeyirPlayerActivity activity = currentActivity;
        if (activity != null) activity.runOnUiThread(() -> {
            if (!activity.isFinishing()) activity.finish();
        });
    }
    private PlayerView playerView;
    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;
    private JSONArray candidates = new JSONArray();
    private JSONArray queueItems = new JSONArray();
    private String title = "Seyir";
    private TextView status;
    private String videoId = "";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable fallbackRunnable;
    private final java.util.List<LinearLayout> queueCards = new java.util.ArrayList<>();
    private final java.util.List<TextView> queueMeta = new java.util.ArrayList<>();
    private LinearLayout rootLayout;
    private boolean tabletLayoutMode = false;
    private LinearLayout topBar;
    private LinearLayout queuePanel;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private String playerMode = "seyir";
    private String modeBeforePip = "seyir";
    private SharedPreferences playerPrefs;
    private GestureDetector gestureDetector;
    private boolean subtitlesEnabled = true;
    private void applyPlayerMode() {
        if (playerView == null) return;
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setControllerHideOnTouch(true);
        playerView.setControllerShowTimeoutMs("minimal".equals(playerMode) ? 2200 : 4500);
        boolean cinema = "cinema".equals(playerMode);
        playerView.setResizeMode(cinema ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT);
        boolean minimal = "minimal".equals(playerMode);
        if (topBar != null) topBar.setVisibility(minimal || cinema ? View.GONE : View.VISIBLE);
        if (queuePanel != null) queuePanel.setVisibility("seyir".equals(playerMode) ? View.VISIBLE : View.GONE);
        if (status != null && cinema) status.setBackgroundColor(0x99000000);
        updatePipParams();
        if ("mini".equals(playerMode)) minimizePlayer();
    }
    private void showPlayerModeMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Minimal oynatıcı").setOnMenuItemClickListener(item -> { setPlayerMode("minimal"); return true; });
        menu.getMenu().add("Seyir oynatıcı").setOnMenuItemClickListener(item -> { setPlayerMode("seyir"); return true; });
        menu.getMenu().add("Sinema modu").setOnMenuItemClickListener(item -> { setPlayerMode("cinema"); return true; });
        menu.getMenu().add("Mini oynatıcı (PiP)").setOnMenuItemClickListener(item -> { setPlayerMode("mini"); return true; });
        menu.show();
    }
    private void setPlayerMode(String mode) {
        if ("mini".equals(mode) && !"mini".equals(playerMode)) modeBeforePip = playerMode;
        if (!"mini".equals(mode)) modeBeforePip = mode;
        playerMode = mode;
        if (playerPrefs != null && !"mini".equals(mode)) playerPrefs.edit().putString("mode", mode).apply();
        applyPlayerMode();
    }
    private void showPlaybackOptions(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (controller != null) {
            float speed = controller.getPlaybackParameters().speed;
            menu.getMenu().add("Oynatma hızı: " + speed + "x").setEnabled(false);
            for (float value : new float[]{0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f}) {
                final float selected = value;
                menu.getMenu().add(value + "x").setOnMenuItemClickListener(item -> {
                    controller.setPlaybackParameters(new androidx.media3.common.PlaybackParameters(selected));
                    return true;
                });
            }
            menu.getMenu().add(subtitlesEnabled ? "Altyazıyı kapat" : "Altyazıyı aç").setOnMenuItemClickListener(item -> {
                subtitlesEnabled = !subtitlesEnabled;
                controller.setTrackSelectionParameters(controller.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, !subtitlesEnabled).build());
                return true;
            });
            menu.getMenu().add("Görüntüyü sığdır").setOnMenuItemClickListener(item -> { playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT); return true; });
            menu.getMenu().add("Görüntüyü doldur").setOnMenuItemClickListener(item -> { playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM); return true; });
        }
        menu.show();
    }


    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        active = true;
        currentActivity = this;
        title = getIntent().getStringExtra("title") == null ? "Seyir" : getIntent().getStringExtra("title");
        playerPrefs = getSharedPreferences("seyir_player_preferences", MODE_PRIVATE);
        playerMode = playerPrefs.getString("mode", "seyir");
        videoId = getIntent().getStringExtra("videoId") == null ? "" : getIntent().getStringExtra("videoId").replaceAll("[^A-Za-z0-9_-]", "");
        try { candidates = new JSONArray(getIntent().getStringExtra("candidates") == null ? "[]" : getIntent().getStringExtra("candidates")); } catch (Exception ignored) {}
        try { queueItems = new JSONArray(getIntent().getStringExtra("queue") == null ? "[]" : getIntent().getStringExtra("queue")); } catch (Exception ignored) {}
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        boolean tabletLayout = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        LinearLayout root = new LinearLayout(this);
        rootLayout = root;
        tabletLayoutMode = tabletLayout;
        root.setOrientation(tabletLayout ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        FrameLayout playerStage = new FrameLayout(this);
        LinearLayout.LayoutParams stageParams = tabletLayout
            ? new LinearLayout.LayoutParams(0, -1, 1f)
            : new LinearLayout.LayoutParams(-1, 0, 1f);
        root.addView(playerStage, stageParams);

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setKeepContentOnPlayerReset(true);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setControllerAutoShow(true);
        playerStage.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        topBar = new LinearLayout(this);
        LinearLayout top = topBar;
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));
        top.setBackgroundColor(0x99000000);
        ImageButton close = new ImageButton(this);
        close.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        close.setBackgroundColor(Color.TRANSPARENT);
        close.setColorFilter(Color.WHITE);
        top.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
        close.setOnClickListener(v -> { stopService(new android.content.Intent(this, SeyirMediaService.class)); finish(); });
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
        top.addView(quality, new LinearLayout.LayoutParams(dp(40), dp(44)));
        quality.setOnClickListener(v -> showQualityMenu(v));

        ImageButton modes = new ImageButton(this);
        modes.setImageResource(android.R.drawable.ic_menu_view);
        modes.setBackgroundColor(Color.TRANSPARENT);
        modes.setColorFilter(Color.WHITE);
        top.addView(modes, new LinearLayout.LayoutParams(dp(40), dp(44)));
        modes.setOnClickListener(v -> showPlayerModeMenu(v));

        ImageButton options = new ImageButton(this);
        options.setImageResource(android.R.drawable.ic_menu_preferences);
        options.setBackgroundColor(Color.TRANSPARENT);
        options.setColorFilter(Color.WHITE);
        top.addView(options, new LinearLayout.LayoutParams(dp(40), dp(44)));
        options.setOnClickListener(v -> showPlaybackOptions(v));

        ImageButton tracksButton = new ImageButton(this);
        tracksButton.setImageResource(android.R.drawable.ic_lock_silent_mode_off);
        tracksButton.setBackgroundColor(0x33FFFFFF);
        tracksButton.setColorFilter(0xFF71C7FF);
        top.addView(tracksButton, new LinearLayout.LayoutParams(dp(40), dp(44)));
        tracksButton.setOnClickListener(v -> showAudioSubtitlePanel(v));
        playerStage.addView(top, new FrameLayout.LayoutParams(-1, dp(60), Gravity.TOP));

        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent start, MotionEvent end, float velocityX, float velocityY) {
                if (start != null && end != null && end.getY() - start.getY() > dp(90) && velocityY > dp(450) && hasActiveVideo()) {
                    minimizePlayer();
                    return true;
                }
                return false;
            }
            @Override public boolean onDoubleTap(MotionEvent event) {
                if (controller == null || playerView == null) return false;
                long delta = event.getX() < playerView.getWidth() / 2f ? -10000L : 10000L;
                long duration = controller.getDuration();
                long target = Math.max(0L, controller.getCurrentPosition() + delta);
                if (duration > 0) target = Math.min(duration, target);
                controller.seekTo(target);
                status.setText(delta < 0 ? "10 saniye geri" : "10 saniye ileri");
                status.setVisibility(View.VISIBLE);
                status.postDelayed(() -> { if (status != null) status.setVisibility(View.GONE); }, 850);
                return true;
            }
        });
        playerStage.setOnTouchListener((view, event) -> { gestureDetector.onTouchEvent(event); return false; });
        playerView.setOnTouchListener((view, event) -> { gestureDetector.onTouchEvent(event); return false; });

        status = new TextView(this);
        status.setText("Video hazırlanıyor…");
        status.setTextColor(Color.WHITE);
        status.setTextSize(13);
        status.setGravity(Gravity.CENTER);
        playerStage.addView(status, new FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM));

        if (queueItems.length() > 1) {
            LinearLayout panel = new LinearLayout(this);
            queuePanel = panel;
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(12), dp(12), dp(12), dp(12));
            android.graphics.drawable.GradientDrawable panelBackground = new android.graphics.drawable.GradientDrawable();
            panelBackground.setColor(0xFF10141F);
            panelBackground.setCornerRadius(dp(tabletLayout ? 0 : 16));
            panelBackground.setStroke(dp(1), 0x333F9BFF);
            panel.setBackground(panelBackground);

            TextView queueTitle = new TextView(this);
            queueTitle.setText("OYNATMA SIRASI  ·  " + queueItems.length() + " VİDEO");
            queueTitle.setLetterSpacing(0.08f);
            queueTitle.setTextColor(Color.WHITE);
            queueTitle.setTextSize(12);
            queueTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
            titleParams.bottomMargin = dp(10);
            panel.addView(queueTitle, titleParams);

            LinearLayout queueRows = new LinearLayout(this);
            queueRows.setOrientation(tabletLayout ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            if (tabletLayout) {
                android.widget.ScrollView scroll = new android.widget.ScrollView(this);
                scroll.setFillViewport(false);
                scroll.setVerticalScrollBarEnabled(false);
                scroll.addView(queueRows);
                panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            } else {
                android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
                scroll.setHorizontalScrollBarEnabled(false);
                scroll.setFillViewport(false);
                scroll.addView(queueRows);
                panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            }

            for (int i = 0; i < queueItems.length(); i++) {
                JSONObject entry = queueItems.optJSONObject(i);
                if (entry == null) continue;
                final int itemIndex = i;
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(tabletLayout ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
                item.setGravity(tabletLayout ? Gravity.CENTER_VERTICAL : Gravity.TOP);
                item.setPadding(dp(8), dp(8), dp(8), dp(8));

                ImageView thumbnail = new ImageView(this);
                thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbnail.setBackgroundColor(0xFF263449);
                int thumbWidth = dp(tabletLayout ? 104 : 132);
                int thumbHeight = dp(tabletLayout ? 64 : 74);
                item.addView(thumbnail, new LinearLayout.LayoutParams(thumbWidth, thumbHeight));
                String artworkUrl = entry.optString("artwork", "");
                if (!artworkUrl.isEmpty()) loadQueueArtwork(thumbnail, artworkUrl);

                LinearLayout textColumn = new LinearLayout(this);
                textColumn.setOrientation(LinearLayout.VERTICAL);
                textColumn.setGravity(Gravity.CENTER_VERTICAL);
                if (tabletLayout) {
                    LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -1, 1f);
                    textParams.leftMargin = dp(10);
                    item.addView(textColumn, textParams);
                } else {
                    LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-1, -2);
                    textParams.topMargin = dp(6);
                    item.addView(textColumn, textParams);
                }

                TextView itemTitle = new TextView(this);
                itemTitle.setText(entry.optString("title", "Seyir videosu"));
                itemTitle.setTextColor(Color.WHITE);
                itemTitle.setTextSize(tabletLayout ? 12 : 11);
                itemTitle.setMaxLines(2);
                itemTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
                textColumn.addView(itemTitle);

                TextView itemMeta = new TextView(this);
                itemMeta.setText(itemIndex == 0 ? "Şimdi oynatılıyor" : "Sıradaki video");
                itemMeta.setTextColor(0xFFABB5CA);
                itemMeta.setTextSize(10);
                LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
                metaParams.topMargin = dp(3);
                textColumn.addView(itemMeta, metaParams);

                queueCards.add(item);
                queueMeta.add(itemMeta);
                LinearLayout.LayoutParams itemParams = tabletLayout
                    ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(dp(156), -2);
                if (tabletLayout) itemParams.bottomMargin = dp(7);
                else itemParams.rightMargin = dp(8);
                queueRows.addView(item, itemParams);
                item.setOnClickListener(v -> {
                    if (controller != null && itemIndex < controller.getMediaItemCount()) {
                        controller.seekTo(itemIndex, 0L);
                        controller.play();
                        updateQueueHighlight(itemIndex);
                    }
                });
            }
            LinearLayout.LayoutParams panelParams = tabletLayout
                ? new LinearLayout.LayoutParams(dp(320), -1)
                : new LinearLayout.LayoutParams(-1, dp(176));
            root.addView(panel, panelParams);
        }
        setContentView(root);

        SessionToken token = new SessionToken(this, new ComponentName(this, SeyirMediaService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                playerView.setPlayer(controller);
                applyPlayerMode();
                status.setVisibility(View.GONE);
                controller.addListener(new Player.Listener() {
                    @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                        showPlaybackError(error);
                    }
                    @Override public void onTimelineChanged(androidx.media3.common.Timeline timeline, int reason) {
                        rebuildQueuePanelFromController();
                    }
                    @Override public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
                        updateQueueHighlight(controller.getCurrentMediaItemIndex());
                        if (mediaItem != null && mediaItem.mediaMetadata.title != null) heading.setText(mediaItem.mediaMetadata.title);
                    }
                    @Override public void onPlaybackStateChanged(int state) {
                        updatePipParams();
                        if (state == Player.STATE_BUFFERING) {
                            playerView.setVisibility(View.VISIBLE);
                            status.setVisibility(View.VISIBLE);
                            status.setText("Video yükleniyor…");
                        }
                        else if (state == Player.STATE_READY || state == Player.STATE_ENDED) {
                            mainHandler.removeCallbacksAndMessages(null);
                            playerView.setVisibility(View.VISIBLE);
                            status.setVisibility(View.GONE);
                        }
                    }
                });
                updateQueueHighlight(controller.getCurrentMediaItemIndex());
                updatePipParams();
                // The service can fail before this Activity finishes binding. Read its current
                // state after attaching the listener so an early error is never silently lost.
                androidx.media3.common.PlaybackException existingError = controller.getPlayerError();
                if (existingError != null) showPlaybackError(existingError);
                else if (controller.getPlaybackState() == Player.STATE_BUFFERING) {
                    status.setVisibility(View.VISIBLE);
                    status.setText("Video yükleniyor…");
                } else if (controller.getPlaybackState() == Player.STATE_READY) {
                    status.setVisibility(View.GONE);
                } else {
                    status.setVisibility(View.VISIBLE);
                    status.setText("Akışa bağlanılıyor…");
                }
            } catch (Exception error) {
                status.setVisibility(View.VISIBLE);
                status.setText("Medya oturumu bağlanamadı.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void showPlaybackError(androidx.media3.common.PlaybackException error) {
        String detail;
        switch (error.errorCode) {
            case androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
                detail = "Bu kaynak biçimi desteklenmiyor. Alternatif video kalitesi deneniyor.";
                break;
            case androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
            case androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED:
                detail = "Video akışı bozuk veya eksik geldi. Başka kaynak deneniyor.";
                break;
            case androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
            case androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES:
                detail = "Bu video codec'i cihaz tarafından desteklenmiyor. Daha uyumlu kalite deneniyor.";
                break;
            case androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
            case androidx.media3.common.PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE:
                detail = "Video sunucusu geçerli medya yanıtı vermedi. Kaynak engellenmiş veya süresi dolmuş olabilir.";
                break;
            default:
                detail = "Akış başlatılamadı (" + error.getErrorCodeName() + "). Alternatif kaynaklar kontrol ediliyor.";
                break;
        }
        status.setVisibility(View.VISIBLE);
        status.setText(detail);
        if (fallbackRunnable != null) mainHandler.removeCallbacks(fallbackRunnable);
    }


    private void rebuildQueuePanelFromController() {
        if (rootLayout == null || controller == null) return;
        if (queuePanel != null) {
            rootLayout.removeView(queuePanel);
            queuePanel = null;
        }
        queueCards.clear();
        queueMeta.clear();
        int count = controller.getMediaItemCount();
        if (count <= 1) return;

        LinearLayout panel = new LinearLayout(this);
        queuePanel = panel;
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(12), dp(12), dp(12));
        android.graphics.drawable.GradientDrawable panelBackground = new android.graphics.drawable.GradientDrawable();
        panelBackground.setColor(0xFF10141F);
        panelBackground.setCornerRadius(dp(tabletLayoutMode ? 0 : 16));
        panelBackground.setStroke(dp(1), 0x333F9BFF);
        panel.setBackground(panelBackground);

        TextView header = new TextView(this);
        header.setText("OYNATMA SIRASI  ·  " + count + " VİDEO");
        header.setLetterSpacing(0.08f);
        header.setTextColor(Color.WHITE);
        header.setTextSize(12);
        header.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(-1, -2);
        headerParams.bottomMargin = dp(10);
        panel.addView(header, headerParams);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(tabletLayoutMode ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (tabletLayoutMode) {
            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(rows);
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        } else {
            android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(rows);
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        for (int i = 0; i < count; i++) {
            MediaItem media = controller.getMediaItemAt(i);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(tabletLayoutMode ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            item.setGravity(tabletLayoutMode ? Gravity.CENTER_VERTICAL : Gravity.TOP);
            item.setPadding(dp(8), dp(8), dp(8), dp(8));

            ImageView thumbnail = new ImageView(this);
            thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbnail.setBackgroundColor(0xFF263449);
            item.addView(thumbnail, new LinearLayout.LayoutParams(dp(tabletLayoutMode ? 104 : 132), dp(tabletLayoutMode ? 64 : 74)));
            Uri artwork = media.mediaMetadata.artworkUri;
            if (artwork != null) loadQueueArtwork(thumbnail, artwork.toString());

            LinearLayout textColumn = new LinearLayout(this);
            textColumn.setOrientation(LinearLayout.VERTICAL);
            textColumn.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams textParams = tabletLayoutMode
                ? new LinearLayout.LayoutParams(0, -1, 1f)
                : new LinearLayout.LayoutParams(-1, -2);
            if (tabletLayoutMode) textParams.leftMargin = dp(10);
            else textParams.topMargin = dp(6);
            item.addView(textColumn, textParams);

            TextView itemTitle = new TextView(this);
            CharSequence mediaTitle = media.mediaMetadata.title;
            itemTitle.setText(mediaTitle == null ? "Seyir videosu" : mediaTitle);
            itemTitle.setTextColor(Color.WHITE);
            itemTitle.setTextSize(tabletLayoutMode ? 12 : 11);
            itemTitle.setMaxLines(2);
            itemTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textColumn.addView(itemTitle);

            TextView meta = new TextView(this);
            meta.setText(i == controller.getCurrentMediaItemIndex() ? "Şimdi oynatılıyor" : "Sıradaki video");
            meta.setTextColor(0xFFABB5CA);
            meta.setTextSize(10);
            LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
            metaParams.topMargin = dp(3);
            textColumn.addView(meta, metaParams);

            queueCards.add(item);
            queueMeta.add(meta);
            LinearLayout.LayoutParams itemParams = tabletLayoutMode
                ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(dp(156), -2);
            if (tabletLayoutMode) itemParams.bottomMargin = dp(7);
            else itemParams.rightMargin = dp(8);
            rows.addView(item, itemParams);
            final int itemIndex = i;
            item.setOnClickListener(v -> {
                if (controller != null && itemIndex < controller.getMediaItemCount()) {
                    controller.seekTo(itemIndex, 0L);
                    controller.play();
                    updateQueueHighlight(itemIndex);
                }
            });
        }

        LinearLayout.LayoutParams panelParams = tabletLayoutMode
            ? new LinearLayout.LayoutParams(dp(320), -1)
            : new LinearLayout.LayoutParams(-1, dp(176));
        rootLayout.addView(panel, panelParams);
        panel.setVisibility("seyir".equals(playerMode) && !isInPictureInPictureMode() ? View.VISIBLE : View.GONE);
        updateQueueHighlight(controller.getCurrentMediaItemIndex());
    }

    private void updateQueueHighlight(int activeIndex) {
        for (int i = 0; i < queueCards.size(); i++) {
            boolean selected = i == activeIndex;
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(selected ? 0xFF172B42 : 0xFF202637);
            bg.setCornerRadius(dp(10));
            bg.setStroke(dp(selected ? 2 : 1), selected ? 0xFF48B8FF : 0x33445566);
            queueCards.get(i).setBackground(bg);
            queueMeta.get(i).setText(selected ? "● ŞİMDİ OYNUYOR" : "Sıradaki video");
            queueMeta.get(i).setTextColor(selected ? 0xFF68C5FF : 0xFFABB5CA);
            queueCards.get(i).animate().scaleX(selected ? 1.025f : 1f).scaleY(selected ? 1.025f : 1f).alpha(selected ? 1f : 0.88f).setDuration(180).start();
        }
    }

    private void loadQueueArtwork(ImageView target, String imageUrl) {
        target.setTag(imageUrl);
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(imageUrl).openConnection();
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(8000);
                connection.setInstanceFollowRedirects(true);
                android.graphics.Bitmap bitmap = BitmapFactory.decodeStream(connection.getInputStream());
                if (bitmap != null) runOnUiThread(() -> {
                    if (imageUrl.equals(target.getTag())) target.setImageBitmap(bitmap);
                });
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void showAudioSubtitlePanel(View anchor) {
        if (controller == null) return;
        PopupMenu menu = new PopupMenu(this, anchor);
        androidx.media3.common.Tracks tracks = controller.getCurrentTracks();
        boolean found = false;
        for (androidx.media3.common.Tracks.Group group : tracks.getGroups()) {
            int type = group.getType();
            if (type != androidx.media3.common.C.TRACK_TYPE_AUDIO && type != androidx.media3.common.C.TRACK_TYPE_TEXT) continue;
            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) continue;
                androidx.media3.common.Format format = group.getTrackFormat(i);
                String kind = type == androidx.media3.common.C.TRACK_TYPE_AUDIO ? "Ses" : "Altyazı";
                String name = format.label != null ? format.label : (format.language != null ? format.language : kind + " " + (i + 1));
                final int selectedTrack = i;
                final androidx.media3.common.TrackSelectionOverride override = new androidx.media3.common.TrackSelectionOverride(group.getMediaTrackGroup(), java.util.Collections.singletonList(selectedTrack));
                menu.getMenu().add(kind + " · " + name).setOnMenuItemClickListener(item -> {
                    controller.setTrackSelectionParameters(controller.getTrackSelectionParameters().buildUpon().setOverrideForType(override).build());
                    return true;
                });
                found = true;
            }
        }
        menu.getMenu().add("Altyazıyı kapat").setOnMenuItemClickListener(item -> {
            controller.setTrackSelectionParameters(controller.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true).build());
            return true;
        });
        if (!found) menu.getMenu().add("Bu videoda ayrı ses/altyazı izi yok").setEnabled(false);
        menu.show();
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
        if (!mime.equals("application/vnd.apple.mpegurl") && !mime.equals("application/x-mpegurl") && !mime.equals("application/dash+xml")) mime = "";
        if (mime.isEmpty()) {
            String lower = url.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".m3u8")) mime = "application/vnd.apple.mpegurl";
            else if (lower.contains(".mpd")) mime = "application/dash+xml";
        }
        MediaItem item = new MediaItem.Builder().setUri(Uri.parse(url)).setMimeType(mime.isEmpty() ? null : mime).build();
        controller.setMediaItem(item, position);
        controller.prepare();
        controller.setPlayWhenReady(wasPlaying);
        status.setVisibility(View.VISIBLE);
        status.setText("Kalite değiştiriliyor…");
    }


    private boolean hasActiveVideo() {
        return controller != null && controller.getCurrentMediaItem() != null
            && controller.getPlaybackState() != Player.STATE_IDLE
            && controller.getPlaybackState() != Player.STATE_ENDED;
    }

    private PictureInPictureParams buildPipParams(boolean autoEnter) {
        PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder()
            .setAspectRatio(new Rational(16, 9));
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setAutoEnterEnabled(autoEnter).setSeamlessResizeEnabled(true);
        }
        if (Build.VERSION.SDK_INT >= 26 && playerView != null) {
            android.graphics.Rect bounds = new android.graphics.Rect();
            if (playerView.getGlobalVisibleRect(bounds) && !bounds.isEmpty()) builder.setSourceRectHint(bounds);
        }
        return builder.build();
    }

    private void updatePipParams() {
        if (Build.VERSION.SDK_INT < 26 || playerView == null) return;
        try { setPictureInPictureParams(buildPipParams(hasActiveVideo())); }
        catch (Exception ignored) {}
    }

    private void minimizePlayer() {
        if (!hasActiveVideo()) { finish(); return; }
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                updatePipParams();
                if (enterPictureInPictureMode(buildPipParams(false))) return;
            } catch (Exception ignored) {}
        }
        // Android versions without PiP keep playback in the Media3 service.
        moveTaskToBack(true);
    }

    @Override public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!hasActiveVideo() || Build.VERSION.SDK_INT < 26 || isInPictureInPictureMode()) return;
        if (Build.VERSION.SDK_INT >= 31) {
            // Android 12+ performs the Home/gesture transition itself using auto-enter PiP.
            updatePipParams();
        } else {
            minimizePlayer();
        }
    }

    @Override public void onBackPressed() {
        if (!isInPictureInPictureMode() && hasActiveVideo()) {
            minimizePlayer();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, android.content.res.Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (playerView != null) {
            playerView.setUseController(!isInPictureInPictureMode);
            if (isInPictureInPictureMode) {
                if (topBar != null) topBar.setVisibility(View.GONE);
                if (queuePanel != null) queuePanel.setVisibility(View.GONE);
                if (status != null) status.setVisibility(View.GONE);
            } else {
                if ("mini".equals(playerMode)) {
                    playerMode = modeBeforePip == null ? "seyir" : modeBeforePip;
                    if (playerPrefs != null) playerPrefs.edit().putString("mode", playerMode).apply();
                }
                applyPlayerMode();
            }
            updatePipParams();
        }
    }

    @Override protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        if (playerView != null) playerView.setPlayer(null);
        if (controllerFuture != null) MediaController.releaseFuture(controllerFuture);
        active = false;
        if (currentActivity == this) currentActivity = null;
        controller = null;
        super.onDestroy();
    }
}
