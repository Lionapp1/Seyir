package __PACKAGE__;

import android.content.Intent;
import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.exoplayer.ExoPlayer;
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
        player = new ExoPlayer.Builder(this).build();
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build();
        player.setAudioAttributes(audioAttributes, true);
        player.setWakeMode(C.WAKE_MODE_LOCAL);
        mediaSession = new MediaSession.Builder(this, player).build();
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
                MediaMetadata.Builder metadata = new MediaMetadata.Builder()
                    .setTitle(title == null ? "Seyir" : title)
                    .setArtist(artist == null ? "Şimdi dinleniyor" : artist);
                if (artwork != null && !artwork.isEmpty()) {
                    metadata.setArtworkUri(Uri.parse(artwork));
                }
                MediaItem item = new MediaItem.Builder()
                    .setUri(url)
                    .setMediaMetadata(metadata.build())
                    .build();
                player.setMediaItem(item);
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
