package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.os.Bundle;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.mobile.feed.FeedAdapter;

/**
 * Pagina canalului: rânduri orizontale (Clipuri, Shorts, Live, Playlisturi).<br/>
 * The channel page: horizontal rows (Videos, Shorts, Live, Playlists).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class ChannelActivity extends ListActivity implements ChannelView {
    private ChannelPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        mPresenter = ChannelPresenter.instance(this);
        mPresenter.setView(this);
        updateTitle();
        mPresenter.onViewInitialized();
    }

    @Override
    protected int getListMode() {
        return FeedAdapter.MODE_SHELVES;
    }

    private void updateTitle() {
        Video channel = mPresenter.getChannel();

        if (channel != null) {
            setScreenTitle(channel.isChannel() && channel.getTitle() != null ? channel.getTitle() : channel.getAuthor());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mPresenter != null) {
            mPresenter.setView(this);
            mPresenter.onViewResumed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (mPresenter != null && mPresenter.getView() == this) {
            mPresenter.onViewDestroyed();
        }
    }

    @Override
    public void onBackPressed() {
        if (mPresenter != null) {
            mPresenter.onFinish();
        }

        finish();
    }

    @Override
    public void onVideoClicked(Video video) {
        if (video != null && video.isShorts) {
            // Shorts pe tot ecranul / full-screen Shorts
            com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.start(mAdapter.shortsAround(video), video, mAdapter.groupIdOf(video), mPresenter::onScrollEnd);
        } else {
            com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.clear();
        }

        mPresenter.onVideoItemClicked(video);
    }

    @Override
    public void onVideoLongClicked(Video video) {
        mPresenter.onVideoItemLongClicked(video);
    }

    @Override
    public void onScrollEnd(Video lastVideo) {
        mPresenter.onScrollEnd(lastVideo);
    }

    @Override
    public void update(VideoGroup videoGroup) {
        updateList(videoGroup);
    }

    @Override
    public void setPosition(int index) {
        scrollToGroup(index);
    }

    @Override
    public void showProgressBar(boolean show) {
        setProgress(show);
    }

    @Override
    public void clear() {
        clearList();
        updateTitle();
    }
}
