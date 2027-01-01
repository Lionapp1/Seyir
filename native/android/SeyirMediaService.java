package __PACKAGE__;

import android.content.Intent;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import android.app.PendingIntent;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

public class SeyirMediaService extends MediaSessionService {
    public static final String ACTION_PLAY = "app.seyir.action.PLAY";
    public static final String ACTION_PAUSE = "app.seyir.action.PAUSE";
    public static final String ACTION_RESUME = "app.seyir.action.RESUME";
    public static final String ACTION_STOP = "app.seyir.action.STOP";
    public static final String ACTION_SEEK = "app.seyir.action.SEEK";

    private ExoPlayer player;
    private MediaSession mediaSession;

    @Override
    public void onCreate() {
        super.onCreate();
        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Seyir/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(30000);
        DefaultDataSource.Factory dataSourceFactory = new DefaultDataSource.Factory(this, httpFactory);
        player = new ExoPlayer.Builder(this)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSourceFactory))
            .build();
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build();
        player.setAudioAttributes(audioAttributes, true);
        player.setWakeMode(C.WAKE_MODE_NETWORK);
        player.setHandleAudioBecomingNoisy(true);
        Intent launchIntent = new Intent();
        launchIntent.setClassName(getPackageName(), getPackageName() + ".MainActivity");
        PendingIntent sessionActivity = PendingIntent.getActivity(this, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        mediaSession = new MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_PLAY.equals(action)) {
                String url = intent.getStringExtra("url");
                String title = intent.getStringExtra("title");
                String artist = intent.getStringExtra("artist");
                String artwork = intent.getStringExtra("artwork");
                String mimeType = intent.getStringExtra("mimeType");
                MediaMetadata.Builder metadata = new MediaMetadata.Builder()
                    .setTitle(title == null ? "Seyir" : title)
                    .setArtist(artist == null ? "Şimdi dinleniyor" : artist);
                if (artwork != null && !artwork.isEmpty()) {
                    metadata.setArtworkUri(Uri.parse(artwork));
                }
                MediaItem currentItem = new MediaItem.Builder()
                    .setMediaId(url)
                    .setUri(url)
                    .setMimeType(mimeType == null || mimeType.isEmpty() ? null : mimeType)
                    .setMediaMetadata(metadata.build())
                    .build();
                List<MediaItem> queueItems = new ArrayList<>();
                int startIndex = 0;
                String queueJson = intent.getStringExtra("queue");
                try {
                    JSONArray queue = new JSONArray(queueJson == null ? "[]" : queueJson);
                    for (int i = 0; i < queue.length(); i++) {
                        JSONObject entry = queue.optJSONObject(i);
                        if (entry == null) continue;
                        String itemUrl = entry.optString("url", "");
                        if (itemUrl.isEmpty()) continue;
                        MediaMetadata.Builder itemMetadata = new MediaMetadata.Builder()
                            .setTitle(entry.optString("title", "Seyir"))
                            .setArtist(entry.optString("artist", "Şimdi dinleniyor"));
                        String itemArtwork = entry.optString("artwork", "");
                        String itemMimeType = entry.optString("mimeType", "");
                        if (!itemArtwork.isEmpty()) itemMetadata.setArtworkUri(Uri.parse(itemArtwork));
                        queueItems.add(new MediaItem.Builder()
                            .setMediaId(itemUrl)
                            .setUri(itemUrl)
                            .setMimeType(itemMimeType.isEmpty() ? null : itemMimeType)
                            .setMediaMetadata(itemMetadata.build())
                            .build());
                    }
                    startIndex = Math.max(0, intent.getIntExtra("index", 0));
                } catch (Exception ignored) {
                    queueItems.clear();
                }
                if (queueItems.isEmpty()) {
                    queueItems.add(currentItem);
                    startIndex = 0;
                } else if (startIndex >= queueItems.size()) {
                    startIndex = 0;
                }
                player.setMediaItems(queueItems, startIndex, 0L);
                player.prepare();
                player.play();
            } else if (ACTION_PAUSE.equals(action)) {
                player.pause();
            } else if (ACTION_RESUME.equals(action)) {
                player.play();
            } else if (ACTION_SEEK.equals(action)) {
                player.seekTo(Math.max(0L, intent.getLongExtra("position", 0L)));
            } else if (ACTION_STOP.equals(action)) {
                player.stop();
                stopSelf();
            }
        }
        return super.onStartCommand(intent, flags, startId);
    }

    @Nullable
    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onDestroy() {
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
