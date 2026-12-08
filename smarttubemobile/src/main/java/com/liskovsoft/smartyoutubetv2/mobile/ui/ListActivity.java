package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.res.Configuration;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.feed.FeedAdapter;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

/**
 * Ecran cu bară de sus și listă de clipuri (canal, playlist).<br/>
 * Screen with a top bar and a video list (channel, playlist).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public abstract class ListActivity extends BaseActivity implements FeedAdapter.Callback {
    protected FeedAdapter mAdapter;
    private RecyclerView mList;
    private GridLayoutManager mLayoutManager;
    private View mProgress;
    private TextView mTitle;
    private boolean mProgressShowing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_list);

        mList = findViewById(R.id.hm_list);
        mProgress = findViewById(R.id.hm_progress);
        mTitle = findViewById(R.id.hm_screen_title);

        View back = findViewById(R.id.hm_back);
        back.setBackground(MobileUi.borderlessRipple());
        back.setOnClickListener(v -> onBackPressed());

        View search = findViewById(R.id.hm_search);
        search.setBackground(MobileUi.borderlessRipple());
        search.setOnClickListener(v -> SearchPresenter.instance(this).startSearch(null));

        mAdapter = new FeedAdapter(this, this);
        mAdapter.setMode(getListMode());
        mAdapter.setColumns(MobileUi.feedColumns(this));
        mLayoutManager = new GridLayoutManager(this, mAdapter.getSpanCount());
        mLayoutManager.setSpanSizeLookup(mAdapter.getSpanSizeLookup());
        mList.setLayoutManager(mLayoutManager);
        mList.setAdapter(mAdapter);
        mList.setItemAnimator(null);
        mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                mAdapter.checkScrollEnd(mLayoutManager.findLastVisibleItemPosition());
            }
        });
    }

    protected abstract int getListMode();

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (mAdapter != null) {
            mAdapter.setColumns(MobileUi.feedColumns(this));
            mLayoutManager.setSpanCount(mAdapter.getSpanCount());
            mAdapter.notifyDataSetChanged();
        }
    }

    protected void setScreenTitle(CharSequence title) {
        if (mTitle != null && !TextUtils.isEmpty(title)) {
            mTitle.setText(title);
        }
    }

    protected boolean hasScreenTitle() {
        return mTitle != null && !TextUtils.isEmpty(mTitle.getText());
    }

    protected void updateList(VideoGroup group) {
        mAdapter.update(group);
        updateProgress();
        com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.offer(group);

        // Titlul din primul clip, dacă nu îl știm / the title from the first video if we don't know it
        if (!hasScreenTitle() && group != null && group.getVideos() != null && !group.getVideos().isEmpty()) {
            Video first = group.getVideos().get(0);
            setScreenTitle(first.getAuthor());
        }
    }

    protected void clearList() {
        if (mAdapter != null) {
            mAdapter.clear();
        }
    }

    protected void scrollToGroup(int index) {
        if (index >= 0 && mLayoutManager != null) {
            mLayoutManager.scrollToPositionWithOffset(0, 0);
        }
    }

    protected void setProgress(boolean show) {
        mProgressShowing = show;
        updateProgress();
    }

    private void updateProgress() {
        if (mProgress != null && mAdapter != null) {
            mProgress.setVisibility(mProgressShowing && mAdapter.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }
}
