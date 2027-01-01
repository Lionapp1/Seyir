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
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import android.app.PendingIntent;
import android.util.Log;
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
    private JSONArray fallbackCandidates = new JSONArray();
    private int fallbackCandidateIndex = 0;
    private String fallbackMediaId = "";

    interface PlaybackCallback {
        void onReady();
        void onError(String message);
    }
    private static volatile PlaybackCallback playbackCallback;
    static void setPlaybackCallback(PlaybackCallback callback) {
        playbackCallback = callback;
    }
    private static String normalizedMime(String value, String url) {
        String mime = value == null ? "" : value.split(";", 2)[0].trim().toLowerCase(java.util.Locale.ROOT);
        if (mime.equals("application/x-mpegurl") || mime.equals("application/vnd.apple.mpegurl")) return "application/vnd.apple.mpegurl";
        if (mime.equals("application/dash+xml")) return "application/dash+xml";
        // Let Media3 sniff progressive containers; API MIME labels can be stale or wrong.
        String lower = url == null ? "" : url.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains(".m3u8")) return "application/vnd.apple.mpegurl";
        if (lower.contains(".mpd")) return "application/dash+xml";
        return null;
    }

    private static void notifyPlaybackReady() {
        PlaybackCallback callback = playbackCallback;
        playbackCallback = null;
        if (callback != null) callback.onReady();
    }
    private static void notifyPlaybackError(String message) {
        PlaybackCallback callback = playbackCallback;
        playbackCallback = null;
        if (callback != null) callback.onError(message);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        java.util.Map<String, String> requestHeaders = new java.util.HashMap<>();
        requestHeaders.put("Accept", "*/*");
        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 Seyir/1.0")
            .setDefaultRequestProperties(requestHeaders)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(30000);
        DefaultDataSource.Factory dataSourceFactory = new DefaultDataSource.Factory(this, httpFactory);
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true);
        player = new ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSourceFactory))
            .build();
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build();
        player.setAudioAttributes(audioAttributes, true);
        player.setWakeMode(C.WAKE_MODE_LOCAL);
        player.setHandleAudioBecomingNoisy(true);
        player.addListener(new androidx.media3.common.Player.Listener() {
            @Override
            public void onPlayerError(androidx.media3.common.PlaybackException error) {
                Log.e("SeyirMediaService", "Media3 playback failed: " + error.getErrorCodeName(), error);
                String failedMediaId = player.getCurrentMediaItem() == null ? "" : player.getCurrentMediaItem().mediaId;
                if (!failedMediaId.isEmpty() && failedMediaId.equals(fallbackMediaId)) {
                    while (fallbackCandidateIndex < fallbackCandidates.length()) {
                        JSONObject candidate = fallbackCandidates.optJSONObject(fallbackCandidateIndex++);
                        if (candidate == null) continue;
                        String nextUrl = candidate.optString("url", "").trim();
                        if (nextUrl.isEmpty()) continue;
                        String nextMime = normalizedMime(candidate.optString("mimeType", ""), nextUrl);
                        Log.w("SeyirMediaService", "Trying fallback stream " + fallbackCandidateIndex + "/" + fallbackCandidates.length());
                        int currentIndex = player.getCurrentMediaItemIndex();
                        long currentPosition = Math.max(0L, player.getCurrentPosition());
                        MediaItem current = player.getCurrentMediaItem();
                        MediaItem next = new MediaItem.Builder().setMediaId(current.mediaId)
                            .setUri(Uri.parse(nextUrl)).setMimeType(nextMime)
                            .setMediaMetadata(current.mediaMetadata).build();
                        player.replaceMediaItem(currentIndex, next);
                        player.seekTo(currentIndex, currentPosition);
                        player.prepare();
                        player.play();
                        return;
                    }
                }
                notifyPlaybackError("Medya akışı açılamadı: " + error.getErrorCodeName()
                    + " (kod " + error.errorCode + "). Kaynak biçimi, erişim izni veya cihaz codec desteği kontrol edilmeli.");
            }
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == androidx.media3.common.Player.STATE_READY && player.getPlayWhenReady()) {
                    notifyPlaybackReady();
                }
            }
        });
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
                try { fallbackCandidates = new JSONArray(intent.getStringExtra("candidates") == null ? "[]" : intent.getStringExtra("candidates")); } catch (Exception ignored) { fallbackCandidates = new JSONArray(); }
                fallbackCandidateIndex = 1;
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
                    .setMimeType(normalizedMime(mimeType, url))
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
                            .setMimeType(normalizedMime(itemMimeType, itemUrl))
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
                fallbackMediaId = queueItems.get(startIndex).mediaId;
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

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Keep playback alive when Seyir is swiped away while audio is active.
        if (player != null && player.getPlayWhenReady()
                && player.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE
                && player.getPlaybackState() != androidx.media3.common.Player.STATE_ENDED) {
            return;
        }
        stopSelf();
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
