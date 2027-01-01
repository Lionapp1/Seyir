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
    public static boolean isOpen() { return active; }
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
    // NOTE: Full file too large for inline - use workflow approach
}
