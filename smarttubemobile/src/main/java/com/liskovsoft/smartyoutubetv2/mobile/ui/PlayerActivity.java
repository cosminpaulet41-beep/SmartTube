package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.OrientationEventListener;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.video.VideoListener;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.CommentsController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.HQDialogController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysData;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.feed.FeedAdapter;
import com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue;
import com.liskovsoft.smartyoutubetv2.mobile.widget.DimSheet;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobilePrefs;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;
import com.liskovsoft.smartyoutubetv2.mobile.widget.SheetMenu;
import com.liskovsoft.smartyoutubetv2.mobile.widget.RatioFrameLayout;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.reactivex.disposables.Disposable;

/**
 * Playerul pentru telefon: clipul sus, glisezi în sus pentru tot ecranul și în jos înapoi,
 * dublă atingere stânga/dreapta pentru ±10 s, iar sub clip titlul, canalul, butoanele, comentariile și sugestiile.<br/>
 * The phone player: the video on top, swipe up for full screen and down to go back,
 * double tap left/right for ±10 s, and below the video the title, channel, buttons, comments and suggestions.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class PlayerActivity extends BaseActivity implements PlaybackView, FeedAdapter.Callback, ShortsUi.Host, PlaybackService.Controls {
    private static final long SEEK_STEP_MS = 10_000;
    private static final long CONTROLS_HIDE_MS = 3_500;
    private static final long SEEK_STREAK_MS = 700;
    private static final int FLING_MIN_VELOCITY = 900;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, Integer> mButtonStates = new HashMap<>();
    private final List<VideoGroup> mSuggestionGroups = new ArrayList<>();
    private PlaybackPresenter mPresenter;
    private ExoPlayerInitializer mPlayerInitializer;
    private ExoPlayerController mController;
    private SimpleExoPlayer mPlayer;
    private PlayerView mPlayerView;
    private RatioFrameLayout mVideoFrame;
    private View mControls;
    private ImageView mPlayPause;
    private ProgressBar mBuffering;
    private ProgressBar mLoading;
    private ProgressBar mMiniProgress;
    private SeekBar mSeekBar;
    private TextView mTime;
    private TextView mControlsTitle;
    private ImageView mFullscreenButton;
    private ImageView mCcButton;
    private TextView mSeekFeedbackLeft;
    private TextView mSeekFeedbackRight;
    private RecyclerView mInfoList;
    private RecyclerView mSideList;
    private FeedAdapter mInfoAdapter;
    private FeedAdapter mSideAdapter;
    private View mInfoView;
    private LinearLayout mActions;
    private OrientationEventListener mOrientationListener;
    private Disposable mCommentsAction;
    private String mCommentsKey;
    private String mTitle;
    private String mChannelIconUrl;
    private boolean mEngineBlocked;
    private boolean mFullscreen;
    private boolean mSeekBarTracking;
    private boolean mWasInPip;
    private int mReleaseOrientationWhen; // 0 nimic, 1 când e culcat, 2 când e în picioare / 0 none, 1 when landscape, 2 when portrait
    private int mSeekStreakSide;
    private long mSeekStreakTotalMs;
    private long mLastSeekTapMs;
    private boolean mStreakTouch;
    private boolean mFinishing;
    private boolean mUserFinish;
    private boolean mShortsMode;
    private ShortsUi mShortsUi;
    private boolean mMinimized;
    private boolean mSurfaceTaken;
    private boolean mLeavingApp;
    private boolean mServiceStarted;
    private long mOwnStartMs;
    private AudioManager mAudioManager;
    private int mVolumeStart;
    private View mFsSuggestions;
    private RecyclerView mFsList;
    private FeedAdapter mFsAdapter;
    private TextView mTip;
    private TextView mVolumeText;
    private static WeakReference<PlayerActivity> sActive;
    private final Runnable mHideTip = () -> mTip.setVisibility(View.GONE);
    private final Runnable mHideVolume = () -> mVolumeText.setVisibility(View.GONE);

    private final VideoListener mVideoListener = new VideoListener() {
        @Override
        public void onRenderedFirstFrame() {
            if (mShortsMode && mShortsUi != null) {
                mShortsUi.onVideoReady();
            }
        }
    };

    private final Runnable mUpdateProgress = this::updateProgressLoop;
    private final Runnable mHideControls = () -> showControls(false);
    private final Runnable mHideSeekFeedback = this::hideSeekFeedback;

    private final Player.EventListener mUiListener = new Player.EventListener() {
        @Override
        public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
            updatePlayState();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_player);

        mPlayerInitializer = new ExoPlayerInitializer(this);
        mPresenter = PlaybackPresenter.instance(this);
        mPresenter.setView(this);
        mController = new ExoPlayerController(this, mPresenter);

        sActive = new WeakReference<>(this);
        mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        setupViews();
        mShortsUi = new ShortsUi(findViewById(R.id.hm_shorts_layer), this);
        setupGestures();
        setupOrientationListener();
        applyLayout();

        mPresenter.onViewInitialized();
    }

    // ===== Ecranul / the screen =====

    private void setupViews() {
        mVideoFrame = findViewById(R.id.hm_video_frame);
        mPlayerView = findViewById(R.id.hm_player_view);
        mControls = findViewById(R.id.hm_controls);
        mPlayPause = findViewById(R.id.hm_play_pause);
        mBuffering = findViewById(R.id.hm_buffering);
        mLoading = findViewById(R.id.hm_loading);
        mMiniProgress = findViewById(R.id.hm_mini_progress);
        mSeekBar = findViewById(R.id.hm_seek);
        mTime = findViewById(R.id.hm_time);
        mControlsTitle = findViewById(R.id.hm_controls_title);
        mFullscreenButton = findViewById(R.id.hm_fullscreen);
        mCcButton = findViewById(R.id.hm_cc);
        mSeekFeedbackLeft = findViewById(R.id.hm_seek_feedback_left);
        mSeekFeedbackRight = findViewById(R.id.hm_seek_feedback_right);
        mInfoList = findViewById(R.id.hm_info_list);
        mSideList = findViewById(R.id.hm_side_list);

        mPlayerView.setUseController(false);
        mPlayerView.setShutterBackgroundColor(Color.BLACK);
        mPlayerView.setKeepContentOnPlayerReset(true);
        mPlayerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);

        int roundBg = 0x59000000;
        mSeekFeedbackLeft.setBackground(MobileUi.rounded(roundBg, MobileUi.dp(this, 20)));
        mSeekFeedbackRight.setBackground(MobileUi.rounded(roundBg, MobileUi.dp(this, 20)));

        View playFrame = findViewById(R.id.hm_play_pause_frame);
        playFrame.setBackground(MobileUi.ripple(MobileUi.oval(0x40000000), MobileUi.oval(Color.WHITE)));
        playFrame.setOnClickListener(v -> togglePlay());

        for (int id : new int[] {R.id.hm_prev, R.id.hm_next, R.id.hm_minimize, R.id.hm_settings, R.id.hm_cc, R.id.hm_fullscreen}) {
            findViewById(id).setBackground(MobileUi.borderlessRipple());
        }

        findViewById(R.id.hm_prev).setOnClickListener(v -> {
            mPresenter.onPreviousClicked();
            scheduleHideControls();
        });
        findViewById(R.id.hm_next).setOnClickListener(v -> {
            mPresenter.onNextClicked();
            scheduleHideControls();
        });
        findViewById(R.id.hm_minimize).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.hm_settings).setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_player_settings));
        mCcButton.setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.lb_control_closed_captioning));
        mFullscreenButton.setOnClickListener(v -> setFullscreenByUser(!mFullscreen));

        mSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    long duration = getDurationMs();
                    mTime.setText(formatTime(duration * progress / 1000) + " / " + formatTime(duration));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mSeekBarTracking = true;
                mHandler.removeCallbacks(mHideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                mSeekBarTracking = false;
                long duration = getDurationMs();
                if (duration > 0) {
                    long position = duration * seekBar.getProgress() / 1000;
                    setPositionMs(position);
                    mPresenter.onSeekPositionChanged(position);
                }
                scheduleHideControls();
            }
        });

        // Informațiile de sub clip și sugestiile / info below the video and suggestions
        mInfoView = LayoutInflater.from(this).inflate(R.layout.hm_player_info, new android.widget.FrameLayout(this), false);
        mActions = mInfoView.findViewById(R.id.hm_actions);
        setupInfoView();

        mInfoAdapter = new FeedAdapter(this, this);
        mInfoAdapter.setTopView(mInfoView);
        mInfoList.setLayoutManager(createLayoutManager(mInfoAdapter));
        mInfoList.setAdapter(mInfoAdapter);
        mInfoList.setItemAnimator(null);
        mInfoList.addOnScrollListener(scrollEndListener(mInfoAdapter));

        mSideAdapter = new FeedAdapter(this, this);
        mSideList.setLayoutManager(createLayoutManager(mSideAdapter));
        mSideList.setAdapter(mSideAdapter);
        mSideList.setItemAnimator(null);
        mSideList.addOnScrollListener(scrollEndListener(mSideAdapter));

        // Sugestiile pe tot ecranul / suggestions in full screen
        mFsSuggestions = findViewById(R.id.hm_fs_suggestions);
        mFsList = findViewById(R.id.hm_fs_list);
        mFsAdapter = new FeedAdapter(this, new FeedAdapter.Callback() {
            @Override
            public void onVideoClicked(Video video) {
                showFsSuggestions(false);
                PlayerActivity.this.onVideoClicked(video);
            }

            @Override
            public void onVideoLongClicked(Video video) {
                PlayerActivity.this.onVideoLongClicked(video);
            }

            @Override
            public void onScrollEnd(Video lastVideo) {
                PlayerActivity.this.onScrollEnd(lastVideo);
            }
        });
        mFsAdapter.setMode(FeedAdapter.MODE_SHELVES);
        mFsList.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        mFsList.setAdapter(mFsAdapter);
        mFsList.setItemAnimator(null);

        mTip = findViewById(R.id.hm_tip);
        mTip.setBackground(MobileUi.rounded(0xB3000000, MobileUi.dp(this, 18)));
        mVolumeText = findViewById(R.id.hm_volume);
        mVolumeText.setBackground(MobileUi.rounded(0xB3000000, MobileUi.dp(this, 22)));
    }

    private GridLayoutManager createLayoutManager(FeedAdapter adapter) {
        GridLayoutManager manager = new GridLayoutManager(this, adapter.getSpanCount());
        manager.setSpanSizeLookup(adapter.getSpanSizeLookup());
        return manager;
    }

    private RecyclerView.OnScrollListener scrollEndListener(FeedAdapter adapter) {
        return new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (manager instanceof GridLayoutManager) {
                    adapter.checkScrollEnd(((GridLayoutManager) manager).findLastVisibleItemPosition());
                }
            }
        };
    }

    private void setupInfoView() {
        View titleBlock = mInfoView.findViewById(R.id.hm_title_block);
        titleBlock.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        titleBlock.setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_info));

        View channelRow = mInfoView.findViewById(R.id.hm_channel_row);
        channelRow.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        channelRow.setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel));

        TextView subscribe = mInfoView.findViewById(R.id.hm_subscribe);
        subscribe.setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe));

        View comments = mInfoView.findViewById(R.id.hm_comments_box);
        comments.setBackground(MobileUi.roundedRipple(this, MobileUi.color(this, R.color.hm_surface_high), 12));
        comments.setOnClickListener(v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_chat));

        refreshInfo();
    }

    /**
     * Butoanele de sub clip (varianta aprobată): like cu număr, dislike, lună, Distribuie, Salvează.<br/>
     * The buttons below the video (approved variant): like with count, dislike, moon, Share, Save.
     */
    private void buildActions() {
        mActions.removeAllViews();
        Video video = getVideo();
        boolean liked = getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up) == PlayerUI.BUTTON_ON;
        boolean disliked = getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_down) == PlayerUI.BUTTON_ON;
        boolean saved = getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_playlist_add) == PlayerUI.BUTTON_ON;

        addAction(liked ? R.drawable.hunys_ic_like_filled : R.drawable.hunys_ic_like,
                video != null ? video.likeCount : null,
                v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up));
        addAction(disliked ? R.drawable.hunys_ic_dislike_filled : R.drawable.hunys_ic_dislike, null,
                v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_down));
        addAction(R.drawable.hunys_ic_moon, null, v -> DimSheet.show(this));
        addAction(R.drawable.hunys_ic_share, getString(R.string.hm_share), v -> shareVideo());
        addAction(saved ? R.drawable.hunys_ic_playlist_added : R.drawable.hunys_ic_playlist_add, getString(R.string.hm_save),
                v -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_playlist_add));
    }

    private void addAction(int iconRes, CharSequence text, View.OnClickListener listener) {
        View pill = LayoutInflater.from(this).inflate(R.layout.hm_action_pill, mActions, false);
        ImageView icon = pill.findViewById(R.id.hm_icon);
        TextView title = pill.findViewById(R.id.hm_title);
        icon.setImageResource(iconRes);
        MobileUi.tint(icon, Color.WHITE);

        if (TextUtils.isEmpty(text)) {
            title.setVisibility(View.GONE);
        } else {
            title.setText(text);
        }

        pill.setBackground(MobileUi.pill(this, MobileUi.color(this, R.color.hm_chip)));
        pill.setOnClickListener(listener);
        mActions.addView(pill);
    }

    private void refreshInfo() {
        if (mInfoView == null) {
            return;
        }

        Video video = getVideo();
        TextView title = mInfoView.findViewById(R.id.hm_video_title);
        TextView meta = mInfoView.findViewById(R.id.hm_video_meta);
        TextView channel = mInfoView.findViewById(R.id.hm_channel_name);
        TextView subs = mInfoView.findViewById(R.id.hm_channel_subs);
        TextView subscribe = mInfoView.findViewById(R.id.hm_subscribe);
        ImageView channelIcon = mInfoView.findViewById(R.id.hm_channel_icon);

        String videoTitle = video != null && !TextUtils.isEmpty(video.getTitle()) ? video.getTitle() : mTitle;
        title.setText(videoTitle);
        mControlsTitle.setText(videoTitle);

        CharSequence second = video != null ? video.getSecondTitle() : null;
        meta.setText(second);
        meta.setVisibility(TextUtils.isEmpty(second) ? View.GONE : View.VISIBLE);

        channel.setText(video != null ? video.getAuthor() : null);
        String subscribers = video != null ? video.subscriberCount : null;
        subs.setText(subscribers);
        subs.setVisibility(TextUtils.isEmpty(subscribers) ? View.GONE : View.VISIBLE);

        boolean subscribed = getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe) == PlayerUI.BUTTON_ON;
        subscribe.setText(subscribed ? R.string.hm_subscribed : R.string.hm_subscribe);
        subscribe.setTextColor(subscribed ? Color.WHITE : MobileUi.color(this, R.color.hm_ink));
        subscribe.setBackground(MobileUi.pill(this, subscribed ? MobileUi.color(this, R.color.hm_chip) : Color.WHITE));

        if (mChannelIconUrl != null) {
            MobileUi.loadImage(channelIcon, mChannelIconUrl, true);
        } else {
            channelIcon.setImageDrawable(MobileUi.oval(MobileUi.color(this, R.color.hm_chip)));
        }

        boolean cc = getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.lb_control_closed_captioning) == PlayerUI.BUTTON_ON;
        MobileUi.tint(mCcButton, cc ? MobileUi.accent(this) : Color.WHITE);

        buildActions();
        loadCommentsPreview();
    }

    /**
     * Căsuța de comentarii (varianta A): titlul și primul comentariu pe un rând.<br/>
     * The comments box (variant A): the title and the first comment on one line.
     */
    private void loadCommentsPreview() {
        String key = null;

        try {
            CommentsController controller = mPresenter != null ? mPresenter.getController(CommentsController.class) : null;
            key = controller != null ? controller.getCommentsKey() : null;
        } catch (RuntimeException e) {
            // fără comentarii / no comments
        }

        View box = mInfoView.findViewById(R.id.hm_comments_box);
        TextView preview = mInfoView.findViewById(R.id.hm_comments_preview);

        if (key == null) {
            if (mCommentsKey != null) {
                mCommentsKey = null;
                preview.setText(R.string.hm_comments_hint);
            }
            return;
        }

        if (key.equals(mCommentsKey)) {
            return;
        }

        mCommentsKey = key;
        box.setVisibility(View.VISIBLE);
        preview.setText(R.string.hm_comments_hint);
        RxHelper.disposeActions(mCommentsAction);

        final String requestKey = key;
        mCommentsAction = RxHelper.execute(YouTubeServiceManager.instance().getCommentsService().getCommentsObserve(key),
                group -> {
                    if (!requestKey.equals(mCommentsKey) || group == null || group.getComments() == null) {
                        return;
                    }

                    for (CommentItem item : group.getComments()) {
                        if (item != null && !TextUtils.isEmpty(item.getMessage())) {
                            String author = item.getAuthorName();
                            preview.setText(TextUtils.isEmpty(author) ? item.getMessage() : author + "  " + item.getMessage());
                            break;
                        }
                    }
                },
                error -> {
                    // păstrăm textul de ajutor / keep the hint text
                });
    }

    private void clickButton(int buttonId) {
        mPresenter.onButtonClicked(buttonId, getButtonState(buttonId) == PlayerUI.BUTTON_ON ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
    }

    /**
     * Distribuie: meniul Android (cu „Copiază linkul”) / Share: the Android menu (with "Copy link")
     */
    private void shareVideo() {
        Video video = getVideo();

        if (video == null || video.videoId == null) {
            return;
        }

        shareLink("https://youtu.be/" + video.videoId, video.getTitle());
    }

    private void shareLink(String link, String title) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, link);
        send.putExtra(Intent.EXTRA_SUBJECT, title);

        try {
            startActivity(Intent.createChooser(send, getString(R.string.hm_share_via)));
        } catch (RuntimeException e) {
            copyLink(link);
        }
    }

    // ===== Gesturi / gestures =====

    private void setupGestures() {
        View touch = findViewById(R.id.hm_touch);
        GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                showControls(!isControlsShown());
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!MobilePrefs.isDoubleTapSeek(PlayerActivity.this)) {
                    showControls(!isControlsShown()); // dubla atingere oprită din setări / double tap turned off in settings
                    return true;
                }
                startSeekStreak(sideOf(e.getX()));
                return true;
            }

        });

        // Sus: tot ecranul (din tot ecranul: sugestii); jos: mini-player (din tot ecranul: înapoi sus)
        // Up: full screen (from full screen: suggestions); down: mini player (from full screen: back to the top)
        mVideoFrame.setSwipeListener((up, startYFraction) -> {
            if (mShortsMode || isInPIPMode()) {
                return;
            }

            if (mFullscreen) {
                if (up) {
                    showFsSuggestions(true);
                } else if (isFsSuggestionsShown()) {
                    showFsSuggestions(false);
                } else {
                    MobilePrefs.setTipDone(this, MobilePrefs.TIP_FULLSCREEN);
                    setFullscreenByUser(false);
                }
            } else if (up) {
                MobilePrefs.setTipDone(this, MobilePrefs.TIP_SWIPE_UP);
                setFullscreenByUser(true);
            } else {
                MobilePrefs.setTipDone(this, MobilePrefs.TIP_MINI);
                minimize();
            }
        });

        // Volumul: glisare în partea dreaptă, pe tot ecranul / the volume: swipe on the right side, in full screen
        mVideoFrame.setDragListener(new RatioFrameLayout.DragListener() {
            @Override
            public boolean onDragStart(float xFraction, float yFraction) {
                if (!mFullscreen || mShortsMode || xFraction < 0.55f || mAudioManager == null
                        || !MobilePrefs.isVolumeSwipe(PlayerActivity.this) || isFsSuggestionsShown()) {
                    return false;
                }
                mVolumeStart = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                showVolume(mVolumeStart);
                return true;
            }

            @Override
            public void onDragMove(float dyPx) {
                int max = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                float height = Math.max(1, mVideoFrame.getHeight() * 0.8f);
                int volume = Math.round(mVolumeStart - dyPx / height * max);
                volume = Math.max(0, Math.min(max, volume));
                try {
                    mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0);
                } catch (SecurityException e) {
                    // modul Nu deranja / Do not disturb mode
                }
                showVolume(volume);
            }

            @Override
            public void onDragEnd() {
                mHandler.removeCallbacks(mHideVolume);
                mHandler.postDelayed(mHideVolume, 700);
            }
        });

        touch.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            long now = System.currentTimeMillis();

            // După o dublă atingere, fiecare atingere pe aceeași parte mai adaugă 10 s
            // After a double tap, every tap on the same side adds another 10 s
            if (action == MotionEvent.ACTION_DOWN && mSeekStreakSide != 0 && now - mLastSeekTapMs < SEEK_STREAK_MS
                    && sideOf(event.getX()) == mSeekStreakSide) {
                mStreakTouch = true;
                return true;
            }

            if (mStreakTouch) {
                if (action == MotionEvent.ACTION_UP) {
                    continueSeekStreak();
                    mStreakTouch = false;
                } else if (action == MotionEvent.ACTION_CANCEL) {
                    mStreakTouch = false;
                }
                return true;
            }

            return detector.onTouchEvent(event);
        });
    }

    private int sideOf(float x) {
        View touch = findViewById(R.id.hm_touch);
        return x < touch.getWidth() / 2f ? -1 : 1;
    }

    private void startSeekStreak(int side) {
        MobilePrefs.setTipDone(this, MobilePrefs.TIP_DOUBLE_TAP);
        mTip.setVisibility(View.GONE);
        mSeekStreakSide = side;
        mSeekStreakTotalMs = 0;
        // Comenzile se ascund ca să se vadă cât ai sărit / the controls hide so you can see how far you jumped
        if (isControlsShown()) {
            showControls(false);
        }
        continueSeekStreak();
    }

    private void continueSeekStreak() {
        if (mPlayer == null) {
            return;
        }

        long duration = getDurationMs();
        long position = getPositionMs() + mSeekStreakSide * SEEK_STEP_MS;
        position = Math.max(0, duration > 0 ? Math.min(duration - 1000, position) : position);
        setPositionMs(position);
        mPresenter.onSeekPositionChanged(position);

        mSeekStreakTotalMs += SEEK_STEP_MS;
        mLastSeekTapMs = System.currentTimeMillis();

        TextView feedback = mSeekStreakSide < 0 ? mSeekFeedbackLeft : mSeekFeedbackRight;
        TextView other = mSeekStreakSide < 0 ? mSeekFeedbackRight : mSeekFeedbackLeft;
        other.setVisibility(View.GONE);
        int seconds = (int) (mSeekStreakTotalMs / 1000);
        feedback.setText((mSeekStreakSide < 0 ? "« −" : "+") + getString(R.string.hm_seek_seconds, seconds) + (mSeekStreakSide < 0 ? "" : " »"));
        feedback.setVisibility(View.VISIBLE);

        mHandler.removeCallbacks(mHideSeekFeedback);
        mHandler.postDelayed(mHideSeekFeedback, SEEK_STREAK_MS + 200);
        updateProgressViews();
    }

    private void hideSeekFeedback() {
        mSeekFeedbackLeft.setVisibility(View.GONE);
        mSeekFeedbackRight.setVisibility(View.GONE);
        mSeekStreakSide = 0;
    }

    private void togglePlay() {
        if (mPlayer == null) {
            return;
        }

        if (getPlayWhenReady()) {
            setPlayWhenReady(false);
            mPresenter.onPauseClicked();
            if (!mShortsMode && !isBackgroundOrMini()) {
                showControls(true);
            }
            mHandler.removeCallbacks(mHideControls);
        } else {
            setPlayWhenReady(true);
            mPresenter.onPlayClicked();
            scheduleHideControls();
        }

        updatePlayState();
    }

    private boolean isBackgroundOrMini() {
        return mMinimized || mServiceStarted;
    }

    private void updatePlayState() {
        boolean playing = mPlayer != null && mPlayer.getPlayWhenReady();
        int state = mPlayer != null ? mPlayer.getPlaybackState() : Player.STATE_IDLE;
        boolean buffering = state == Player.STATE_BUFFERING;

        mPlayPause.setImageResource(playing ? R.drawable.hunys_ic_pause_filled : R.drawable.hunys_ic_play_filled);
        mPlayPause.setVisibility(buffering ? View.INVISIBLE : View.VISIBLE);
        mBuffering.setVisibility(buffering && isControlsShown() ? View.VISIBLE : View.GONE);
        mLoading.setVisibility(buffering && !isControlsShown() ? View.VISIBLE : View.GONE);

        if (mShortsMode && mShortsUi != null) {
            mShortsUi.onPlayState(playing, buffering);
            mBuffering.setVisibility(View.GONE);
            mLoading.setVisibility(View.GONE);
        }

        if (mServiceStarted) {
            PlaybackService.update(this);
        }

        // Ecranul rămâne aprins cât rulează clipul / the screen stays on while the video plays
        if (playing && state != Player.STATE_ENDED) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void scheduleHideControls() {
        mHandler.removeCallbacks(mHideControls);

        if (getPlayWhenReady()) {
            mHandler.postDelayed(mHideControls, CONTROLS_HIDE_MS);
        }
    }

    private void updateProgressLoop() {
        updateProgressViews();
        mHandler.removeCallbacks(mUpdateProgress);
        mHandler.postDelayed(mUpdateProgress, 500);
    }

    private void updateProgressViews() {
        if (mPlayer == null) {
            return;
        }

        long duration = getDurationMs();
        long position = getPositionMs();
        int progress = duration > 0 ? (int) (position * 1000 / duration) : 0;
        int buffered = duration > 0 ? (int) (mPlayer.getBufferedPosition() * 1000 / duration) : 0;

        mMiniProgress.setProgress(progress);
        mMiniProgress.setVisibility(isControlsShown() || mFullscreen || mShortsMode ? View.GONE : View.VISIBLE);

        if (mShortsMode && mShortsUi != null) {
            mShortsUi.updateProgress(position, duration);
        }

        if (!mSeekBarTracking) {
            mSeekBar.setProgress(progress);
            mSeekBar.setSecondaryProgress(buffered);
            mTime.setText(duration > 0 ? formatTime(position) + " / " + formatTime(duration) : formatTime(position));
        }
    }

    private static String formatTime(long ms) {
        long totalSec = Math.max(0, ms / 1000);
        long hours = totalSec / 3600;
        long minutes = (totalSec % 3600) / 60;
        long seconds = totalSec % 60;

        return hours > 0
                ? String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(Locale.US, "%d:%02d", minutes, seconds);
    }

    // ===== Tot ecranul și rotirea / full screen and rotation =====

    private boolean isAutoRotateOn() {
        try {
            return Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void setupOrientationListener() {
        mOrientationListener = new OrientationEventListener(this) {
            @Override
            public void onOrientationChanged(int orientation) {
                if (orientation == ORIENTATION_UNKNOWN || mReleaseOrientationWhen == 0) {
                    return;
                }

                boolean landscape = (orientation > 60 && orientation < 120) || (orientation > 240 && orientation < 300);
                boolean portrait = orientation < 25 || orientation > 335;

                // Telefonul a ajuns în poziția aleasă: lăsăm din nou rotirea automată
                // The phone reached the chosen position: allow auto rotation again
                if ((mReleaseOrientationWhen == 1 && landscape) || (mReleaseOrientationWhen == 2 && portrait)) {
                    mReleaseOrientationWhen = 0;
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                }
            }
        };
    }

    private void setFullscreenByUser(boolean fullscreen) {
        if (MobileUi.isTablet(this)) {
            mFullscreen = fullscreen; // tableta nu se rotește singură / the tablet isn't rotated
            applyLayout();
            return;
        }

        boolean autoRotate = isAutoRotateOn();
        setRequestedOrientation(fullscreen ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        if (autoRotate) {
            mReleaseOrientationWhen = fullscreen ? 1 : 2;
            if (mOrientationListener.canDetectOrientation()) {
                mOrientationListener.enable();
            }
        } else {
            mReleaseOrientationWhen = 0;
        }

        mFullscreen = fullscreen;
        applyLayout();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (!MobileUi.isTablet(this) && !mShortsMode) {
            // Pe telefon, culcat = tot ecranul / on the phone, landscape = full screen
            mFullscreen = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;
        }

        applyLayout();
        mHandler.postDelayed(this::maybeShowTip, 800);
    }

    private void applyLayout() {
        boolean pip = isInPIPMode();
        boolean full = mFullscreen || pip || mShortsMode;
        boolean tabletSide = MobileUi.isTablet(this) && MobileUi.isLandscape(this) && !full;

        if (mShortsUi != null) {
            boolean showShorts = mShortsMode && !pip;
            if (showShorts != mShortsUi.isShown()) {
                mShortsUi.show(showShorts);
            }
        }

        if (!mFullscreen || pip) {
            showFsSuggestions(false);
        }

        mVideoFrame.setRatioEnabled(!full);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mVideoFrame.getLayoutParams();
        lp.height = full ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.weight = full ? 1 : 0;
        mVideoFrame.setLayoutParams(lp);

        mInfoList.setVisibility(full ? View.GONE : View.VISIBLE);
        mSideList.setVisibility(tabletSide ? View.VISIBLE : View.GONE);

        mFullscreenButton.setImageResource(mFullscreen ? R.drawable.hunys_ic_minimize : R.drawable.hunys_ic_maximize);
        mControlsTitle.setVisibility(mFullscreen ? View.VISIBLE : View.INVISIBLE);

        // Sugestiile: dedesubt pe telefon, în dreapta pe tabletă / suggestions: below on phones, on the right on tablets
        mInfoAdapter.setColumns(tabletSide ? 1 : MobileUi.isTablet(this) ? 2 : 1);
        ((GridLayoutManager) mInfoList.getLayoutManager()).setSpanCount(mInfoAdapter.getSpanCount());
        fillSuggestions();

        applySystemBars(full && !mShortsMode);

        if (mShortsMode) {
            findViewById(R.id.hm_player_root).setBackgroundColor(Color.BLACK);
        }

        if (pip || mShortsMode) {
            showControls(false);
        }
    }

    // ===== Sugestii pe tot ecranul, volum, sfaturi / full-screen suggestions, volume, tips =====

    private boolean isFsSuggestionsShown() {
        return mFsSuggestions != null && mFsSuggestions.getVisibility() == View.VISIBLE;
    }

    private void showFsSuggestions(boolean show) {
        if (mFsSuggestions == null || show == isFsSuggestionsShown()) {
            return;
        }

        if (show) {
            List<VideoGroup> first = new ArrayList<>();
            for (VideoGroup group : mSuggestionGroups) {
                if (!group.isChapters()) {
                    first.add(group);
                    break;
                }
            }

            if (first.isEmpty()) {
                return;
            }

            mFsAdapter.setGroups(first);
            showControls(false);
        }

        mFsSuggestions.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void showVolume(int volume) {
        int max = Math.max(1, mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        mVolumeText.setText(getString(R.string.hm_volume, Math.round(volume * 100f / max)));
        mVolumeText.setVisibility(View.VISIBLE);
        mHandler.removeCallbacks(mHideVolume);
    }

    /**
     * Sfatul pentru un gest, până îl faci o dată / the tip for a gesture, until you do it once
     */
    private void maybeShowTip() {
        if (mTip == null || isFinishing() || isInPIPMode() || mShortsMode || mPlayer == null) {
            return;
        }

        String tip = null;
        int text = 0;

        if (mFullscreen) {
            tip = MobilePrefs.TIP_FULLSCREEN;
            text = MobilePrefs.isVolumeSwipe(this) ? R.string.hm_tip_fullscreen_volume : R.string.hm_tip_fullscreen;
        } else if (MobilePrefs.isDoubleTapSeek(this) && !MobilePrefs.isTipDone(this, MobilePrefs.TIP_DOUBLE_TAP)) {
            tip = MobilePrefs.TIP_DOUBLE_TAP;
            text = R.string.hm_tip_double_tap;
        } else if (!MobilePrefs.isTipDone(this, MobilePrefs.TIP_SWIPE_UP)) {
            tip = MobilePrefs.TIP_SWIPE_UP;
            text = R.string.hm_tip_swipe_up;
        } else if (!MobilePrefs.isTipDone(this, MobilePrefs.TIP_MINI)) {
            tip = MobilePrefs.TIP_MINI;
            text = R.string.hm_tip_mini;
        }

        if (tip == null || MobilePrefs.isTipDone(this, tip)) {
            mTip.setVisibility(View.GONE);
            return;
        }

        mTip.setText(text);
        mTip.setVisibility(View.VISIBLE);
        mHandler.removeCallbacks(mHideTip);
        mHandler.postDelayed(mHideTip, 5000);
    }

    @SuppressWarnings("deprecation")
    private void applySystemBars(boolean fullscreen) {
        View decor = getWindow().getDecorView();
        View root = findViewById(R.id.hm_player_root);

        if (fullscreen) {
            // Clipul ocupă și locul barelor sistemului / the video also takes the system bars' space
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            root.setBackgroundColor(Color.BLACK);
        } else {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            root.setBackgroundColor(MobileUi.color(this, R.color.hm_background));
        }

        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = fullscreen
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            getWindow().setAttributes(lp);
        }
    }

    private void fillSuggestions() {
        boolean side = mSideList.getVisibility() == View.VISIBLE;
        FeedAdapter target = side ? mSideAdapter : mInfoAdapter;
        FeedAdapter other = side ? mInfoAdapter : mSideAdapter;

        other.setGroups(null);
        target.setGroups(mSuggestionGroups);
    }

    private int indexOfSuggestions(int groupId) {
        for (int i = 0; i < mSuggestionGroups.size(); i++) {
            if (mSuggestionGroups.get(i).getId() == groupId) {
                return i;
            }
        }
        return -1;
    }

    // ===== Ciclul de viață / lifecycle =====

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Clipul nou e deja încărcat de prezentator / the new video is already loaded by the presenter
        mInfoList.scrollToPosition(0);
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (isRedirected()) {
            return;
        }

        initializePlayer();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isRedirected()) {
            return;
        }

        if (mPlayer == null) {
            initializePlayer();
        } else if (mSurfaceTaken || mMinimized) {
            // Mini-playerul a folosit imaginea: o luăm înapoi / the mini player used the picture: take it back
            mPlayerView.setPlayer(null);
            mPlayerView.setPlayer(mPlayer);
        }

        mSurfaceTaken = false;
        mMinimized = false;
        mLeavingApp = false;
        mWasInPip = false;
        stopService();
        mPresenter.setView(this);
        mPresenter.onViewResumed();
        blockEngine(false);
        updateProgressLoop();
        updatePlayState();
        mHandler.postDelayed(this::maybeShowTip, 1500);
    }

    @Override
    protected void onPause() {
        if (!isRedirected()) {
            boolean playing = mPlayer != null && getPlayWhenReady() && !isFinishing();

            if (isInPIPMode() || mMinimized) {
                blockEngine(true);
            } else if (playing && MobilePrefs.isBackgroundPlay(this) && (isScreenOff() || mLeavingApp)) {
                // Ecran stins sau altă aplicație: sunetul continuă, cu notificare
                // Screen off or another app: the sound keeps going, with a notification
                blockEngine(true);
                startService();
            }

            mPresenter.onViewPaused();
        }

        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (isRedirected()) {
            return;
        }

        mHandler.removeCallbacks(mUpdateProgress);

        // Fereastra plutitoare a fost închisă din X: oprim tot / the floating window was closed with X: stop everything
        if (mWasInPip && !isInPIPMode() && !isScreenOff()) {
            mWasInPip = false;
            finishPlayer();
            return;
        }

        if (!isEngineBlocked()) {
            releasePlayer();
        }
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);
        RxHelper.disposeActions(mCommentsAction);
        stopService();

        if (sActive != null && sActive.get() == this) {
            sActive = null;
            HunysData.sMobileShortsLoop = false;
        }

        if (mShortsUi != null) {
            mShortsUi.show(false);
        }

        if (mOrientationListener != null) {
            mOrientationListener.disable();
        }

        if (!isRedirected()) {
            blockEngine(false);
            releasePlayer();

            if (mPresenter.getView() == this) {
                mPresenter.onViewDestroyed();
            }
        }

        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (mFullscreen) {
            setFullscreenByUser(false);
            return;
        }

        finishPlayer();
    }

    /**
     * Acasă: fereastra plutitoare pornește singură cât rulează clipul / Home: the floating window starts by itself while the video plays
     */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();

        if (isFinishing() || mPlayer == null || !getPlayWhenReady()) {
            return;
        }

        // Un ecran al aplicației (meniu, comentarii, canal, Distribuie) nu înseamnă că ai plecat
        // A screen of the app (menu, comments, channel, Share) doesn't mean you left
        if (ViewManager.instance(this).isNewViewPending() || android.os.SystemClock.uptimeMillis() - mOwnStartMs < 1_000) {
            return;
        }

        if (MobilePrefs.isAutoPip(this) && enterPip()) {
            return;
        }

        mLeavingApp = true; // fără fereastră plutitoare: doar sunet / no floating window: sound only
    }

    @Override
    public void startActivity(Intent intent, Bundle options) {
        mOwnStartMs = android.os.SystemClock.uptimeMillis();
        super.startActivity(intent, options);
    }

    private boolean enterPip() {
        if (Build.VERSION.SDK_INT < 26) {
            return false;
        }

        try {
            blockEngine(true);
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(mShortsMode ? new Rational(9, 16) : new Rational(16, 9))
                    .build();
            boolean entered = enterPictureInPictureMode(params);
            if (!entered) {
                blockEngine(false);
            }
            return entered;
        } catch (RuntimeException e) {
            blockEngine(false);
            return false;
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode);

        if (isInPictureInPictureMode) {
            mWasInPip = true;
        }

        applyLayout();
    }

    private boolean isScreenOff() {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return power != null && !power.isInteractive();
    }

    private void initializePlayer() {
        if (mPlayer != null) {
            return;
        }

        DefaultTrackSelector trackSelector = new RestoreTrackSelector(new AdaptiveTrackSelection.Factory());
        mController.setTrackSelector(trackSelector);

        DefaultRenderersFactory renderersFactory = new CustomOverridesRenderersFactory(this);
        mPlayer = mPlayerInitializer.createPlayer(this, renderersFactory, trackSelector);
        mController.setPlayer(mPlayer);
        mPlayerView.setPlayer(mPlayer);
        mPlayer.addListener(mUiListener);
        mPlayer.addVideoListener(mVideoListener);

        mPresenter.setView(this);
        mPresenter.onEngineInitialized();
    }

    private void releasePlayer() {
        if (mPlayer == null) {
            return;
        }

        mPresenter.onEngineReleased();
        mPlayer.removeListener(mUiListener);
        mPlayer.removeVideoListener(mVideoListener);
        mPlayerView.setPlayer(null);
        mPlayerInitializer.release();
        mController.release();
        mPlayer = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void finishPlayer() {
        mUserFinish = true;
        finish();
    }

    private void startService() {
        mServiceStarted = true;
        PlaybackService.start(this, this);
    }

    private void stopService() {
        if (mServiceStarted) {
            mServiceStarted = false;
            PlaybackService.stop(this);
        }
    }

    // ===== Mini-player =====

    /**
     * Playerul deschis acum (pentru mini-playerul de pe Acasă) / the player open now (for the mini player on Home)
     */
    public static PlayerActivity getActive() {
        PlayerActivity activity = sActive != null ? sActive.get() : null;
        return activity != null && !activity.isFinishing() && !activity.mFinishing ? activity : null;
    }

    /**
     * Clipul merge jos sau în fundal (nu în fereastra plutitoare) / the video goes on at the bottom or in the background (not in the floating window)
     */
    public boolean isMinimized() {
        return (mMinimized || mServiceStarted) && mPlayer != null && !isInPIPMode();
    }

    public boolean isInPictureInPictureModeCompat() {
        return isInPIPMode();
    }

    public SimpleExoPlayer getExoPlayer() {
        return mPlayer;
    }

    /**
     * Mini-playerul își pune imaginea pe ecranul de Acasă / the mini player puts its picture on the Home screen
     */
    public void onSurfaceTaken() {
        mSurfaceTaken = true;
    }

    /**
     * Glisare în jos: clipul continuă jos, peste Acasă / swipe down: the video goes on at the bottom, over Home
     */
    private void minimize() {
        if (mPlayer == null || mFullscreen || mShortsMode) {
            return;
        }

        mMinimized = true;
        blockEngine(true);
        startService();

        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
    }

    public void restoreFromMini(android.app.Activity from) {
        Intent intent = new Intent(from, PlayerActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        from.startActivity(intent);
    }

    public void closeFromMini() {
        finishPlayer();
    }

    public void togglePlayFromMini() {
        togglePlay();
    }

    // ===== PlaybackService.Controls =====

    @Override
    public boolean isPlayingNow() {
        return mPlayer != null && getPlayWhenReady();
    }

    @Override
    public void notificationToggle() {
        togglePlay();
    }

    @Override
    public void notificationNext() {
        mPresenter.onNextClicked();
    }

    @Override
    public void notificationClose() {
        finishPlayer();
    }

    // ===== Shorts =====

    /**
     * Shorts pe tot ecranul sau playerul obișnuit / full-screen Shorts or the regular player
     */
    private void setShortsMode(boolean shorts) {
        mShortsMode = shorts;
        HunysData.sMobileShortsLoop = shorts;

        if (!MobileUi.isTablet(this)) {
            if (shorts) {
                mFullscreen = false;
                mReleaseOrientationWhen = 0;
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            }
        }

        mPlayerView.setResizeMode(shorts ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT);
        applyLayout();
    }

    @Override
    public void onShortSelected(Video video) {
        mPresenter.openVideo(video);
    }

    @Override
    public void onShortTogglePlay() {
        togglePlay();
    }

    @Override
    public void onShortLike(boolean fromDoubleTap) {
        if (fromDoubleTap && isShortLiked()) {
            return; // dubla atingere doar dă like, nu-l scoate / double tap only likes, never unlikes
        }
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up);
    }

    @Override
    public void onShortDislike() {
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_down);
    }

    @Override
    public void onShortComments() {
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_chat);
    }

    @Override
    public void onShortShare(Video video) {
        if (video != null && video.videoId != null) {
            shareLink("https://youtube.com/shorts/" + video.videoId, video.getTitle());
        }
    }

    @Override
    public void onShortSave() {
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_playlist_add);
    }

    /**
     * Meniul ⋮ (aprobat): Descriere, Nu sunt interesat, Nu recomanda canalul, Salvează în playlist,
     * Subtitrări, Calitate, Întunecare, Copiază linkul.<br/>
     * The ⋮ menu (approved): Description, Not interested, Don't recommend channel, Save to playlist,
     * Subtitles, Quality, Dimming, Copy link.
     */
    @Override
    public void onShortMore(Video video) {
        if (video == null) {
            return;
        }

        VideoMenuPresenter.VideoMenuCallback removed = (item, action) -> {
            if (action == VideoMenuPresenter.VideoMenuCallback.ACTION_REMOVE) {
                mShortsUi.removeCurrent(video);
            }
        };

        new SheetMenu(this)
                .add(R.drawable.hunys_ic_info, getString(R.string.hm_description),
                        () -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_info))
                .add(R.drawable.hunys_ic_close, getString(R.string.hm_not_interested),
                        () -> VideoMenuPresenter.instance(this).hunysNotInterested(video, false, removed))
                .add(R.drawable.hunys_ic_channel, getString(R.string.hm_not_recommend_channel),
                        () -> VideoMenuPresenter.instance(this).hunysNotInterested(video, true, removed))
                .add(R.drawable.hunys_ic_playlist_add, getString(R.string.hm_save_to_playlist),
                        () -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_playlist_add))
                .add(R.drawable.hunys_ic_cc, getString(R.string.hm_subtitles),
                        () -> clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.lb_control_closed_captioning))
                .add(R.drawable.hunys_ic_quality, getString(R.string.hm_quality), this::showQuality)
                .add(R.drawable.hunys_ic_moon, getString(R.string.hm_dimming), () -> DimSheet.show(this))
                .add(R.drawable.hunys_ic_copy, getString(R.string.hm_copy_link), () -> copyLink("https://youtube.com/shorts/" + video.videoId))
                .show();
    }

    private void showQuality() {
        HQDialogController controller = mPresenter.getController(HQDialogController.class);

        if (controller != null) {
            controller.hunysShowQuality();
        } else {
            clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_player_settings);
        }
    }

    private void copyLink(String link) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);

        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("link", link));
            MessageHelpers.showMessage(this, R.string.hm_link_copied);
        }
    }

    @Override
    public void onShortChannel() {
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel);
    }

    @Override
    public void onShortSubscribe() {
        clickButton(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe);
    }

    @Override
    public void onShortSeek(long positionMs) {
        setPositionMs(positionMs);
        mPresenter.onSeekPositionChanged(positionMs);
    }

    @Override
    public void onShortBack() {
        finishPlayer();
    }

    @Override
    public boolean isShortLiked() {
        return getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up) == PlayerUI.BUTTON_ON;
    }

    @Override
    public boolean isShortDisliked() {
        return getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_down) == PlayerUI.BUTTON_ON;
    }

    @Override
    public boolean isShortSubscribed() {
        return getButtonState(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe) == PlayerUI.BUTTON_ON;
    }

    @Override
    public String getShortChannelIcon() {
        return mChannelIconUrl;
    }

    @Override
    public Video getCurrentShort() {
        return getVideo();
    }

    // ===== FeedAdapter.Callback (sugestii / suggestions) =====

    @Override
    public void onVideoClicked(Video video) {
        if (video != null && video.isShorts && !mShortsMode) {
            ShortsQueue.start(mInfoAdapter.shortsAround(video), video, Integer.MIN_VALUE, null);
        } else if (!mShortsMode) {
            ShortsQueue.clear();
        }
        mPresenter.onSuggestionItemClicked(video);
        mInfoList.scrollToPosition(0);
    }

    @Override
    public void onVideoLongClicked(Video video) {
        mPresenter.onSuggestionItemLongClicked(video);
    }

    @Override
    public void onScrollEnd(Video lastVideo) {
        mPresenter.onScrollEnd(lastVideo);
    }

    // ===== PlayerUI =====

    @Override
    public void updateSuggestions(VideoGroup group) {
        // Aceleași reguli ca rândurile de sugestii de pe TV / the same rules as the TV suggestion rows
        if (group == null || group.isEmpty()) {
            return;
        }

        int action = group.getAction();

        if (mShortsMode) {
            ShortsQueue.offerSuggestions(group.getVideos()); // ca Shorts-urile să nu se termine / so the Shorts don't run out
        }

        if (action == VideoGroup.ACTION_SYNC) {
            currentSuggestionsAdapter().update(group);
            return;
        }

        int index = indexOfSuggestions(group.getId());

        if (action == VideoGroup.ACTION_REPLACE && index != -1) {
            // Înlocuim rândul cu același id / replace the row with the same id
            for (int i = mSuggestionGroups.size() - 1; i >= 0; i--) {
                if (mSuggestionGroups.get(i).getId() == group.getId()) {
                    mSuggestionGroups.remove(i);
                }
            }
            mSuggestionGroups.add(Math.min(index, mSuggestionGroups.size()), group);
        } else if (index == -1) {
            int position = group.getPosition();
            if (position >= 0 && position < mSuggestionGroups.size()) {
                mSuggestionGroups.add(position, group);
            } else {
                mSuggestionGroups.add(group);
            }
        } else if (!containsInstance(group)) {
            mSuggestionGroups.add(index + 1, group); // continuarea rândului / the row continues
        }

        fillSuggestions();
    }

    private boolean containsInstance(VideoGroup group) {
        for (VideoGroup item : mSuggestionGroups) {
            if (item == group) {
                return true;
            }
        }
        return false;
    }

    private FeedAdapter currentSuggestionsAdapter() {
        return mSideList.getVisibility() == View.VISIBLE ? mSideAdapter : mInfoAdapter;
    }

    @Override
    public void removeSuggestions(VideoGroup group) {
        if (group == null || group.getVideos() == null) {
            return;
        }

        List<Video> removed = new ArrayList<>(group.getVideos());

        for (int i = mSuggestionGroups.size() - 1; i >= 0; i--) {
            VideoGroup item = mSuggestionGroups.get(i);

            if (item.getId() != group.getId()) {
                continue;
            }

            if (item != group) {
                for (Video video : removed) {
                    item.remove(video);
                }
            }

            if (item == group || item.isEmpty()) {
                mSuggestionGroups.remove(i);
            }
        }

        fillSuggestions();
    }

    @Override
    public int getSuggestionsIndex(VideoGroup group) {
        for (int i = 0; i < mSuggestionGroups.size(); i++) {
            VideoGroup item = mSuggestionGroups.get(i);
            if (item == group || (group != null && item.getId() == group.getId())) {
                return i;
            }
        }

        return -1;
    }

    @Override
    public VideoGroup getSuggestionsByIndex(int index) {
        return index >= 0 && index < mSuggestionGroups.size() ? mSuggestionGroups.get(index) : null;
    }

    @Override
    public void focusSuggestedItem(int index) {
        // Pe telefon lista nu se mută singură / on the phone the list doesn't move by itself
    }

    @Override
    public void focusSuggestedItem(Video video) {
        // NOP
    }

    @Override
    public void resetSuggestedPosition() {
        // NOP
    }

    @Override
    public boolean isSuggestionsEmpty() {
        return mSuggestionGroups.isEmpty();
    }

    @Override
    public void clearSuggestions() {
        mSuggestionGroups.clear();
        fillSuggestions();
    }

    @Override
    public void showOverlay(boolean show) {
        showControls(show);
    }

    @Override
    public boolean isOverlayShown() {
        return isControlsShown();
    }

    @Override
    public void showSuggestions(boolean show) {
        // Sugestiile sunt mereu sub clip / suggestions are always below the video
    }

    @Override
    public boolean isSuggestionsShown() {
        return false;
    }

    @Override
    public void showControls(boolean show) {
        if (mControls == null) {
            return;
        }

        if (show && isInPIPMode()) {
            show = false;
        }

        mControls.setVisibility(show ? View.VISIBLE : View.GONE);
        updatePlayState();
        updateProgressViews();

        if (show) {
            scheduleHideControls();
        } else {
            mHandler.removeCallbacks(mHideControls);
        }

        if (mPresenter != null) {
            mPresenter.onControlsShown(show);
        }
    }

    @Override
    public boolean isControlsShown() {
        return mControls != null && mControls.getVisibility() == View.VISIBLE;
    }

    @Override
    public int getButtonState(int buttonId) {
        Integer state = mButtonStates.get(buttonId);
        return state != null ? state : PlayerUI.BUTTON_OFF;
    }

    @Override
    public void setButtonState(int buttonId, int buttonState) {
        mButtonStates.put(buttonId, buttonState);
        refreshInfo();

        if (mShortsMode && mShortsUi != null) {
            mShortsUi.refreshCurrent();
        }
    }

    @Override
    public void setChannelIcon(String iconUrl) {
        mChannelIconUrl = iconUrl;
        refreshInfo();

        if (mShortsMode && mShortsUi != null) {
            mShortsUi.refreshCurrent();
        }
    }

    @Override
    public void setSeekPreviewTitle(String title) {
        // NOP
    }

    @Override
    public void setNextTitle(Video nextVideo) {
        // NOP
    }

    @Override
    public void showDebugInfo(boolean show) {
        // NOP
    }

    @Override
    public void showSubtitles(boolean show) {
        if (mPlayerView != null && mPlayerView.getSubtitleView() != null) {
            mPlayerView.getSubtitleView().setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void loadStoryboard() {
        // NOP
    }

    @Override
    public void setTitle(String title) {
        mTitle = title;
        refreshInfo();
    }

    @Override
    public void showProgressBar(boolean show) {
        if (mLoading != null) {
            mLoading.setVisibility(show && !isControlsShown() ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void setSeekBarSegments(List<SeekBarSegment> segments) {
        // NOP
    }

    @Override
    public void updateEndingTime() {
        // NOP
    }

    @Override
    public void setChatReceiver(ChatReceiver chatReceiver) {
        // NOP
    }

    // ===== PlayerManager =====

    @Override
    public void setVideo(Video item) {
        mController.setVideo(item);

        // Shorts deschis din fila Shorts, un rând sau căutare: pe tot ecranul / a Short opened from the Shorts tab, a row or search: full screen
        boolean shorts = item != null && !ShortsQueue.isEmpty() && ShortsQueue.contains(item);
        HunysData.sMobileShortsLoop = shorts;
        if (shorts != mShortsMode) {
            setShortsMode(shorts);
        }
        if (shorts) {
            mShortsUi.onVideoChanged(item);
        }

        mButtonStates.clear();
        mChannelIconUrl = null;
        mCommentsKey = null;

        if (mInfoView != null) {
            ((TextView) mInfoView.findViewById(R.id.hm_comments_preview)).setText(R.string.hm_comments_hint);
        }

        refreshInfo();
    }

    @Override
    public Video getVideo() {
        return mController != null ? mController.getVideo() : null;
    }

    /**
     * Închiderea playerului (Înapoi sau la cererea prezentatorului) / closing the player (Back or asked by the presenter)
     */
    @Override
    public void finish() {
        // Prezentatorul cere „PiP” (blochează motorul și închide): fereastra plutitoare, ca pe TV
        // The presenter asks for "PiP" (blocks the engine and closes): the floating window, like on TV
        if (!mUserFinish && !mFinishing && isEngineBlocked() && mPlayer != null && !isInPIPMode() && !isBackgroundOrMini() && enterPip()) {
            return;
        }

        stopService();

        if (!mFinishing && mPresenter != null) {
            mFinishing = true;
            blockEngine(false);
            releasePlayer();
            mPresenter.onFinish();
        }

        super.finish();
    }

    @Override
    public void finishReally() {
        finishPlayer();
    }

    @Override
    public void showBackground(String url) {
        // NOP
    }

    @Override
    public void showBackgroundColor(int colorResId) {
        // NOP
    }

    @Override
    public void resetPlayerState() {
        mController.resetPlayerState();
    }

    @Override
    public boolean isEmbed() {
        return false;
    }

    // ===== PlayerEngine =====

    @Override
    public void openSabr(MediaItemFormatInfo formatInfo) {
        mController.openSabr(formatInfo);
    }

    @Override
    public void openDash(MediaItemFormatInfo formatInfo) {
        mController.openDash(formatInfo);
    }

    @Override
    public void openDash(InputStream dashManifest) {
        mController.openDash(dashManifest);
    }

    @Override
    public void openDashUrl(String dashManifestUrl) {
        mController.openDashUrl(dashManifestUrl);
    }

    @Override
    public void openHlsUrl(String hlsPlaylistUrl) {
        mController.openHlsUrl(hlsPlaylistUrl);
    }

    @Override
    public void openUrlList(List<String> urlList) {
        mController.openUrlList(urlList);
    }

    @Override
    public void openMerged(MediaItemFormatInfo formatInfo, String hlsPlaylistUrl) {
        mController.openMerged(formatInfo, hlsPlaylistUrl);
    }

    @Override
    public void openMerged(InputStream dashManifest, String hlsPlaylistUrl) {
        mController.openMerged(dashManifest, hlsPlaylistUrl);
    }

    @Override
    public long getPositionMs() {
        return mController.getPositionMs();
    }

    @Override
    public void setPositionMs(long positionMs) {
        mController.setPositionMs(positionMs);
    }

    @Override
    public long getDurationMs() {
        return mController.getDurationMs();
    }

    @Override
    public void setPlayWhenReady(boolean play) {
        mController.setPlayWhenReady(play);
    }

    @Override
    public boolean getPlayWhenReady() {
        return mController.getPlayWhenReady();
    }

    @Override
    public boolean isPlaying() {
        return mController.isPlaying();
    }

    @Override
    public boolean isLoading() {
        return mController.isLoading();
    }

    @Override
    public List<FormatItem> getVideoFormats() {
        return mController.getVideoFormats();
    }

    @Override
    public List<FormatItem> getAudioFormats() {
        return mController.getAudioFormats();
    }

    @Override
    public List<FormatItem> getSubtitleFormats() {
        return mController.getSubtitleFormats();
    }

    @Override
    public void setFormat(FormatItem option) {
        mController.selectFormat(option);
    }

    @Override
    public FormatItem getVideoFormat() {
        return mController.getVideoFormat();
    }

    @Override
    public FormatItem getAudioFormat() {
        return mController.getAudioFormat();
    }

    @Override
    public FormatItem getSubtitleFormat() {
        return mController.getSubtitleFormat();
    }

    @Override
    public boolean isEngineInitialized() {
        return mPlayer != null;
    }

    @Override
    public void restartEngine() {
        if (isFinishing()) {
            return;
        }

        releasePlayer();
        initializePlayer();
    }

    @Override
    public void reloadPlayback() {
        if (mPlayer != null) {
            mPresenter.onEngineReleased();
            mPresenter.onEngineInitialized();
        }
    }

    @Override
    public void blockEngine(boolean block) {
        mEngineBlocked = block;
    }

    @Override
    public boolean isEngineBlocked() {
        return mEngineBlocked;
    }

    @Override
    public boolean isInPIPMode() {
        return Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode();
    }

    @Override
    public boolean containsMedia() {
        return mController.containsMedia();
    }

    @Override
    public void setSpeed(float speed) {
        mController.setSpeed(speed);
    }

    @Override
    public float getSpeed() {
        return mController.getSpeed();
    }

    @Override
    public void setPitch(float pitch) {
        mController.setPitch(pitch);
    }

    @Override
    public float getPitch() {
        return mController.getPitch();
    }

    @Override
    public void setVolume(float volume) {
        mController.setVolume(volume);
    }

    @Override
    public float getVolume() {
        return mController.getVolume();
    }

    @Override
    public void setResizeMode(int mode) {
        mPlayerView.setResizeMode(mShortsMode ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : mode);
    }

    @Override
    public int getResizeMode() {
        return mPlayerView.getResizeMode();
    }

    @Override
    public void setZoomPercents(int percents) {
        // NOP
    }

    @Override
    public void setAspectRatio(float ratio) {
        // NOP
    }

    @Override
    public void setRotationAngle(int angle) {
        // NOP
    }

    @Override
    public void setVideoFlipEnabled(boolean enabled) {
        // NOP
    }

    @Override
    public void setVideoGravity(int gravity) {
        // NOP
    }
}
