package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.ui.PlayerView;
import com.liskovsoft.smartyoutubetv2.mobile.feed.FeedAdapter;
import com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobilePrefs;
import com.liskovsoft.smartyoutubetv2.mobile.widget.DimSheet;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Acasă pe telefon: bara de sus (lună, căutare, cont), filtrele și bara de jos Acasă / Shorts / Abonamente / Tu.
 * Fiecare filtru e o secțiune din bara laterală de pe TV.<br/>
 * Home on the phone: top bar (moon, search, account), chips and the bottom bar Home / Shorts / Subscriptions / You.
 * Every chip is a section from the TV sidebar.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class MainActivity extends BaseActivity implements BrowseView, FeedAdapter.Callback {
    private static final int TAB_HOME = 0;
    private static final int TAB_SHORTS = 1;
    private static final int TAB_SUBSCRIPTIONS = 2;
    private static final int TAB_YOU = 3;
    private static final int[] TAB_ICONS = {R.drawable.hunys_ic_home, R.drawable.hunys_ic_shorts, R.drawable.hunys_ic_subscriptions, R.drawable.hunys_ic_account};
    private static final int[] TAB_TITLES = {R.string.hm_tab_home, R.string.hm_tab_shorts, R.string.hm_tab_subscriptions, R.string.hm_tab_you};

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<BrowseSection> mSections = new ArrayList<>();
    private final Map<Integer, Integer> mLastSectionPerTab = new HashMap<>();
    private final View[] mTabViews = new View[4];
    private BrowsePresenter mPresenter;
    private FeedAdapter mAdapter;
    private RecyclerView mList;
    private GridLayoutManager mLayoutManager;
    private LinearLayout mChips;
    private View mChipsScroll;
    private View mProgress;
    private View mProgressLine;
    private ImageView mAccountIcon;
    private int mCurrentSectionId = -1;
    private int mCurrentTab = TAB_HOME;
    private int mPendingSectionId = -1;
    private boolean mProgressShowing;
    private boolean mShortsAutoOpen;
    private boolean mShortsOpenedFromTab;
    private int mReturnSectionId = -1;
    private View mMiniBar;
    private PlayerView mMiniVideo;
    private ImageView mMiniPlay;
    private SimpleExoPlayer mMiniPlayer;
    private final Runnable mFocusSection = this::focusPendingSection;
    private final Player.EventListener mMiniListener = new Player.EventListener() {
        @Override
        public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
            updateMiniPlayIcon();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_main);

        mChips = findViewById(R.id.hm_chips);
        mChipsScroll = findViewById(R.id.hm_chips_scroll);
        mProgress = findViewById(R.id.hm_progress);
        mProgressLine = findViewById(R.id.hm_progress_line);
        mAccountIcon = findViewById(R.id.hm_account_icon);
        mList = findViewById(R.id.hm_list);

        setupTopBar();
        setupList();
        setupTabs();
        setupMiniBar();
        askNotificationPermission();

        mPresenter = BrowsePresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    private void setupTopBar() {
        View moon = findViewById(R.id.hm_moon);
        View search = findViewById(R.id.hm_search);
        View account = findViewById(R.id.hm_account);

        moon.setBackground(MobileUi.borderlessRipple());
        search.setBackground(MobileUi.borderlessRipple());
        account.setBackground(MobileUi.borderlessRipple());

        moon.setOnClickListener(v -> DimSheet.show(this));
        search.setOnClickListener(v -> SearchPresenter.instance(this).startSearch(null));
        account.setOnClickListener(v -> AccountSettingsPresenter.instance(this).show());
    }

    private void setupList() {
        mAdapter = new FeedAdapter(this, this);
        mAdapter.setColumns(MobileUi.feedColumns(this));
        mLayoutManager = new GridLayoutManager(this, mAdapter.getSpanCount());
        mLayoutManager.setSpanSizeLookup(mAdapter.getSpanSizeLookup());
        mList.setLayoutManager(mLayoutManager);
        mList.setAdapter(mAdapter);
        mList.setItemAnimator(null); // fără clipiri la încărcare / no blinking while loading
        mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                mAdapter.checkScrollEnd(mLayoutManager.findLastVisibleItemPosition());
            }
        });
    }

    private void setupTabs() {
        boolean rail = MobileUi.isTablet(this) && MobileUi.isLandscape(this);
        LinearLayout bottom = findViewById(R.id.hm_bottom_nav);
        LinearLayout side = findViewById(R.id.hm_rail);
        bottom.removeAllViews();
        side.removeAllViews();
        bottom.setVisibility(rail ? View.GONE : View.VISIBLE);
        side.setVisibility(rail ? View.VISIBLE : View.GONE);
        LinearLayout container = rail ? side : bottom;
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < 4; i++) {
            View tab = inflater.inflate(R.layout.hm_nav_tab, container, false);

            if (rail) {
                tab.setLayoutParams(new LinearLayout.LayoutParams(MobileUi.dp(this, 76), MobileUi.dp(this, 68)));
            }

            ((ImageView) tab.findViewById(R.id.hm_icon)).setImageResource(TAB_ICONS[i]);
            ((TextView) tab.findViewById(R.id.hm_title)).setText(TAB_TITLES[i]);
            tab.setBackground(MobileUi.borderlessRipple());
            final int index = i;
            tab.setOnClickListener(v -> onTabClicked(index));
            container.addView(tab);
            mTabViews[i] = tab;
        }

        updateTabs();
    }

    // ===== Mini-player =====

    private void setupMiniBar() {
        mMiniBar = findViewById(R.id.hm_mini_bar);
        mMiniVideo = findViewById(R.id.hm_mini_video);
        mMiniPlay = findViewById(R.id.hm_mini_play);
        mMiniVideo.setUseController(false);
        mMiniVideo.setShutterBackgroundColor(0xFF000000);
        mMiniVideo.setKeepContentOnPlayerReset(true);

        View close = findViewById(R.id.hm_mini_close);
        mMiniPlay.setBackground(MobileUi.borderlessRipple());
        close.setBackground(MobileUi.borderlessRipple());

        mMiniBar.setOnClickListener(v -> restoreMini());
        mMiniPlay.setOnClickListener(v -> {
            PlayerActivity player = PlayerActivity.getActive();
            if (player != null) {
                player.togglePlayFromMini();
                updateMiniPlayIcon();
            }
        });
        close.setOnClickListener(v -> {
            PlayerActivity player = PlayerActivity.getActive();
            detachMini();
            mMiniBar.setVisibility(View.GONE);
            if (player != null) {
                player.closeFromMini();
            }
        });

        // Glisare în sus pe mini-player: înapoi la player / swipe up on the mini player: back to the player
        android.view.GestureDetector detector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(android.view.MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(android.view.MotionEvent e) {
                restoreMini();
                return true;
            }

            @Override
            public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                if (velocityY < -600) {
                    restoreMini();
                    return true;
                }
                return false;
            }
        });
        mMiniVideo.setOnTouchListener((v, event) -> detector.onTouchEvent(event));
    }

    private void restoreMini() {
        PlayerActivity player = PlayerActivity.getActive();

        if (player != null) {
            detachMini();
            player.restoreFromMini(this);
        } else {
            mMiniBar.setVisibility(View.GONE);
        }
    }

    private void updateMiniBar() {
        PlayerActivity player = PlayerActivity.getActive();
        boolean show = player != null && player.isMinimized() && player.getExoPlayer() != null;
        mMiniBar.setVisibility(show ? View.VISIBLE : View.GONE);

        if (!show) {
            detachMini();
            return;
        }

        Video video = player.getVideo();
        if (video == null) {
            video = com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter.instance(this).getVideo();
        }
        ((TextView) findViewById(R.id.hm_mini_title)).setText(video != null ? video.getTitle() : null);
        ((TextView) findViewById(R.id.hm_mini_author)).setText(video != null ? video.getAuthor() : null);

        // Imaginea clipului vine aici cât stă jos / the video picture comes here while it sits at the bottom
        SimpleExoPlayer exoPlayer = player.getExoPlayer();
        if (mMiniPlayer != exoPlayer) {
            detachMini();
            mMiniPlayer = exoPlayer;
            mMiniPlayer.addListener(mMiniListener);
            mMiniVideo.setPlayer(mMiniPlayer);
            player.onSurfaceTaken();
        }

        updateMiniPlayIcon();
    }

    private void detachMini() {
        if (mMiniPlayer != null) {
            mMiniPlayer.removeListener(mMiniListener);
            mMiniVideo.setPlayer(null);
            mMiniPlayer = null;
        }
    }

    private void updateMiniPlayIcon() {
        boolean playing = mMiniPlayer != null && mMiniPlayer.getPlayWhenReady();
        mMiniPlay.setImageResource(playing ? R.drawable.hunys_ic_pause_filled : R.drawable.hunys_ic_play_filled);
        MobileUi.tint(mMiniPlay, MobileUi.color(this, R.color.hm_text));
    }

    /**
     * Android 13+: voie pentru notificarea de redare în fundal / permission for the background playback notification
     */
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33 || MobilePrefs.isNotifyAsked(this)) {
            return;
        }

        MobilePrefs.setNotifyAsked(this);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            try {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 33);
            } catch (RuntimeException e) {
                // NOP
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (mAdapter == null) {
            return;
        }

        mAdapter.setColumns(MobileUi.feedColumns(this));
        mLayoutManager.setSpanCount(mAdapter.getSpanCount());
        mAdapter.notifyDataSetChanged();
        setupTabs();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mPresenter == null) {
            return;
        }

        mPresenter.setView(this);
        mPresenter.onViewResumed();
        updateAccountIcon();
        updateMiniBar();

        // Înapoi din Shorts deschise din filă: revenim unde erai / back from Shorts opened from the tab: return to where you were
        if (mShortsOpenedFromTab && PlayerActivity.getActive() == null) {
            mShortsOpenedFromTab = false;
            ShortsQueue.clear();
            int sectionId = mReturnSectionId != -1 && findSection(mReturnSectionId) != null ? mReturnSectionId : firstSectionOfTab(TAB_HOME);
            if (sectionId != -1) {
                focusSection(sectionId);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();

        if (mPresenter != null) {
            mPresenter.onViewPaused();
        }

        detachMini();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mHandler.removeCallbacksAndMessages(null);

        if (mPresenter != null && mPresenter.getView() == this) {
            mPresenter.onViewDestroyed();
        }
    }

    @Override
    public void onBackPressed() {
        // Din orice altă secțiune, Înapoi duce întâi pe Acasă / from any other section, Back goes to Home first
        int homeId = firstSectionOfTab(TAB_HOME);

        if (homeId != -1 && mCurrentSectionId != homeId) {
            focusSection(homeId);
            return;
        }

        moveTaskToBack(true); // aplicația rămâne pornită, ca YouTube / the app keeps running, like YouTube
    }

    // ===== Taburi și filtre / tabs and chips =====

    private static int tabOf(BrowseSection section) {
        switch (section.getId()) {
            case MediaGroup.TYPE_SHORTS:
                return TAB_SHORTS;
            case MediaGroup.TYPE_SUBSCRIPTIONS:
            case MediaGroup.TYPE_CHANNEL_UPLOADS:
                return TAB_SUBSCRIPTIONS;
            case MediaGroup.TYPE_HISTORY:
            case MediaGroup.TYPE_USER_PLAYLISTS:
            case MediaGroup.TYPE_MY_VIDEOS:
            case MediaGroup.TYPE_PLAYBACK_QUEUE:
            case MediaGroup.TYPE_BLOCKED_CHANNELS:
            case MediaGroup.TYPE_NOTIFICATIONS:
            case MediaGroup.TYPE_SETTINGS:
                return TAB_YOU;
            default:
                return TAB_HOME;
        }
    }

    private List<BrowseSection> sectionsOfTab(int tab) {
        List<BrowseSection> result = new ArrayList<>();
        for (BrowseSection section : mSections) {
            if (tabOf(section) == tab) {
                result.add(section);
            }
        }
        return result;
    }

    private int firstSectionOfTab(int tab) {
        List<BrowseSection> sections = sectionsOfTab(tab);

        for (BrowseSection section : sections) {
            if (section.getId() == MediaGroup.TYPE_HOME || section.getId() == MediaGroup.TYPE_SUBSCRIPTIONS) {
                return section.getId();
            }
        }

        return sections.isEmpty() ? -1 : sections.get(0).getId();
    }

    private void onTabClicked(int tab) {
        if (tab == mCurrentTab) {
            // Atingi din nou: sus în listă, iar dacă ești deja sus, reîncarcă / tap again: top of the list, refresh if already there
            if (mLayoutManager.findFirstCompletelyVisibleItemPosition() <= 0) {
                if (mPresenter != null) {
                    mPresenter.refresh(false);
                }
            } else {
                mList.smoothScrollToPosition(0);
            }
            return;
        }

        Integer last = mLastSectionPerTab.get(tab);
        int sectionId = last != null && findSection(last) != null ? last : firstSectionOfTab(tab);

        if (sectionId != -1) {
            if (tab == TAB_SHORTS) {
                // Fila Shorts deschide direct Shorts pe tot ecranul / the Shorts tab opens full-screen Shorts right away
                mReturnSectionId = mCurrentSectionId;
                mShortsAutoOpen = true;
            }
            focusSection(sectionId);
        }
    }

    private void openShortsFromTab() {
        List<Video> shorts = mAdapter.shortsAround(null);

        if (shorts.isEmpty() || mPresenter == null) {
            return;
        }

        mShortsAutoOpen = false;
        mShortsOpenedFromTab = true;
        Video first = shorts.get(0);
        ShortsQueue.start(shorts, first, mAdapter.groupIdOf(first), this::loadMoreShorts, true);
        mPresenter.onVideoItemSelected(first);
        mPresenter.onVideoItemClicked(first);
    }

    private void loadMoreShorts(Video lastVideo) {
        if (mPresenter != null) {
            mPresenter.onScrollEnd(lastVideo);
        }
    }

    private BrowseSection findSection(int id) {
        for (BrowseSection section : mSections) {
            if (section.getId() == id) {
                return section;
            }
        }
        return null;
    }

    private void focusSection(int sectionId) {
        BrowseSection section = findSection(sectionId);

        if (section == null) {
            return;
        }

        mCurrentSectionId = sectionId;
        mCurrentTab = tabOf(section);
        mLastSectionPerTab.put(mCurrentTab, sectionId);

        if (mCurrentTab != TAB_SHORTS) {
            mShortsAutoOpen = false;
        }

        applyMode(section);
        mAdapter.clear();
        mList.scrollToPosition(0);
        updateTabs();
        updateChips();

        // O singură încărcare chiar dacă secțiunea e aleasă de mai multe ori la rând
        // One load even if the section is chosen several times in a row
        mPendingSectionId = sectionId;
        mHandler.removeCallbacks(mFocusSection);
        mHandler.post(mFocusSection);
    }

    private void focusPendingSection() {
        if (mPresenter != null && mPendingSectionId != -1) {
            mPresenter.onSectionFocused(mPendingSectionId);
        }
    }

    private void applyMode(BrowseSection section) {
        int mode;

        if (section.getType() == BrowseSection.TYPE_SHORTS_GRID || section.getId() == MediaGroup.TYPE_SHORTS) {
            mode = FeedAdapter.MODE_SHORTS;
        } else if (section.getType() == BrowseSection.TYPE_ROW && section.getId() != MediaGroup.TYPE_HOME) {
            mode = FeedAdapter.MODE_SHELVES;
        } else {
            mode = FeedAdapter.MODE_FEED;
        }

        mAdapter.setMode(mode);
    }

    private void updateTabs() {
        int accent = MobileUi.color(this, R.color.hm_text);
        int normal = MobileUi.color(this, R.color.hm_text_secondary);

        for (int i = 0; i < mTabViews.length; i++) {
            View tab = mTabViews[i];

            if (tab == null) {
                continue;
            }

            boolean selected = i == mCurrentTab;
            boolean available = !sectionsOfTab(i).isEmpty() || mSections.isEmpty();
            tab.setVisibility(available ? View.VISIBLE : View.GONE);

            ImageView icon = tab.findViewById(R.id.hm_icon);
            TextView title = tab.findViewById(R.id.hm_title);
            MobileUi.tint(icon, selected ? accent : normal);
            title.setTextColor(selected ? accent : normal);
            MobileUi.font(title, selected ? 600 : 500);

            if (i == TAB_YOU) {
                updateAccountIcon();
            }
        }
    }

    private void updateChips() {
        mChips.removeAllViews();
        List<BrowseSection> sections = sectionsOfTab(mCurrentTab);

        // Un singur filtru nu are rost / a single chip is pointless
        mChipsScroll.setVisibility(sections.size() > 1 ? View.VISIBLE : View.GONE);

        if (sections.size() <= 1) {
            return;
        }

        int selectedIndex = -1;

        for (int i = 0; i < sections.size(); i++) {
            BrowseSection section = sections.get(i);
            boolean selected = section.getId() == mCurrentSectionId;
            TextView chip = new TextView(this);
            chip.setText(chipTitle(section));
            chip.setTextSize(14);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setMaxLines(1);
            int padH = MobileUi.dp(this, 14);
            chip.setPadding(padH, 0, padH, 0);
            chip.setTextColor(selected ? MobileUi.color(this, R.color.hm_ink) : MobileUi.color(this, R.color.hm_text));
            chip.setBackground(MobileUi.roundedRipple(this, selected ? 0xFFFFFFFF : MobileUi.color(this, R.color.hm_chip), 8));
            MobileUi.font(chip, selected ? 600 : 500);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, MobileUi.dp(this, 34));
            lp.rightMargin = MobileUi.dp(this, 8);
            final int id = section.getId();
            chip.setOnClickListener(v -> {
                if (id != mCurrentSectionId) {
                    focusSection(id);
                }
            });
            chip.setOnLongClickListener(v -> {
                if (mPresenter != null) {
                    mPresenter.onSectionLongPressed(id);
                }
                return true;
            });
            mChips.addView(chip, lp);

            if (selected) {
                selectedIndex = i;
            }
        }

        if (selectedIndex > 0) {
            final View selectedChip = mChips.getChildAt(selectedIndex);
            mChipsScroll.post(() -> mChipsScroll.scrollTo(Math.max(0, selectedChip.getLeft() - MobileUi.dp(this, 40)), 0));
        } else {
            mChipsScroll.scrollTo(0, 0);
        }
    }

    private CharSequence chipTitle(BrowseSection section) {
        if (section.getId() == MediaGroup.TYPE_HOME || section.getId() == MediaGroup.TYPE_SUBSCRIPTIONS) {
            return getString(R.string.hm_chip_all);
        }

        return section.getTitle();
    }

    private void updateAccountIcon() {
        if (mAccountIcon == null) {
            return;
        }

        Account account = null;

        try {
            account = MediaServiceManager.instance().getSelectedAccount();
        } catch (RuntimeException e) {
            // fără cont / no account
        }

        if (account != null && !TextUtils.isEmpty(account.getAvatarImageUrl())) {
            mAccountIcon.setPadding(0, 0, 0, 0);
            mAccountIcon.setImageTintList(null);
            MobileUi.loadImage(mAccountIcon, account.getAvatarImageUrl(), true);
        } else {
            int pad = MobileUi.dp(this, 4);
            mAccountIcon.setPadding(pad, pad, pad, pad);
            mAccountIcon.setImageResource(R.drawable.hunys_ic_account);
            MobileUi.tint(mAccountIcon, MobileUi.color(this, R.color.hm_text));
        }
    }

    // ===== FeedAdapter.Callback =====

    @Override
    public void onVideoClicked(Video video) {
        if (mPresenter != null) {
            if (video != null && (video.isShorts || mCurrentTab == TAB_SHORTS)) {
                // Shorts pe tot ecranul, cu rândul din care face parte / full-screen Shorts, with the row it belongs to
                ShortsQueue.start(mAdapter.shortsAround(video), video, mAdapter.groupIdOf(video), this::loadMoreShorts, mCurrentTab == TAB_SHORTS);
            } else {
                ShortsQueue.clear();
            }
            mPresenter.onVideoItemSelected(video);
            mPresenter.onVideoItemClicked(video);
        }
    }

    @Override
    public void onVideoLongClicked(Video video) {
        if (mPresenter != null) {
            mPresenter.onVideoItemSelected(video);
            mPresenter.onVideoItemLongClicked(video);
        }
    }

    @Override
    public void onScrollEnd(Video lastVideo) {
        if (mPresenter != null) {
            mPresenter.onScrollEnd(lastVideo);
        }
    }

    // ===== BrowseView =====

    @Override
    public void addSection(int index, BrowseSection section) {
        if (section == null) {
            return;
        }

        BrowseSection existing = findSection(section.getId());

        if (existing != null) {
            mSections.remove(existing);
        }

        if (index < 0 || index > mSections.size()) {
            mSections.add(section);
        } else {
            mSections.add(index, section);
        }

        updateTabs();
        updateChips();
        updateAccountIcon();
    }

    @Override
    public void removeSection(BrowseSection section) {
        if (section == null) {
            return;
        }

        BrowseSection existing = findSection(section.getId());

        if (existing != null) {
            mSections.remove(existing);
            updateTabs();
            updateChips();
        }
    }

    @Override
    public void removeAllSections() {
        mSections.clear();
        updateTabs();
        updateChips();
    }

    @Override
    public void selectSection(int index, boolean focusOnContent) {
        if (mSections.isEmpty() || index < 0) {
            return;
        }

        BrowseSection section = mSections.get(Math.min(index, mSections.size() - 1));
        focusSection(section.getId());
    }

    @Override
    public void updateSection(VideoGroup group) {
        mAdapter.update(group);
        updateProgress();
        ShortsQueue.offer(group);

        if (mShortsAutoOpen && mCurrentTab == TAB_SHORTS && !mAdapter.isEmpty()) {
            openShortsFromTab();
        }
    }

    @Override
    public void updateSection(SettingsGroup group) {
        if (group != null && group.getItems() != null) {
            List<SettingsItem> items = new ArrayList<>();
            for (SettingsItem item : group.getItems()) {
                if (item.imageResId == com.liskovsoft.smartyoutubetv2.common.R.drawable.settings_hunys) {
                    // Setările Hunys pentru telefon / the Hunys settings for the phone
                    items.add(new SettingsItem(item.title, () -> startActivity(new Intent(this, HunysSettingsActivity.class)), item.imageResId));
                } else {
                    items.add(item);
                }
            }
            mAdapter.setSettings(items);
        }
        updateProgress();
    }

    @Override
    public void clearSection(BrowseSection section) {
        mAdapter.clear();
    }

    @Override
    public void selectSectionItem(int index) {
        if (index >= 0) {
            List<Video> videos = mAdapter.getAllVideos();
            if (index < videos.size()) {
                selectSectionItem(videos.get(index));
            }
        }
    }

    @Override
    public void selectSectionItem(Video item) {
        if (item == null) {
            return;
        }

        int position = mAdapter.findPosition(item);

        if (position >= 0) {
            mLayoutManager.scrollToPositionWithOffset(position, MobileUi.dp(this, 40));
        }
    }

    @Override
    public void showError(ErrorFragmentData data) {
        if (data == null) {
            return;
        }

        mAdapter.showMessage(data.getMessage(), data.getActionText(), data::onAction);
        showProgressBar(false);
    }

    @Override
    public void showProgressBar(boolean show) {
        mProgressShowing = show;
        updateProgress();
    }

    private void updateProgress() {
        boolean empty = mAdapter.isEmpty();
        mProgress.setVisibility(mProgressShowing && empty ? View.VISIBLE : View.GONE);
        mProgressLine.setVisibility(mProgressShowing && !empty ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean isProgressBarShowing() {
        return mProgressShowing;
    }

    @Override
    public void focusOnContent() {
        // Pe telefon nu există focus / no focus on the phone
    }

    @Override
    public boolean isEmpty() {
        return mAdapter == null || mAdapter.isEmpty();
    }

    @Override
    public void updateBadge() {
        // NOP
    }
}
