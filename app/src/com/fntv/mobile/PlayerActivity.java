package com.fntv.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.PictureInPictureParams;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.util.Rational;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.Format;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.audio.AudioAttributes;
import com.google.android.exoplayer2.mediacodec.MediaCodecInfo;
import com.google.android.exoplayer2.mediacodec.MediaCodecSelector;
import com.google.android.exoplayer2.mediacodec.MediaCodecUtil;
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.TrackGroup;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.trackselection.MappingTrackSelector;
import com.google.android.exoplayer2.trackselection.TrackSelectionParameters;
import com.google.android.exoplayer2.trackselection.TrackSelectionOverride;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;
import com.google.android.exoplayer2.video.VideoFrameMetadataListener;
import com.google.android.exoplayer2.video.VideoSize;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class PlayerActivity extends Activity {
    private static final String TAG = "FntvPlayer";

    public static final String EXTRA_URL = "url";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_POSITION = "position";
    public static final String EXTRA_PORT = "port";
    public static final String EXTRA_ITEM_GUID = "item_guid";
    public static final String EXTRA_MEDIA_GUID = "media_guid";
    public static final String EXTRA_DURATION = "duration";
    public static final String EXTRA_SKIP_OPENING = "skip_opening";
    public static final String EXTRA_SERIES = "series";
    public static final String EXTRA_EPISODE = "episode";
    public static final String EXTRA_SERIES_GUID = "series_guid";
    public static final String EXTRA_SEASON_GUID = "season_guid";

    public static final String EXTRA_SEASON = "season";

    public static final String EXTRA_HEADERS = "headers";

    public static final String EXTRA_HW_DECODE = "hw_decode";

    public static final String EXTRA_CLOUD_NICK = "cloud_nick";

    public static final String EXTRA_CLOUD_NAME = "cloud_name";

    public static final String EXTRA_CLOUD_VIP = "cloud_vip";

    public static final String EXTRA_PLAY_MODE = "play_mode";

    public static final String EXTRA_ALT_URL = "alt_url";

    public static final String EXTRA_CLOUD_LINKS = "cloud_links";

    public static final String EXTRA_CLOUD_QUALITY = "cloud_quality";

    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
    private static final String[] SPEED_LABELS = {"0.5X", "0.75X", "1X", "1.25X", "1.5X", "1.75X", "2X"};

    private static final String[] SCALE_LABELS = {"适应", "填充", "4:3", "16:9", "21:9"};
    private static final float[] SCALE_RATIOS = {0f, 0f, 4f / 3f, 16f / 9f, 21f / 9f};

    private static final String PREF_PLAYER = "fntv_player";

    private static final String PREF_SUB_FONT = "sub_font_size";

    private static final int REQ_PICK_SUB = 0x5B01;

    private static final int REQ_PICK_DANMU = 0x5B02;

    private static final String K_AUTO_ROTATE = "auto_landscape";
    private static final String K_AUTO_NEXT = "auto_next";
    private static final String K_SKIP_OPEN = "skip_open";
    private static final String K_SKIP_END = "skip_end";
    private static final String K_RATIO = "ratio";

    private static final String K_DECODER = "decoder";

    private static final String K_VIDEO_INFO = "video_info";

    private static final int VIDEO_INFO_BODY_ID = 0x0F17001;

    private FrameLayout root;
    private SurfaceView surface;
    private FrameLayout controls;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private SeekBarView bar;
    private TextView tvCur;
    private TextView tvDur;
    private TextView tvTitle;
    private IconButton tvPlay;
    private IconButton tvNext;
    private TextView tvEps;
    private TextView tvSpeed;
    private TextView tvAudio;
    private TextView tvSub;

    private TextView tvQuality;
    private TextView tvDanmu;

    private TextView tvAvatar;
    private String cloudNick = "";
    private String cloudName = "";
    private boolean cloudVip;

    private String playMode = "";

    private String altUrl = "";

    private final java.util.List<CloudLink> cloudLinks = new java.util.ArrayList<CloudLink>();

    static class CloudLink {
        final String name;
        final String url;

        CloudLink(String name, String url) {
            this.name = name;
            this.url = url;
        }
    }
    private TextView tvHint;
    private IconButton tvLock;
    private IconButton tvOrient;
    private IconButton tvCast;
    private IconButton tvPip;
    private IconButton tvBack;
    private IconButton tvMore;
    private View spinner;

    private ExoPlayer mp;
    private SurfaceHolder holder;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private GestureDetector gesture;
    private AudioManager audio;

    private boolean surfaceReady;

    private boolean displayAttached;
    private boolean prepared;

    private boolean wantPlaying;

    private boolean pausedByLifecycle;

    private boolean inBackground;

    private String pendingError;

    private boolean errorHandled;

    private boolean autoFellBack;

    private boolean hwFellBack;
    private boolean dragging;
    private boolean controlsVisible = true;
    private boolean locked;
    private boolean boosting;
    private boolean ended;

    private int pendingSeek = -1;
    private int videoW;
    private int videoH;
    private int durationSec;
    private int skipOpening;
    private int skipEnding;
    private int lastRecordedTs = -1;
    private float speed = 1f;

    private int scaleMode = 0;

    private LinearLayout settingsPanel;

    private Dialog settingsDialog;

    private Dialog advancedDialog;

    private View advancedPanel;

    private int decoderMode;

    private LinearLayout decCardHard;
    private LinearLayout decCardSoft;
    private TextView decTitleHard;
    private TextView decTitleSoft;
    private TextView decDescHard;
    private TextView decDescSoft;

    private boolean videoInfo;

    private FrameLayout videoInfoOverlay;
    private Switch swVideoInfo;

    private long probedTotalBytes = -1;
    private boolean probingTotalBytes;

    private float measuredFps;
    private long fpsWindowStart;
    private int fpsWindowCount;

    private TextView tvInfoBuffer;
    private TextView tvInfoFps;

    private boolean pauseWhenReady;
    private boolean settingsOpen;

    private boolean cloudSheetOpen;

    private boolean qualitySheetOpen;

    private View cloudErrorView;

    private Dialog qualityDialog;
    private Dialog cloudSheetDialog;

    private int danmuVisBeforeSheet = -1;

    private boolean sheetHidesDanmu;

    private boolean autoRotate = true;
    private boolean autoNext = true;
    private Switch swAutoRotate;
    private Switch swAutoNext;
    private TextView tvSkipOpen;

    private Dialog skipDialog;
    private View skipPanel;
    private boolean skipSheetOpen;
    private boolean skipSheetOpening;
    private boolean skipBackToSettings;
    private TextView tvSkipValue;
    private TextView tvSkipNow;

    private Dialog customSkipDialog;
    private View customSkipPanel;
    private boolean customSkipOpen;
    private boolean customBackToSkip;

    private Dialog optionDialog;
    private View optionPanel;
    private boolean optionSheetOpen;

    private FrameLayout sheetHost;

    private FrameLayout sheetPager;

    private View rootSheetPanel;

    private final List<View> sheetStack = new ArrayList<View>();

    private final List<Runnable> sheetStackClose = new ArrayList<Runnable>();

    private boolean sheetClosing;
    private View subTip;
    private TextView tvSkipEnd;
    private final TextView[] ratioChips = new TextView[SCALE_LABELS.length];

    private float downX;
    private float downY;
    private boolean sliding;
    private boolean slideBrightness;
    private float startBright = 0.5f;
    private int startVolume;
    private int maxVolume = 15;
    private float curBright = -1f;

    private String itemGuid = "";
    private String mediaGuid = "";
    private String playUrl = "";
    private String overrideUrl = "";

    private java.util.Map<String, String> httpHeaders;

    private boolean hardwareDecoder;
    private String title = "";
    private int port;

    private DanmuView danmuView;
    private SubtitleView subtitleView;
    private DanmuManager danmuManager;
    private Tracks.Info tracks;
    private Tracks.AudioTrack curAudio;
    private Tracks.SubtitleTrack curSubtitle;

    private String localSubName;
    private boolean localSubOn;

    private List<Subtitle.Cue> localSubCues;

    private String localDanmuName;
    private List<DanmuView.DanmuComment> localDanmuItems;

    private int curTextIndex = -1;

    private float subFontSize = 18f;
    private String seriesName = "";
    private int episodeNumber;
    private boolean danmuLoading;
    private String castDevice = "";
    private String curQuality;

    private final List<Tracks.Episode> episodes = new ArrayList<Tracks.Episode>();
    private int curEpisode = -1;

    private int epPage;
    private String seriesGuid = "";
    private String seasonGuid = "";

    private int seasonNumber;
    private boolean episodesLoading;
    private final java.util.List<Subtitle.Cue> emptyCues = new java.util.ArrayList<Subtitle.Cue>();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshProgress();
            feedOverlays();
            checkSkipEnding();
            ui.postDelayed(this, 100);
        }
    };

    private void feedOverlays() {
        if (mp == null || !prepared) {
            return;
        }
        int ms;
        try {
            ms = (int) mp.getCurrentPosition();
        } catch (Exception e) {
            return;
        }
        if (danmuView != null && danmuView.getVisibility() == View.VISIBLE) {
            danmuView.setPlayTime(ms);
        }
        if (subtitleView != null) {
            subtitleView.setTimeMs(ms);
        }
    }

    private final Runnable hideControls = new Runnable() {
        @Override
        public void run() {
            setControlsVisible(false);
        }
    };

    private final Runnable hideHintRunnable = new Runnable() {
        @Override
        public void run() {
            tvHint.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams wlp = getWindow().getAttributes();
            wlp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(wlp);
        }
        applyImmersive();

        SharedPreferences pp = playerPrefs();
        autoRotate = pp.getBoolean(K_AUTO_ROTATE, true);
        autoNext = pp.getBoolean(K_AUTO_NEXT, true);
        scaleMode = Math.min(SCALE_LABELS.length - 1, Math.max(0, pp.getInt(K_RATIO, 0)));
        decoderMode = pp.getInt(K_DECODER, 0) == 1 ? 1 : 0;
        videoInfo = pp.getBoolean(K_VIDEO_INFO, false);
        applyOrientation();

        Intent it = getIntent();
        playUrl = safe(it.getStringExtra(EXTRA_URL));
        title = safe(it.getStringExtra(EXTRA_TITLE));
        int position = it.getIntExtra(EXTRA_POSITION, 0);
        port = it.getIntExtra(EXTRA_PORT, 0);
        itemGuid = safe(it.getStringExtra(EXTRA_ITEM_GUID));
        mediaGuid = safe(it.getStringExtra(EXTRA_MEDIA_GUID));
        durationSec = it.getIntExtra(EXTRA_DURATION, 0);
        seriesName = safe(it.getStringExtra(EXTRA_SERIES));
        seriesGuid = safe(it.getStringExtra(EXTRA_SERIES_GUID));
        seasonGuid = safe(it.getStringExtra(EXTRA_SEASON_GUID));
        seasonNumber = it.getIntExtra(EXTRA_SEASON, 0);

        skipEnding = loadSkipPref(false);
        skipOpening = loadSkipPref(true);

        if (skipOpening <= 0) {
            skipOpening = it.getIntExtra(EXTRA_SKIP_OPENING, 0);
        }
        httpHeaders = parseHeaders(it.getStringExtra(EXTRA_HEADERS));
        hardwareDecoder = it.getBooleanExtra(EXTRA_HW_DECODE, false);
        episodeNumber = it.getIntExtra(EXTRA_EPISODE, 0);
        readCloudExtras(it);
        if (episodeNumber <= 0) {
            episodeNumber = DanmuManager.epNumberOf(title);
        }
        if (position > 0) {
            pendingSeek = position;
        }

        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audio != null) {
            maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            startVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        }

        buildUi();
        setupGestures();

        if (playUrl.length() == 0) {
            showFatal("没有播放地址");
            return;
        }
        ui.post(tick);
    }

    @Override
    protected void onNewIntent(Intent it) {
        super.onNewIntent(it);
        setIntent(it);
        if (it == null) {
            return;
        }
        String url = safe(it.getStringExtra(EXTRA_URL));
        if (url.length() == 0) {
            return;
        }
        Log.i(TAG, "onNewIntent -> " + url);

        tracks = null;
        curAudio = null;
        clearSubtitle();
        setQuality(null);
        if (danmuView != null) {
            danmuView.clear();
        }
        clearLocalDanmu();
        episodes.clear();

        playUrl = url;
        overrideUrl = null;
        title = safe(it.getStringExtra(EXTRA_TITLE));
        itemGuid = safe(it.getStringExtra(EXTRA_ITEM_GUID));
        mediaGuid = safe(it.getStringExtra(EXTRA_MEDIA_GUID));
        durationSec = it.getIntExtra(EXTRA_DURATION, 0);
        int newPort = it.getIntExtra(EXTRA_PORT, 0);
        if (newPort > 0) {
            port = newPort;
        }
        seriesName = safe(it.getStringExtra(EXTRA_SERIES));
        seriesGuid = safe(it.getStringExtra(EXTRA_SERIES_GUID));
        seasonGuid = safe(it.getStringExtra(EXTRA_SEASON_GUID));
        seasonNumber = it.getIntExtra(EXTRA_SEASON, 0);
        skipEnding = loadSkipPref(false);
        skipOpening = loadSkipPref(true);
        if (skipOpening <= 0) {
            skipOpening = it.getIntExtra(EXTRA_SKIP_OPENING, 0);
        }
        httpHeaders = parseHeaders(it.getStringExtra(EXTRA_HEADERS));
        hardwareDecoder = it.getBooleanExtra(EXTRA_HW_DECODE, false);
        episodeNumber = it.getIntExtra(EXTRA_EPISODE, 0);
        readCloudExtras(it);
        if (episodeNumber <= 0) {
            episodeNumber = DanmuManager.epNumberOf(title);
        }

        autoFellBack = false;
        hwFellBack = false;
        errorHandled = false;
        ended = false;

        if (tvTitle != null) {
            tvTitle.setText(title);
        }
        if (tvDur != null) {
            tvDur.setText(fmt(durationSec));
        }
        updateTrackLabels();
        refreshSettingsUi();
        restartWith(url, it.getIntExtra(EXTRA_POSITION, 0));

        updateEpisodeButtons();
        loadEpisodes(null);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private void readCloudExtras(Intent it) {
        cloudNick = safe(it.getStringExtra(EXTRA_CLOUD_NICK));
        cloudName = safe(it.getStringExtra(EXTRA_CLOUD_NAME));
        cloudVip = it.getBooleanExtra(EXTRA_CLOUD_VIP, false);
        String m = safe(it.getStringExtra(EXTRA_PLAY_MODE));
        playMode = "nas".equals(m) ? "nas" : ("direct".equals(m) ? "direct" : "");
        altUrl = safe(it.getStringExtra(EXTRA_ALT_URL));

        cloudLinks.clear();
        String linksJson = safe(it.getStringExtra(EXTRA_CLOUD_LINKS));
        if (linksJson.length() > 0) {
            try {
                org.json.JSONArray arr = new org.json.JSONArray(linksJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) {
                        continue;
                    }
                    String u = o.optString("url", "");
                    if (u.length() > 0) {
                        cloudLinks.add(new CloudLink(o.optString("name", "画质"), u));
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "cloud_links: " + e);
            }
        }

        String q0 = safe(it.getStringExtra(EXTRA_CLOUD_QUALITY));
        if (q0.length() > 0) {
            setQuality(q0);
        }
    }

    private String avatarLetter() {
        String s = cloudNick.length() > 0 ? cloudNick : cloudName;
        if (s.length() == 0) {
            return "";
        }
        return s.substring(0, 1).toUpperCase();
    }

    private static java.util.Map<String, String> parseHeaders(String json) {
        if (json == null || json.length() == 0) {
            return null;
        }
        try {
            JSONObject o = new JSONObject(json);
            java.util.Map<String, String> map = new java.util.HashMap<String, String>();
            java.util.Iterator<String> keys = o.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String v = o.optString(k, "");
                if (k.length() > 0 && v.length() > 0) {
                    map.put(k, v);
                }
            }
            return map.isEmpty() ? null : map;
        } catch (Exception e) {
            Log.w(TAG, "parseHeaders: " + e);
            return null;
        }
    }

    private String fullUrl() {
        String u = overrideUrl != null && overrideUrl.length() > 0 ? overrideUrl : playUrl;
        if (u.startsWith("http")) {
            return u;
        }
        return "http://127.0.0.1:" + port + u;
    }

    private static boolean isHls(String url) {
        if (url == null) {
            return false;
        }
        int q = url.indexOf('?');
        String path = q < 0 ? url : url.substring(0, q);
        return path.toLowerCase(java.util.Locale.ROOT).endsWith(".m3u8");
    }

    private String absUrl(String u) {
        if (u == null || u.length() == 0) {
            return "";
        }
        if (u.startsWith("/")) {
            return "http://127.0.0.1:" + port + u;
        }
        return u;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private int panelWidth(float ratio) {
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        if (screenH > screenW) {
            ratio = Math.max(ratio, 0.72f);
        }
        int w = Math.round(screenW * ratio);
        int min = dp(180);
        if (w < min) {
            w = Math.min(min, screenW);
        }
        if (w > screenW) {
            w = screenW;
        }
        return w;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        surface = new SurfaceView(this);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        sp.gravity = Gravity.CENTER;
        root.addView(surface, sp);

        holder = surface.getHolder();
        holder.addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder h) {
                surfaceReady = true;
                Log.i(TAG, "surfaceCreated mp=" + (mp != null) + " prepared=" + prepared);

                if (mp != null) {
                    boolean ok = false;
                    try {
                        mp.setVideoSurfaceHolder(h);
                        displayAttached = true;
                        ok = prepared;
                    } catch (Exception e) {
                        Log.w(TAG, "setDisplay failed: " + e);
                    }
                    if (ok) {
                        layoutVideo();
                        resumeIfNeeded();
                        return;
                    }

                    if (pendingSeek < 0) {
                        pendingSeek = bar.getProgress();
                    }
                    releasePlayer();
                }
                preparePlayer();
            }

            @Override
            public void surfaceChanged(SurfaceHolder h, int format, int width, int height) {
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder h) {
                surfaceReady = false;
                displayAttached = false;
                Log.i(TAG, "surfaceDestroyed mp=" + (mp != null) + " prepared=" + prepared);
                if (mp != null) {
                    try {
                        mp.clearVideoSurface();
                    } catch (Exception ignored) {
                    }
                }
            }
        });

        spinner = new android.widget.ProgressBar(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(40), dp(40));
        plp.gravity = Gravity.CENTER;
        root.addView(spinner, plp);

        subtitleView = new SubtitleView(this);

        subFontSize = playerPrefs().getFloat(PREF_SUB_FONT, 18f);
        subtitleView.setFontSize(subFontSize);
        root.addView(subtitleView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        danmuView = new DanmuView(this);
        DanmuManager.applyTo(this, danmuView);
        danmuView.setVisibility(DanmuManager.enabled(this) ? View.VISIBLE : View.GONE);
        root.addView(danmuView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tvHint = new TextView(this);
        tvHint.setTextColor(0xFFEEEEEE);
        tvHint.setTextSize(13);
        tvHint.setGravity(Gravity.CENTER);
        tvHint.setBackground(roundBg(0xB3000000));
        tvHint.setPadding(dp(16), dp(9), dp(16), dp(9));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.gravity = Gravity.CENTER;
        root.addView(tvHint, hp);
        tvHint.setVisibility(View.GONE);

        controls = buildControls();
        root.addView(controls, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildLockButton();

        if (videoInfo) {
            showVideoInfoOverlay();
        }
    }

    private FrameLayout buildControls() {
        FrameLayout layer = new FrameLayout(this);

        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(6), dp(6), dp(6), dp(6));
        topBar.setBackground(gradient(true));

        tvBack = new IconButton(IconButton.BACK, 0.55f);
        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (settingsReallyOpen()) {
                    closeSettings();
                } else {
                    finishPlayer("back-button");
                }
            }
        });
        topBar.addView(tvBack, new LinearLayout.LayoutParams(dp(36), dp(36)));

        tvTitle = new TextView(this);
        tvTitle.setText(displayTitle());
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(15);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tvTitle.setPadding(dp(8), 0, dp(8), 0);
        topBar.addView(tvTitle, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvCast = new IconButton(IconButton.CAST, 0.60f);
        tvCast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCastMenu();
            }
        });
        topBar.addView(tvCast, iconLp());

        tvPip = new IconButton(IconButton.PIP, 0.60f);
        tvPip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                enterPip();
            }
        });
        topBar.addView(tvPip, iconLp());

        tvMore = new IconButton(IconButton.MORE, 0.55f);
        tvMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        topBar.addView(tvMore, iconLp());

        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP;
        layer.addView(topBar, tlp);

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);

        bottomBar.setPadding(dp(34), dp(16), dp(34), dp(10));
        bottomBar.setBackground(gradient(false));

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);

        timeRow.setPadding(dp(6), 0, 0, 0);

        timeRow.setTranslationY(dp(8));

        tvCur = new TextView(this);
        tvCur.setText("00:00");
        tvCur.setTextColor(Color.WHITE);
        tvCur.setTextSize(12);

        TextView slash = new TextView(this);
        slash.setText("/");
        slash.setTextColor(0x99FFFFFF);
        slash.setTextSize(12);

        tvDur = new TextView(this);
        tvDur.setText("00:00");
        tvDur.setTextColor(0x99FFFFFF);
        tvDur.setTextSize(12);

        timeRow.addView(tvCur);
        timeRow.addView(slash);
        timeRow.addView(tvDur);

        LinearLayout seekRow = new LinearLayout(this);
        seekRow.setOrientation(LinearLayout.HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);

        bar = new SeekBarView();
        bar.setMax(1);
        bar.setOnSeekListener(new OnSeekListener() {
            @Override
            public void onProgressChanged(SeekBarView sb, int progress, boolean fromUser) {
                if (fromUser) {
                    tvCur.setText(fmt(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBarView sb) {
                dragging = true;
                ui.removeCallbacks(hideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBarView sb) {
                dragging = false;
                seekTo(sb.getProgress());
                scheduleHide();
            }
        });
        seekRow.addView(bar, new LinearLayout.LayoutParams(0, dp(24), 1f));

        tvOrient = new IconButton(IconButton.ORIENT, 0.67f);
        tvOrient.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleOrientation();
            }
        });
        LinearLayout.LayoutParams rip = new LinearLayout.LayoutParams(dp(30), dp(30));
        rip.leftMargin = dp(10);
        seekRow.addView(tvOrient, rip);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        btnRow.setPadding(0, dp(2), 0, 0);

        tvPlay = new IconButton(IconButton.PLAY, 0.96f);
        tvPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlay();
            }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(30), dp(40));
        plp.leftMargin = dp(1.5f);
        btnRow.addView(tvPlay, plp);

        tvNext = new IconButton(IconButton.NEXT, 0.44f);
        tvNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playNext();
            }
        });
        btnRow.addView(tvNext, new LinearLayout.LayoutParams(dp(40), dp(40)));

        View spacer = new View(this);
        btnRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        tvDanmu = iconText("弹幕", 13);
        tvDanmu.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvDanmu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDanmuMenu();
            }
        });
        btnRow.addView(tvDanmu, wrap());

        tvEps = iconText("选集", 13);
        tvEps.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvEps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEpisodeList();
            }
        });
        btnRow.addView(tvEps, wrap());

        tvSpeed = iconText("1X", 13);
        tvSpeed.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvSpeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSpeedMenu();
            }
        });
        btnRow.addView(tvSpeed, wrap());

        tvAudio = iconText("音频", 13);
        tvAudio.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvAudio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAudioMenu();
            }
        });
        btnRow.addView(tvAudio, wrap());

        tvSub = iconText("字幕", 13);
        tvSub.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvSub.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSubtitleMenu();
            }
        });
        btnRow.addView(tvSub, wrap());

        tvQuality = iconText("原画", 13);
        tvQuality.setPadding(dp(9), dp(8), dp(9), dp(8));
        tvQuality.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQualityMenu();
            }
        });
        btnRow.addView(tvQuality, wrap());

        tvAvatar = new TextView(this);
        tvAvatar.setText(avatarLetter());
        tvAvatar.setTextColor(Color.WHITE);
        tvAvatar.setTextSize(13);
        tvAvatar.setTypeface(null, Typeface.BOLD);
        tvAvatar.setGravity(Gravity.CENTER);
        GradientDrawable avaBg = new GradientDrawable();
        avaBg.setShape(GradientDrawable.OVAL);

        avaBg.setColor(0xFF2F6DF6);
        tvAvatar.setBackground(avaBg);
        tvAvatar.setVisibility(cloudName.length() == 0 && cloudNick.length() == 0
                ? View.GONE : View.VISIBLE);
        tvAvatar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCloudSheet();
            }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(26), dp(26));
        alp.leftMargin = dp(6);
        btnRow.addView(tvAvatar, alp);

        bottomBar.addView(timeRow);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = 0;
        bottomBar.addView(seekRow, sp);
        bottomBar.addView(btnRow);

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        layer.addView(bottomBar, blp);

        buildSettingsPanel();

        updateTrackLabels();
        updateQualityLabel();
        updateEpisodeButtons();
        return layer;
    }

    private String displayTitle() {
        if (seriesName.length() > 0 && episodeNumber > 0) {
            StringBuilder sb = new StringBuilder(seriesName);
            sb.append(" · 第").append(episodeNumber).append(" 集");
            if (title.length() > 0 && !title.contains(seriesName) && !title.equals(seriesName)) {
                sb.append(" · ").append(title);
            }
            return sb.toString();
        }
        return title;
    }

    private void updateEpisodeButtons() {
        boolean multi;
        if (!episodes.isEmpty()) {
            multi = episodes.size() > 1;
        } else {
            multi = episodeNumber > 0;
        }
        int vis = multi ? View.VISIBLE : View.GONE;
        if (tvNext != null && tvNext.getVisibility() != vis) {
            tvNext.setVisibility(vis);
        }
        if (tvEps != null && tvEps.getVisibility() != vis) {
            tvEps.setVisibility(vis);
        }
    }

    private void updateTrackLabels() {
        if (tvAudio != null) {
            tvAudio.setText("音频");
            tvAudio.setTextColor(Color.WHITE);
        }
        if (tvSub != null) {
            boolean on = curSubtitle != null || localSubOn || curTextIndex >= 0;
            tvSub.setText(on ? "字幕 ✓" : "字幕");
            tvSub.setTextColor(on ? 0xFF8FB6FF : Color.WHITE);
        }
        if (tvDanmu != null) {
            boolean on = DanmuManager.enabled(this);
            tvDanmu.setText(on ? "弹幕" : "弹幕 关");

            tvDanmu.setTextColor(on ? Color.WHITE : 0xFF9AA4B2);
        }
        if (tvTitle != null) {
            tvTitle.setText(displayTitle());
        }
    }

    private SharedPreferences playerPrefs() {
        return getSharedPreferences(PREF_PLAYER, MODE_PRIVATE);
    }

    private void applyOrientation() {
        setRequestedOrientation(autoRotate
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
    }

    private void toggleOrientation() {
        boolean nowPortrait = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;

        autoRotate = nowPortrait;
        playerPrefs().edit().putBoolean(K_AUTO_ROTATE, autoRotate).apply();
        applyOrientation();
        refreshSettingsUi();
        showHint(autoRotate ? "横屏" : "竖屏");
    }

    private void buildSettingsPanel() {
        settingsPanel = new LinearLayout(this);
        settingsPanel.setOrientation(LinearLayout.VERTICAL);
        settingsPanel.setBackgroundColor(0xE2090A0C);
        settingsPanel.setPadding(dp(24), dp(16), dp(24), dp(16));
        settingsPanel.setVisibility(View.VISIBLE);
        settingsPanel.setClickable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, dp(6));

        TextView h = new TextView(this);
        h.setText("设置");
        h.setTextColor(Color.WHITE);
        h.setTextSize(20);
        head.addView(h, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView adv = new TextView(this);
        adv.setText("⚙ 高级设置");
        adv.setTextColor(0xFFAAB4C2);
        adv.setTextSize(13);
        adv.setPadding(dp(8), dp(8), 0, dp(8));
        adv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMoreMenu();
            }
        });
        head.addView(adv, wrap());
        settingsPanel.addView(head);

        swAutoRotate = newSwitch(autoRotate, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                autoRotate = checked;
                playerPrefs().edit().putBoolean(K_AUTO_ROTATE, checked).apply();
                applyOrientation();
            }
        });
        settingsPanel.addView(settingRow("自动横屏", swAutoRotate, false, null));

        swAutoNext = newSwitch(autoNext, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                autoNext = checked;
                playerPrefs().edit().putBoolean(K_AUTO_NEXT, checked).apply();
            }
        });
        settingsPanel.addView(settingRow("自动连播", swAutoNext, false, null));

        tvSkipOpen = skipValueView();
        settingsPanel.addView(settingRow("跳过片头", tvSkipOpen, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSkipSheet(true);
            }
        }));

        tvSkipEnd = skipValueView();
        settingsPanel.addView(settingRow("跳过片尾", tvSkipEnd, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSkipSheet(false);
            }
        }));

        TextView ratioLabel = new TextView(this);
        ratioLabel.setText("画面比例");
        ratioLabel.setTextColor(0xFFE9EDF3);
        ratioLabel.setTextSize(15);
        LinearLayout.LayoutParams rllp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rllp.topMargin = dp(12);
        settingsPanel.addView(ratioLabel, rllp);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        chips.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < SCALE_LABELS.length; i++) {
            final int idx = i;
            TextView c = new TextView(this);
            c.setText(SCALE_LABELS[i]);
            c.setTextSize(13);
            c.setGravity(Gravity.CENTER);
            c.setPadding(0, dp(9), 0, dp(9));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setScaleMode(idx);
                }
            });
            ratioChips[i] = c;
            chips.addView(c, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        settingsPanel.addView(chips);

        refreshSettingsUi();
    }

    private LinearLayout settingRow(String label, View right, boolean chevron,
                                    View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(0xFFE9EDF3);
        t.setTextSize(15);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (right != null) {
            row.addView(right, wrap());
        }
        if (chevron) {
            TextView c = new TextView(this);
            c.setText("›");
            c.setTextColor(0xFF7C8798);
            c.setTextSize(18);
            c.setPadding(dp(6), 0, 0, 0);
            row.addView(c, wrap());
        }
        if (click != null) {
            row.setClickable(true);
            row.setOnClickListener(click);
        }
        return row;
    }

    private TextView skipValueView() {
        TextView v = new TextView(this);
        v.setTextSize(14);
        v.setTextColor(0xFFAAB4C2);
        return v;
    }

    private Switch newSwitch(boolean checked,
                             final CompoundButton.OnCheckedChangeListener extra) {
        final Switch s = new Switch(this);
        s.setChecked(checked);
        tintSwitch(s, checked);
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean isChecked) {
                tintSwitch(s, isChecked);
                if (extra != null) {
                    extra.onCheckedChanged(b, isChecked);
                }
            }
        });
        return s;
    }

    private void tintSwitch(Switch s, boolean on) {
        s.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
        s.setTrackTintList(ColorStateList.valueOf(on ? 0xFF3B82F6 : 0xFF3A3F47));
    }

    private String skipLabel(int sec) {
        return sec > 0 ? fmt(sec) : "未设置";
    }

    private void refreshSettingsUi() {
        for (int i = 0; i < ratioChips.length; i++) {
            TextView c = ratioChips[i];
            if (c == null) {
                continue;
            }
            c.setTextColor(i == scaleMode ? 0xFF5B9BFF : 0xFFAAB4C2);
        }
        if (tvSkipOpen != null) {
            tvSkipOpen.setText(skipLabel(skipOpening));
            tvSkipOpen.setTextColor(skipOpening > 0 ? 0xFFE9EDF3 : 0xFFAAB4C2);
        }
        if (tvSkipEnd != null) {
            tvSkipEnd.setText(skipLabel(skipEnding));
            tvSkipEnd.setTextColor(skipEnding > 0 ? 0xFFE9EDF3 : 0xFFAAB4C2);
        }
        if (swAutoRotate != null && swAutoRotate.isChecked() != autoRotate) {
            swAutoRotate.setChecked(autoRotate);
        }
        if (swAutoNext != null && swAutoNext.isChecked() != autoNext) {
            swAutoNext.setChecked(autoNext);
        }
    }

    private void setScaleMode(int m) {
        scaleMode = Math.min(SCALE_LABELS.length - 1, Math.max(0, m));
        playerPrefs().edit().putInt(K_RATIO, scaleMode).apply();
        layoutVideo();
        refreshSettingsUi();
    }

    private void openSettings() {
        if (settingsPanel == null) {
            return;
        }

        if (settingsOpen && settingsDialog != null && settingsDialog.isShowing()) {
            return;
        }
        settingsOpen = false;
        ui.removeCallbacks(hideControls);

        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();

        setControlsVisible(false);
        setDanmuForSheet(true);
        settingsOpen = true;
        refreshSettingsUi();

        android.view.ViewParent old = settingsPanel.getParent();
        if (old instanceof ViewGroup) {
            ((ViewGroup) old).removeView(settingsPanel);
        }
        settingsDialog = showSideSheet(settingsPanel, 0.39f, new Runnable() {
            @Override
            public void run() {
                settingsOpen = false;
                settingsDialog = null;

                skipSheetOpen = false;
                skipPanel = null;
                skipDialog = null;
                tvSkipValue = null;
                tvSkipNow = null;
                customSkipOpen = false;
                customSkipPanel = null;
                customSkipDialog = null;
                ui.removeCallbacks(skipTick);
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private void closeSettings() {
        if (settingsDialog != null && settingsDialog.isShowing()) {
            settingsDialog.dismiss();
            return;
        }

        settingsOpen = false;
        settingsDialog = null;
        setDanmuForSheet(false);
        scheduleHide();
    }

    private String skipKey(boolean opening) {
        String base = opening ? K_SKIP_OPEN : K_SKIP_END;
        return seriesGuid.length() == 0 ? base : base + ":" + seriesGuid;
    }

    private int loadSkipPref(boolean opening) {
        return playerPrefs().getInt(skipKey(opening), 0);
    }

    private void storeSkipPref(boolean opening, int v) {
        int val = Math.max(0, Math.min(3600, v));
        playerPrefs().edit().putInt(skipKey(opening), val).apply();
        if (opening) {
            skipOpening = val;
        } else {
            skipEnding = val;
        }
        refreshSettingsUi();
    }

    private static String fmtSkip(int sec) {
        int v = Math.max(0, sec);
        return (v / 60) + "分" + (v % 60) + "秒";
    }

    private String skipScopeLabel() {
        String name = seriesName.length() > 0 ? seriesName : title;
        if (name.length() == 0) {
            return "";
        }
        return seasonNumber > 0 ? name + " · 第 " + seasonNumber + " 季" : name;
    }

    private void openSkipSheet(final boolean opening) {
        if (skipSheetOpen) {
            return;
        }
        skipSheetOpening = opening;
        skipBackToSettings = false;
        skipPanel = buildSkipPanel(opening);
        skipSheetOpen = true;

        if (sheetPager != null && rootSheetPanel == settingsPanel) {
            skipDialog = null;
            pushSheetPanel(skipPanel, new Runnable() {
                @Override
                public void run() {
                    skipSheetOpen = false;
                    skipPanel = null;
                    tvSkipValue = null;
                    tvSkipNow = null;
                    ui.removeCallbacks(skipTick);

                    refreshSettingsUi();
                }
            });
            ui.post(skipTick);
            return;
        }

        if (settingsDialog != null) {
            settingsDialog.setOnDismissListener(null);
            settingsDialog.dismiss();
            settingsDialog = null;
        }
        settingsOpen = false;

        setDanmuForSheet(true);
        skipDialog = showSideSheet(skipPanel, 0.39f, new Runnable() {
            @Override
            public void run() {
                skipSheetOpen = false;
                skipDialog = null;
                skipPanel = null;
                tvSkipValue = null;
                tvSkipNow = null;
                setDanmuForSheet(false);
                if (skipBackToSettings) {
                    skipBackToSettings = false;
                    openSettings();
                } else {
                    scheduleHide();
                }
            }
        });
        ui.post(skipTick);
    }

    private void backToSettings() {
        if (skipPanel != null && sheetPager != null && skipPanel.getParent() == sheetPager) {
            popSheetPanel();
            return;
        }
        if (skipDialog == null) {
            return;
        }
        skipBackToSettings = true;
        slideOutAndDismiss(skipDialog, skipPanel, panelWidth(0.39f));
    }

    private final Runnable skipTick = new Runnable() {
        @Override
        public void run() {
            if (!skipSheetOpen || tvSkipNow == null) {
                return;
            }
            tvSkipNow.setText(fmtSkip(currentSec()));
            ui.postDelayed(this, 1000);
        }
    };

    private void refreshSkipSheet() {
        if (tvSkipValue != null) {
            tvSkipValue.setText(fmtSkip(skipSheetOpening ? skipOpening : skipEnding));
        }
        if (tvSkipNow != null) {
            tvSkipNow.setText(fmtSkip(currentSec()));
        }
    }

    private View buildSkipPanel(final boolean opening) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(22), dp(20), dp(18));
        box.setClickable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(22);
        back.setTextColor(0xFFE9EDF3);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                backToSettings();
            }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(26), dp(34)));

        TextView titleView = new TextView(this);
        titleView.setText(opening ? "片头时长" : "片尾时长");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(20);
        head.addView(titleView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout reset = new LinearLayout(this);
        reset.setOrientation(LinearLayout.HORIZONTAL);
        reset.setGravity(Gravity.CENTER_VERTICAL);
        reset.setPadding(dp(8), dp(8), 0, dp(8));
        TextView resetIcon = new TextView(this);
        resetIcon.setText("↻");
        resetIcon.setTextSize(15);
        resetIcon.setTextColor(0xFF9AA3AE);
        reset.addView(resetIcon, wrap());
        TextView resetText = new TextView(this);
        resetText.setText("重置");
        resetText.setTextSize(13.5f);
        resetText.setTextColor(0xFF9AA3AE);
        resetText.setPadding(dp(5), 0, 0, 0);
        reset.addView(resetText, wrap());
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                storeSkipPref(opening, 0);
                refreshSkipSheet();
                showHint((opening ? "片头" : "片尾") + "已重置");
            }
        });
        head.addView(reset, wrap());
        box.addView(head);

        String scope = skipScopeLabel();
        if (scope.length() > 0) {
            TextView tvScope = new TextView(this);
            tvScope.setText("生效范围：" + scope);
            tvScope.setTextSize(13);
            tvScope.setTextColor(0xFF8D95A0);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(10);
            box.addView(tvScope, slp);
        }

        tvSkipValue = new TextView(this);
        tvSkipValue.setText(fmtSkip(opening ? skipOpening : skipEnding));
        tvSkipValue.setTextColor(Color.WHITE);
        tvSkipValue.setTextSize(25);
        tvSkipValue.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(18);
        box.addView(tvSkipValue, vlp);

        LinearLayout card1 = skipCard();
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = new TextView(this);
        t1.setText("当前播放时间");
        t1.setTextColor(0xFFE9EDF3);
        t1.setTextSize(14);
        left.addView(t1, wrap());
        tvSkipNow = new TextView(this);
        tvSkipNow.setText(fmtSkip(currentSec()));
        tvSkipNow.setTextColor(0xFF8D95A0);
        tvSkipNow.setTextSize(13);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(3);
        left.addView(tvSkipNow, nlp);
        card1.addView(left, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView setAs = new TextView(this);
        setAs.setText(opening ? "设为片头" : "设为片尾");
        setAs.setTextColor(0xFFE9EDF3);
        setAs.setTextSize(14);
        card1.addView(setAs, wrap());
        card1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int now = currentSec();
                if (now <= 0) {
                    showHint("还没开始播放，拿不到当前时间");
                    return;
                }
                storeSkipPref(opening, now);
                refreshSkipSheet();
                showHint((opening ? "片头 " : "片尾 ") + fmtSkip(now));
            }
        });
        LinearLayout.LayoutParams c1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        c1lp.topMargin = dp(20);
        box.addView(card1, c1lp);

        LinearLayout card2 = skipCard();
        TextView cus = new TextView(this);
        cus.setText("自定义");
        cus.setTextColor(0xFFE9EDF3);
        cus.setTextSize(14);
        card2.addView(cus, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(18);
        arrow.setTextColor(0xFF8D95A0);
        card2.addView(arrow, wrap());
        card2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askCustomSkip(opening);
            }
        });
        LinearLayout.LayoutParams c2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        c2lp.topMargin = dp(8);
        box.addView(card2, c2lp);

        return box;
    }

    private LinearLayout skipCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(0x0FFFFFFF);
        g.setStroke(Math.max(1, dp(1)), 0x24FFFFFF);
        card.setBackground(g);
        card.setClickable(true);
        return card;
    }

    private class WheelView extends ScrollView {
        private final LinearLayout list;
        private final int itemH;
        private final int count;
        private final TextView[] nums;
        private final TextView[] units;
        private int cur = -1;
        private Runnable onPick;

        WheelView(int count, int itemH, int visible, String unitText) {
            super(PlayerActivity.this);
            this.count = count;
            this.itemH = itemH;
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setFillViewport(false);

            list = new LinearLayout(PlayerActivity.this);
            list.setOrientation(LinearLayout.VERTICAL);

            int pad = itemH * (visible - 1) / 2;
            list.setPadding(0, pad, 0, pad);

            nums = new TextView[count];
            units = new TextView[count];
            for (int i = 0; i < count; i++) {
                LinearLayout row = new LinearLayout(PlayerActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);

                TextView num = new TextView(PlayerActivity.this);
                num.setText(String.valueOf(i));
                num.setTextSize(18);
                num.setGravity(Gravity.CENTER);
                row.addView(num, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

                TextView u = new TextView(PlayerActivity.this);
                u.setText(unitText);
                u.setTextSize(12);
                u.setPadding(dp(6), dp(5), 0, 0);

                u.setVisibility(View.INVISIBLE);
                row.addView(u, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

                list.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, itemH));
                nums[i] = num;
                units[i] = u;
            }
            addView(list, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        void setOnPick(Runnable r) {
            onPick = r;
        }

        int value() {
            return Math.max(0, cur);
        }

        void setValue(int v) {
            int idx = Math.max(0, Math.min(count - 1, v));
            paint(idx);
            scrollTo(0, idx * itemH);
        }

        private void paint(int idx) {
            if (idx == cur) {
                return;
            }
            if (cur >= 0) {
                nums[cur].setTextColor(0xFF8D95A0);
                units[cur].setVisibility(View.INVISIBLE);
            }
            cur = idx;
            nums[cur].setTextColor(0xFFFFFFFF);
            units[cur].setVisibility(View.VISIBLE);
        }

        @Override
        protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);

            paint(Math.max(0, Math.min(count - 1, Math.round(t / (float) itemH))));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                snap();
            }
            return super.onTouchEvent(e);
        }

        @Override
        public void fling(int velocityY) {
        }

        private void snap() {
            int idx = Math.max(0, Math.min(count - 1, Math.round(getScrollY() / (float) itemH)));
            smoothScrollTo(0, idx * itemH);
            paint(idx);
            if (onPick != null) {
                onPick.run();
            }
        }
    }

    private void askCustomSkip(final boolean opening) {
        if (customSkipOpen) {
            return;
        }
        customBackToSkip = false;
        customSkipPanel = buildCustomSkipPanel(opening);
        customSkipOpen = true;

        if (sheetPager != null) {
            pushSheetPanel(customSkipPanel, new Runnable() {
                @Override
                public void run() {
                    customSkipOpen = false;
                    customSkipPanel = null;
                }
            });
            return;
        }

        if (skipDialog != null) {
            skipDialog.setOnDismissListener(null);
            skipDialog.dismiss();
            skipDialog = null;
            skipSheetOpen = false;
        }

        setDanmuForSheet(true);
        customSkipDialog = showSideSheet(customSkipPanel, 0.39f, new Runnable() {
            @Override
            public void run() {
                customSkipOpen = false;
                customSkipDialog = null;
                customSkipPanel = null;
                setDanmuForSheet(false);
                if (customBackToSkip) {
                    customBackToSkip = false;
                    openSkipSheet(opening);
                } else {
                    scheduleHide();
                }
            }
        });
    }

    private View buildCustomSkipPanel(final boolean opening) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(14));
        box.setClickable(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(22);
        back.setTextColor(0xFFE9EDF3);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                backToSkipSheet();
            }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(26), dp(34)));

        TextView titleView = new TextView(this);
        titleView.setText(opening ? "自定义片头时长" : "自定义片尾时长");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(20);
        head.addView(titleView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(head);

        final int itemH = dp(42);
        final int visible = 5;
        FrameLayout area = new FrameLayout(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, itemH * visible);
        alp.topMargin = dp(10);
        box.addView(area, alp);

        View hl = new View(this);
        GradientDrawable hbg = new GradientDrawable();
        hbg.setCornerRadius(dp(8));
        hbg.setColor(0x1AFFFFFF);
        hl.setBackground(hbg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, itemH);
        hlp.gravity = Gravity.CENTER_VERTICAL;
        hlp.leftMargin = dp(6);
        hlp.rightMargin = dp(6);
        area.addView(hl, hlp);

        final WheelView wMin = new WheelView(60, itemH, visible, "分");
        final WheelView wSec = new WheelView(60, itemH, visible, "秒");
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        cols.addView(wMin, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        cols.addView(wSec, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        area.addView(cols, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, itemH * visible));

        int start = Math.max(0, opening ? skipOpening : skipEnding);
        wMin.setValue(start / 60);
        wSec.setValue(start % 60);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        blp.topMargin = dp(14);

        TextView reset = new TextView(this);
        reset.setText("重置");
        reset.setTextSize(15);
        reset.setTextColor(0xFF8D95A0);
        reset.setGravity(Gravity.CENTER);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                wMin.setValue(0);
                wSec.setValue(0);
            }
        });
        btns.addView(reset, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView ok = new TextView(this);
        ok.setText("确定");
        ok.setTextSize(15);
        ok.setTextColor(Color.WHITE);
        ok.setGravity(Gravity.CENTER);
        GradientDrawable obg = new GradientDrawable();
        obg.setCornerRadius(dp(8));
        obg.setColor(0xFF3B82F6);
        ok.setBackground(obg);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int val = wMin.value() * 60 + wSec.value();
                storeSkipPref(opening, val);
                showHint((opening ? "片头 " : "片尾 ") + fmtSkip(val));
                backToSkipSheet();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1.3f);
        olp.leftMargin = dp(10);
        btns.addView(ok, olp);
        box.addView(btns, blp);

        return box;
    }

    private void backToSkipSheet() {
        if (customSkipPanel != null && sheetPager != null
                && customSkipPanel.getParent() == sheetPager) {
            popSheetPanel();
            return;
        }
        if (customSkipDialog == null) {
            return;
        }
        customBackToSkip = true;
        slideOutAndDismiss(customSkipDialog, customSkipPanel, panelWidth(0.39f));
    }

    private static int parsePositive(String s) {
        try {
            int v = Integer.parseInt(s.trim());
            return Math.max(0, v);
        } catch (Exception e) {
            return 0;
        }
    }

    private LinearLayout.LayoutParams iconLp() {
        return new LinearLayout.LayoutParams(dp(34), dp(34));
    }

    private interface OnSeekListener {
        void onProgressChanged(SeekBarView sb, int progress, boolean fromUser);

        void onStartTrackingTouch(SeekBarView sb);

        void onStopTrackingTouch(SeekBarView sb);
    }

    private interface OnQualityPick {
        void onPick(int index);
    }

    private class SeekBarView extends View {
        private final android.graphics.Paint trackPaint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint playedPaint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint thumbPaint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        private OnSeekListener listener;
        private int max = 1;
        private int progress = 0;

        SeekBarView() {
            super(PlayerActivity.this);
            trackPaint.setColor(0x66FFFFFF);
            playedPaint.setColor(0xFFFFFFFF);
            thumbPaint.setColor(0xFFFFFFFF);
        }

        void setOnSeekListener(OnSeekListener l) {
            listener = l;
        }

        void setMax(int m) {
            max = Math.max(1, m);
            invalidate();
        }

        int getMax() {
            return max;
        }

        void setProgress(int p) {
            int v = Math.max(0, Math.min(max, p));
            if (v != progress) {
                progress = v;
                invalidate();
            }
        }

        int getProgress() {
            return progress;
        }

        private float thumbR() {
            return dp(8);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float r = thumbR();
            float cy = getHeight() / 2f;
            float x0 = r;
            float x1 = getWidth() - r;
            if (x1 <= x0) {
                return;
            }
            float h = dp(3);
            float px = x0 + (x1 - x0) * (progress / (float) max);

            rect.set(x0, cy - h / 2f, x1, cy + h / 2f);
            c.drawRoundRect(rect, h / 2f, h / 2f, trackPaint);

            if (px > x0) {
                rect.set(x0, cy - h / 2f, px, cy + h / 2f);
                c.drawRoundRect(rect, h / 2f, h / 2f, playedPaint);
            }

            c.drawCircle(px, cy, r, thumbPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:

                    getParent().requestDisallowInterceptTouchEvent(true);
                    if (listener != null) {
                        listener.onStartTrackingTouch(this);
                    }
                    seekToTouch(e.getX());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    seekToTouch(e.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if (listener != null) {
                        listener.onStopTrackingTouch(this);
                    }
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }

        private void seekToTouch(float x) {
            float r = thumbR();
            float span = getWidth() - 2 * r;
            if (span <= 0) {
                return;
            }
            float f = Math.max(0f, Math.min(1f, (x - r) / span));
            int p = Math.round(f * max);
            if (p != progress) {
                progress = p;
                invalidate();
                if (listener != null) {
                    listener.onProgressChanged(this, p, true);
                }
            }
        }
    }

    private class IconButton extends View {
        static final int CAST = 1;
        static final int PIP = 2;
        static final int MORE = 3;
        static final int BACK = 4;
        static final int PLAY = 5;
        static final int NEXT = 6;
        static final int LOCK = 7;
        static final int ORIENT = 8;

        private final int kind;
        private final float scale;
        private boolean playing = true;
        private boolean lockClosed = false;
        private final android.graphics.Paint p = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();

        IconButton(int kind) {
            this(kind, 1f);
        }

        IconButton(int kind, float scale) {
            super(PlayerActivity.this);
            this.kind = kind;
            this.scale = scale;

            p.setColor(Color.WHITE);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }

        void setPlaying(boolean v) {
            if (playing != v) {
                playing = v;
                invalidate();
            }
        }

        void setLockClosed(boolean v) {
            if (lockClosed != v) {
                lockClosed = v;
                invalidate();
            }
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float s = Math.min(getWidth(), getHeight()) * scale;
            if (s <= 0) {
                return;
            }
            float ox = (getWidth() - s) / 2f;
            float oy = (getHeight() - s) / 2f;

            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.6f, s * 0.085f));

            int layer = kind == ORIENT ? c.saveLayerAlpha(null, 0xB3) : -1;
            switch (kind) {
                case CAST:
                    drawCast(c, ox, oy, s);
                    break;
                case PIP:
                    drawPip(c, ox, oy, s);
                    break;
                case MORE:
                    drawMore(c, ox, oy, s);
                    break;
                case BACK:
                    drawBack(c, ox, oy, s);
                    break;
                case PLAY:
                    drawPlayPause(c, ox, oy, s);
                    break;
                case NEXT:
                    drawNext(c, ox, oy, s);
                    break;
                case LOCK:
                    drawLock(c, ox, oy, s);
                    break;
                default:
                    drawOrient(c, ox, oy, s);
                    break;
            }
            if (layer != -1) {
                c.restoreToCount(layer);
            }
        }

        private void drawCast(android.graphics.Canvas c, float ox, float oy, float s) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            rect.set(ox + s * 0.08f, oy + s * 0.14f, ox + s * 0.92f, oy + s * 0.68f);
            c.drawRoundRect(rect, s * 0.14f, s * 0.14f, p);

            p.setStyle(android.graphics.Paint.Style.FILL);
            path.reset();
            path.moveTo(ox + s * 0.50f, oy + s * 0.62f);
            path.lineTo(ox + s * 0.67f, oy + s * 0.90f);
            path.lineTo(ox + s * 0.33f, oy + s * 0.90f);
            path.close();
            c.drawPath(path, p);
        }

        private void drawPip(android.graphics.Canvas c, float ox, float oy, float s) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            rect.set(ox + s * 0.06f, oy + s * 0.18f, ox + s * 0.94f, oy + s * 0.86f);
            c.drawRoundRect(rect, s * 0.14f, s * 0.14f, p);

            p.setStyle(android.graphics.Paint.Style.FILL);
            rect.set(ox + s * 0.13f, oy + s * 0.52f, ox + s * 0.47f, oy + s * 0.78f);
            c.drawRoundRect(rect, s * 0.08f, s * 0.08f, p);

            p.setStyle(android.graphics.Paint.Style.STROKE);
            c.drawLine(ox + s * 0.88f, oy + s * 0.26f, ox + s * 0.66f, oy + s * 0.48f, p);
            path.reset();
            path.moveTo(ox + s * 0.66f, oy + s * 0.30f);
            path.lineTo(ox + s * 0.66f, oy + s * 0.48f);
            path.lineTo(ox + s * 0.84f, oy + s * 0.48f);
            c.drawPath(path, p);
        }

        private void drawMore(android.graphics.Canvas c, float ox, float oy, float s) {
            p.setStyle(android.graphics.Paint.Style.FILL);
            float r = s * 0.075f;
            for (int i = -1; i <= 1; i++) {
                c.drawCircle(ox + s * (0.5f + i * 0.30f), oy + s * 0.5f, r, p);
            }
        }

        private void drawBack(android.graphics.Canvas c, float ox, float oy, float s) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            c.drawLine(ox + s * 0.88f, oy + s * 0.50f, ox + s * 0.16f, oy + s * 0.50f, p);
            path.reset();
            path.moveTo(ox + s * 0.46f, oy + s * 0.20f);
            path.lineTo(ox + s * 0.16f, oy + s * 0.50f);
            path.lineTo(ox + s * 0.46f, oy + s * 0.80f);
            c.drawPath(path, p);
        }

        private void drawPlayPause(android.graphics.Canvas c, float ox, float oy, float s) {
            if (playing) {
                p.setStyle(android.graphics.Paint.Style.FILL);
                float w = s * 0.17f;
                rect.set(ox + s * 0.24f, oy + s * 0.10f, ox + s * 0.24f + w, oy + s * 0.90f);
                c.drawRoundRect(rect, s * 0.05f, s * 0.05f, p);
                rect.set(ox + s * 0.59f, oy + s * 0.10f, ox + s * 0.59f + w, oy + s * 0.90f);
                c.drawRoundRect(rect, s * 0.05f, s * 0.05f, p);
                return;
            }

            final float k = 0.11f;              
            final float gy0 = 0.10f + k / 2f;   
            final float gy1 = 0.90f - k / 2f;
            final float gx0 = 0.229f;
            final float gx1 = gx0 + (0.652f - k);
            path.reset();
            path.moveTo(ox + s * gx0, oy + s * gy0);
            path.lineTo(ox + s * gx1, oy + s * 0.50f);
            path.lineTo(ox + s * gx0, oy + s * gy1);
            path.close();
            p.setStyle(android.graphics.Paint.Style.FILL);
            c.drawPath(path, p);

            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.6f, s * k));
            c.drawPath(path, p);
        }

        private void drawNext(android.graphics.Canvas c, float ox, float oy, float s) {
            float h = s * 0.86f;
            float top = oy + (s - h) / 2f;
            float bot = top + h;
            float wa = h * 0.65f;
            float gap = h * 0.133f;
            float wb = h * 0.10f;
            float x = ox + (s - (wa + gap + wb)) / 2f;

            path.reset();
            path.moveTo(x, top);
            path.lineTo(x + wa, top + h / 2f);
            path.lineTo(x, bot);
            path.close();
            p.setStyle(android.graphics.Paint.Style.FILL);
            c.drawPath(path, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f, s * 0.035f));
            c.drawPath(path, p);

            p.setStyle(android.graphics.Paint.Style.FILL);
            rect.set(x + wa + gap, top, x + wa + gap + wb, bot);
            c.drawRoundRect(rect, wb * 0.35f, wb * 0.35f, p);
        }

        private void drawLock(android.graphics.Canvas c, float ox, float oy, float s) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.6f, s * 0.10f));

            rect.set(ox + s * 0.22f, oy + s * 0.48f, ox + s * 0.78f, oy + s * 0.88f);
            c.drawRoundRect(rect, s * 0.12f, s * 0.12f, p);

            float top = oy + s * 0.28f;
            float mid = oy + s * 0.48f;
            float left = ox + s * 0.30f;
            float right = ox + s * 0.70f;

            if (lockClosed) {
                rect.set(left, top, right, mid + s * 0.20f);
                c.drawArc(rect, 180f, 180f, false, p);
            } else {
                c.save();
                c.rotate(-28f, left, mid);
                rect.set(left, top, right, mid + s * 0.20f);
                c.drawArc(rect, 180f, 180f, false, p);
                c.restore();
            }
        }

        private void drawOrient(android.graphics.Canvas c, float ox, float oy, float s) {
            float x0 = ox + s * 0.04f;   
            float y0 = oy + s * 0.08f;   
            float x1 = ox + s * 0.50f;   
            float y1 = oy + s * 0.90f;   
            float r = s * 0.08f;         
            float lx = ox + s * 0.87f;   
            float ly = oy + s * 0.43f;   

            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.6f, s * 0.09f));

            c.drawRoundRect(new RectF(x0, y0, x1, y1), r, r, p);

            path.reset();
            path.moveTo(x1, ly);
            path.lineTo(lx - r, ly);
            path.arcTo(new RectF(lx - 2 * r, ly, lx, ly + 2 * r), -90f, 90f, false);
            path.lineTo(lx, y1 - r);
            path.arcTo(new RectF(lx - 2 * r, y1 - 2 * r, lx, y1), 0f, 90f, false);
            path.lineTo(lx - r, y1);
            path.lineTo(x1, y1);
            c.drawPath(path, p);

            float cx = ox + s * 0.57f;
            float cy = oy + s * 0.34f;
            float R = s * 0.27f;
            c.drawArc(new RectF(cx - R, cy - R, cx + R, cy + R), -90f, 90f, false, p);
        }
    }

    private TextView iconText(String text, float sizeSp) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.WHITE);
        v.setTextSize(sizeSp);
        v.setGravity(Gravity.CENTER);
        v.setMinWidth(dp(28));
        return v;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private GradientDrawable gradient(boolean top) {
        return new GradientDrawable(
                top ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD9000000, 0x66000000, 0x00000000});
    }

    private GradientDrawable roundBg(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(24));
        return g;
    }

    private void setupGestures() {
        gesture = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (locked) {
                    boolean wasHidden = tvLock.getVisibility() != View.VISIBLE;
                    if (wasHidden) {
                        showHint("已锁定 · 点右侧锁图标解锁");
                    }
                    flashLockButton();
                    return true;
                }
                setControlsVisible(!controlsVisible);
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (locked) {
                    return true;
                }

                togglePlay();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (locked || mp == null || !prepared) {
                    return;
                }
                startBoost();
            }
        });

        root.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                gesture.onTouchEvent(e);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        sliding = false;
                        startBright = currentBrightness();
                        if (audio != null) {
                            startVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                        }
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (locked) {
                            break;
                        }
                        float dx = e.getX() - downX;
                        float dy = e.getY() - downY;
                        if (!sliding && !boosting
                                && Math.abs(dy) > dp(22) && Math.abs(dy) > Math.abs(dx) * 1.5f) {
                            sliding = true;
                            slideBrightness = downX < root.getWidth() / 2f;
                        }
                        if (sliding) {
                            float pct = -dy / (root.getHeight() * 0.65f);
                            if (slideBrightness) {
                                setBrightness(startBright + pct);
                            } else {
                                setVolume(Math.round(startVolume + pct * maxVolume));
                            }
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (boosting) {
                            stopBoost();
                        }
                        sliding = false;
                        break;
                }
                return true;
            }
        });
    }

    private void startBoost() {
        boosting = true;
        applySpeed(2f);
        showHint("2X 快进中…");
    }

    private void stopBoost() {
        boosting = false;
        applySpeed(speed);
        hideHint();
    }

    private float currentBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (lp.screenBrightness >= 0) {
            curBright = lp.screenBrightness;
        } else {
            try {
                int sys = android.provider.Settings.System.getInt(
                        getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS);
                curBright = Math.max(0.05f, Math.min(1f, sys / 255f));
            } catch (Exception e) {
                curBright = 0.5f;
            }
        }
        return curBright;
    }

    private void setBrightness(float value) {
        float v = Math.max(0.05f, Math.min(1f, value));
        curBright = v;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v;
        getWindow().setAttributes(lp);
        showHint("亮度 " + Math.round(v * 100) + "%");
    }

    private void setVolume(int index) {
        if (audio == null) {
            return;
        }
        int v = Math.max(0, Math.min(maxVolume, index));
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0);
        showHint("音量 " + Math.round(v * 100f / Math.max(1, maxVolume)) + "%");
    }

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/87.0.4280.88 Safari/537.36";

    private static final MediaCodecSelector SOFT_FIRST_SELECTOR = new MediaCodecSelector() {
        @Override
        public List<MediaCodecInfo> getDecoderInfos(String mimeType, boolean requiresSecureDecoder,
                                                    boolean requiresTunnelingDecoder)
                throws MediaCodecUtil.DecoderQueryException {
            List<MediaCodecInfo> infos = new ArrayList<>(MediaCodecSelector.DEFAULT
                    .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder));

            Collections.sort(infos, SOFT_FIRST_ORDER);
            return infos;
        }
    };

    private static final Comparator<MediaCodecInfo> SOFT_FIRST_ORDER =
            new Comparator<MediaCodecInfo>() {
                @Override
                public int compare(MediaCodecInfo a, MediaCodecInfo b) {
                    boolean sa = isSoftwareCodec(a);
                    boolean sb = isSoftwareCodec(b);
                    if (sa == sb) {
                        return 0;
                    }
                    return sa ? -1 : 1;
                }
            };

    private static boolean isSoftwareCodec(MediaCodecInfo info) {
        if (info == null) {
            return false;
        }

        return info.softwareOnly;
    }

    private final VideoFrameMetadataListener frameCounter = new VideoFrameMetadataListener() {
        @Override
        public void onVideoFrameAboutToBeRendered(long presentationTimeUs, long releaseTimeNs,
                                                  Format format, android.media.MediaFormat mediaFormat) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (fpsWindowStart == 0) {
                fpsWindowStart = now;
                fpsWindowCount = 0;
            }
            fpsWindowCount++;
            long dt = now - fpsWindowStart;
            if (dt >= 1000) {
                measuredFps = fpsWindowCount * 1000f / dt;
                fpsWindowStart = now;
                fpsWindowCount = 0;
            }
        }
    };

    private float currentFps(Format f) {
        if (f != null && f.frameRate > 0) {
            return f.frameRate;
        }
        return measuredFps;
    }

    private void preparePlayer() {
        if (!surfaceReady) {
            return;
        }
        if (mp != null) {
            if (prepared) {
                return;
            }

            releasePlayer();
        }
        try {
            DefaultRenderersFactory renderers = new DefaultRenderersFactory(this);

            renderers.setExtensionRendererMode(
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER);

            renderers.setEnableDecoderFallback(true);

            if (decoderMode == 1) {
                renderers.setMediaCodecSelector(SOFT_FIRST_SELECTOR);
            }

            DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                    .setUserAgent(USER_AGENT)
                    .setConnectTimeoutMs(15000)
                    .setReadTimeoutMs(30000)
                    .setAllowCrossProtocolRedirects(true);
            if (httpHeaders != null && !httpHeaders.isEmpty()) {
                http.setDefaultRequestProperties(httpHeaders);
            }

            mp = new ExoPlayer.Builder(this, renderers)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                    .build();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(), true);
            mp.addListener(playerListener);

            mp.setTrackSelectionParameters(mp.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build());
            mp.setVideoSurfaceHolder(holder);

            mp.setVideoFrameMetadataListener(frameCounter);

            String src = fullUrl();
            MediaItem item = MediaItem.fromUri(src);
            MediaSource mediaSource = isHls(src)
                    ? new HlsMediaSource.Factory(http).createMediaSource(item)
                    : new ProgressiveMediaSource.Factory(http).createMediaSource(item);
            mp.setMediaSource(mediaSource);
            mp.prepare();
            Log.i(TAG, "play " + src
                    + (isHls(src) ? " (hls)" : "")
                    + (httpHeaders == null ? "" : " headers=" + httpHeaders));
        } catch (Exception e) {
            Log.e(TAG, "prepare failed: " + e);
            showFatal("打不开视频流：" + e.getMessage());
        }
    }

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int state) {
            if (state == Player.STATE_READY) {
                if (prepared) {
                    return;
                }
                prepared = true;
                ended = false;
                spinner.setVisibility(View.GONE);
                durationSec = (int) Math.max(1, mp.getDuration() / 1000);
                bar.setMax(durationSec);
                tvDur.setText(fmt(durationSec));
                if (pendingSeek > 0) {
                    mp.seekTo(pendingSeek * 1000L);
                    pendingSeek = -1;
                }
                applySpeed(speed);
                mp.play();
                wantPlaying = true;
                pausedByLifecycle = false;

                if (pauseWhenReady) {
                    pauseWhenReady = false;
                    mp.pause();
                    wantPlaying = false;
                }
                updatePlayIcon();
                refreshVideoInfoOverlay();

                syncAudioFromPlayer();
                scheduleHide();
                maybeSkipOpening();
                startOverlays();
            } else if (state == Player.STATE_ENDED) {
                Log.i(TAG, "onCompletion inBackground=" + inBackground + " ended=" + ended);
                onPlaybackCompleted();
            } else if (state == Player.STATE_BUFFERING) {
                if (prepared && !inBackground) {
                    spinner.setVisibility(View.VISIBLE);
                }
            }
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            if (isPlaying) {
                spinner.setVisibility(View.GONE);
            }
            updatePlayIcon();
        }

        @Override
        public void onVideoSizeChanged(VideoSize size) {
            videoW = size.width;
            videoH = size.height;
            layoutVideo();
            refreshVideoInfoOverlay();
        }

        @Override
        public void onCues(com.google.android.exoplayer2.text.CueGroup cueGroup) {
            if (subtitleView == null) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (com.google.android.exoplayer2.text.Cue c : cueGroup.cues) {
                CharSequence t = c.text;
                if (t == null || t.length() == 0) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(t);
            }
            subtitleView.setLiveText(sb.toString());
        }

        @Override
        public void onPlayerError(PlaybackException e) {
            spinner.setVisibility(View.GONE);
            onPlaybackError(e);
        }
    };

    private void releasePlayer() {
        if (mp != null) {
            try {
                mp.stop();
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        prepared = false;
        wantPlaying = false;
        displayAttached = false;
    }

    private void resumeIfNeeded() {
        if (mp == null || !prepared || !surfaceReady || ended) {
            return;
        }
        if (!pausedByLifecycle || !wantPlaying) {
            return;
        }
        try {
            if (!mp.isPlaying()) {
                mp.play();
                applySpeed(speed);
            }
            if (danmuView != null && danmuView.getVisibility() == View.VISIBLE) {
                danmuView.seekToTime(mp.getCurrentPosition());
                danmuView.start();
            }
            pausedByLifecycle = false;
            updatePlayIcon();
        } catch (Exception e) {
            Log.w(TAG, "resume failed: " + e);
        }
    }

    private void layoutVideo() {
        if (videoW <= 0 || videoH <= 0 || root.getWidth() == 0) {
            return;
        }
        int sw = root.getWidth();
        int sh = root.getHeight();
        float vr = scaleMode >= 2 ? SCALE_RATIOS[scaleMode] : (float) videoW / videoH;
        float sr = (float) sw / sh;
        int w;
        int h;
        if (scaleMode == 1) {
            if (vr > sr) {
                h = sh;
                w = Math.round(sh * vr);
            } else {
                w = sw;
                h = Math.round(sw / vr);
            }
        } else {
            if (vr > sr) {
                w = sw;
                h = Math.round(sw / vr);
            } else {
                h = sh;
                w = Math.round(sh * vr);
            }
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER;
        surface.setLayoutParams(lp);
    }

    private void togglePlay() {
        if (mp == null || !prepared) {
            return;
        }

        if (wantPlaying && !pausedByLifecycle) {
            mp.pause();
            wantPlaying = false;
            recordPlayback(currentSec());
            if (danmuView != null) {
                danmuView.pause();
            }
        } else {
            if (ended) {
                ended = false;
                mp.seekTo(0);
            }
            mp.play();
            wantPlaying = true;
            pausedByLifecycle = false;
            applySpeed(speed);
            if (danmuView != null && danmuView.getVisibility() == View.VISIBLE) {
                danmuView.seekToTime(mp.getCurrentPosition());
                danmuView.start();
            }
        }
        updatePlayIcon();
        scheduleHide();
    }

    private void updatePlayIcon() {
        boolean playing = mp != null && prepared && wantPlaying && !ended && !pausedByLifecycle;
        tvPlay.setPlaying(playing);
    }

    private void seekTo(int sec) {
        if (mp == null || !prepared) {
            return;
        }
        int target = Math.max(0, sec);
        mp.seekTo(target * 1000);
        bar.setProgress(target);
        tvCur.setText(fmt(target));
        resetOverlays(target * 1000L);
        hideHint();
    }

    private void resetOverlays(long ms) {
        if (danmuView != null) {
            danmuView.seekToTime(ms);
        }
        if (subtitleView != null) {
            subtitleView.setTimeMs(ms);
        }
    }

    private void seekBy(int delta) {
        if (mp == null || !prepared) {
            return;
        }
        int target = Math.max(0, Math.min(Math.max(1, durationSec - 1), currentSec() + delta));
        mp.seekTo(target * 1000);
        bar.setProgress(target);
        tvCur.setText(fmt(target));
        showHint((delta > 0 ? "快进 " : "后退 ") + Math.abs(delta) + " 秒");
    }

    private int currentSec() {
        try {
            if (mp != null && prepared) {
                return (int) Math.max(0, mp.getCurrentPosition() / 1000);
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private void applySpeed(float s) {
        if (mp == null || !prepared) {
            return;
        }
        try {
            mp.setPlaybackParameters(new PlaybackParameters(s));
        } catch (Exception e) {
            Log.w(TAG, "setSpeed: " + e);
        }
        if (danmuView != null) {
            danmuView.setPlaybackSpeed(s);
        }
    }

    private void showSpeedMenu() {
        if (optionSheetOpen) {
            return;
        }
        ui.removeCallbacks(hideControls);

        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);
        setDanmuForSheet(true);
        optionSheetOpen = true;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setClickable(true);

        TextView h = new TextView(this);
        h.setText("倍速");
        h.setTextColor(Color.WHITE);
        h.setTextSize(20);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        box.addView(h, hlp);

        final int cols = 3;
        LinearLayout row = null;
        for (int i = 0; i < SPEEDS.length; i++) {
            int col = i % cols;
            if (col == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(8);
                box.addView(row, rlp);
            }
            row.addView(speedCard(i), cellParams(col < cols - 1, dp(44)));
            if (i == SPEEDS.length - 1) {
                for (int k = col + 1; k < cols; k++) {
                    row.addView(new View(this), cellParams(k < cols - 1, dp(44)));
                }
            }
        }

        optionPanel = box;
        optionDialog = showSideSheet(box, 0.39f, new Runnable() {
            @Override
            public void run() {
                optionSheetOpen = false;
                optionDialog = null;
                optionPanel = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private LinearLayout.LayoutParams cellParams(boolean gapRight, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, height, 1f);
        if (gapRight) {
            lp.rightMargin = dp(8);
        }
        return lp;
    }

    private int squareCellSide(int cols) {
        int gridW = panelWidth(0.39f) - dp(40);
        return Math.max(dp(36), (gridW - dp(8) * (cols - 1)) / cols);
    }

    private View speedCard(final int i) {
        final boolean on = Math.abs(SPEEDS[i] - speed) < 0.01f;

        TextView card = new TextView(this);
        card.setText(SPEED_LABELS[i]);
        card.setGravity(Gravity.CENTER);
        card.setTextSize(14);
        card.setTextColor(on ? 0xFF3D8BFF : 0xFFE9EDF3);

        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(on ? 0x143D8BFF : 0x0AFFFFFF);
        g.setStroke(Math.max(1, dp(1)), on ? 0xFF3D8BFF : 0x1AFFFFFF);
        card.setBackground(g);

        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speed = SPEEDS[i];
                if (tvSpeed != null) {
                    tvSpeed.setText(SPEED_LABELS[i]);
                }
                applySpeed(speed);
                closeOptionSheet();
            }
        });
        return card;
    }

    private void showCloudSheet() {
        if (cloudName.length() == 0 && cloudNick.length() == 0) {
            showHint("当前文件不在网盘上，没有可切换的播放方式");
            return;
        }
        ui.removeCallbacks(hideControls);

        removeCloudErrorView();

        setControlsVisible(false);

        setDanmuForSheet(true);
        cloudSheetOpen = true;

        FrameLayout panel = new FrameLayout(this);
        GradientDrawable panelBg = new GradientDrawable();

        panelBg.setColor(0xE2090A0C);
        panel.setBackground(panelBg);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);

        sheet.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView t = new TextView(this);
        t.setText("正在播放网盘文件");
        t.setTextColor(Color.WHITE);
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp(16);
        sheet.addView(t, tlp);

        LinearLayout acct = new LinearLayout(this);
        acct.setOrientation(LinearLayout.HORIZONTAL);
        acct.setGravity(Gravity.CENTER_VERTICAL);
        acct.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable acctBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF1D2C44, 0xFF1B2233});
        acctBg.setCornerRadius(dp(12));
        acct.setBackground(acctBg);

        TextView ava = new TextView(this);
        ava.setText(avatarLetter());
        ava.setTextColor(Color.WHITE);
        ava.setTextSize(15);
        ava.setTypeface(null, Typeface.BOLD);
        ava.setGravity(Gravity.CENTER);
        GradientDrawable avaBg = new GradientDrawable();
        avaBg.setShape(GradientDrawable.OVAL);
        avaBg.setColor(0xFF2F6DF6);
        ava.setBackground(avaBg);
        acct.addView(ava, new LinearLayout.LayoutParams(dp(32), dp(32)));

        LinearLayout who = new LinearLayout(this);
        who.setOrientation(LinearLayout.HORIZONTAL);
        who.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = dp(12);
        acct.addView(who, wlp);

        TextView nick = new TextView(this);
        nick.setText(cloudNick.length() > 0 ? cloudNick : cloudName);
        nick.setTextColor(Color.WHITE);
        nick.setTextSize(16);
        nick.setTypeface(null, Typeface.BOLD);
        who.addView(nick);

        if (cloudVip) {
            TextView tag = new TextView(this);
            tag.setText("SVIP");
            tag.setTextColor(0xFFE0B070);
            tag.setTextSize(11);
            tag.setGravity(Gravity.CENTER);
            tag.setPadding(dp(5), 0, dp(5), 0);
            GradientDrawable tagBg = new GradientDrawable();
            tagBg.setCornerRadius(dp(4));
            tagBg.setStroke(Math.max(1, dp(1)), 0xFFA9793F);
            tag.setBackground(tagBg);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.leftMargin = dp(6);
            who.addView(tag, glp);
        }

        if (cloudName.length() > 0) {
            TextView src = new TextView(this);
            src.setText(cloudName);
            src.setTextColor(0xFFA0A0A8);
            src.setTextSize(12);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.leftMargin = dp(8);
            who.addView(src, slp);
        }

        LinearLayout.LayoutParams acctLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acctLp.bottomMargin = dp(14);
        sheet.addView(acct, acctLp);

        TextView hint = new TextView(this);
        hint.setText("播放速度、画质等功能取决于网盘方规则。如遇播放异常，可尝试切换播放方式。");
        hint.setTextColor(0xFFA0A0A8);
        hint.setTextSize(12);
        hint.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        sheet.addView(hint, hlp);

        boolean canSwitch = altUrl.length() > 0;

        final Runnable close = new Runnable() {
            @Override
            public void run() {
                if (cloudSheetDialog != null) {
                    cloudSheetDialog.dismiss();
                }
            }
        };
        sheet.addView(optionCard("direct", "网盘直连播放", true, "速度较快、省流",
                "direct".equals(playMode), canSwitch, close));
        sheet.addView(optionCard("nas", "NAS 代理播放", false, "色调或音频异常时可尝试切换",
                "nas".equals(playMode), canSwitch, close));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(sheet, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cloudSheetDialog = showSideSheet(panel, 0.39f, new Runnable() {
            @Override
            public void run() {
                cloudSheetDialog = null;
                cloudSheetOpen = false;

                setControlsVisible(true);
                setDanmuForSheet(false);
            }
        });
    }

    private Dialog showSideSheet(final View panel, float ratio, final Runnable onDismiss) {
        final Dialog dlg = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        final int pw = panelWidth(ratio);

        FrameLayout host = new FrameLayout(this);
        View scrim = new View(this);
        scrim.setBackgroundColor(0x00000000);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                slideOutAndDismiss(dlg, panel, pw);
            }
        });
        host.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        panel.setClickable(true);

        panel.setTranslationX(0f);
        panel.setAlpha(1f);

        FrameLayout pager = new FrameLayout(this);
        pager.setClipChildren(true);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                pw, ViewGroup.LayoutParams.MATCH_PARENT);
        glp.gravity = Gravity.END;
        host.addView(pager, glp);
        pager.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dlg.setContentView(host);
        sheetHost = host;
        sheetPager = pager;
        rootSheetPanel = panel;

        dlg.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int code, android.view.KeyEvent ev) {
                if (code == android.view.KeyEvent.KEYCODE_BACK
                        && ev.getAction() == android.view.KeyEvent.ACTION_UP
                        && !sheetStack.isEmpty()) {
                    popSheetPanel();
                    return true;
                }
                return false;
            }
        });
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));

            w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN);
        }
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                sheetHost = null;
                sheetPager = null;
                rootSheetPanel = null;
                sheetStack.clear();
                sheetStackClose.clear();
                subTip = null;
                if (onDismiss != null) {
                    onDismiss.run();
                }
            }
        });
        dlg.show();

        Window w2 = dlg.getWindow();
        if (w2 != null) {
            w2.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w2.setGravity(Gravity.FILL);
        }

        pager.setTranslationX(pw);
        sheetClosing = false;
        pager.post(new Runnable() {
            @Override
            public void run() {
                pager.animate().translationX(0f).setDuration(200).start();
                pager.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!sheetClosing && dlg.isShowing()
                                && Math.abs(pager.getTranslationX()) > 1f) {
                            pager.setTranslationX(0f);
                        }
                    }
                }, 300);
            }
        });
        return dlg;
    }

    private void slideOutAndDismiss(final Dialog dlg, final View panel, int pw) {
        sheetClosing = true;

        final View mover = (panel != null && sheetPager != null && panel.getParent() == sheetPager)
                ? (View) sheetPager : panel;

        if (mover == panel) {
            int w = pw > 0 ? pw : (panel != null ? panel.getWidth() : 0);
            for (int i = sheetStack.size() - 1; i >= 0; i--) {
                View v = sheetStack.get(i);
                v.animate().translationX(w).setDuration(160).start();
            }
        }
        sheetStack.clear();
        sheetStackClose.clear();
        if (mover == null || !mover.isAttachedToWindow()) {
            dlg.dismiss();
            return;
        }
        int distance = pw > 0 ? pw : mover.getWidth();
        mover.animate().translationX(distance).setDuration(180)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        dlg.dismiss();
                    }
                }).start();

        mover.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (dlg.isShowing()) {
                    dlg.dismiss();
                }
            }
        }, 400);
    }

    private View optionCard(final String mode, String name, boolean rec, String desc,
                            boolean on, final boolean canSwitch, final Runnable close) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable cbg = new GradientDrawable();
        cbg.setCornerRadius(dp(12));

        cbg.setColor(on ? 0x123D8BFF : 0x05FFFFFF);
        cbg.setStroke(Math.max(1, dp(1)), on ? 0xFF3D8BFF : 0x1FFFFFFF);
        card.setBackground(cbg);

        RadioDot dot = new RadioDot(on);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(20), dp(20));
        dlp.topMargin = dp(2);
        card.addView(dot, dlp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = dp(12);
        card.addView(body, blp);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView nt = new TextView(this);
        nt.setText(name);
        nt.setTextColor(Color.WHITE);
        nt.setTextSize(15);
        nt.setTypeface(null, Typeface.BOLD);
        nameRow.addView(nt);
        if (rec) {
            TextView rc = new TextView(this);
            rc.setText("推荐");
            rc.setTextColor(0xFFDCDCE2);
            rc.setTextSize(11);
            rc.setGravity(Gravity.CENTER);
            rc.setPadding(dp(5), 0, dp(5), 0);
            GradientDrawable rbg = new GradientDrawable();
            rbg.setCornerRadius(dp(4));
            rbg.setColor(0x29FFFFFF);
            rc.setBackground(rbg);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.leftMargin = dp(8);
            nameRow.addView(rc, rlp);
        }
        body.addView(nameRow);

        TextView dt = new TextView(this);
        dt.setText(desc);
        dt.setTextColor(0xFFA0A0A8);
        dt.setTextSize(12);
        LinearLayout.LayoutParams dtlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtlp.topMargin = dp(4);
        body.addView(dt, dtlp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(12);
        card.setLayoutParams(cardLp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                close.run();
                if (!canSwitch) {
                    showHint("没有另一条播放地址，无法切换");
                    return;
                }
                switchPlayMode(mode);
            }
        });
        return card;
    }

    private void switchPlayMode(String mode) {
        if (mode.equals(playMode)) {
            return;
        }
        if (altUrl.length() == 0) {
            showHint("没有另一条播放地址，无法切换");
            return;
        }
        String cur = overrideUrl != null && overrideUrl.length() > 0 ? overrideUrl : playUrl;
        int pos = 0;
        if (mp != null) {
            try {
                pos = (int) (mp.getCurrentPosition() / 1000L);
            } catch (Exception ignored) {
            }
        }
        String target = altUrl;
        altUrl = cur;
        playMode = mode;
        showHint("正在切换到" + ("direct".equals(mode) ? "网盘直连" : "NAS 代理") + "…");
        restartWith(target, pos);
    }

    private class RadioDot extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean on;

        RadioDot(boolean on) {
            super(PlayerActivity.this);
            this.on = on;
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            if (s <= 0) {
                return;
            }
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            if (on) {
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(0xFF3D8BFF);
                c.drawCircle(cx, cy, s / 2f, p);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setColor(Color.WHITE);
                p.setStrokeWidth(Math.max(1.5f, s * 0.12f));
                path.reset();
                path.moveTo(cx - s * 0.20f, cy + s * 0.01f);
                path.lineTo(cx - s * 0.05f, cy + s * 0.16f);
                path.lineTo(cx + s * 0.22f, cy - s * 0.18f);
                c.drawPath(path, p);
            } else {
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setColor(0xFF5A5A63);
                p.setStrokeWidth(Math.max(1.5f, s * 0.10f));
                c.drawCircle(cx, cy, s / 2f - p.getStrokeWidth() / 2f, p);
            }
        }
    }

    private void showMoreMenu() {
        showAdvancedSettings();
    }

    private void showAdvancedSettings() {
        if (sheetPager != null) {
            advancedPanel = buildAdvancedPanel();
            pushSheetPanel(advancedPanel);
            return;
        }
        ui.removeCallbacks(hideControls);
        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);
        setDanmuForSheet(true);

        advancedPanel = buildAdvancedPanel();
        advancedDialog = showSideSheet(advancedPanel, 0.39f, new Runnable() {
            @Override
            public void run() {
                advancedDialog = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private LinearLayout buildAdvancedPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();

        bg.setColor(0xE2090A0C);
        box.setBackground(bg);
        box.setPadding(dp(20), dp(12), dp(20), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(4), 0, dp(8));

        IconButton back = new IconButton(IconButton.BACK, 0.42f);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                advancedBackToSettings();
            }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(30), dp(30)));

        TextView t = new TextView(this);
        t.setText("高级设置");
        t.setTextColor(Color.WHITE);
        t.setTextSize(19);
        t.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(8);
        head.addView(t, tlp);
        box.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body.addView(advGroup("解码方式"));
        body.addView(buildDecoderCards());

        swVideoInfo = newSwitch(videoInfo, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                videoInfo = checked;
                playerPrefs().edit().putBoolean(K_VIDEO_INFO, checked).apply();
                if (checked) {
                    showVideoInfoOverlay();
                } else {
                    hideVideoInfoOverlay();
                }
            }
        });

        body.addView(advSwitchRow("显示视频详细信息", swVideoInfo));

        return box;
    }

    private TextView advGroup(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFF8A93A0);
        t.setTextSize(12.5f);
        t.setPadding(0, dp(12), 0, dp(2));
        return t;
    }

    private View buildDecoderCards() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));

        decCardHard = decoderCard("硬解码", "效率高、功耗低，推荐", 0);
        decCardSoft = decoderCard("软解码", "兼容更多视频格式", 1);

        row.addView(decCardHard, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View gap = new View(this);
        row.addView(gap, new LinearLayout.LayoutParams(dp(10), dp(1)));
        row.addView(decCardSoft, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        paintDecoderCards();
        return row;
    }

    private LinearLayout decoderCard(String name, String desc, final int mode) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(8), dp(13), dp(8), dp(13));
        card.setMinimumHeight(dp(74));
        card.setClickable(true);

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title, wrap());

        TextView sub = new TextView(this);
        sub.setText(desc);
        sub.setTextSize(11.5f);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(6);
        card.addView(sub, slp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseDecoder(mode);
            }
        });

        if (mode == 0) {
            decTitleHard = title;
            decDescHard = sub;
        } else {
            decTitleSoft = title;
            decDescSoft = sub;
        }
        return card;
    }

    private void paintDecoderCards() {
        paintDecoderCard(decCardHard, decTitleHard, decDescHard, decoderMode == 0);
        paintDecoderCard(decCardSoft, decTitleSoft, decDescSoft, decoderMode == 1);
    }

    private void paintDecoderCard(LinearLayout card, TextView title, TextView desc, boolean on) {
        if (card == null) {
            return;
        }
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));

        g.setColor(on ? 0x1A3D8BFF : 0x0DFFFFFF);
        g.setStroke(Math.max(1, dp(1)), on ? 0xFF3D8BFF : 0x1FFFFFFF);
        card.setBackground(g);
        if (title != null) {
            title.setTextColor(on ? 0xFF5B9BFF : 0xFFFFFFFF);
        }
        if (desc != null) {
            desc.setTextColor(on ? 0xFFE9EDF3 : 0xFF9AA4B2);
        }
    }

    private void chooseDecoder(int mode) {
        if (mode == decoderMode) {
            return;
        }
        decoderMode = mode;
        playerPrefs().edit().putInt(K_DECODER, mode).apply();
        paintDecoderCards();
        if (mp == null) {
            return;
        }
        int pos = (int) Math.max(0, mp.getCurrentPosition() / 1000);
        pauseWhenReady = !mp.isPlaying();
        restartWith(fullUrl(), pos);
        refreshVideoInfoOverlay();
    }

    private View advSwitchRow(String label, View sw) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(16), 0, dp(16));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(0xFFE9EDF3);
        l.setTextSize(15);
        row.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sw, wrap());
        return row;
    }

    private void showVideoInfoOverlay() {
        if (videoInfoOverlay == null) {
            videoInfoOverlay = buildVideoInfoOverlay();
            root.addView(videoInfoOverlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        videoInfoOverlay.setVisibility(View.VISIBLE);
        refreshVideoInfoOverlay();
        ui.removeCallbacks(infoTick);
        ui.postDelayed(infoTick, 1000);
    }

    private void hideVideoInfoOverlay() {
        ui.removeCallbacks(infoTick);
        if (videoInfoOverlay != null) {
            videoInfoOverlay.setVisibility(View.GONE);
        }
    }

    private final Runnable infoTick = new Runnable() {
        @Override
        public void run() {
            if (videoInfoOverlay == null || videoInfoOverlay.getVisibility() != View.VISIBLE) {
                return;
            }
            if (tvInfoBuffer != null) {
                tvInfoBuffer.setText("缓冲时长：" + bufferedSeconds() + " s");
            }
            if (tvInfoFps != null) {
                tvInfoFps.setText("帧率：" + fpsText());
            }
            ui.postDelayed(this, 1000);
        }
    };

    private long bufferedSeconds() {
        if (mp == null) {
            return 0;
        }
        return Math.max(0, mp.getBufferedPosition() - mp.getCurrentPosition()) / 1000;
    }

    private String fpsText() {
        float fps = currentFps(mp == null ? null : mp.getVideoFormat());
        return fps > 0 ? Math.round(fps) + " fps" : "测量中…";
    }

    private void closeVideoInfoOverlay() {
        hideVideoInfoOverlay();
        videoInfo = false;
        playerPrefs().edit().putBoolean(K_VIDEO_INFO, false).apply();
        if (swVideoInfo != null && swVideoInfo.isChecked()) {
            swVideoInfo.setChecked(false);
        }
    }

    private FrameLayout buildVideoInfoOverlay() {
        FrameLayout overlay = new FrameLayout(this);

        overlay.setBackgroundColor(0x00000000);
        overlay.setClickable(true);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeVideoInfoOverlay();
            }
        });

        FrameLayout card = new FrameLayout(this);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xC412161C);
        cardBg.setCornerRadius(dp(12));
        card.setBackground(cardBg);
        card.setClickable(true);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(0, 0);
        cardLp.gravity = Gravity.TOP | Gravity.START;
        overlay.addView(card, cardLp);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setId(VIDEO_INFO_BODY_ID);
        sv.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextColor(0xFFD6DCE6);
        close.setTextSize(18);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeVideoInfoOverlay();
            }
        });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(40), dp(40));
        clp.gravity = Gravity.TOP | Gravity.END;
        clp.topMargin = dp(8);
        clp.rightMargin = dp(8);
        card.addView(close, clp);
        return overlay;
    }

    private void layoutInfoCard() {
        if (videoInfoOverlay == null || videoInfoOverlay.getChildCount() == 0) {
            return;
        }
        View card = videoInfoOverlay.getChildAt(0);
        ViewGroup.LayoutParams raw = card.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int w = (int) (sw * 0.47f);
        int h = (int) (sh * 0.87f);
        int left = (int) (sw * 0.078f);
        int top = (int) (sh * 0.049f);
        if (lp.width == w && lp.height == h && lp.leftMargin == left && lp.topMargin == top) {
            return;
        }
        lp.width = w;
        lp.height = h;
        lp.leftMargin = left;
        lp.topMargin = top;
        card.setLayoutParams(lp);
    }

    private void refreshVideoInfoOverlay() {
        if (videoInfoOverlay == null || videoInfoOverlay.getVisibility() != View.VISIBLE) {
            return;
        }
        View v = videoInfoOverlay.findViewById(VIDEO_INFO_BODY_ID);
        if (!(v instanceof LinearLayout)) {
            return;
        }
        LinearLayout body = (LinearLayout) v;
        layoutInfoCard();

        ScrollView sv = null;
        if (videoInfoOverlay.getChildCount() > 0) {
            View card = videoInfoOverlay.getChildAt(0);
            if (card instanceof ViewGroup && ((ViewGroup) card).getChildCount() > 0
                    && ((ViewGroup) card).getChildAt(0) instanceof ScrollView) {
                sv = (ScrollView) ((ViewGroup) card).getChildAt(0);
            }
        }
        int keepScrollY = sv == null ? 0 : sv.getScrollY();
        body.removeAllViews();

        tvInfoBuffer = null;
        tvInfoFps = null;
        body.setPadding(dp(22), dp(16), dp(22), dp(18));

        TextView type = new TextView(this);
        type.setText("播放类型：" + playTypeLabel());
        type.setTextColor(Color.WHITE);
        type.setTextSize(13.5f);
        type.setPadding(0, 0, dp(40), 0);
        body.addView(type);

        body.addView(infoTitle("播放信息"));
        tvInfoBuffer = infoLine("缓冲时长", bufferedSeconds() + " s");
        body.addView(tvInfoBuffer);
        if (videoW > 0 && videoH > 0) {
            body.addView(infoLine("分辨率", videoW + " x " + videoH));
        }

        addInfoLine(body, "码率", bitrateLabel(totalBitrate()));
        probeTotalBytes();

        String container = containerLabel();
        boolean hasSize = probedTotalBytes > 0;
        if (container.length() > 0 || hasSize) {
            body.addView(infoTitle("媒体源信息"));
            addInfoLine(body, "封装容器", container);
            if (hasSize) {
                body.addView(infoLine("文件大小", sizeLabel(probedTotalBytes)));
            }
        }

        Format vf = mp == null ? null : mp.getVideoFormat();
        Format af = mp == null ? null : mp.getAudioFormat();
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cols.addView(videoColumn(vf), colLp);
        LinearLayout.LayoutParams colLp2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp2.leftMargin = dp(16);
        cols.addView(audioColumn(af), colLp2);
        body.addView(cols);

        if (sv != null && keepScrollY > 0) {
            sv.scrollTo(0, keepScrollY);
        }
    }

    private LinearLayout videoColumn(Format f) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(infoTitle("视频"));
        if (f == null) {
            col.addView(infoLine("状态", "读取中"));
            return col;
        }
        col.addView(infoLine("编码解码器", codecLabel(f.sampleMimeType)));
        if (f.colorInfo != null) {
            col.addView(infoLine("动态范围", hdrLabel(f.colorInfo.colorTransfer)));
        }
        if (f.width > 0 && f.height > 0) {
            col.addView(infoLine("分辨率", f.width + " x " + f.height));
        }
        addInfoLine(col, "码率", bitrateLabel(formatBitrate(f)));

        tvInfoFps = infoLine("帧率", fpsText());
        col.addView(tvInfoFps);
        addInfoLine(col, "位深", bitDepthLabel(f));
        return col;
    }

    private LinearLayout audioColumn(Format f) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(infoTitle("音频"));
        if (f == null) {
            col.addView(infoLine("状态", "无音轨"));
            return col;
        }
        col.addView(infoLine("编解码器", codecLabel(f.sampleMimeType)));
        if (f.channelCount > 0) {
            col.addView(infoLine("声道", String.valueOf(f.channelCount)));
        }
        addInfoLine(col, "码率", bitrateLabel(formatBitrate(f)));
        if (f.sampleRate > 0) {
            col.addView(infoLine("采样率", f.sampleRate + " Hz"));
        }
        return col;
    }

    private static String sizeLabel(long bytes) {
        if (bytes <= 0) {
            return "";
        }
        double gb = bytes / 1073741824.0;
        if (gb >= 1) {
            return String.format(java.util.Locale.US, "%.2f GB", gb);
        }
        double mb = bytes / 1048576.0;
        if (mb >= 1) {
            return String.format(java.util.Locale.US, "%.0f MB", mb);
        }
        return String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0);
    }

    private TextView infoTitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(12), 0, dp(3));
        return t;
    }

    private TextView infoLine(String label, String value) {
        TextView t = new TextView(this);
        t.setText(label + "：" + value);
        t.setTextColor(0xFFDCE2EA);
        t.setTextSize(12.5f);
        t.setPadding(0, dp(2), 0, 0);
        return t;
    }

    private void addInfoLine(LinearLayout parent, String label, String value) {
        if (value == null || value.length() == 0 || "未知".equals(value)) {
            return;
        }
        parent.addView(infoLine(label, value));
    }

    private String playTypeLabel() {
        String mode;
        if (!cloudLinks.isEmpty()) {
            mode = "nas".equals(playMode) ? "网盘转码播放" : "网盘直连播放";
        } else if ("nas".equals(playMode)) {
            mode = "NAS 代理播放";
        } else {
            mode = "NAS 直连播放";
        }
        return mode + "（" + (decoderMode == 1 ? "客户端软解码" : "客户端硬解码") + "）";
    }

    private int videoBitrate() {
        if (mp == null) {
            return 0;
        }
        Format f = mp.getVideoFormat();
        return formatBitrate(f);
    }

    private static int formatBitrate(Format f) {
        if (f == null) {
            return 0;
        }
        if (f.bitrate > 0) {
            return f.bitrate;
        }
        if (f.averageBitrate > 0) {
            return f.averageBitrate;
        }
        if (f.peakBitrate > 0) {
            return f.peakBitrate;
        }
        return 0;
    }

    private int totalBitrate() {
        if (probedTotalBytes > 0 && durationSec > 0) {
            return (int) Math.min(Integer.MAX_VALUE, probedTotalBytes * 8 / durationSec);
        }
        int v = videoBitrate();
        if (v > 0) {
            return v;
        }
        return 0;
    }

    private void probeTotalBytes() {
        if (probingTotalBytes || probedTotalBytes >= 0) {
            return;
        }
        final String src = fullUrl();
        if (src.length() == 0 || isHls(src)) {
            return;
        }
        probingTotalBytes = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                long len = -1;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(src).openConnection();
                    c.setRequestMethod("HEAD");
                    c.setConnectTimeout(6000);
                    c.setReadTimeout(6000);
                    applyHeaders(c);
                    len = c.getContentLength();
                    c.disconnect();
                } catch (Exception ignored) {
                }
                if (len <= 0) {
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(src).openConnection();
                        c.setRequestProperty("Range", "bytes=0-0");
                        c.setConnectTimeout(6000);
                        c.setReadTimeout(6000);
                        applyHeaders(c);
                        c.getResponseCode();
                        String cr = c.getHeaderField("Content-Range");
                        c.disconnect();
                        if (cr != null) {
                            int slash = cr.lastIndexOf('/');
                            if (slash > 0) {
                                len = Long.parseLong(cr.substring(slash + 1).trim());
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
                final long total = len;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        probedTotalBytes = total;
                        probingTotalBytes = false;
                        refreshVideoInfoOverlay();
                    }
                });
            }
        }, "fntv-probe-size").start();
    }

    private void applyHeaders(HttpURLConnection c) {
        if (httpHeaders == null) {
            return;
        }
        for (java.util.Map.Entry<String, String> e : httpHeaders.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                c.setRequestProperty(e.getKey(), e.getValue());
            }
        }
    }

    private static String bitDepthLabel(Format f) {
        if (f == null || f.codecs == null) {
            return "";
        }
        String c = f.codecs.toLowerCase(java.util.Locale.ROOT);
        try {
            if (c.startsWith("hvc1") || c.startsWith("hev1")) {
                String[] p = c.split("\\.");
                if (p.length >= 2) {
                    int profile = Integer.parseInt(p[1]);
                    if (profile == 2) {
                        return "10 bit";
                    }
                    if (profile == 1 || profile == 3) {
                        return "8 bit";
                    }
                }
            } else if (c.startsWith("avc1") || c.startsWith("avc3")) {
                if (c.length() >= 7) {
                    int profile = Integer.parseInt(c.substring(5, 7), 16);
                    if (profile == 110 || profile == 122) {
                        return "10 bit";
                    }
                    if (profile == 244) {
                        return "14 bit";
                    }
                    return "8 bit";
                }
            } else if (c.startsWith("av01")) {
                String[] p = c.split("\\.");
                if (p.length >= 4) {
                    return Integer.parseInt(p[3]) + " bit";
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private String bitrateLabel(int bps) {
        if (bps <= 0) {
            return "";
        }
        if (bps >= 1000000) {
            return String.format(java.util.Locale.US, "%.1f Mbps", bps / 1000000f);
        }
        return (bps / 1000) + " kbps";
    }

    private String codecLabel(String mime) {
        if (mime == null) {
            return "未知";
        }
        if (mime.contains("hevc") || mime.contains("h265")) {
            return "HEVC";
        }
        if (mime.contains("avc") || mime.contains("h264")) {
            return "H.264";
        }
        if (mime.contains("av01")) {
            return "AV1";
        }
        if (mime.contains("vp9")) {
            return "VP9";
        }
        if (mime.contains("vp8")) {
            return "VP8";
        }
        if (mime.contains("mp4a")) {
            return "AAC";
        }
        if (mime.contains("ac3") || mime.contains("eac3")) {
            return "AC3/EAC3";
        }
        if (mime.contains("dts")) {
            return "DTS";
        }
        if (mime.contains("truehd")) {
            return "TrueHD";
        }
        if (mime.contains("opus")) {
            return "Opus";
        }
        if (mime.contains("flac")) {
            return "FLAC";
        }
        return mime.substring(mime.indexOf('/') + 1).toUpperCase();
    }

    private String hdrLabel(int colorTransfer) {
        switch (colorTransfer) {
            case C.COLOR_TRANSFER_ST2084:
                return "HDR10 (PQ)";
            case C.COLOR_TRANSFER_HLG:
                return "HLG";
            case C.COLOR_TRANSFER_SDR:
                return "SDR";
            default:
                return "SDR";
        }
    }

    private String containerLabel() {
        String src = fullUrl();
        if (src == null) {
            return "";
        }
        if (isHls(src)) {
            return "HLS (m3u8)";
        }
        String byPath = containerOfPath(src);
        if (byPath.length() > 0) {
            return byPath;
        }

        int q = src.indexOf('?');
        if (q > 0) {
            String query = src.substring(q + 1);
            for (String part : query.split("&")) {
                if (part.startsWith("u=")) {
                    try {
                        String upstream = java.net.URLDecoder.decode(
                                part.substring(2), "UTF-8");
                        if (isHls(upstream)) {
                            return "HLS (m3u8)";
                        }
                        return containerOfPath(upstream);
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return "";
    }

    private static String containerOfPath(String url) {
        String s = url.toLowerCase(java.util.Locale.ROOT);
        int q = s.indexOf('?');
        if (q > 0) {
            s = s.substring(0, q);
        }
        if (s.endsWith(".mkv")) {
            return "MKV";
        }
        if (s.endsWith(".mp4")) {
            return "MP4";
        }
        if (s.endsWith(".ts")) {
            return "TS";
        }
        if (s.endsWith(".mov")) {
            return "MOV";
        }
        if (s.endsWith(".avi")) {
            return "AVI";
        }
        if (s.endsWith(".flv")) {
            return "FLV";
        }
        return "";
    }

    private void dismissAdvanced() {
        if (advancedPanel != null && sheetPager != null
                && advancedPanel.getParent() == sheetPager) {
            advancedPanel = null;
            popSheetPanel();
            return;
        }
        if (advancedDialog == null) {
            return;
        }
        Dialog d = advancedDialog;
        advancedDialog = null;
        slideOutAndDismiss(d, advancedPanel, panelWidth(0.39f));
    }

    private void advancedBackToSettings() {
        boolean pushed = advancedPanel != null && sheetPager != null
                && advancedPanel.getParent() == sheetPager;
        dismissAdvanced();
        if (pushed) {
            return;
        }
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                openSettings();
            }
        }, 210);
    }

    private void updateQualityLabel() {
        if (tvQuality == null) {
            return;
        }
        String s = curQuality == null || curQuality.length() == 0 ? "原画" : curQuality;
        int i = s.indexOf("  ");
        if (i > 0) {
            s = s.substring(0, i);
        }
        tvQuality.setText(s);
    }

    private void setQuality(String q) {
        curQuality = q;
        updateQualityLabel();
    }

    private String trackHint() {
        if (tracks == null) {
            return "（读取中…）";
        }
        if (tracks.audios.size() <= 1) {
            return "（1 条）";
        }
        return "（" + tracks.audios.size() + " 条）";
    }

    private void showJumpDialog() {
        final String[] items = {"-10 分钟", "-1 分钟", "+1 分钟", "+10 分钟", "回到开头"};
        new AlertDialog.Builder(this)
                .setTitle("跳转")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            seekBy(-600);
                        } else if (which == 1) {
                            seekBy(-60);
                        } else if (which == 2) {
                            seekBy(60);
                        } else if (which == 3) {
                            seekBy(600);
                        } else {
                            seekTo(0);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showPlayInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("标题：").append(title)
                .append("\n画面：").append(videoW > 0 ? videoW + " × " + videoH : "未知")
                .append("\n时长：").append(fmt(durationSec))
                .append("\n倍速：").append(tvSpeed.getText())
                .append("\n比例：").append(SCALE_LABELS[scaleMode])
                .append("\n方向：").append(autoRotate ? "横屏" : "竖屏")
                .append("\n画质：").append(curQuality == null ? "原画（直连）" : curQuality);

        if (tracks != null) {
            sb.append("\n\n音轨：").append(tracks.audios.size()).append(" 条");
            if (curAudio != null) {
                sb.append("，当前 ").append(curAudio.language.length() > 0 ? curAudio.language : curAudio.codecName);
            }
            sb.append("\n字幕：");
            if (curSubtitle != null) {
                sb.append(curSubtitle.title.length() > 0 ? curSubtitle.title : curSubtitle.language);
            } else if (tracks.subtitles.isEmpty()) {
                sb.append("无");
            } else {
                sb.append(tracks.subtitles.size()).append(" 条（未开启）");
            }
        } else {
            sb.append("\n\n音轨/字幕：读取中或不可用");
        }

        sb.append("\n弹幕：");
        if (danmuView == null || danmuView.getVisibility() != View.VISIBLE) {
            sb.append("已关闭");
        } else if (danmuView.loadedCount() == 0) {
            sb.append("未加载");
        } else {
            sb.append(danmuView.loadedCount()).append(" 条");
        }
        if (castDevice.length() > 0) {
            sb.append("\n投屏：").append(castDevice);
        }
        sb.append("\n\n解码由系统 MediaPlayer 负责。");

        new AlertDialog.Builder(this)
                .setTitle("播放信息")
                .setMessage(sb.toString())
                .setPositiveButton("知道了", null)
                .show();
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) {
            Toast.makeText(this, "系统版本过低，不支持画中画", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
            if (videoW > 0 && videoH > 0) {
                b.setAspectRatio(new Rational(videoW, videoH));
            }
            enterPictureInPictureMode(b.build());
        } catch (Exception e) {
            Toast.makeText(this, "进入画中画失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void askTranscode() {
        new AlertDialog.Builder(this)
                .setTitle("转码播放")
                .setMessage("让 NAS 把视频转成 H.264/AAC 再播。\n\n"
                        + "适合系统解码器解不了的片源（HEVC 10bit / AV1 / DTS 音轨）。"
                        + "会占用服务器 CPU，画质会有损失。")
                .setPositiveButton("开始转码", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Intent r = new Intent();
                        r.putExtra("transcode", true);
                        r.putExtra("position", currentSec());
                        setResult(RESULT_OK, r);
                        finishPlayer("transcode");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void startOverlays() {
        if (danmuManager == null) {
            danmuManager = new DanmuManager(this);
        }
        if (danmuView != null && danmuView.getVisibility() == View.VISIBLE) {
            danmuView.setPlaybackSpeed(speed);
            danmuView.start();
            danmuView.seekToTime(currentMs());
        }
        if (port > 0 && itemGuid.length() > 0) {
            loadTracks();

            loadEpisodes(null);
        } else if (DanmuManager.enabled(this)) {
            loadDanmu(false);
        }
    }

    private int currentMs() {
        try {
            if (mp != null && prepared) {
                return (int) mp.getCurrentPosition();
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private void showQualityMenu() {
        if (!cloudLinks.isEmpty()) {
            showCloudQualityMenu();
            return;
        }
        if (port <= 0 || mediaGuid.length() == 0) {
            showHint("缺少媒体信息，没法切画质");
            return;
        }
        showHint("正在获取画质列表…");
        final String proxy = "http://127.0.0.1:" + port;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Tracks.Quality> list = new ArrayList<Tracks.Quality>();
                String errTmp = null;
                try {
                    list.addAll(Tracks.qualities(proxy, mediaGuid));
                } catch (Exception e) {
                    errTmp = e.getMessage();
                }
                final String err = errTmp;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        hideHint();
                        if (list.isEmpty()) {
                            showProblem("服务端没返回可用画质" + (err != null ? "：" + err : "")
                                    + "\n\n当前仍是原画直连播放。");
                            return;
                        }

                        final String[] names = new String[list.size() + 1];
                        int sel = curQuality == null ? 0 : -1;
                        names[0] = "原画";
                        for (int i = 0; i < list.size(); i++) {
                            names[i + 1] = qualityCardName(list.get(i), names, i + 1);
                            if (curQuality != null && curQuality.equals(list.get(i).label())) {
                                sel = i + 1;
                            }
                        }
                        showQualityPanel("视频质量", names, sel, new OnQualityPick() {
                            @Override
                            public void onPick(int which) {
                                if (which == 0) {
                                    if (curQuality == null) {
                                        return;
                                    }
                                    setQuality(null);
                                    restartWith(playUrl, currentSec());
                                } else {
                                    applyQuality(list.get(which - 1));
                                }
                            }
                        });
                    }
                });
            }
        }, "fntv-quality").start();
    }

    private void showCloudQualityMenu() {
        final String cur = absUrl(overrideUrl != null && overrideUrl.length() > 0 ? overrideUrl : playUrl);
        String[] names = new String[cloudLinks.size()];
        int sel = -1;
        for (int i = 0; i < cloudLinks.size(); i++) {
            CloudLink l = cloudLinks.get(i);
            names[i] = l.name;
            if (absUrl(l.url).equals(cur)) {
                sel = i;
                setQuality(l.name);
            }
        }
        showQualityPanel("视频质量", names, sel, new OnQualityPick() {
            @Override
            public void onPick(int which) {
                CloudLink l = cloudLinks.get(which);
                String target = absUrl(l.url);
                if (target.equals(cur)) {
                    return;
                }

                if (!"direct".equals(playMode)) {
                    altUrl = cur;
                    playMode = "direct";
                }
                setQuality(l.name);
                showHint("正在切换到 " + l.name + "…");
                restartWith(target, currentSec());
            }
        });
    }

    private void showQualityPanel(String title, final String[] names, int selected,
                                  final OnQualityPick cb) {
        if (names == null || names.length == 0) {
            return;
        }
        ui.removeCallbacks(hideControls);

        removeCloudErrorView();

        setControlsVisible(false);

        setDanmuForSheet(true);
        qualitySheetOpen = true;

        FrameLayout panel = new FrameLayout(this);
        GradientDrawable panelBg = new GradientDrawable();

        panelBg.setColor(0xE2090A0C);
        panel.setBackground(panelBg);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp(14);
        sheet.addView(t, tlp);

        final int perRow = 3;
        for (int r = 0; r * perRow < names.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) {
                rlp.topMargin = dp(8);
            }
            for (int c = 0; c < perRow; c++) {
                final int idx = r * perRow + c;
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(52), 1f);
                if (c > 0) {
                    clp.leftMargin = dp(8);
                }
                if (idx >= names.length) {
                    row.addView(new View(this), clp);
                    continue;
                }
                TextView card = qualityCard(names[idx], idx == selected);
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (qualityDialog != null) {
                            qualityDialog.dismiss();
                        }
                        cb.onPick(idx);
                    }
                });
                row.addView(card, clp);
            }
            sheet.addView(row, rlp);
        }

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(sheet, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        qualityDialog = showSideSheet(panel, 0.39f, new Runnable() {
            @Override
            public void run() {
                qualityDialog = null;
                qualitySheetOpen = false;
                setControlsVisible(true);
                setDanmuForSheet(false);
            }
        });
    }

    private TextView qualityCard(String name, boolean on) {
        TextView card = new TextView(this);
        card.setText(name);
        card.setTextSize(13);
        card.setSingleLine(true);
        card.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(8), 0, dp(8), 0);
        card.setTextColor(on ? 0xFF3D8BFF : Color.WHITE);
        if (on) {
            card.setTypeface(null, Typeface.BOLD);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(on ? 0x123D8BFF : 0x0DFFFFFF);
        bg.setStroke(Math.max(1, dp(on ? 2 : 1)), on ? 0xFF3D8BFF : 0x26FFFFFF);
        card.setBackground(bg);
        return card;
    }

    private String qualityCardName(Tracks.Quality q, String[] used, int usedCount) {
        String res = q.resolution.length() > 0
                ? q.resolution.toUpperCase(java.util.Locale.ROOT) : "未知";
        boolean dup = false;
        for (int i = 0; i < usedCount; i++) {
            if (res.equals(used[i])) {
                dup = true;
                break;
            }
        }
        if (dup && q.bitrate > 0) {
            return res + " " + Math.round(q.bitrate / 1000000f) + "M";
        }
        return res;
    }

    private void applyQuality(final Tracks.Quality q) {        final int pos = currentSec();
        final String proxy = "http://127.0.0.1:" + port;
        showHint("正在切换到 " + q.label() + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String link = Tracks.requestStream(proxy, mediaGuid, tracks, curAudio,
                            "", q.resolution, q.bitrate, pos);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            setQuality(q.label());
                            restartWith(toProxyUrl(link), pos);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            hideHint();
                            showProblem("切换画质失败：" + e.getMessage());
                        }
                    });
                }
            }
        }, "fntv-quality-sw").start();
    }

    private void loadTracks() {
        final String proxy = "http://127.0.0.1:" + port;
        new Thread(new Runnable() {
            @Override
            public void run() {
                Tracks.Info info = null;
                try {
                    info = Tracks.fetch(proxy, itemGuid);
                } catch (Exception e) {
                    Log.w(TAG, "loadTracks: " + e);
                }
                final Tracks.Info got = info;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (got != null) {
                            tracks = got;
                            Log.i(TAG, "tracks: audio=" + got.audios.size()
                                    + " subtitle=" + got.subtitles.size()
                                    + " file=" + got.fileName);

                            syncAudioFromPlayer();
                        }

                        if (DanmuManager.enabled(PlayerActivity.this)) {
                            loadDanmu(false);
                        }
                    }
                });
            }
        }, "fntv-tracks").start();
    }

    private static class SheetOption {
        final String label;

        final String sub;
        final boolean on;
        final Runnable action;

        SheetOption(String label, boolean on, Runnable action) {
            this(label, null, on, action);
        }

        SheetOption(String label, String sub, boolean on, Runnable action) {
            this.label = label;
            this.sub = sub;
            this.on = on;
            this.action = action;
        }

        boolean twoLine() {
            return sub != null && sub.length() > 0;
        }
    }

    private void showOptionSheet(final String title, List<SheetOption> opts) {
        if (optionSheetOpen) {
            return;
        }
        ui.removeCallbacks(hideControls);

        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);
        setDanmuForSheet(true);
        optionSheetOpen = true;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setClickable(true);

        TextView h = new TextView(this);
        h.setText(title);
        h.setTextColor(Color.WHITE);
        h.setTextSize(20);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        box.addView(h, hlp);

        for (int i = 0; i < opts.size(); i++) {
            box.addView(optionRow(opts.get(i)));
        }

        optionPanel = box;

        if (sheetPager != null) {
            pushSheetPanel(box, new Runnable() {
                @Override
                public void run() {
                    optionSheetOpen = false;
                    optionPanel = null;
                }
            });
            return;
        }
        optionDialog = showSideSheet(box, 0.39f, new Runnable() {
            @Override
            public void run() {
                optionSheetOpen = false;
                optionDialog = null;
                optionPanel = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private void closeOptionSheet() {
        if (optionDialog == null) {
            return;
        }

        View top = sheetStack.isEmpty()
                ? optionPanel
                : sheetStack.get(sheetStack.size() - 1);
        slideOutAndDismiss(optionDialog, top != null ? top : rootSheetPanel,
                panelWidth(0.39f));
    }

    private View optionRow(final SheetOption o) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), 0, dp(14), 0);

        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));

        g.setColor(o.on ? 0x143D8BFF : 0x08FFFFFF);
        g.setStroke(Math.max(1, dp(1)), o.on ? 0xFF3D8BFF : 0x1AFFFFFF);
        card.setBackground(g);

        TextView dot = new TextView(this);
        dot.setGravity(Gravity.CENTER);
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        if (o.on) {
            dg.setColor(0xFF3D8BFF);
            dot.setText("✓");
            dot.setTextSize(11);
            dot.setTextColor(Color.WHITE);
        } else {
            dg.setColor(0x00000000);
            dg.setStroke(Math.max(2, dp(1) * 3 / 2), 0xFF8D95A0);
        }
        dot.setBackground(dg);
        card.addView(dot, new LinearLayout.LayoutParams(dp(20), dp(20)));

        if (o.twoLine()) {
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);

            TextView label = new TextView(this);
            label.setText(o.label);
            label.setTextSize(14);
            label.setTextColor(o.on ? 0xFF3D8BFF : 0xFFE9EDF3);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            body.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView sub = new TextView(this);
            sub.setText(o.sub);
            sub.setTextSize(11);
            sub.setTextColor(o.on ? 0xCC3D8BFF : 0xFF8B939F);
            sub.setMaxLines(1);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(3);
            body.addView(sub, slp);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            blp.leftMargin = dp(12);
            card.addView(body, blp);
        } else {
            TextView label = new TextView(this);
            label.setText(o.label);
            label.setTextSize(14);

            label.setTextColor(o.on ? 0xFF3D8BFF : 0xFFE9EDF3);
            label.setMaxLines(2);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            llp.leftMargin = dp(12);
            card.addView(label, llp);
        }

        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeOptionSheet();
                if (o.action != null) {
                    o.action.run();
                }
            }
        });

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, o.twoLine() ? dp(64) : dp(56));
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);
        return card;
    }

    private static String audioLabel(Tracks.AudioTrack t) {
        String ch;
        if (t.channels == 1) {
            ch = "单声道";
        } else if (t.channels == 2) {
            ch = "立体声";
        } else if (t.channels == 6) {
            ch = "5.1";
        } else if (t.channels == 8) {
            ch = "7.1";
        } else if (t.channels > 0) {
            ch = t.channels + " 声道";
        } else {
            ch = "未知声道";
        }

        String lang = t.language.length() > 0 ? Tracks.prettyLang(t.language) : "其他";
        String codec = codecDisplay(t.codecName);
        if (t.channels == 2) {
            codec = codec + " 2.0";
        }
        return ch + "：" + lang + "：" + codec;
    }

    private static String codecDisplay(String codec) {
        String c = codec == null ? "" : codec.toLowerCase();
        if (c.length() == 0) {
            return "未知编码";
        }
        if (c.equals("eac3")) {
            return "DDP";
        }
        if (c.equals("ac3")) {
            return "DD";
        }
        if (c.equals("truehd")) {
            return "TrueHD";
        }
        return codec.toUpperCase();
    }

    private void showAudioMenu() {
        if (tracks == null) {
            showHint("正在读取音轨信息…");
            loadTracks();
            return;
        }
        if (tracks.audios.isEmpty()) {
            showHint("这个文件只有一条音轨，或者服务端没返回音轨列表");
            return;
        }

        if (curAudio == null) {
            curAudio = playingAudio();
        }
        int sel = -1;
        for (int i = 0; i < tracks.audios.size(); i++) {
            if (curAudio != null && curAudio.guid.equals(tracks.audios.get(i).guid)) {
                sel = i;
                break;
            }
        }
        if (sel < 0) {
            for (int i = 0; i < tracks.audios.size(); i++) {
                if (tracks.audios.get(i).isDefault) {
                    sel = i;
                    break;
                }
            }
        }
        if (sel < 0) {
            sel = 0;
        }
        List<SheetOption> opts = new ArrayList<SheetOption>();
        for (int i = 0; i < tracks.audios.size(); i++) {
            final Tracks.AudioTrack t = tracks.audios.get(i);
            final boolean on = i == sel;
            opts.add(new SheetOption(audioLabel(t), on, new Runnable() {
                @Override
                public void run() {
                    if (on) {
                        return;
                    }
                    switchAudio(t);
                }
            }));
        }
        showOptionSheet("音频", opts);
    }

    private void switchAudio(final Tracks.AudioTrack t) {
        Log.i("FnTvPlayer", "switchAudio: " + audioLabel(t)
                + " index=" + (tracks == null ? -1 : tracks.audios.indexOf(t)));
        if (curAudio != null && curAudio.guid.equals(t.guid)) {
            showHint("已经在放这条音轨了");
            return;
        }
        if (switchAudioLocal(t)) {
            return;
        }

        if (!cloudLinks.isEmpty() && "direct".equals(playMode)) {
            Log.i("FnTvPlayer", "switchAudio: 网盘直连的流里没有这条音轨，切不了");
            showHint("网盘直连的流里没有这条音轨");
            return;
        }

        Log.i("FnTvPlayer", "switchAudio: 本地找不到对应轨，退回服务端出流");
        applyTrackChange(t, "", "音轨 " + codecDisplay(t.codecName));
    }

    private void syncAudioFromPlayer() {
        Tracks.AudioTrack t = playingAudio();
        if (t != null) {
            curAudio = t;
        }
        updateTrackLabels();
    }

    private Tracks.AudioTrack playingAudio() {
        if (mp == null || tracks == null) {
            return null;
        }
        try {
            TrackGroupArray arr = mp.getCurrentTrackGroups();
            for (int g = 0; g < arr.length; g++) {
                TrackGroup grp = arr.get(g);
                for (int i = 0; i < grp.length; i++) {
                    Format f = grp.getFormat(i);
                    if (f.sampleMimeType == null || !f.sampleMimeType.startsWith("audio/")) {
                        continue;
                    }
                    for (int k = 0; k < tracks.audios.size(); k++) {
                        if (sameAudio(f, tracks.audios.get(k))) {
                            return tracks.audios.get(k);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w("FnTvPlayer", "读当前音轨失败: " + e);
        }
        return null;
    }

    private boolean switchAudioLocal(Tracks.AudioTrack t) {
        if (mp == null || tracks == null || t == null) {
            return false;
        }
        if (!(mp.getTrackSelector() instanceof MappingTrackSelector)) {
            return false;
        }
        MappingTrackSelector sel = (MappingTrackSelector) mp.getTrackSelector();
        MappingTrackSelector.MappedTrackInfo map = sel.getCurrentMappedTrackInfo();
        if (map == null) {
            return false;
        }

        List<TrackGroup> groups = new ArrayList<TrackGroup>();
        List<Integer> indices = new ArrayList<Integer>();
        for (int r = 0; r < map.getRendererCount(); r++) {
            if (map.getRendererType(r) != C.TRACK_TYPE_AUDIO) {
                continue;
            }
            TrackGroupArray arr = map.getTrackGroups(r);
            for (int g = 0; g < arr.length; g++) {
                TrackGroup group = arr.get(g);
                for (int i = 0; i < group.length; i++) {
                    groups.add(group);
                    indices.add(i);
                }
            }
        }
        if (groups.isEmpty()) {
            return false;
        }
        Log.i("FnTvPlayer", "容器里共 " + groups.size() + " 条音轨，服务端列表 "
                + tracks.audios.size() + " 条");

        int pick = -1;
        for (int i = 0; i < groups.size(); i++) {
            if (sameAudio(groups.get(i).getFormat(indices.get(i)), t)) {
                if (pick < 0) {
                    pick = i;
                } else {
                    pick = -2;   
                    break;
                }
            }
        }
        if (pick == -2) {
            pick = -1;
            for (int i = 0; i < groups.size(); i++) {
                Format f = groups.get(i).getFormat(indices.get(i));
                if (sameAudio(f, t) && langMatch(f, t)) {
                    pick = i;
                    break;
                }
            }
        }
        if (pick < 0) {
            int want = tracks.audios.indexOf(t);
            if (want >= 0 && want < groups.size() && groups.size() >= tracks.audios.size()) {
                pick = want;
            }
        }
        if (pick < 0) {
            return false;
        }
        return applyAudioOverride(groups.get(pick), indices.get(pick), t);
    }

    private boolean applyAudioOverride(TrackGroup group, int trackIndex, Tracks.AudioTrack t) {
        try {
            mp.setTrackSelectionParameters(mp.getTrackSelectionParameters().buildUpon()
                    .setOverrideForType(new TrackSelectionOverride(group, trackIndex))
                    .build());
        } catch (Exception e) {
            Log.w("FnTvPlayer", "本地切音轨失败: " + e);
            return false;
        }

        logCurrentAudio("切轨后", 1200);
        afterAudioSwitched(t);
        return true;
    }

    private void logCurrentAudio(final String tag, int delayMs) {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mp == null) {
                    return;
                }
                try {
                    TrackGroupArray arr = mp.getCurrentTrackGroups();
                    for (int g = 0; g < arr.length; g++) {
                        TrackGroup grp = arr.get(g);
                        for (int i = 0; i < grp.length; i++) {
                            Format f = grp.getFormat(i);
                            if (f.sampleMimeType == null
                                    || !f.sampleMimeType.startsWith("audio/")) {
                                continue;
                            }
                            Log.i("FnTvPlayer", tag + " 在播音轨: " + f.sampleMimeType
                                    + " codecs=" + f.codecs + " ch=" + f.channelCount
                                    + " lang=" + f.language);
                        }
                    }
                } catch (Exception e) {
                    Log.w("FnTvPlayer", tag + " 读当前音轨失败: " + e);
                }
            }
        }, delayMs);
    }

    private void afterAudioSwitched(Tracks.AudioTrack t) {
        curAudio = t;
        updateTrackLabels();

        String codec = codecDisplay(t.codecName);
        if (t.channels == 2) {
            codec = codec + " 2.0";
        }
        showHint("已切到 " + codec);
    }

    private static boolean sameAudio(Format f, Tracks.AudioTrack t) {
        if (f == null) {
            return false;
        }
        if (t.channels > 0 && f.channelCount > 0 && t.channels != f.channelCount) {
            return false;
        }
        String fc = f.codecs == null ? "" : f.codecs.toLowerCase();
        String tc = t.codecName == null ? "" : t.codecName.toLowerCase();
        if (fc.length() == 0 || tc.length() == 0) {
            return true;   
        }
        if (fc.startsWith(tc) || tc.startsWith(fc)) {
            return true;
        }

        if (tc.equals("eac3") || tc.equals("ddp")) {
            return fc.startsWith("ec-3") || fc.startsWith("eac3");
        }
        if (tc.equals("ac3") || tc.equals("dd")) {
            return fc.startsWith("ac-3") || fc.startsWith("ac3");
        }
        if (tc.equals("aac")) {
            return fc.startsWith("mp4a") || fc.startsWith("aac");
        }
        return false;
    }

    private static boolean langMatch(Format f, Tracks.AudioTrack t) {
        String fl = f.language == null ? "" : f.language.toLowerCase();
        String tl = t.language == null ? "" : t.language.toLowerCase();
        if (fl.length() == 0 || tl.length() == 0) {
            return false;
        }
        return fl.startsWith(tl) || tl.startsWith(fl);
    }

    private void applyTrackChange(final Tracks.AudioTrack audio, final String subtitleGuid,
                                  final String what) {
        if (port <= 0 || mediaGuid.length() == 0) {
            showHint("缺少媒体信息，没法切换");
            return;
        }
        final int pos = currentSec();
        final String proxy = "http://127.0.0.1:" + port;
        showHint("正在让 NAS 重新出流（" + what + "），可能要等一会儿…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String link = Tracks.switchAudio(proxy, mediaGuid, tracks, audio,
                            subtitleGuid, pos);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            curAudio = audio;
                            if (subtitleGuid != null && subtitleGuid.length() > 0) {
                                subtitleView.clear();
                                curSubtitle = null;
                            }
                            restartWith(toProxyUrl(link), pos);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            hideHint();
                            showProblem("切换失败：" + e.getMessage()
                                    + "\n\n有些片源服务端不支持重新出流，可以试试「用转码重新播放」。");
                        }
                    });
                }
            }
        }, "fntv-switch").start();
    }

    private String toProxyUrl(String link) {
        if (link == null || link.length() == 0) {
            return "";
        }
        if (!link.startsWith("http")) {
            return link;
        }
        try {
            URL u = new URL(link);
            String base = Config.baseUrl(this);
            if (base.length() > 0) {
                URL b = new URL(base);
                if (u.getHost().equalsIgnoreCase(b.getHost())) {
                    return u.getPath() + (u.getQuery() != null ? "?" + u.getQuery() : "");
                }
            }
        } catch (Exception ignored) {
        }
        return link;
    }

    private void restartWith(String url, int pos) {
        if (url == null || url.length() == 0) {
            return;
        }
        overrideUrl = url;
        pendingSeek = Math.max(0, pos);

        hideCloudErrorView();
        prepared = false;
        ended = false;
        pausedByLifecycle = false;
        displayAttached = false;

        errorHandled = false;

        hwFellBack = false;
        spinner.setVisibility(View.VISIBLE);
        if (mp != null) {
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        preparePlayer();
    }

    private void loadEpisodes(final Runnable after) {
        if (port <= 0 || itemGuid.length() == 0) {
            if (after != null) {
                ui.post(after);
            }
            return;
        }
        if (!episodes.isEmpty()) {
            syncCurEpisode();
            if (after != null) {
                ui.post(after);
            }
            return;
        }
        if (episodesLoading) {
            return;
        }
        episodesLoading = true;
        final String proxy = "http://127.0.0.1:" + port;
        final int wantSeason = seasonNumber;
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Tracks.Episode> got = new ArrayList<Tracks.Episode>();
                String resolved = "";
                String errTmp = null;
                try {
                    List<String> tried = new ArrayList<String>();
                    String sg = seriesGuid;
                    String seasonG = seasonGuid;

                    if (seasonG.length() > 0) {
                        tried.add(seasonG);
                        got = tryEpisodes(proxy, seasonG);
                        if (!got.isEmpty()) {
                            resolved = seasonG;
                        }
                    }
                    if (got.isEmpty() && sg.length() > 0 && !tried.contains(sg)) {
                        tried.add(sg);
                        got = tryEpisodes(proxy, sg);
                        if (!got.isEmpty()) {
                            resolved = sg;
                        }
                    }
                    if (got.isEmpty()) {
                        String parent = "";
                        try {
                            JSONObject info = Tracks.playInfo(proxy, itemGuid);
                            JSONObject it = info.optJSONObject("item");
                            if (it != null) {
                                parent = it.optString("parent_guid", "");
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "playInfo for episodes: " + e);
                        }
                        if (parent.length() > 0 && !tried.contains(parent)) {
                            tried.add(parent);
                            got = tryEpisodes(proxy, parent);
                            if (!got.isEmpty()) {
                                resolved = parent;
                            }
                        }
                    }
                    if (got.isEmpty() && sg.length() > 0) {
                        List<Tracks.Season> seasons = new ArrayList<Tracks.Season>();
                        try {
                            seasons = Tracks.seasons(proxy, sg);
                        } catch (Exception e) {
                            Log.w(TAG, "season/list: " + e);
                        }
                        Tracks.Season pick = null;
                        if (wantSeason > 0) {
                            for (int i = 0; i < seasons.size(); i++) {
                                if (seasons.get(i).number == wantSeason) {
                                    pick = seasons.get(i);
                                    break;
                                }
                            }
                        }
                        if (pick == null) {
                            for (int i = 0; i < seasons.size(); i++) {
                                if (seasons.get(i).number == 1) {
                                    pick = seasons.get(i);
                                    break;
                                }
                            }
                        }
                        if (pick == null && !seasons.isEmpty()) {
                            pick = seasons.get(0);
                            for (int i = 1; i < seasons.size(); i++) {
                                if (seasons.get(i).episodeCount > pick.episodeCount) {
                                    pick = seasons.get(i);
                                }
                            }
                        }
                        if (pick != null && !tried.contains(pick.guid)) {
                            tried.add(pick.guid);
                            got = tryEpisodes(proxy, pick.guid);
                            if (!got.isEmpty()) {
                                resolved = pick.guid;
                            }
                        }
                    }
                } catch (Exception e) {
                    errTmp = e.getMessage();
                    Log.w(TAG, "loadEpisodes: " + e);
                }
                final List<Tracks.Episode> list = got;
                final String sgFinal = resolved;
                final String err = errTmp;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        episodesLoading = false;
                        if (sgFinal.length() > 0) {
                            seriesGuid = sgFinal;
                        }
                        if (!list.isEmpty()) {
                            episodes.clear();
                            episodes.addAll(list);
                            syncCurEpisode();
                            Log.i(TAG, "episodes: " + episodes.size() + " cur=" + curEpisode);
                        } else if (err != null) {
                            Log.w(TAG, "episodes empty: " + err);
                        }

                        updateEpisodeButtons();
                        if (after != null) {
                            after.run();
                        }
                    }
                });
            }
        }, "fntv-eps").start();
    }

    private static List<Tracks.Episode> tryEpisodes(String proxy, String guid) {
        try {
            List<Tracks.Episode> list = Tracks.episodes(proxy, guid);
            return list == null ? new ArrayList<Tracks.Episode>() : list;
        } catch (Exception e) {
            Log.w(TAG, "episodes(" + guid + "): " + e);
            return new ArrayList<Tracks.Episode>();
        }
    }

    private void syncCurEpisode() {
        curEpisode = -1;
        if (episodes.isEmpty()) {
            return;
        }
        for (int i = 0; i < episodes.size(); i++) {
            if (episodes.get(i).guid.equals(itemGuid)) {
                curEpisode = i;
                return;
            }
        }
        if (episodeNumber > 0) {
            for (int i = 0; i < episodes.size(); i++) {
                if (episodes.get(i).number == episodeNumber) {
                    curEpisode = i;
                    return;
                }
            }
        }
    }

    private void showEpisodeList() {
        if (port <= 0) {
            showHint("代理未就绪，没法取剧集");
            return;
        }
        if (episodes.isEmpty()) {
            showHint("正在读取剧集列表…");
            loadEpisodes(new Runnable() {
                @Override
                public void run() {
                    hideHint();
                    if (episodes.isEmpty()) {
                        showProblem("没取到剧集列表。\n\n"
                                + "只有剧集（连续剧 / 动漫）才有选集，电影是单个文件；"
                                + "如果这是剧集，可能是服务端版本没有 episode/list 接口。");
                    } else {
                        showEpisodeList();
                    }
                }
            });
            return;
        }
        if (optionSheetOpen) {
            return;
        }

        syncCurEpisode();

        epPage = curEpisode >= 0 ? curEpisode / EP_PAGE : 0;

        ui.removeCallbacks(hideControls);
        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);
        setDanmuForSheet(true);
        optionSheetOpen = true;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setClickable(true);

        TextView h = new TextView(this);
        h.setText(seriesName.length() > 0 ? seriesName : "选集");
        h.setTextColor(Color.WHITE);
        h.setTextSize(20);
        h.setSingleLine(true);
        h.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(10);
        box.addView(h, hlp);

        final LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams tslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tslp.bottomMargin = dp(8);
        box.addView(tabScroll, tslp);
        tabScroll.addView(tabs);

        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(grid, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildEpisodeTabs(tabs, grid);
        buildEpisodeGrid(grid);

        optionPanel = box;
        optionDialog = showSideSheet(box, 0.39f, new Runnable() {
            @Override
            public void run() {
                optionSheetOpen = false;
                optionDialog = null;
                optionPanel = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private static final int EP_PAGE = 30;

    private int epNumber(int index) {
        Tracks.Episode e = episodes.get(index);
        return e.number > 0 ? e.number : index + 1;
    }

    private void buildEpisodeTabs(final LinearLayout tabs, final LinearLayout grid) {
        tabs.removeAllViews();
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        int pages = (episodes.size() + EP_PAGE - 1) / EP_PAGE;
        for (int p = 0; p < pages; p++) {
            int from = p * EP_PAGE;
            int to = Math.min(episodes.size(), from + EP_PAGE);
            TextView t = new TextView(this);
            t.setText(epNumber(from) + "-" + epNumber(to - 1));
            t.setTextSize(13);
            t.setTextColor(p == epPage ? 0xFF3D8BFF : 0xFFC9CFD8);
            t.setSingleLine(true);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(0, dp(6), dp(16), dp(6));
            final int page = p;
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (epPage == page) {
                        return;
                    }
                    epPage = page;
                    buildEpisodeTabs(tabs, grid);
                    buildEpisodeGrid(grid);
                }
            });
            tabs.addView(t);
        }
    }

    private void buildEpisodeGrid(final LinearLayout grid) {
        grid.removeAllViews();
        final int cols = 6;
        final int side = squareCellSide(cols);
        int from = epPage * EP_PAGE;
        int to = Math.min(episodes.size(), from + EP_PAGE);
        LinearLayout row = null;
        for (int i = from; i < to; i++) {
            int col = (i - from) % cols;
            if (col == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

                rlp.bottomMargin = dp(6);
                grid.addView(row, rlp);
            }
            row.addView(episodeCell(i), cellParams(col < cols - 1, side));
        }

        if (row != null) {
            int used = (to - from) % cols;
            for (int k = used; k > 0 && k < cols; k++) {
                row.addView(new View(this), cellParams(k < cols - 1, side));
            }
        }
    }

    private View episodeCell(final int index) {
        final boolean on = index == curEpisode;
        TextView c = new TextView(this);
        c.setText(String.valueOf(epNumber(index)));
        c.setGravity(Gravity.CENTER);
        c.setTextSize(14);
        c.setTextColor(on ? 0xFF3D8BFF : 0xFFE9EDF3);

        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(6));
        g.setColor(on ? 0x143D8BFF : 0x0AFFFFFF);
        g.setStroke(Math.max(1, dp(1)), on ? 0xFF3D8BFF : 0x1AFFFFFF);
        c.setBackground(g);

        c.setClickable(true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (index == curEpisode) {
                    closeOptionSheet();
                    return;
                }
                closeOptionSheet();
                switchToEpisode(episodes.get(index));
            }
        });
        return c;
    }

    private void switchToEpisode(final Tracks.Episode ep) {
        if (port <= 0) {
            showHint("代理未就绪");
            return;
        }
        if (ep.guid.equals(itemGuid)) {
            showHint("已经在播这一集了");
            return;
        }
        final String proxy = "http://127.0.0.1:" + port;
        showHint("正在打开第 " + (ep.number > 0 ? ep.number : "?") + " 集…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String urlTmp = null;
                String mediaTmp = "";
                int durTmp = 0;
                int tsTmp = 0;
                String titleTmp = ep.title;
                int numTmp = ep.number;
                int skipTmp = 0;
                String errTmp = null;
                try {
                    JSONObject info = Tracks.playInfo(proxy, ep.guid);
                    String mg = info.optString("media_guid", "");
                    if (mg.length() == 0) {
                        throw new Exception("这一集没有可播放的媒体文件");
                    }
                    mediaTmp = mg;
                    urlTmp = "/v/api/v1/media/range/" + mg;
                    tsTmp = info.optInt("ts", 0);
                    JSONObject pc = info.optJSONObject("play_config");
                    if (pc != null) {
                        skipTmp = pc.optInt("skip_opening", 0);
                    }
                    JSONObject it = info.optJSONObject("item");
                    if (it != null) {
                        if (it.optInt("duration", 0) > 0) {
                            durTmp = it.optInt("duration", 0);
                        }
                        String t = it.optString("title", "");
                        if (t.length() > 0) {
                            titleTmp = t;
                        }
                        if (it.optInt("episode_number", 0) > 0) {
                            numTmp = it.optInt("episode_number", 0);
                        }
                    }
                } catch (Exception e) {
                    errTmp = e.getMessage();
                }
                final String url = urlTmp;
                final String mg = mediaTmp;
                final int dur = durTmp;
                final int ts = tsTmp;
                final String newTitle = titleTmp;
                final int num = numTmp;
                final int skip = skipTmp;
                final String err = errTmp;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (url == null) {
                            hideHint();
                            showProblem("切集失败：" + (err == null ? "未知错误" : err));
                            return;
                        }
                        itemGuid = ep.guid;
                        mediaGuid = mg;
                        playUrl = url;
                        overrideUrl = null;
                        durationSec = dur;
                        title = newTitle;

                        int prefSkipOpen = loadSkipPref(true);
                        skipOpening = prefSkipOpen > 0 ? prefSkipOpen : skip;
                        if (num > 0) {
                            episodeNumber = num;
                        }

                        tracks = null;
                        curAudio = null;
                        clearSubtitle();
                        setQuality(null);
                        if (danmuView != null) {
                            danmuView.clear();
                        }
                        clearLocalDanmu();
                        if (tvDur != null) {
                            tvDur.setText(fmt(durationSec));
                        }
                        syncCurEpisode();
                        updateTrackLabels();
                        refreshSettingsUi();
                        showHint("第 " + (num > 0 ? num : "?") + " 集");
                        restartWith(url, ts);
                    }
                });
            }
        }, "fntv-ep-switch").start();
    }

    private void onPlaybackCompleted() {
        if (ended) {
            return;
        }
        ended = true;
        wantPlaying = false;
        updatePlayIcon();
        recordPlayback(durationSec);

        if (inBackground) {
            Log.i(TAG, "completed while in background, keep activity");
            return;
        }

        if (autoNext) {
            if (curEpisode < 0) {
                syncCurEpisode();
            }
            if (curEpisode >= 0 && curEpisode + 1 < episodes.size()) {
                showHint("即将播放下一集…");
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            playNext();
                        }
                    }
                }, 1500);
                return;
            }
        }
        showHint("播放结束");
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) {
                    finishPlayer("completed");
                }
            }
        }, 1200);
    }

    private void checkSkipEnding() {
        if (skipEnding <= 0 || inBackground || !prepared || ended || mp == null
                || durationSec <= 0) {
            return;
        }
        try {
            int pos = (int) (mp.getCurrentPosition() / 1000);
            if (durationSec - pos <= skipEnding) {
                onPlaybackCompleted();
            }
        } catch (Exception ignored) {
        }
    }

    private void playNext() {
        if (episodes.isEmpty()) {
            showHint("正在读取剧集列表…");
            loadEpisodes(new Runnable() {
                @Override
                public void run() {
                    hideHint();
                    if (episodes.isEmpty()) {
                        showProblem("没有下一集。\n\n电影或单集文件没有剧集列表。");
                    } else {
                        playNext();
                    }
                }
            });
            return;
        }
        if (curEpisode < 0) {
            syncCurEpisode();
        }
        if (curEpisode < 0) {
            showHint("没在剧集列表里找到当前这一集");
            return;
        }
        if (curEpisode + 1 >= episodes.size()) {
            showHint("已经是最后一集了");
            return;
        }
        switchToEpisode(episodes.get(curEpisode + 1));
    }

    private void showSubtitleMenu() {
        if (optionSheetOpen) {
            return;
        }

        if (tracks == null && containerTextTracks().isEmpty()) {
            showHint("正在读取字幕信息…");
            loadTracks();
            return;
        }
        ui.removeCallbacks(hideControls);
        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);
        setDanmuForSheet(true);
        optionSheetOpen = true;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setClickable(true);

        box.addView(sheetHead("字幕", "调整", new Runnable() {
            @Override
            public void run() {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showSubtitleStyleSheet();
                    }
                }, 240);
            }
        }), matchWrapTop(dp(16)));

        box.addView(sheetSubHead("字幕列表", "+ 字幕", new Runnable() {
            @Override
            public void run() {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        pickLocalSubtitle();
                    }
                }, 240);
            }
        }), matchWrapTop(dp(12)));

        List<SheetOption> opts = subtitleOptions();
        if (opts.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.addView(new SubtitleEmptyIcon(),
                    new LinearLayout.LayoutParams(dp(76), dp(76)));

            TextView t = new TextView(this);
            t.setText("当前没有字幕可选择");
            t.setTextColor(0xFFB9C0CA);
            t.setTextSize(13);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(18);
            tlp.gravity = Gravity.CENTER_HORIZONTAL;
            empty.addView(t, tlp);

            box.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            box.addView(noSubtitleNote(), matchWrapTop(dp(10)));
        } else {
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < opts.size(); i++) {
                list.addView(optionRow(opts.get(i)));
            }
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.addView(list, new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        optionPanel = box;
        optionDialog = showSideSheet(box, 0.39f, new Runnable() {
            @Override
            public void run() {
                optionSheetOpen = false;
                optionDialog = null;
                optionPanel = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private List<SheetOption> subtitleOptions() {
        List<SheetOption> opts = new ArrayList<SheetOption>();

        final List<TrackRef> texts = containerTextTracks();
        List<Tracks.SubtitleTrack> externals = new ArrayList<Tracks.SubtitleTrack>();
        List<Tracks.SubtitleTrack> bitmaps = new ArrayList<Tracks.SubtitleTrack>();
        if (tracks != null) {
            for (int i = 0; i < tracks.subtitles.size(); i++) {
                Tracks.SubtitleTrack s = tracks.subtitles.get(i);
                if (s.isExternal) {
                    externals.add(s);
                } else if (s.isBitmap) {
                    bitmaps.add(s);
                }
            }
        }

        if (texts.isEmpty() && externals.isEmpty() && bitmaps.isEmpty()
                && localSubName == null) {
            return opts;
        }

        opts.add(new SheetOption("关闭",
                curTextIndex < 0 && curSubtitle == null && !localSubOn, new Runnable() {
            @Override
            public void run() {
                curSubtitle = null;
                localSubOn = false;
                curTextIndex = -1;
                disableTextTracks();
                if (subtitleView != null) {
                    subtitleView.clear();
                    subtitleView.setLiveText("");
                }
                updateTrackLabels();
                showHint("字幕已关闭");
            }
        }));

        if (localSubName != null) {
            opts.add(new SheetOption(localSubName, "本地文件", localSubOn, new Runnable() {
                @Override
                public void run() {
                    if (localSubOn) {
                        return;
                    }
                    localSubOn = true;
                    curSubtitle = null;
                    curTextIndex = -1;
                    disableTextTracks();
                    if (subtitleView != null && localSubCues != null) {
                        subtitleView.setCues(localSubCues);
                        subtitleView.setTimeMs(currentMs());
                    }
                    updateTrackLabels();
                    showHint("已切回本地字幕");
                }
            }));
        }

        for (int i = 0; i < texts.size(); i++) {
            final int idx = i;
            final boolean on = curTextIndex == i;
            opts.add(new SheetOption(textTrackName(texts.get(i)),
                    textTrackMeta(texts.get(i)), on, new Runnable() {
                @Override
                public void run() {
                    if (on) {
                        return;
                    }
                    selectTextTrack(idx);
                }
            }));
        }

        for (int i = 0; i < externals.size(); i++) {
            final Tracks.SubtitleTrack t = externals.get(i);
            final boolean on = curSubtitle != null && curSubtitle.guid.equals(t.guid);
            opts.add(new SheetOption(subtitleName(t), subtitleMeta(t), on, new Runnable() {
                @Override
                public void run() {
                    if (on) {
                        return;
                    }
                    pickSubtitle(t);
                }
            }));
        }

        for (int i = 0; i < bitmaps.size(); i++) {
            final Tracks.SubtitleTrack t = bitmaps.get(i);
            final boolean on = curSubtitle != null && curSubtitle.guid.equals(t.guid);
            opts.add(new SheetOption(subtitleName(t), subtitleMeta(t), on, new Runnable() {
                @Override
                public void run() {
                    if (on) {
                        return;
                    }
                    pickSubtitle(t);
                }
            }));
        }
        return opts;
    }

    private static class TrackRef {
        final TrackGroup group;
        final int index;

        TrackRef(TrackGroup group, int index) {
            this.group = group;
            this.index = index;
        }
    }

    private List<TrackRef> containerTextTracks() {
        List<TrackRef> out = new ArrayList<TrackRef>();
        if (mp == null || !(mp.getTrackSelector() instanceof MappingTrackSelector)) {
            return out;
        }
        try {
            MappingTrackSelector sel = (MappingTrackSelector) mp.getTrackSelector();
            MappingTrackSelector.MappedTrackInfo map = sel.getCurrentMappedTrackInfo();
            if (map == null) {
                return out;
            }
            for (int r = 0; r < map.getRendererCount(); r++) {
                if (map.getRendererType(r) != C.TRACK_TYPE_TEXT) {
                    continue;
                }
                TrackGroupArray arr = map.getTrackGroups(r);
                for (int g = 0; g < arr.length; g++) {
                    TrackGroup grp = arr.get(g);
                    for (int i = 0; i < grp.length; i++) {
                        Format f = grp.getFormat(i);

                        if (f.sampleMimeType == null
                                || com.google.android.exoplayer2.util.MimeTypes.getTrackType(
                                        f.sampleMimeType) != C.TRACK_TYPE_TEXT) {
                            continue;
                        }
                        out.add(new TrackRef(grp, i));
                    }
                }
            }
        } catch (Exception e) {
            Log.w("FnTvPlayer", "读内嵌字幕轨失败: " + e);
        }
        return out;
    }

    private void selectTextTrack(int index) {
        List<TrackRef> texts = containerTextTracks();
        if (index < 0 || index >= texts.size()) {
            showHint("播放器里没有这条字幕");
            return;
        }
        if (mp == null) {
            showHint("播放器还没准备好");
            return;
        }
        try {
            mp.setTrackSelectionParameters(mp.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(new TrackSelectionOverride(texts.get(index).group,
                            texts.get(index).index))
                    .build());
        } catch (Exception e) {
            Log.w("FnTvPlayer", "切内嵌字幕失败: " + e);
            showHint("这条字幕切不过去");
            return;
        }
        curTextIndex = index;
        curSubtitle = null;
        localSubOn = false;
        if (subtitleView != null) {
            subtitleView.clear();
            subtitleView.setLiveText("");
        }
        updateTrackLabels();
        showHint("字幕已切换");
    }

    private void disableTextTracks() {
        if (mp == null) {
            return;
        }
        try {
            mp.setTrackSelectionParameters(mp.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build());
        } catch (Exception ignored) {
        }
    }

    private static String textFormatLabel(TrackRef ref) {
        Format f = ref.group.getFormat(ref.index);
        String mime = f.sampleMimeType == null ? "" : f.sampleMimeType;
        if (mime.contains("subrip")) {
            return "SRT";
        }
        if (mime.contains("ssa") || mime.contains("ass")) {
            return "ASS";
        }
        if (mime.contains("vtt")) {
            return "VTT";
        }
        if (mime.contains("ttml")) {
            return "TTML";
        }
        return "文本字幕";
    }

    private static String textTrackName(TrackRef ref) {
        Format f = ref.group.getFormat(ref.index);
        if (f.language != null && f.language.length() > 0) {
            return Tracks.prettyLang(f.language);
        }
        if (f.label != null && f.label.length() > 0) {
            return f.label;
        }
        return "字幕";
    }

    private static String textTrackMeta(TrackRef ref) {
        Format f = ref.group.getFormat(ref.index);
        StringBuilder sb = new StringBuilder(textFormatLabel(ref));
        if (f.label != null && f.label.length() > 0) {
            sb.append(' ').append(f.label);
        }
        return sb.toString();
    }

    private static String subtitleName(Tracks.SubtitleTrack t) {
        String name;
        if (t.language.length() > 0) {
            name = Tracks.prettyLang(t.language);
        } else if (t.title.length() > 0) {
            name = t.title;
        } else {
            name = "字幕";
        }
        if (t.isDefault && !name.contains("默认")) {
            name = name + "（默认）";
        }
        return name;
    }

    private static String subtitleMeta(Tracks.SubtitleTrack t) {
        String fmt = t.format.length() > 0 ? t.format : t.codecName;
        StringBuilder sb = new StringBuilder(fmt.length() > 0 ? fmt.toUpperCase() : "字幕");
        if (t.title.length() > 0) {
            sb.append(' ').append(t.title);
        }
        if (t.isExternal) {
            sb.append(" · 外挂");
        }
        return sb.toString();
    }

    private View sheetHead(String title, String action, final Runnable onAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView h = new TextView(this);
        h.setText(title);
        h.setTextColor(Color.WHITE);
        h.setTextSize(20);
        row.addView(h, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setPadding(dp(6), dp(6), 0, dp(6));
        btn.addView(new GearIcon(), new LinearLayout.LayoutParams(dp(15), dp(15)));

        TextView t = new TextView(this);
        t.setText(action);
        t.setTextColor(0xFFB9C0CA);
        t.setTextSize(13);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(5);
        btn.addView(t, tlp);

        btn.setClickable(true);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeOptionSheet();
                if (onAction != null) {
                    onAction.run();
                }
            }
        });
        row.addView(btn);
        return row;
    }

    private View sheetSubHead(String text, String action, final Runnable onAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFF9AA4B2);
        t.setTextSize(13);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setText(action);
        pill.setTextColor(Color.WHITE);
        pill.setTextSize(13);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(12), dp(7), dp(12), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(0xFF33363C);
        pill.setBackground(bg);
        pill.setClickable(true);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeOptionSheet();
                if (onAction != null) {
                    onAction.run();
                }
            }
        });
        row.addView(pill);
        return row;
    }

    private LinearLayout.LayoutParams matchWrapTop(int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = topMargin;
        return p;
    }

    private View noSubtitleNote() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        TextView t = new TextView(this);
        t.setText("直链播放缺失内置字幕");
        t.setTextColor(0xFF8B939F);
        t.setTextSize(11);
        row.addView(t);

        TextView q = new TextView(this);
        q.setText("?");
        q.setTextColor(0xFF8B939F);
        q.setTextSize(9);
        q.setGravity(Gravity.CENTER);
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setStroke(Math.max(1, dp(1)), 0xFF8B939F);
        q.setBackground(dg);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(13), dp(13));
        qlp.leftMargin = dp(5);
        row.addView(q, qlp);

        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSubtitleTip("由于网盘方的限制，直链转码播放时可能无法获取内置字幕列表。"
                        + "如需切换内置字幕，请切换播放方式为“NAS 代理播放”。");
            }
        });
        return row;
    }

    private void showSubtitleTip(String text) {
        if (sheetHost == null) {
            showHint(text);
            return;
        }
        dismissSubtitleTip();

        int hostW = sheetHost.getWidth() > 0
                ? sheetHost.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int panelW = panelWidth(0.39f);
        int videoW = Math.max(dp(220), hostW - panelW);
        int boxW = Math.min(videoW - dp(48), dp(460));

        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFEDEFF2);
        t.setTextSize(13);
        t.setLineSpacing(dp(4), 1f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(13), dp(16), dp(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(6));
        bg.setColor(0xB3000000);
        t.setBackground(bg);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                boxW, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_VERTICAL | Gravity.LEFT;
        lp.leftMargin = Math.max(dp(12), (videoW - boxW) / 2);
        sheetHost.addView(t, lp);
        subTip = t;

        final View tip = t;
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSubtitleTip();
            }
        });
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (subTip == tip) {
                    dismissSubtitleTip();
                }
            }
        }, 3000);
    }

    private void dismissSubtitleTip() {
        if (subTip != null && sheetHost != null) {
            sheetHost.removeView(subTip);
        }
        subTip = null;
    }

    private void showSubtitleStyleSheet() {
        final float[] sizes = {14f, 18f, 22f};
        final String[] names = {"小", "中", "大"};
        List<SheetOption> opts = new ArrayList<SheetOption>();
        for (int i = 0; i < sizes.length; i++) {
            final float s = sizes[i];
            final String n = names[i];
            final boolean on = Math.abs(subFontSize - s) < 0.5f;
            opts.add(new SheetOption("字号 · " + n, on, new Runnable() {
                @Override
                public void run() {
                    subFontSize = s;
                    if (subtitleView != null) {
                        subtitleView.setFontSize(s);
                    }
                    playerPrefs().edit().putFloat(PREF_SUB_FONT, s).apply();
                    showHint("字幕字号：" + n);
                }
            }));
        }
        showOptionSheet("字幕样式", opts);
    }

    private void pickLocalSubtitle() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_PICK_SUB);
        } catch (Exception e) {
            showHint("这台设备没有文件选择器");
        }
    }

    private void pickLocalDanmuFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_PICK_DANMU);
        } catch (Exception e) {
            showHint("这台设备没有文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (req == REQ_PICK_SUB) {
            loadLocalSubtitle(data.getData());
        } else if (req == REQ_PICK_DANMU) {
            loadLocalDanmu(data.getData());
        }
    }

    private void loadLocalSubtitle(final Uri uri) {
        final String name = pickedFileName(uri);
        showHint("正在读取 " + name + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String text = null;
                String err = null;
                try {
                    text = readTextFile(uri);
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final String body = text;
                final String fail = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        hideHint();
                        if (body == null) {
                            showProblem("字幕文件读不出来：" + fail);
                            return;
                        }
                        List<Subtitle.Cue> cues = Subtitle.parse(body, subFileExt(name));
                        if (cues.isEmpty()) {
                            showProblem("这个文件里没解析出字幕内容。\n\n"
                                    + "支持 srt / ass / vtt 这类文本字幕；"
                                    + "sup 这种图形字幕解不了。");
                            return;
                        }
                        localSubName = name;
                        localSubOn = true;
                        localSubCues = cues;
                        curSubtitle = null;
                        if (subtitleView != null) {
                            subtitleView.setCues(cues);
                            subtitleView.setTimeMs(currentMs());
                        }
                        updateTrackLabels();
                        showHint("已载入本地字幕：" + cues.size() + " 条");
                    }
                });
            }
        }, "fntv-local-sub").start();
    }

    private void loadLocalDanmu(final Uri uri) {
        final String name = pickedFileName(uri);
        showHint("正在读取 " + name + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String text = null;
                String err = null;
                List<DanmuView.DanmuComment> parsed = null;
                try {
                    text = readTextFile(uri);
                    parsed = DanmuManager.parseLocal(text, name, DanmuManager.maxComments());
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final String fail = err;
                final List<DanmuView.DanmuComment> list = parsed;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        hideHint();
                        if (list == null) {
                            showProblem("弹幕文件读不出来：" + fail);
                            return;
                        }
                        if (list.isEmpty()) {
                            showProblem("这个文件里没解析出弹幕。\n\n"
                                    + "支持 xml / json / ass：\n"
                                    + "· xml —— 哔哩哔哩或弹弹play 导出的 <d p=\"…\">\n"
                                    + "· json —— 弹弹play 的 comments 结构\n"
                                    + "· ass —— 弹幕字幕（只取文字和时间）");
                            return;
                        }
                        localDanmuName = name;
                        localDanmuItems = list;
                        if (danmuView != null) {
                            danmuView.load(list, DanmuManager.offsetSec(PlayerActivity.this));
                            danmuView.seekToTime(currentMs());
                            danmuView.setPlaybackSpeed(speed);
                            applyDanmuVisibility(View.VISIBLE);
                            danmuView.start();
                        }
                        showHint("已载入本地弹幕：" + list.size() + " 条");

                        closeOptionSheet();
                    }
                });
            }
        }, "fntv-local-danmu").start();
    }

    private String readTextFile(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new Exception("打开失败");
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bo.write(buf, 0, n);
        }
        in.close();
        byte[] bytes = bo.toByteArray();
        int off = (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) ? 3 : 0;
        String s = new String(bytes, off, bytes.length - off, "UTF-8");
        if (s.indexOf('\uFFFD') >= 0) {
            String gbk = new String(bytes, off, bytes.length - off, "GBK");
            if (gbk.indexOf('\uFFFD') < 0) {
                return gbk;
            }
        }
        return s;
    }

    private String pickedFileName(Uri uri) {
        String name = "";
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    name = c.getString(idx);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        if (name == null || name.length() == 0) {
            String p = uri.getLastPathSegment();
            name = p == null ? "字幕" : p;
        }
        return name;
    }

    private static String subFileExt(String name) {
        int dot = name == null ? -1 : name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "srt";
        }
        return name.substring(dot + 1).toLowerCase();
    }

    private void clearSubtitle() {
        curSubtitle = null;
        localSubName = null;
        localSubOn = false;
        localSubCues = null;
        curTextIndex = -1;
        disableTextTracks();
        if (subtitleView != null) {
            subtitleView.clear();
            subtitleView.setLiveText("");
        }
        updateTrackLabels();
    }

    private class GearIcon extends View {
        private final android.graphics.Paint p =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        GearIcon() {
            super(PlayerActivity.this);
            p.setColor(0xFFB9C0CA);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            if (s <= 0) {
                return;
            }
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            p.setStrokeWidth(Math.max(1.5f, s * 0.09f));
            c.drawCircle(cx, cy, s * 0.28f, p);
            c.drawCircle(cx, cy, s * 0.08f, p);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i;
                float cos = (float) Math.cos(a);
                float sin = (float) Math.sin(a);
                c.drawLine(cx + cos * s * 0.30f, cy + sin * s * 0.30f,
                        cx + cos * s * 0.47f, cy + sin * s * 0.47f, p);
            }
        }
    }

    private class SubtitleEmptyIcon extends View {
        private final android.graphics.Paint p =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        SubtitleEmptyIcon() {
            super(PlayerActivity.this);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            if (s <= 0) {
                return;
            }
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            p.setStyle(android.graphics.Paint.Style.FILL);

            p.setColor(0xFF3B3E44);
            c.drawCircle(cx, cy, s / 2f, p);

            float dw = s * 0.34f;
            float dh = s * 0.42f;
            float l = cx - dw / 2f;
            float t = cy - dh / 2f;
            float r = cx + dw / 2f;
            float b = cy + dh / 2f;
            p.setColor(0xFFB9C0CA);
            c.drawRoundRect(new RectF(l, t, r, b), s * 0.03f, s * 0.03f, p);

            p.setColor(0xFF3B3E44);
            float lh = Math.max(1.5f, s * 0.024f);
            for (int i = 0; i < 3; i++) {
                float yy = t + dh * (0.30f + i * 0.19f);
                float right = i == 2 ? l + dw * 0.66f : r - dw * 0.18f;
                c.drawRoundRect(new RectF(l + dw * 0.16f, yy, right, yy + lh),
                        lh / 2f, lh / 2f, p);
            }
        }
    }

    private void pickSubtitle(final Tracks.SubtitleTrack t) {
        if (t.isBitmap) {
            new AlertDialog.Builder(this)
                    .setTitle("图形字幕")
                    .setMessage("这条字幕是图形字幕（PGS / VobSub），画面里存的就是一张张图，"
                            + "App 没法单独取出来渲染。\n\n"
                            + "可以让 NAS 把它烧进画面（需要转码，画面会重新编码，"
                            + "切换后进度会自动接上）。")
                    .setPositiveButton("烧进画面", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            applyTrackChange(curAudio, t.guid, "烧录字幕");
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }

        if (port <= 0) {
            showHint("代理未就绪，没法下载字幕");
            return;
        }
        final String proxy = "http://127.0.0.1:" + port;
        showHint("正在下载字幕…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String body = Tracks.downloadSubtitle(proxy, t.guid);
                    String fmt = t.format.length() > 0 ? t.format : t.codecName;
                    final List<Subtitle.Cue> cues = Subtitle.parse(body, fmt);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (cues.isEmpty()) {
                                hideHint();
                                showProblem("字幕文件里没解析出内容（可能是图形字幕或编码异常）。\n\n"
                                        + "图形字幕只能靠服务端烧进画面，可以试试用转码重新播放。");
                                return;
                            }
                            curSubtitle = t;

                            localSubOn = false;
                            curTextIndex = -1;
                            disableTextTracks();
                            subtitleView.setCues(cues);
                            subtitleView.setLiveText("");
                            subtitleView.setTimeMs(currentMs());
                            updateTrackLabels();
                            showHint("字幕已载入：" + cues.size() + " 条");
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            hideHint();
                            showProblem("字幕下载失败：" + e.getMessage());
                        }
                    });
                }
            }
        }, "fntv-sub").start();
    }

    private void loadDanmu(boolean force) {
        if (danmuView == null || danmuLoading) {
            return;
        }
        if (force) {
            clearLocalDanmu();
        } else if (localDanmuItems != null) {
            return;
        }
        if (!force && danmuView.loadedCount() > 0) {
            return;
        }
        if (danmuManager == null) {
            danmuManager = new DanmuManager(this);
        }
        String series = seriesName.length() > 0 ? seriesName : title;
        String fileName = tracks == null ? "" : tracks.fileName;
        danmuLoading = true;
        danmuManager.loadAsync(itemGuid, fileName, series, title, episodeNumber,
                new DanmuManager.Callback() {
            @Override
            public void onStatus(String msg) {
                showHint(msg);
            }

            @Override
            public void onLoaded(List<DanmuView.DanmuComment> list, String matchedName) {
                danmuLoading = false;
                if (danmuView == null) {
                    return;
                }
                danmuView.load(list, DanmuManager.offsetSec(PlayerActivity.this));
                danmuView.seekToTime(currentMs());

                applyDanmuVisibility(View.VISIBLE);
                danmuView.start();
                showHint("弹幕已加载 · " + matchedName);
            }

            @Override
            public void onFailed(String reason) {
                danmuLoading = false;
                showHint(reason);
            }
        });
    }

    private void clearLocalDanmu() {
        localDanmuName = null;
        localDanmuItems = null;
    }

    private void setDanmuOn(boolean on) {
        DanmuManager.setEnabled(this, on);

        updateTrackLabels();
        if (danmuView == null) {
            return;
        }

        applyDanmuVisibility(on ? View.VISIBLE : View.GONE);
        if (on) {
            danmuView.setPlaybackSpeed(speed);
            danmuView.seekToTime(currentMs());
            danmuView.start();
            loadDanmu(false);
        } else {
            danmuView.pause();
        }
    }

    private interface IntSetter {
        void set(int v);
    }

    private interface BoolSetter {
        void set(boolean v);
    }

    private interface ValueFmt {
        String fmt(int v);
    }

    private ValueFmt suffix(final String s) {
        return new ValueFmt() {
            @Override
            public String fmt(int v) {
                return v + s;
            }
        };
    }

    private SharedPreferences danmuPrefs() {
        return DanmuManager.prefs(this);
    }

    private LinearLayout sheetBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xE2090A0C);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setClickable(true);
        return box;
    }

    private GradientDrawable cardBg() {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(0x08FFFFFF);
        g.setStroke(Math.max(1, dp(1)), 0x1AFFFFFF);
        return g;
    }

    private View sheetBackHead(String title) {
        return sheetBackHead(title, null, null);
    }

    private View sheetBackHead(String title, String actionText, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextColor(0xFFB9C0CA);
        back.setTextSize(20);
        row.addView(back);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(20);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        row.addView(t, tlp);

        if (actionText != null && action != null) {
            TextView act = new TextView(this);
            act.setText(actionText);
            act.setTextColor(Color.WHITE);
            act.setTextSize(13);
            act.setGravity(Gravity.CENTER);
            act.setPadding(dp(12), dp(7), dp(12), dp(7));
            GradientDrawable ab = new GradientDrawable();
            ab.setCornerRadius(dp(8));
            ab.setColor(0xFF33363C);
            act.setBackground(ab);
            act.setClickable(true);
            act.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    action.run();
                }
            });
            row.addView(act);
        }

        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                popSheetPanel();
            }
        });
        return row;
    }

    private void addSheetList(LinearLayout box, LinearLayout list) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = dp(14);
        box.addView(sv, lp);
    }

    private void pushSheetPanel(final View panel) {
        pushSheetPanel(panel, null);
    }

    private void pushSheetPanel(final View panel, final Runnable onPop) {
        if (sheetHost == null || sheetPager == null) {
            return;
        }
        final int pw = panelWidth(0.39f);
        panel.setClickable(true);

        panel.setElevation(dp(14));
        sheetPager.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final View under = sheetStack.isEmpty() ? rootSheetPanel
                : sheetStack.get(sheetStack.size() - 1);
        sheetStack.add(panel);
        sheetStackClose.add(onPop);
        panel.setTranslationX(pw);
        panel.animate().translationX(0f)
                .setDuration(240)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
        if (under != null) {
            under.animate().translationX(-pw)
                    .setDuration(240)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    private void popSheetPanel() {
        if (sheetStack.isEmpty()) {
            return;
        }
        final int idx = sheetStack.size() - 1;
        final View top = sheetStack.remove(idx);
        final Runnable onPop = sheetStackClose.isEmpty() ? null : sheetStackClose.remove(idx);
        int pw = panelWidth(0.39f);
        final View under = sheetStack.isEmpty() ? rootSheetPanel
                : sheetStack.get(sheetStack.size() - 1);
        top.animate().translationX(pw)
                .setDuration(200)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (sheetPager != null) {
                            sheetPager.removeView(top);
                        }
                        if (onPop != null) {
                            onPop.run();
                        }
                    }
                }).start();
        if (under != null) {
            under.animate().translationX(0f)
                    .setDuration(200)
                    .setInterpolator(new android.view.animation.AccelerateInterpolator())
                    .start();
        }
    }

    private View sheetNavRow(String label, String sub, String value, boolean arrow,
                             final Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), 0, dp(14), 0);
        card.setBackground(cardBg());

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14);
        t.setTextColor(0xFFE9EDF3);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        body.addView(t);

        if (sub != null && sub.length() > 0) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextSize(11);
            s.setTextColor(0xFF8B939F);
            s.setMaxLines(1);
            s.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(3);
            body.addView(s, slp);
        }
        card.addView(body, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && value.length() > 0) {
            TextView v = new TextView(this);
            v.setText(value);
            v.setTextSize(13);
            v.setTextColor(0xFFB9C0CA);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = dp(10);
            card.addView(v, vlp);
        }
        if (arrow) {
            TextView a = new TextView(this);
            a.setText("›");
            a.setTextSize(16);
            a.setTextColor(0xFF8B939F);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = dp(8);
            card.addView(a, alp);
        }

        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (action != null) {
                    action.run();
                }
            }
        });

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (sub != null && sub.length() > 0) ? dp(64) : dp(56));
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);
        return card;
    }

    private View sheetToggleRow(String label, String sub, boolean value, final BoolSetter cb) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), 0, dp(14), 0);
        card.setBackground(cardBg());

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14);
        t.setTextColor(0xFFE9EDF3);
        body.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextSize(11);
            s.setTextColor(0xFF8B939F);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(3);
            body.addView(s, slp);
        }
        card.addView(body, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TogglePill pill = new TogglePill(value);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(40), dp(22));
        plp.leftMargin = dp(12);
        card.addView(pill, plp);

        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nv = !pill.isOn();
                pill.setOn(nv);
                if (cb != null) {
                    cb.set(nv);
                }
            }
        });

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (sub != null && sub.length() > 0) ? dp(64) : dp(56));
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);
        return card;
    }

    private View sheetSliderRow(String label, int min, int max, int step, int value,
                                ValueFmt fmt, final IntSetter cb) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(2));
        card.setBackground(cardBg());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14);
        t.setTextColor(0xFFE9EDF3);
        head.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView val = new TextView(this);
        val.setText(fmt.fmt(value));
        val.setTextSize(13);
        val.setTextColor(0xFFB9C0CA);
        head.addView(val);
        card.addView(head);

        final SeekBarView sb = new SeekBarView();
        int span = Math.max(1, (max - min) / step);
        sb.setMax(span);
        sb.setProgress(Math.max(0, Math.min(span, (value - min) / step)));
        final int fMin = min;
        final int fStep = step;
        final ValueFmt fFmt = fmt;
        sb.setOnSeekListener(new OnSeekListener() {
            @Override
            public void onProgressChanged(SeekBarView b, int progress, boolean fromUser) {
                int v = fMin + progress * fStep;
                val.setText(fFmt.fmt(v));
                if (fromUser && cb != null) {
                    cb.set(v);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBarView b) {
            }

            @Override
            public void onStopTrackingTouch(SeekBarView b) {
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(26));
        card.addView(sb, slp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);
        return card;
    }

    private class TogglePill extends View {
        private boolean on;
        private final android.graphics.Paint pt =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();

        TogglePill(boolean v) {
            super(PlayerActivity.this);
            on = v;
        }

        boolean isOn() {
            return on;
        }

        void setOn(boolean v) {
            if (on != v) {
                on = v;
                invalidate();
            }
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float r = h / 2f;
            pt.setStyle(android.graphics.Paint.Style.FILL);
            pt.setColor(on ? 0xFF3D8BFF : 0x33FFFFFF);
            rf.set(0, 0, w, h);
            c.drawRoundRect(rf, r, r, pt);
            pt.setColor(on ? Color.WHITE : 0xFF9AA4B2);
            c.drawCircle(on ? w - r : r, h / 2f, Math.max(1f, r - dp(2)), pt);
        }
    }

    private void showDanmuMenu() {
        if (optionSheetOpen) {
            return;
        }
        ui.removeCallbacks(hideControls);
        removeCloudErrorView();
        dismissQualityPanel();
        dismissCloudSheetPanel();
        setControlsVisible(false);

        optionSheetOpen = true;

        final SharedPreferences p = danmuPrefs();
        final int count = danmuView == null ? 0 : danmuView.loadedCount();

        LinearLayout box = sheetBox();
        box.addView(sheetHead("弹幕", "服务器", new Runnable() {
            @Override
            public void run() {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showDanmuServerDialog();
                    }
                }, 240);
            }
        }), matchWrapTop(dp(16)));

        String countText = count <= 0 ? "还没有载入弹幕"
                : (localDanmuName != null ? "本地文件 · " + count + " 条" : "当前 " + count + " 条");
        box.addView(sheetSubHead(countText,
                "重新匹配", new Runnable() {
                    @Override
                    public void run() {
                        if (danmuView != null) {
                            danmuView.clear();
                        }
                        loadDanmu(true);
                    }
                }), matchWrapTop(dp(12)));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        list.addView(sheetToggleRow("显示弹幕", "关闭后画面上不再出现弹幕",
                DanmuManager.enabled(this), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        setDanmuOn(v);
                    }
                }));

        list.addView(sheetNavRow("弹幕类型", danmuTypeSummary(p), null, true, new Runnable() {
            @Override
            public void run() {
                showDanmuTypeSheet();
            }
        }));
        list.addView(sheetNavRow("显示与外观", danmuLookSummary(p), null, true, new Runnable() {
            @Override
            public void run() {
                showDanmuLookSheet();
            }
        }));
        list.addView(sheetNavRow("滚动与密度", danmuFlowSummary(p), null, true, new Runnable() {
            @Override
            public void run() {
                showDanmuFlowSheet();
            }
        }));
        list.addView(sheetNavRow("时间与性能", danmuTimeSummary(p), null, true, new Runnable() {
            @Override
            public void run() {
                showDanmuTimeSheet();
            }
        }));

        list.addView(sheetNavRow("手动匹配", "自己搜番剧，或加载本地弹幕文件",
                null, true, new Runnable() {
                    @Override
                    public void run() {
                        showDanmuManualSheet();
                    }
                }));
        list.addView(sheetNavRow("清空弹幕", "只清掉这一集已载入的，下次进来会重新拉",
                null, false, new Runnable() {
                    @Override
                    public void run() {
                        if (danmuView != null) {
                            danmuView.clear();
                        }
                        clearLocalDanmu();
                        showHint("弹幕已清空");
                    }
                }));

        addSheetList(box, list);

        optionPanel = box;
        optionDialog = showSideSheet(box, 0.39f, new Runnable() {
            @Override
            public void run() {
                optionSheetOpen = false;
                optionDialog = null;
                optionPanel = null;
                setDanmuForSheet(false);
                scheduleHide();
            }
        });
    }

    private static String danmuTypeSummary(SharedPreferences p) {
        boolean s = p.getBoolean("danmu_scroll", true);
        boolean t = p.getBoolean("danmu_top", true);
        boolean b = p.getBoolean("danmu_bottom", true);
        if (s && t && b) {
            return "滚动 · 顶部 · 底部";
        }
        StringBuilder sb = new StringBuilder();
        if (s) {
            sb.append("滚动");
        }
        if (t) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("顶部");
        }
        if (b) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("底部");
        }
        return sb.length() == 0 ? "全部关闭" : sb.toString();
    }

    private static String danmuLookSummary(SharedPreferences p) {
        return "区域 " + p.getInt("danmu_area", 35) + "% · 字号 "
                + (int) p.getFloat("danmu_fontsize", 22f);
    }

    private static String danmuFlowSummary(SharedPreferences p) {
        return String.format(java.util.Locale.US, "%.1fx · 同屏 %d",
                p.getFloat("danmu_speed", 1f), p.getInt("danmu_maxactive", 40));
    }

    private static String danmuTimeSummary(SharedPreferences p) {
        return "偏移 " + p.getInt("danmu_offset", 0) + "s · "
                + p.getInt("danmu_fps", 60) + "fps";
    }

    private void showDanmuTypeSheet() {
        final SharedPreferences p = danmuPrefs();
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead("弹幕类型"));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(sheetToggleRow("滚动弹幕", "从右往左飘过画面",
                p.getBoolean("danmu_scroll", true), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        p.edit().putBoolean("danmu_scroll", v).apply();
                        if (danmuView != null) {
                            danmuView.setShowScroll(v);
                        }
                    }
                }));
        list.addView(sheetToggleRow("顶部弹幕", "固定在画面上方",
                p.getBoolean("danmu_top", true), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        p.edit().putBoolean("danmu_top", v).apply();
                        if (danmuView != null) {
                            danmuView.setShowTop(v);
                        }
                    }
                }));
        list.addView(sheetToggleRow("底部弹幕", "固定在画面下方",
                p.getBoolean("danmu_bottom", true), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        p.edit().putBoolean("danmu_bottom", v).apply();
                        if (danmuView != null) {
                            danmuView.setShowBottom(v);
                        }
                    }
                }));
        addSheetList(box, list);
        pushSheetPanel(box);
    }

    private void showDanmuLookSheet() {
        final SharedPreferences p = danmuPrefs();
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead("显示与外观"));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(sheetSliderRow("显示区域", 10, 100, 5, p.getInt("danmu_area", 35),
                suffix("%"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_area", v).apply();
                        if (danmuView != null) {
                            danmuView.setAreaPct(v);
                        }
                    }
                }));
        list.addView(sheetSliderRow("不透明度", 20, 100, 5,
                (int) (p.getFloat("danmu_opacity", 0.85f) * 100), suffix("%"),
                new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putFloat("danmu_opacity", v / 100f).apply();
                        if (danmuView != null) {
                            danmuView.setOpacity(v / 100f);
                        }
                    }
                }));
        list.addView(sheetSliderRow("字号", 12, 40, 1,
                (int) p.getFloat("danmu_fontsize", 22f), suffix(" dp"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putFloat("danmu_fontsize", (float) v).apply();
                        if (danmuView != null) {
                            danmuView.setFontSize(v);
                        }
                    }
                }));
        list.addView(sheetToggleRow("文字描边", "给字加一圈黑边，亮画面上更清楚",
                p.getBoolean("danmu_outline", true), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        p.edit().putBoolean("danmu_outline", v).apply();
                        if (danmuView != null) {
                            danmuView.setShowOutline(v);
                        }
                    }
                }));
        addSheetList(box, list);
        pushSheetPanel(box);
    }

    private void showDanmuFlowSheet() {
        final SharedPreferences p = danmuPrefs();
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead("滚动与密度"));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(sheetSliderRow("滚动速度", 50, 200, 10,
                (int) (p.getFloat("danmu_speed", 1f) * 100), new ValueFmt() {
                    @Override
                    public String fmt(int v) {
                        return String.format(java.util.Locale.US, "%.1fx", v / 100f);
                    }
                }, new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putFloat("danmu_speed", v / 100f).apply();
                        if (danmuView != null) {
                            danmuView.setSpeedMul(v / 100f);
                        }
                    }
                }));
        list.addView(sheetSliderRow("密度", 10, 100, 5, p.getInt("danmu_density", 100),
                suffix("%"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_density", v).apply();
                        if (danmuView != null) {
                            danmuView.setDensityPct(v);
                        }
                    }
                }));
        list.addView(sheetSliderRow("同屏最大", 10, 100, 5, p.getInt("danmu_maxactive", 40),
                suffix(" 条"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_maxactive", v).apply();
                        if (danmuView != null) {
                            danmuView.setMaxActive(v);
                        }
                    }
                }));
        list.addView(sheetSliderRow("行间距", 100, 260, 5,
                (int) (p.getFloat("danmu_rowspacing", 1.8f) * 100), new ValueFmt() {
                    @Override
                    public String fmt(int v) {
                        return String.format(java.util.Locale.US, "%.1f", v / 100f);
                    }
                }, new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putFloat("danmu_rowspacing", v / 100f).apply();
                        if (danmuView != null) {
                            danmuView.setRowSpacing(v / 100f);
                        }
                    }
                }));
        addSheetList(box, list);
        pushSheetPanel(box);
    }

    private void showDanmuTimeSheet() {
        final SharedPreferences p = danmuPrefs();
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead("时间与性能"));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(sheetSliderRow("时间偏移", -60, 60, 1, p.getInt("danmu_offset", 0),
                suffix(" 秒"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_offset", v).apply();

                        if (danmuView != null && danmuView.loadedCount() > 0) {
                            loadDanmu(true);
                        }
                    }
                }));
        list.addView(sheetSliderRow("时间比例", 90, 110, 1,
                (int) (p.getFloat("danmu_timescale", 1f) * 100), new ValueFmt() {
                    @Override
                    public String fmt(int v) {
                        return String.format(java.util.Locale.US, "%.2fx", v / 100f);
                    }
                }, new IntSetter() {
                    @Override
                    public void set(int v) {
                        float s = v / 100f;
                        p.edit().putFloat("danmu_timescale", s).apply();
                        if (danmuView != null) {
                            danmuView.setTimeScale(s);
                        }
                    }
                }));

        list.addView(sheetSliderRow("加载上限", 5000, 200000, 5000,
                p.getInt("danmu_maxload", 50000), suffix(" 条"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_maxload", v).apply();
                        DanmuManager.setMaxComments(v);
                    }
                }));
        list.addView(sheetToggleRow("自定义帧率", "不跟随系统，自己定弹幕刷新帧率",
                p.getBoolean("danmu_custom_fps", false), new BoolSetter() {
                    @Override
                    public void set(boolean v) {
                        p.edit().putBoolean("danmu_custom_fps", v).apply();
                        if (danmuView != null) {
                            danmuView.setCustomFps(v);
                            danmuView.stop();
                            danmuView.start();
                        }
                    }
                }));
        list.addView(sheetSliderRow("刷新率", 24, 120, 2, p.getInt("danmu_fps", 60),
                suffix(" fps"), new IntSetter() {
                    @Override
                    public void set(int v) {
                        p.edit().putInt("danmu_fps", v).apply();
                        if (danmuView != null) {
                            danmuView.setTargetFps(v);
                        }
                    }
                }));
        addSheetList(box, list);
        pushSheetPanel(box);
    }

    private void showDanmuManualSheet() {
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead("手动匹配", "+ 弹幕", new Runnable() {
            @Override
            public void run() {
                pickLocalDanmuFile();
            }
        }));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);

        final EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setTextColor(Color.WHITE);
        edit.setHintTextColor(0xFF7A828E);
        edit.setHint("番剧名，如 吞噬星空");
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        edit.setText(seriesName.length() > 0 ? seriesName : title);
        GradientDrawable eb = new GradientDrawable();
        eb.setCornerRadius(dp(8));
        eb.setColor(0x14FFFFFF);
        eb.setStroke(Math.max(1, dp(1)), 0x1AFFFFFF);
        edit.setBackground(eb);
        edit.setPadding(dp(12), dp(9), dp(12), dp(9));
        searchRow.addView(edit, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = new TextView(this);
        go.setText("搜索");
        go.setTextSize(13);
        go.setTextColor(Color.WHITE);
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(14), dp(9), dp(14), dp(9));
        GradientDrawable gb = new GradientDrawable();
        gb.setCornerRadius(dp(8));
        gb.setColor(0xFF3D8BFF);
        go.setBackground(gb);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = dp(8);
        searchRow.addView(go, glp);

        box.addView(searchRow, matchWrapTop(dp(14)));

        box.addView(sheetMsgRow("搜不到番剧？点右上「+ 弹幕」载入本地文件（xml / json / ass）"),
                matchWrapTop(dp(4)));

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        addSheetList(box, list);
        pushSheetPanel(box);

        final Runnable doSearch = new Runnable() {
            @Override
            public void run() {
                final String kw = edit.getText().toString().trim();
                if (kw.length() == 0) {
                    showHint("先输个番剧名");
                    return;
                }
                hideIme(edit);
                list.removeAllViews();
                list.addView(sheetMsgRow("正在搜索…"));
                if (danmuManager == null) {
                    danmuManager = new DanmuManager(PlayerActivity.this);
                }
                danmuManager.searchAsync(kw, new DanmuManager.ListCallback<DanmuManager.Anime>() {
                    @Override
                    public void onResult(List<DanmuManager.Anime> res, String error) {
                        list.removeAllViews();
                        if (res.isEmpty()) {
                            list.addView(sheetMsgRow(error != null
                                    ? "搜索失败：" + error
                                    : "没搜到「" + kw + "」，换个关键词试试"));
                            return;
                        }
                        for (int i = 0; i < res.size(); i++) {
                            final DanmuManager.Anime a = res.get(i);
                            list.addView(sheetNavRow(a.title, animeTypeLine(a), null, true,
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            showDanmuEpisodesSheet(a);
                                        }
                                    }));
                        }
                    }
                });
            }
        };

        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch.run();
            }
        });
        edit.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                doSearch.run();
                return true;
            }
        });
    }

    private static String animeTypeLine(DanmuManager.Anime a) {
        StringBuilder sb = new StringBuilder();
        if (a.type != null && a.type.length() > 0) {
            sb.append(a.type);
        }
        if (a.year > 0) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(a.year);
        }
        if (sb.length() == 0) {
            sb.append("点开选剧集");
        }
        return sb.toString();
    }

    private void showDanmuEpisodesSheet(final DanmuManager.Anime a) {
        LinearLayout box = sheetBox();
        box.addView(sheetBackHead(a.title));

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(sheetMsgRow("正在读取剧集…"));
        addSheetList(box, list);
        pushSheetPanel(box);

        if (danmuManager == null) {
            danmuManager = new DanmuManager(this);
        }
        danmuManager.episodesAsync(a.id, new DanmuManager.ListCallback<DanmuManager.Ep>() {
            @Override
            public void onResult(List<DanmuManager.Ep> res, String error) {
                list.removeAllViews();
                if (res.isEmpty()) {
                    list.addView(sheetMsgRow(error != null
                            ? "读取剧集失败：" + error
                            : "这部番下面没有剧集"));
                    return;
                }
                for (int i = 0; i < res.size(); i++) {
                    final DanmuManager.Ep e = res.get(i);
                    String label = e.number > 0 ? "第 " + e.number + " 集"
                            : (e.title.length() > 0 ? e.title : "第 " + (i + 1) + " 集");
                    String sub = e.number > 0 && e.title.length() > 0 ? e.title : null;
                    list.addView(sheetNavRow(label, sub, null, false, new Runnable() {
                        @Override
                        public void run() {
                            applyManualDanmu(e);
                        }
                    }));
                }
            }
        });
    }

    private void applyManualDanmu(final DanmuManager.Ep e) {
        if (danmuManager == null) {
            danmuManager = new DanmuManager(this);
        }
        showHint("正在下载这一集的弹幕…");
        danmuManager.loadEpisodeAsync(itemGuid, e.id, new DanmuManager.Callback() {
            @Override
            public void onStatus(String msg) {
                showHint(msg);
            }

            @Override
            public void onLoaded(List<DanmuView.DanmuComment> list, String matchedName) {
                if (danmuView == null) {
                    return;
                }
                danmuView.load(list, DanmuManager.offsetSec(PlayerActivity.this));
                danmuView.seekToTime(currentMs());

                applyDanmuVisibility(View.VISIBLE);
                danmuView.start();
                showHint("弹幕已加载 · " + matchedName);

                closeOptionSheet();
            }

            @Override
            public void onFailed(String reason) {
                showHint(reason);
            }
        });
    }

    private View sheetMsgRow(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFF8B939F);
        t.setTextSize(13);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        return t;
    }

    private void hideIme(View v) {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && v.getWindowToken() != null) {
                imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void showDanmuServerDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF1E1E1E);
        cardBg.setCornerRadius(dp(18));
        cardBg.setStroke(Math.max(1, dp(1)), 0xFF343434);
        card.setBackground(cardBg);
        card.setPadding(dp(22), dp(20), dp(22), dp(14));

        TextView title = new TextView(this);
        title.setText("弹幕服务器");
        title.setTextColor(0xFFF2F2F2);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView desc = new TextView(this);

        desc.setText("需先在 NAS 上运行 dandanplay 兼容的弹幕服务");
        desc.setTextColor(0xFF8A8A8A);
        desc.setTextSize(12);
        desc.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        card.addView(desc, dlp);

        final EditText edit = new EditText(this);
        edit.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        edit.setText(DanmuManager.serverUrl(this));
        edit.setHint("http://192.168.1.10:9321");
        edit.setHintTextColor(0xFF5E5E5E);
        edit.setTextColor(0xFFEDEDED);
        edit.setTextSize(14);
        edit.setSingleLine(true);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0xFF2A2A2A);
        boxBg.setCornerRadius(dp(10));
        boxBg.setStroke(Math.max(1, dp(1)), 0xFF3C3C3C);
        edit.setBackground(boxBg);
        edit.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(16);
        card.addView(edit, elp);

        TextView foot = new TextView(this);
        foot.setText("留空则自动使用 NAS 的 IP（9321 端口）");
        foot.setTextColor(0xFF7C7C7C);
        foot.setTextSize(12);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(10);
        card.addView(foot, flp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(18);

        TextView cancel = new TextView(this);
        cancel.setText("取消");
        cancel.setTextColor(0xFFB4B4B4);
        cancel.setTextSize(15);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(18), dp(10), dp(18), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideIme(edit);
                dialog.dismiss();
            }
        });
        row.addView(cancel);

        TextView save = new TextView(this);
        save.setText("保存");
        save.setTextColor(Color.WHITE);
        save.setTextSize(15);
        save.setGravity(Gravity.CENTER);
        save.setPadding(dp(24), dp(10), dp(24), dp(10));
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setColor(0xFF0B6BFF);
        saveBg.setCornerRadius(dp(10));
        save.setBackground(saveBg);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DanmuManager.setServerUrl(PlayerActivity.this, edit.getText().toString());
                hideIme(edit);
                dialog.dismiss();
                showHint("已保存，重新匹配后生效");
                scheduleHide();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(6);   
        row.addView(save, slp);

        card.addView(row, rlp);

        showCardDialog(dialog, card);
    }

    private void showCastMenu() {
        if (port <= 0) {
            showHint("代理未就绪，没法投屏");
            return;
        }
        if (mediaGuid.length() == 0) {
            showHint("缺少媒体信息，没法投屏");
            return;
        }
        showHint("正在搜索同一网络下的电视…");
        Cast.discover(this, new Cast.DiscoverCallback() {
            @Override
            public void onResult(List<Cast.Device> devices, String error) {
                hideHint();
                if (devices == null || devices.isEmpty()) {
                    showEmptyCastDialog(error);
                    return;
                }
                showCastDeviceDialog(devices);
            }
        });
    }

    private void showCastDeviceDialog(List<Cast.Device> devices) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1E1E1E);
        bg.setCornerRadius(dp(18));
        bg.setStroke(Math.max(1, dp(1)), 0xFF343434);
        card.setBackground(bg);
        card.setPadding(dp(22), dp(20), dp(22), dp(14));

        TextView title = new TextView(this);
        title.setText("投屏到");
        title.setTextColor(0xFFF2F2F2);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("选择要投屏的设备");
        sub.setTextColor(0xFF8A8A8A);
        sub.setTextSize(12);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(10);
        card.addView(sub, slp);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < devices.size(); i++) {
            final Cast.Device dev = devices.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(0xFF2A2A2A);
            rowBg.setCornerRadius(dp(12));
            row.setBackground(rowBg);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setClickable(true);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText(dev.name.length() > 0 ? dev.name : "未知设备");
            name.setTextColor(0xFFEDEDED);
            name.setTextSize(15);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(name);
            if (dev.model != null && dev.model.trim().length() > 0) {
                TextView model = new TextView(this);
                model.setText(dev.model.trim());
                model.setTextColor(0xFF7C7C7C);
                model.setTextSize(11.5f);
                model.setSingleLine(true);
                model.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                mlp.topMargin = dp(3);
                texts.addView(model, mlp);
            }
            row.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView arrow = new TextView(this);
            arrow.setText("›");
            arrow.setTextColor(0xFF6E6E6E);
            arrow.setTextSize(19);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = dp(10);
            row.addView(arrow, alp);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    doCast(dev);
                }
            });

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = i == 0 ? 0 : dp(8);
            list.addView(row, rlp);
        }

        if (devices.size() > 4) {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            sv.addView(list);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(280));
            vlp.topMargin = dp(14);
            card.addView(sv, vlp);
        } else {
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.topMargin = dp(14);
            card.addView(list, vlp);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(12);

        TextView cancel = new TextView(this);
        cancel.setText("取消");
        cancel.setTextColor(0xFFB4B4B4);
        cancel.setTextSize(15);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(18), dp(10), dp(18), dp(10));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        row.addView(cancel);
        card.addView(row, blp);

        showCardDialog(dialog, card);
    }

    private void showEmptyCastDialog(String error) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1E1E1E);
        bg.setCornerRadius(dp(18));
        bg.setStroke(Math.max(1, dp(1)), 0xFF343434);
        card.setBackground(bg);
        card.setPadding(dp(22), dp(20), dp(22), dp(14));

        TextView title = new TextView(this);
        title.setText("没找到可投屏的设备");
        title.setTextColor(0xFFF2F2F2);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("请确认以下几点");
        sub.setTextColor(0xFF8A8A8A);
        sub.setTextSize(12);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(10);
        card.addView(sub, slp);

        String[] tips = {
                "手机和电视连在同一个 WiFi",
                "电视已开启投屏 / DLNA 接收",
                "路由器没有开启 AP 隔离"
        };
        for (int i = 0; i < tips.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);

            View dot = new View(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(0xFF6E6E6E);
            dot.setBackground(dotBg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(4), dp(4));
            dlp.topMargin = dp(8);      
            dlp.rightMargin = dp(9);
            row.addView(dot, dlp);

            TextView t = new TextView(this);
            t.setText(tips[i]);
            t.setTextColor(0xFFC9C9C9);
            t.setTextSize(13);
            t.setLineSpacing(dp(2), 1f);
            row.addView(t, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = i == 0 ? dp(14) : dp(10);
            card.addView(row, rlp);
        }

        if (error != null && error.trim().length() > 0) {
            TextView err = new TextView(this);
            err.setText("错误：" + error.trim());
            err.setTextColor(0xFF7C7C7C);
            err.setTextSize(11.5f);
            err.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = dp(14);
            card.addView(err, elp);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(18);

        TextView ok = new TextView(this);
        ok.setText("知道了");
        ok.setTextColor(Color.WHITE);
        ok.setTextSize(15);
        ok.setGravity(Gravity.CENTER);
        ok.setPadding(dp(26), dp(10), dp(26), dp(10));
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(0xFF0B6BFF);
        okBg.setCornerRadius(dp(10));
        ok.setBackground(okBg);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        row.addView(ok);
        card.addView(row, blp);

        showCardDialog(dialog, card);
    }

    private void showCardDialog(Dialog dialog, View card) {
        dialog.setContentView(card);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams wlp = win.getAttributes();
            wlp.dimAmount = 0.62f;
            win.setAttributes(wlp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        if (win != null) {
            int screenW = getResources().getDisplayMetrics().widthPixels;
            win.setLayout(Math.min(dp(380), (int) (screenW * 0.82f)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void doCast(final Cast.Device device) {
        LocalServer ls = MainActivity.proxyServer();
        if (ls == null) {
            showHint("代理未就绪");
            return;
        }
        int lanPort = ls.openLan();
        String ip = Cast.lanIp();
        if (lanPort == 0 || ip.length() == 0) {
            showHint("拿不到局域网地址，请确认手机连了 WiFi");
            return;
        }
        final String url = "http://" + ip + ":" + lanPort + "/v/api/v1/media/range/" + mediaGuid;
        showHint("正在投屏到 " + device.name + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Cast.play(device, url, title);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            castDevice = device.name;
                            showHint("已投屏到 " + device.name + "（手机上已暂停）");
                            try {
                                if (mp != null && mp.isPlaying()) {
                                    mp.pause();
                                    updatePlayIcon();
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            hideHint();
                            showProblem("投屏失败：" + e.getMessage()
                                    + "\n\n部分电视只支持 mp4/H.264，mkv 源可能放不了。");
                        }
                    });
                }
            }
        }, "fntv-cast").start();
    }

    private void stopCast() {
        castDevice = "";
        LocalServer ls = MainActivity.proxyServer();
        if (ls != null) {
            ls.closeLan();
        }
    }

    private void buildLockButton() {
        tvLock = new IconButton(IconButton.LOCK, 0.52f);
        GradientDrawable lockBg = new GradientDrawable();
        lockBg.setShape(GradientDrawable.OVAL);
        lockBg.setColor(0xE6000000);
        lockBg.setStroke(Math.max(1, dp(1)), 0x40FFFFFF);
        tvLock.setBackground(lockBg);
        tvLock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLocked(!locked);
            }
        });
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(44), dp(44));
        llp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        llp.rightMargin = dp(12);
        root.addView(tvLock, llp);
        tvLock.setVisibility(View.GONE);
        tvLock.setLockClosed(false);
    }

    private static final long LOCK_BTN_LINGER_MS = 1800;

    private void updateLockButton() {
        if (tvLock == null) {
            return;
        }
        if (locked) {
            return;
        }
        ui.removeCallbacks(hideLockButton);
        tvLock.animate().cancel();
        tvLock.setAlpha(1f);
        tvLock.setVisibility(controlsVisible ? View.VISIBLE : View.GONE);
    }

    private void flashLockButton() {
        if (tvLock == null) {
            return;
        }
        ui.removeCallbacks(hideLockButton);
        tvLock.animate().cancel();
        tvLock.setVisibility(View.VISIBLE);
        tvLock.animate().alpha(1f).setDuration(120).start();
        if (locked) {
            ui.postDelayed(hideLockButton, LOCK_BTN_LINGER_MS);
        }
    }

    private void hideLockButtonNow() {
        if (tvLock == null) {
            return;
        }
        ui.removeCallbacks(hideLockButton);
        tvLock.animate().cancel();
        tvLock.setAlpha(1f);
        tvLock.setVisibility(View.GONE);
    }

    private final Runnable hideLockButton = new Runnable() {
        @Override
        public void run() {
            if (!locked || tvLock == null) {
                return;
            }
            tvLock.animate().cancel();
            tvLock.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (locked && tvLock != null) {
                        tvLock.setVisibility(View.GONE);
                        tvLock.setAlpha(1f);
                    }
                }
            }).start();
        }
    };

    private void setLocked(boolean on) {
        if (locked == on) {
            return;
        }
        locked = on;
        tvLock.setLockClosed(on);
        if (on) {
            controlsVisible = false;
            controls.animate().cancel();
            controls.setVisibility(View.GONE);

            applySystemBars(false);

            flashLockButton();
            showHint("已锁定 · 轻点屏幕显示解锁按钮");
        } else {
            ui.removeCallbacks(hideLockButton);
            controls.setVisibility(View.VISIBLE);
            controls.setAlpha(1f);
            setControlsVisible(true);
            updateLockButton();
            showHint("已解锁");
        }
    }

    private boolean settingsReallyOpen() {
        return settingsOpen && settingsDialog != null && settingsDialog.isShowing();
    }

    private void setControlsVisible(boolean visible) {
        if (locked && visible) {
            return;
        }

        if ((cloudSheetOpen || qualitySheetOpen) && visible) {
            return;
        }

        if (!visible && settingsReallyOpen()) {
            return;
        }
        controlsVisible = visible;

        updateLockButton();

        applySystemBars(visible);
        controls.animate().cancel();
        if (visible) {
            controls.setVisibility(View.VISIBLE);
            controls.animate().alpha(1f).setDuration(150).start();
            scheduleHide();
        } else {
            controls.animate().alpha(0f).setDuration(150).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (!controlsVisible) {
                        controls.setVisibility(View.GONE);
                    }
                }
            }).start();
        }
    }

    private void scheduleHide() {
        ui.removeCallbacks(hideControls);
        if (!locked && !settingsReallyOpen()) {
            ui.postDelayed(hideControls, 4000);
        }
    }

    private void showHint(String text) {
        tvHint.setText(text);
        tvHint.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideHintRunnable);
        ui.postDelayed(hideHintRunnable, 1400);
    }

    private void hideHint() {
        ui.removeCallbacks(hideHintRunnable);
        tvHint.setVisibility(View.GONE);
    }

    private void refreshProgress() {
        if (!prepared || dragging) {
            return;
        }
        try {
            int pos = (int) (mp.getCurrentPosition() / 1000);
            int total = (int) (mp.getDuration() / 1000);
            if (total > 0 && bar.getMax() != total) {
                bar.setMax(total);
                durationSec = total;
                tvDur.setText(fmt(total));
            }
            bar.setProgress(pos);
            tvCur.setText(fmt(pos));
            if (pos - lastRecordedTs >= 15) {
                recordPlayback(pos);
            }
        } catch (Exception ignored) {
        }
    }

    private void maybeSkipOpening() {
        if (skipOpening <= 0) {
            return;
        }
        if (currentSec() >= skipOpening - 5) {
            return;
        }
        tvHint.setText("片头 " + fmt(skipOpening) + " 秒 · 点此跳过");
        tvHint.setVisibility(View.VISIBLE);
        tvHint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seekTo(skipOpening);
                hideHint();
            }
        });
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                tvHint.setOnClickListener(null);
                tvHint.setVisibility(View.GONE);
            }
        }, 8000);
    }

    private void onPlaybackError(PlaybackException e) {
        Log.e(TAG, "player error code=" + e.errorCode + " msg=" + e.getMessage(), e);

        final int pos = bar != null ? bar.getProgress() : 0;

        if (errorHandled) {
            return;
        }
        errorHandled = true;

        ui.removeCallbacks(tick);
        prepared = false;

        String reason = describeError(e);
        final String msg = reason + "\n错误码 " + e.errorCode
                + "\n\n片源地址失效、网络断了，或者这台设备确实解不了这个编码。"
                + "\n可以让 NAS 转码成 H.264/AAC 再播（会占用服务器 CPU）。";

        if (!cloudLinks.isEmpty()) {
            if (isFinishing()) {
                return;
            }
            if (inBackground) {
                pendingError = reason;
                return;
            }
            showCloudErrorView(httpStatusOf(e));
            return;
        }

        if (!autoFellBack) {
            autoFellBack = true;
            releasePlayer();
            Log.i(TAG, "auto fallback to transcode at " + pos + "s");
            Toast.makeText(this, "播放失败，已切换转码播放", Toast.LENGTH_LONG).show();
            Intent r = new Intent();
            r.putExtra("transcode", true);
            r.putExtra("position", pos);
            setResult(RESULT_OK, r);
            finishPlayer("error-auto-transcode");
            return;
        }

        if (isFinishing()) {
            return;
        }

        if (inBackground) {
            pendingError = msg;
            return;
        }
        showPlaybackErrorDialog(msg, pos);
    }

    private static String describeError(PlaybackException e) {
        switch (e.errorCode) {
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:
                return "连不上片源服务器";
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:
                return "连接片源超时";
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
                return "片源返回了错误状态码（直链可能已过期或鉴权失败）";
            case PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND:
                return "片源地址不存在（直链可能已过期）";
            case PlaybackException.ERROR_CODE_IO_NO_PERMISSION:
                return "没有读取片源的权限";
            case PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED:
                return "明文 HTTP 被系统拦截";
            case PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE:
                return "读取位置超出范围（片源可能不完整）";
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
                return "文件结构异常，解不出来";
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
                return "不支持的容器格式";
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED:
                return "播放列表（m3u8）格式异常";
            case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:
                return "解码器初始化失败";
            case PlaybackException.ERROR_CODE_DECODING_FAILED:
                return "解码失败（这台设备解不了这个编码）";
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
                return "不支持的音视频格式";
            case PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED:
                return "音频轨道初始化失败";
            case PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED:
                return "音频输出失败";
            default:
                return "播放器内部错误";
        }
    }

    private static int httpStatusOf(Throwable e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof com.google.android.exoplayer2.upstream.HttpDataSource
                    .InvalidResponseCodeException) {
                return ((com.google.android.exoplayer2.upstream.HttpDataSource
                        .InvalidResponseCodeException) t).responseCode;
            }
            t = t.getCause();
        }
        return 0;
    }

    private void showPlaybackErrorDialog(String msg, final int pos) {
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("播放失败")
                .setMessage(msg);
        if (!cloudLinks.isEmpty()) {
            b.setPositiveButton("换画质", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    showCloudQualityMenu();
                }
            });
        } else {
            b.setPositiveButton("转码播放", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    Intent r = new Intent();
                    r.putExtra("transcode", true);
                    r.putExtra("position", pos);
                    setResult(RESULT_OK, r);
                    finishPlayer("error-transcode");
                }
            });
        }
        b.setNeutralButton("接口日志", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        setResult(RESULT_OK, new Intent().putExtra("open_log", true));
                        finishPlayer("error-log");
                    }
                })
                .setNegativeButton("关闭", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        finishPlayer("error-close");
                    }
                })
                .setCancelable(false)
                .show();
    }

    private void showCloudErrorView(int httpStatus) {
        if (isFinishing()) {
            return;
        }

        dismissQualityPanel();
        dismissCloudSheetPanel();
        hideCloudErrorView();
        ui.removeCallbacks(hideControls);
        setControlsVisible(false);
        setDanmuForSheet(true);

        String who = cloudName.length() > 0 ? cloudName : "网盘";
        StringBuilder sb = new StringBuilder();
        sb.append(who).append(" 直链播放异常，可能原因：")
                .append("网盘挂载连接断开、触发网盘风控、网盘限制非会员操作。");
        if (httpStatus > 0) {
            sb.append("（").append(httpStatus).append("）。");
        }
        sb.append("建议尝试切换其他画质");

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        col.setBackgroundColor(Color.BLACK);
        col.setPadding(dp(22), dp(24), dp(22), dp(24));

        ImageView errIcon = new ImageView(this);
        errIcon.setImageResource(R.drawable.ic_playback_error);
        errIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        col.addView(errIcon, new LinearLayout.LayoutParams(dp(84), dp(70)));

        TextView msg = new TextView(this);
        msg.setText(sb.toString());
        msg.setTextColor(0xFFC9C9C9);
        msg.setTextSize(15);
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(dp(5), 1f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(26);
        col.addView(msg, mlp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(26);

        TextView nas = errorButton("NAS 代理播放", 0xFF333333);
        nas.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideCloudErrorView();
                switchPlayMode("nas");
            }
        });
        row.addView(nas, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));

        TextView other = errorButton("播放其他画质", 0xFF0B6BFF);
        other.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeCloudErrorView();
                showCloudQualityMenu();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
        olp.leftMargin = dp(14);
        row.addView(other, olp);

        col.addView(row, rlp);

        cloudErrorView = col;
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        col.setAlpha(0f);
        col.animate().alpha(1f).setDuration(160).start();
    }

    private TextView errorButton(String text, int bgColor) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), 0, dp(20), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(bgColor);
        b.setBackground(bg);
        return b;
    }

    private void hideCloudErrorView() {
        if (cloudErrorView == null) {
            return;
        }
        View v = cloudErrorView;
        cloudErrorView = null;
        v.animate().cancel();
        if (v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
        setControlsVisible(true);
        setDanmuForSheet(false);
    }

    private void removeCloudErrorView() {
        if (cloudErrorView == null) {
            return;
        }
        View v = cloudErrorView;
        cloudErrorView = null;
        v.animate().cancel();
        if (v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
    }

    private void dismissQualityPanel() {
        if (qualityDialog != null) {
            qualityDialog.dismiss();
        }
    }

    private void dismissCloudSheetPanel() {
        if (cloudSheetDialog != null) {
            cloudSheetDialog.dismiss();
        }
    }

    private void setDanmuForSheet(boolean sheetOpen) {
        if (danmuView == null) {
            return;
        }
        if (sheetOpen) {
            if (!sheetHidesDanmu) {
                danmuVisBeforeSheet = danmuView.getVisibility();
                sheetHidesDanmu = true;
            }
            danmuView.setVisibility(View.INVISIBLE);
        } else if (sheetHidesDanmu) {
            danmuView.setVisibility(danmuVisBeforeSheet);
            danmuVisBeforeSheet = -1;
            sheetHidesDanmu = false;
        }
    }

    private void applyDanmuVisibility(int vis) {
        if (danmuView == null) {
            return;
        }
        if (sheetHidesDanmu) {
            danmuVisBeforeSheet = vis;
            return;
        }
        danmuView.setVisibility(vis);
    }

    private void showFatal(String msg) {
        new AlertDialog.Builder(this)
                .setMessage(msg)
                .setPositiveButton("关闭", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        finishPlayer("fatal-close");
                    }
                })
                .setCancelable(false)
                .show();
    }

    private void showProblem(String msg) {
        if (isFinishing()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }

    private void applyImmersive() {
        applySystemBars(false);
    }

    private void applySystemBars(boolean showStatusBar) {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        if (!showStatusBar) {
            flags |= View.SYSTEM_UI_FLAG_FULLSCREEN;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);

        Window win = getWindow();
        win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        win.setStatusBarColor(Color.TRANSPARENT);
        applyTopBarInset(showStatusBar);
    }

    private void applyTopBarInset(boolean statusBarShown) {
        if (topBar == null) {
            return;
        }
        int extra = statusBarShown ? statusBarHeightPx() : 0;
        topBar.setPadding(dp(6), dp(6) + extra, dp(6), dp(6));
    }

    private int statusBarHeightPx() {
        int inset = 0;
        try {
            View decor = getWindow().getDecorView();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.view.WindowInsets wi = decor.getRootWindowInsets();
                if (wi != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        inset = wi.getInsets(android.view.WindowInsets.Type.statusBars()).top;
                    } else {
                        inset = wi.getSystemWindowInsetTop();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        int resPx = 0;
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resId > 0) {
            try {
                resPx = getResources().getDimensionPixelSize(resId);
            } catch (Exception ignored) {
            }
        }
        if (resPx <= 0) {
            resPx = dp(24);
        }
        return Math.max(inset, resPx);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                layoutVideo();
                applySystemBars(controlsVisible);
            }
        }, 120);
    }

    @Override
    protected void onPause() {
        super.onPause();

        boolean inPip = isInPictureInPictureMode();
        Log.i(TAG, "onPause pip=" + inPip + " prepared=" + prepared
                + " playing=" + (mp != null && mp.isPlaying()) + " finishing=" + isFinishing());
        if (!inPip) {
            inBackground = true;
        }
        if (danmuView != null) {
            danmuView.pause();
        }
        if (mp != null && prepared) {
            try {
                recordPlayback(currentSec());
                if (!inPip && mp.isPlaying()) {
                    pausedByLifecycle = true;
                    mp.pause();
                    updatePlayIcon();
                }
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        inBackground = false;
        Log.i(TAG, "onResume surfaceReady=" + surfaceReady + " prepared=" + prepared
                + " attached=" + displayAttached + " wantPlaying=" + wantPlaying
                + " pausedByLifecycle=" + pausedByLifecycle + " finishing=" + isFinishing());

        applySystemBars(controlsVisible);

        if (mp != null && prepared && surfaceReady && !displayAttached) {
            try {
                mp.setVideoSurfaceHolder(holder);
                displayAttached = true;
            } catch (Exception ignored) {
            }
        }
        resumeIfNeeded();
        if (pendingError != null && !isFinishing()) {
            String m = pendingError;
            pendingError = null;
            if (!cloudLinks.isEmpty()) {
                showCloudErrorView(0);
            } else {
                showPlaybackErrorDialog(m, currentSec());
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        Log.i(TAG, "onStop finishing=" + isFinishing() + " changingConfig=" + isChangingConfigurations());
    }

    @Override
    protected void onDestroy() {
        inBackground = true;
        Log.i(TAG, "onDestroy finishing=" + isFinishing());
        ui.removeCallbacksAndMessages(null);
        if (danmuManager != null) {
            danmuManager.cancel();
        }
        if (danmuView != null) {
            danmuView.stop();
        }
        stopCast();
        if (mp != null) {
            try {
                mp.stop();
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        super.onDestroy();
    }

    private void finishPlayer(String why) {
        Log.i(TAG, "finish: " + why + " prepared=" + prepared
                + " surfaceReady=" + surfaceReady + " inBackground=" + inBackground);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (settingsReallyOpen()) {
            closeSettings();
            return;
        }
        settingsOpen = false;
        if (locked) {
            setLocked(false);
            return;
        }
        finishPlayer("onBackPressed");
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        if (inPip) {
            controlsVisible = false;
            controls.setVisibility(View.GONE);

            hideLockButtonNow();
        } else if (locked) {
            controlsVisible = false;
            controls.setVisibility(View.GONE);
            updateLockButton();
        } else {
            controls.setVisibility(View.VISIBLE);
            controls.setAlpha(1f);
            setControlsVisible(true);
        }
    }

    private void recordPlayback(final int ts) {
        if (port <= 0 || itemGuid.length() == 0 || ts <= 0 || ts == lastRecordedTs) {
            return;
        }
        lastRecordedTs = ts;
        final int total = durationSec > 0 ? durationSec : ts;
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    JSONObject body = new JSONObject();
                    body.put("item_guid", itemGuid);
                    body.put("media_guid", mediaGuid);
                    body.put("ts", ts);
                    body.put("duration", total);
                    body.put("guid", itemGuid);
                    body.put("create_time", System.currentTimeMillis() / 1000);
                    byte[] data = body.toString().getBytes("UTF-8");

                    conn = (HttpURLConnection) new URL(
                            "http://127.0.0.1:" + port + "/v/api/v1/play/record").openConnection();
                    conn.setRequestMethod("POST");
                    conn.setDoOutput(true);
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(8000);
                    conn.setFixedLengthStreamingMode(data.length);
                    conn.setRequestProperty("Content-Type", "application/json");
                    OutputStream os = conn.getOutputStream();
                    os.write(data);
                    os.close();
                    Log.i(TAG, "record ts=" + ts + " -> " + conn.getResponseCode());
                } catch (Exception e) {
                    Log.w(TAG, "record failed: " + e);
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
            }
        }, "fntv-record").start();
    }

    private static String fmt(int sec) {
        int s = Math.max(0, sec);
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int ss = s % 60;
        if (h > 0) {
            return h + ":" + pad(m) + ":" + pad(ss);
        }
        return pad(m) + ":" + pad(ss);
    }

    private static String pad(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}
