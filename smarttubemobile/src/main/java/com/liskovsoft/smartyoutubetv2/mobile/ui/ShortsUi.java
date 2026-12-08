package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobilePrefs;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

/**
 * Shorts pe tot ecranul: glisezi sus/jos între Shorts, butoanele în dreapta, atingere = pauză,
 * dublă atingere = like. Clipul rulează în playerul de dedesubt, paginile stau deasupra lui.<br/>
 * Full-screen Shorts: swipe up/down between Shorts, buttons on the right, tap = pause,
 * double tap = like. The video plays in the player below, the pages sit above it.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
final class ShortsUi implements ShortsQueue.Listener {
    /**
     * Ce face playerul când apeși butoanele din Shorts / what the player does when you press the Shorts buttons
     */
    interface Host {
        void onShortSelected(Video video);

        void onShortTogglePlay();

        void onShortLike(boolean fromDoubleTap);

        void onShortDislike();

        void onShortComments();

        void onShortShare(Video video);

        void onShortSave();

        void onShortMore(Video video);

        void onShortChannel();

        void onShortSubscribe();

        void onShortSeek(long positionMs);

        void onShortBack();

        boolean isShortLiked();

        boolean isShortDisliked();

        boolean isShortSubscribed();

        String getShortChannelIcon();

        Video getCurrentShort();
    }

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final View mLayer;
    private final RecyclerView mPager;
    private final LinearLayoutManager mLayoutManager;
    private final ImageView mPaused;
    private final ImageView mHeart;
    private final View mLoading;
    private final TextView mTip;
    private final SeekBar mSeek;
    private final Host mHost;
    private final PagesAdapter mAdapter = new PagesAdapter();
    private int mCurrent = -1;
    private boolean mVideoReady;
    private boolean mSeeking;
    private long mDurationMs;
    private final Runnable mHideHeart;
    private final Runnable mHideTip;

    ShortsUi(View layer, Host host) {
        mLayer = layer;
        mHost = host;
        mPager = layer.findViewById(R.id.hm_shorts_pager);
        mPaused = layer.findViewById(R.id.hm_shorts_paused);
        mHeart = layer.findViewById(R.id.hm_shorts_heart);
        mLoading = layer.findViewById(R.id.hm_shorts_loading);
        mTip = layer.findViewById(R.id.hm_shorts_tip);
        mSeek = layer.findViewById(R.id.hm_shorts_seek);
        mHideHeart = () -> mHeart.setVisibility(View.GONE);
        mHideTip = () -> mTip.setVisibility(View.GONE);

        mPaused.setBackground(MobileUi.oval(0x66000000));
        MobileUi.tint(mPaused, Color.WHITE);
        MobileUi.tint(mHeart, 0xFFFF4D6D);
        mTip.setBackground(MobileUi.rounded(0xB3000000, MobileUi.dp(layer.getContext(), 18)));

        View back = layer.findViewById(R.id.hm_shorts_back);
        back.setBackground(MobileUi.borderlessRipple());
        back.setOnClickListener(v -> mHost.onShortBack());

        mLayoutManager = new LinearLayoutManager(layer.getContext(), LinearLayoutManager.VERTICAL, false);
        mPager.setLayoutManager(mLayoutManager);
        mPager.setAdapter(mAdapter);
        mPager.setItemAnimator(null);
        new PagerSnapHelper().attachToRecyclerView(mPager);
        mPager.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    onSettled();
                } else {
                    // În timpul glisării pagina curentă își arată poza, ca să se miște cu degetul
                    // While swiping the current page shows its picture so it moves with the finger
                    setCurrentThumbVisible(true);
                }
            }
        });

        mSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                mSeeking = false;
                if (mDurationMs > 0) {
                    mHost.onShortSeek(mDurationMs * seekBar.getProgress() / 1000);
                }
            }
        });
    }

    void show(boolean show) {
        mLayer.setVisibility(show ? View.VISIBLE : View.GONE);

        if (show) {
            ShortsQueue.setListener(this);
            mAdapter.notifyDataSetChanged();
        } else {
            ShortsQueue.removeListener(this);
            mCurrent = -1;
            mHandler.removeCallbacksAndMessages(null);
        }
    }

    boolean isShown() {
        return mLayer.getVisibility() == View.VISIBLE;
    }

    /**
     * Prezentatorul a deschis un Short (prima dată sau după glisare) / the presenter opened a Short (first time or after a swipe)
     */
    void onVideoChanged(Video video) {
        int index = ShortsQueue.indexOf(video);
        android.util.Log.d("HunysShorts", "video " + index + " of " + ShortsQueue.size());

        if (index < 0) {
            return;
        }

        boolean jump = index != mCurrent;
        mCurrent = index;
        mVideoReady = false;
        mDurationMs = 0;
        mSeek.setProgress(0);
        mPaused.setVisibility(View.GONE);
        mAdapter.notifyDataSetChanged();

        if (jump && currentPagerPosition() != index) {
            mLayoutManager.scrollToPosition(index);
        }

        if (index >= ShortsQueue.size() - 3) {
            ShortsQueue.requestMore();
        }

        showTipIfNeeded();
    }

    void refreshCurrent() {
        if (mCurrent >= 0) {
            mAdapter.notifyItemChanged(mCurrent);
        }
    }

    /**
     * Primul cadru e pe ecran: ascundem poza paginii curente / the first frame is on screen: hide the current page picture
     */
    void onVideoReady() {
        mVideoReady = true;
        mLoading.setVisibility(View.GONE);

        if (mPager.getScrollState() == RecyclerView.SCROLL_STATE_IDLE) {
            setCurrentThumbVisible(false);
        }
    }

    void onPlayState(boolean playing, boolean buffering) {
        mPaused.setVisibility(!playing && mVideoReady ? View.VISIBLE : View.GONE);
        mLoading.setVisibility(buffering && !mVideoReady ? View.VISIBLE : View.GONE);
        // Bara se îngroașă când e pauză, ca să poți derula / the bar gets thicker on pause so you can scrub
        mSeek.setScaleY(playing ? 0.6f : 1.4f);
        mSeek.getThumb().setAlpha(playing ? 0 : 255);
    }

    void updateProgress(long positionMs, long durationMs) {
        mDurationMs = durationMs;

        if (!mSeeking && durationMs > 0) {
            mSeek.setProgress((int) (positionMs * 1000 / durationMs));
        }
    }

    void showHeart() {
        mHeart.setVisibility(View.VISIBLE);
        mHeart.setScaleX(0.6f);
        mHeart.setScaleY(0.6f);
        mHeart.setAlpha(1f);
        mHeart.animate().scaleX(1.1f).scaleY(1.1f).setDuration(220).withEndAction(() ->
                mHeart.animate().alpha(0f).setDuration(380).start()).start();
        mHandler.removeCallbacks(mHideHeart);
        mHandler.postDelayed(mHideHeart, 700);
    }

    /**
     * Shorts-ul curent a fost scos (Nu sunt interesat): trecem la următorul / the current Short was removed (Not interested): go to the next one
     */
    void removeCurrent(Video video) {
        int index = ShortsQueue.indexOf(video);
        ShortsQueue.remove(video);

        if (ShortsQueue.isEmpty()) {
            mHost.onShortBack();
            return;
        }

        int next = Math.min(Math.max(0, index), ShortsQueue.size() - 1);
        mCurrent = -1;
        mAdapter.notifyDataSetChanged();
        mLayoutManager.scrollToPosition(next);
        mHost.onShortSelected(ShortsQueue.get(next));
    }

    @Override
    public void onQueueChanged() {
        mAdapter.notifyDataSetChanged();
    }

    private void onSettled() {
        int position = currentPagerPosition();
        android.util.Log.d("HunysShorts", "settled at " + position + " current " + mCurrent + " of " + ShortsQueue.size());

        if (position < 0) {
            return;
        }

        if (position == mCurrent) {
            if (mVideoReady) {
                setCurrentThumbVisible(false);
            }
            return;
        }

        Video video = ShortsQueue.get(position);

        if (video != null) {
            MobilePrefs.setTipDone(mLayer.getContext(), MobilePrefs.TIP_SHORTS);
            mTip.setVisibility(View.GONE);
            mCurrent = position;
            mVideoReady = false;
            mHost.onShortSelected(video);
        }
    }

    private int currentPagerPosition() {
        int first = mLayoutManager.findFirstCompletelyVisibleItemPosition();
        return first != RecyclerView.NO_POSITION ? first : mLayoutManager.findFirstVisibleItemPosition();
    }

    private void setCurrentThumbVisible(boolean visible) {
        if (mCurrent < 0) {
            return;
        }

        RecyclerView.ViewHolder holder = mPager.findViewHolderForAdapterPosition(mCurrent);

        if (holder != null) {
            View thumb = holder.itemView.findViewById(R.id.hm_thumb);
            thumb.setVisibility(visible || !mVideoReady ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private void showTipIfNeeded() {
        if (MobilePrefs.isTipDone(mLayer.getContext(), MobilePrefs.TIP_SHORTS)) {
            return;
        }

        mTip.setText(R.string.hm_tip_shorts);
        mTip.setVisibility(View.VISIBLE);
        mHandler.removeCallbacks(mHideTip);
        mHandler.postDelayed(mHideTip, 5000);
    }

    // ===== Paginile / the pages =====

    private final class PagesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull
        @Override
        @SuppressLint("ClickableViewAccessibility")
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.hm_item_short_page, parent, false);
            view.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            GestureDetector detector = new GestureDetector(parent.getContext(), new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDown(MotionEvent e) {
                    return true;
                }

                @Override
                public boolean onSingleTapConfirmed(MotionEvent e) {
                    mHost.onShortTogglePlay();
                    return true;
                }

                @Override
                public boolean onDoubleTap(MotionEvent e) {
                    showHeart();
                    mHost.onShortLike(true);
                    return true;
                }
            });
            view.setOnTouchListener((v, event) -> detector.onTouchEvent(event));

            return new RecyclerView.ViewHolder(view) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Video video = ShortsQueue.get(position);

            if (video == null) {
                return;
            }

            View view = holder.itemView;
            boolean current = position == mCurrent;

            ImageView thumb = view.findViewById(R.id.hm_thumb);
            if (!TextUtils.equals(video.getCardImageUrl(), (CharSequence) thumb.getTag())) {
                thumb.setTag(video.getCardImageUrl());
                MobileUi.loadImage(thumb, video.getCardImageUrl());
            }
            thumb.setVisibility(current && mVideoReady && mPager.getScrollState() == RecyclerView.SCROLL_STATE_IDLE ? View.INVISIBLE : View.VISIBLE);

            ((TextView) view.findViewById(R.id.hm_short_title)).setText(video.getTitle());
            ((TextView) view.findViewById(R.id.hm_channel_name)).setText(video.getAuthor());

            ImageView channelIcon = view.findViewById(R.id.hm_channel_icon);
            String iconUrl = current ? mHost.getShortChannelIcon() : null;
            if (iconUrl != null) {
                MobileUi.loadImage(channelIcon, iconUrl, true);
            } else {
                channelIcon.setImageDrawable(MobileUi.oval(0x55FFFFFF));
            }

            View channel = view.findViewById(R.id.hm_short_channel);
            channel.setOnClickListener(v -> {
                if (current) {
                    mHost.onShortChannel();
                }
            });

            TextView subscribe = view.findViewById(R.id.hm_subscribe);
            boolean subscribed = current && mHost.isShortSubscribed();
            subscribe.setText(subscribed ? R.string.hm_subscribed : R.string.hm_subscribe);
            subscribe.setTextColor(subscribed ? Color.WHITE : MobileUi.color(view.getContext(), R.color.hm_ink));
            subscribe.setBackground(MobileUi.pill(view.getContext(), subscribed ? 0x55FFFFFF : Color.WHITE));
            subscribe.setVisibility(current ? View.VISIBLE : View.INVISIBLE);
            subscribe.setOnClickListener(v -> mHost.onShortSubscribe());

            Video live = current ? mHost.getCurrentShort() : null;
            String likes = live != null && !TextUtils.isEmpty(live.likeCount) ? live.likeCount : null;

            bindAction(view.findViewById(R.id.hm_short_like), current && mHost.isShortLiked() ? R.drawable.hunys_ic_like_filled : R.drawable.hunys_ic_like,
                    likes != null ? likes : view.getContext().getString(R.string.hm_like), v -> {
                        if (current) {
                            mHost.onShortLike(false);
                        }
                    });
            bindAction(view.findViewById(R.id.hm_short_dislike), current && mHost.isShortDisliked() ? R.drawable.hunys_ic_dislike_filled : R.drawable.hunys_ic_dislike,
                    view.getContext().getString(R.string.hm_dislike), v -> {
                        if (current) {
                            mHost.onShortDislike();
                        }
                    });
            bindAction(view.findViewById(R.id.hm_short_comments), R.drawable.hunys_ic_comments,
                    view.getContext().getString(R.string.hm_comments), v -> {
                        if (current) {
                            mHost.onShortComments();
                        }
                    });
            bindAction(view.findViewById(R.id.hm_short_share), R.drawable.hunys_ic_share,
                    view.getContext().getString(R.string.hm_share), v -> mHost.onShortShare(video));
            bindAction(view.findViewById(R.id.hm_short_save), R.drawable.hunys_ic_playlist_add,
                    view.getContext().getString(R.string.hm_save), v -> {
                        if (current) {
                            mHost.onShortSave();
                        }
                    });

            ImageView more = view.findViewById(R.id.hm_short_more);
            MobileUi.tint(more, Color.WHITE);
            more.setBackground(MobileUi.borderlessRipple());
            more.setOnClickListener(v -> mHost.onShortMore(video));
        }

        private void bindAction(View action, int iconRes, CharSequence text, View.OnClickListener listener) {
            ImageView icon = action.findViewById(R.id.hm_icon);
            TextView title = action.findViewById(R.id.hm_title);
            icon.setImageResource(iconRes);
            MobileUi.tint(icon, Color.WHITE);
            icon.setBackground(MobileUi.ripple(MobileUi.oval(0x40000000), MobileUi.oval(Color.WHITE)));
            title.setText(text);
            icon.setOnClickListener(listener);
        }

        @Override
        public int getItemCount() {
            return ShortsQueue.size();
        }
    }
}
