package com.liskovsoft.smartyoutubetv2.mobile.feed;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lista de clipuri pentru telefon: carduri mari unul sub altul, rânduri orizontale pentru Shorts,
 * iar pe tabletă mai multe coloane. Primește grupurile exact ca rândurile de pe TV.<br/>
 * The phone video list: big cards one under another, horizontal rows for Shorts,
 * several columns on a tablet. It receives the groups exactly like the TV rows.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class FeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public static final int MODE_FEED = 0; // carduri mari / big cards
    public static final int MODE_SHELVES = 1; // fiecare grup e un rând orizontal / each group is a horizontal row
    public static final int MODE_SHORTS = 2; // grilă de Shorts / Shorts grid

    static final int TYPE_VIDEO = 1;
    static final int TYPE_HEADER = 2;
    static final int TYPE_SHELF = 3;
    static final int TYPE_SHORT = 4;
    static final int TYPE_CHANNEL = 5;
    static final int TYPE_SETTING = 6;
    static final int TYPE_MESSAGE = 7;
    static final int TYPE_TOP = 8;

    private static final int SCROLL_END_ITEMS = 6;

    public interface Callback {
        void onVideoClicked(Video video);

        void onVideoLongClicked(Video video);

        void onScrollEnd(Video lastVideo);
    }

    public interface MessageAction {
        void run();
    }

    /**
     * Un grup primit (un rând de pe TV) / one received group (one TV row)
     */
    static final class Group {
        final int id;
        String title;
        boolean shorts;
        boolean chapters;
        final List<Video> videos = new ArrayList<>();
        final List<VideoGroup> sources = new ArrayList<>();

        Group(int id) {
            this.id = id;
        }

        Video last() {
            return videos.isEmpty() ? null : videos.get(videos.size() - 1);
        }
    }

    static final class Item {
        final int type;
        final Video video;
        final Group group;
        final SettingsItem setting;
        final long id;

        Item(int type, Video video, Group group, SettingsItem setting, long id) {
            this.type = type;
            this.video = video;
            this.group = group;
            this.setting = setting;
            this.id = id;
        }
    }

    private final Context mContext;
    private final Callback mCallback;
    private final List<Group> mGroups = new ArrayList<>();
    private final List<Item> mItems = new ArrayList<>();
    private final Map<Video, Long> mVideoIds = new IdentityHashMap<>();
    private final Map<String, Long> mKeyIds = new HashMap<>();
    private final Map<Integer, Integer> mScrollEndRequested = new HashMap<>();
    private long mNextId = 1;
    private int mMode = MODE_FEED;
    private int mColumns = 1;
    private List<SettingsItem> mSettings;
    private CharSequence mMessage;
    private CharSequence mMessageActionText;
    private MessageAction mMessageAction;
    private View mTopView;

    public FeedAdapter(Context context, Callback callback) {
        mContext = context;
        mCallback = callback;
        setHasStableIds(true);
    }

    public void setMode(int mode) {
        if (mMode != mode) {
            mMode = mode;
            rebuild();
        }
    }

    public int getMode() {
        return mMode;
    }

    public void setColumns(int columns) {
        mColumns = Math.max(1, columns);
    }

    /**
     * Cap de listă (ex. antetul canalului) / list head (e.g. the channel header)
     */
    public void setTopView(View view) {
        mTopView = view;
        rebuild();
    }

    /**
     * Grilă: lățimea totală, un clip mare ocupă 2 părți, un Short 1 parte.<br/>
     * Grid: the total width, a big video takes 2 parts, a Short 1 part.
     */
    public int getSpanCount() {
        return mColumns * 2;
    }

    public GridLayoutManager.SpanSizeLookup getSpanSizeLookup() {
        return new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (position < 0 || position >= mItems.size()) {
                    return getSpanCount();
                }

                int type = mItems.get(position).type;

                if (type == TYPE_VIDEO) {
                    return 2;
                }

                if (type == TYPE_SHORT) {
                    return 1;
                }

                return getSpanCount();
            }
        };
    }

    // ===== Date / data =====

    public void clear() {
        mGroups.clear();
        mSettings = null;
        mMessage = null;
        mMessageAction = null;
        mScrollEndRequested.clear();
        rebuild();
    }

    public boolean isEmpty() {
        if (mSettings != null && !mSettings.isEmpty()) {
            return false;
        }

        for (Group group : mGroups) {
            if (!group.videos.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    public void showMessage(CharSequence message, CharSequence actionText, MessageAction action) {
        mGroups.clear();
        mSettings = null;
        mMessage = message;
        mMessageActionText = actionText;
        mMessageAction = action;
        rebuild();
    }

    public void setSettings(List<SettingsItem> items) {
        mGroups.clear();
        mMessage = null;
        mSettings = items != null ? new ArrayList<>(items) : null;
        rebuild();
    }

    /**
     * Aceleași reguli ca rândurile de pe TV / the same rules as the TV rows
     */
    public void update(VideoGroup videoGroup) {
        if (videoGroup == null) {
            return;
        }

        mMessage = null;
        mSettings = null;

        int action = videoGroup.getAction();

        if (action == VideoGroup.ACTION_REPLACE) {
            if (videoGroup.getPosition() == -1) {
                mGroups.clear();
                mScrollEndRequested.clear();
            } else {
                Group existing = findGroup(videoGroup.getId());
                if (existing != null) {
                    mGroups.remove(existing);
                }
            }
        } else if (action == VideoGroup.ACTION_REMOVE) {
            removeVideos(videoGroup.getVideos());
            rebuild();
            return;
        } else if (action == VideoGroup.ACTION_REMOVE_AUTHOR) {
            removeAuthor(videoGroup.getVideos());
            rebuild();
            return;
        } else if (action == VideoGroup.ACTION_SYNC) {
            syncVideos(videoGroup.getVideos());
            notifyDataSetChanged();
            return;
        }

        if (videoGroup.isEmpty()) {
            rebuild();
            return;
        }

        List<Video> videos = videoGroup.getVideos();
        Group group = findGroup(videoGroup.getId());

        if (group == null) {
            group = new Group(videoGroup.getId());
            group.title = videoGroup.getTitle();
            group.shorts = videoGroup.isShorts();
            group.chapters = videoGroup.isChapters();
            group.videos.addAll(videos);
            group.sources.add(videoGroup);

            int position = videoGroup.getPosition();

            if (position >= 0 && position < mGroups.size()) {
                mGroups.add(position, group);
            } else {
                mGroups.add(group);
            }
        } else if (action == VideoGroup.ACTION_PREPEND) {
            int begin = group.videos.size();
            if (group.sources.contains(videoGroup) && begin <= videos.size()) {
                group.videos.addAll(0, videos.subList(begin, videos.size()));
            } else {
                group.videos.addAll(0, videos);
                group.sources.add(videoGroup);
            }
        } else {
            // Grupul se continuă: același obiect strânge toate clipurile, adăugăm doar cele noi
            // The group continues: the same object collects all videos, we add only the new ones
            int begin = group.videos.size();
            if (group.sources.contains(videoGroup)) {
                if (begin < videos.size()) {
                    group.videos.addAll(videos.subList(begin, videos.size()));
                }
            } else {
                group.videos.addAll(videos);
                group.sources.add(videoGroup);
            }
        }

        rebuild();
    }

    /**
     * Pune toate grupurile de la capăt (sugestiile din player).<br/>
     * Sets all groups from scratch (the player suggestions).
     */
    public void setGroups(List<VideoGroup> videoGroups) {
        mGroups.clear();
        mMessage = null;
        mSettings = null;

        if (videoGroups != null) {
            for (VideoGroup videoGroup : videoGroups) {
                if (videoGroup == null || videoGroup.getVideos() == null) {
                    continue;
                }

                Group group = findGroup(videoGroup.getId());

                if (group == null) {
                    group = new Group(videoGroup.getId());
                    group.title = videoGroup.getTitle();
                    group.shorts = videoGroup.isShorts();
                    group.chapters = videoGroup.isChapters();
                    mGroups.add(group);
                }

                for (Video video : new ArrayList<>(videoGroup.getVideos())) {
                    if (video != null && !group.videos.contains(video)) {
                        group.videos.add(video);
                    }
                }

                group.sources.add(videoGroup);
            }
        }

        rebuild();
    }

    private Group findGroup(int id) {
        for (Group group : mGroups) {
            if (group.id == id) {
                return group;
            }
        }

        return null;
    }

    private void removeVideos(List<Video> videos) {
        if (videos == null) {
            return;
        }

        for (Group group : mGroups) {
            for (Video video : videos) {
                while (group.videos.remove(video)) {
                    if (video.getGroup() != null) {
                        video.getGroup().remove(video);
                    }
                }
            }
        }
    }

    private void removeAuthor(List<Video> videos) {
        if (videos == null || videos.isEmpty()) {
            return;
        }

        String author = videos.get(0).getAuthor();

        if (author == null) {
            return;
        }

        List<Video> remove = new ArrayList<>();

        for (Group group : mGroups) {
            for (Video video : group.videos) {
                if (author.equals(video.getAuthor())) {
                    remove.add(video);
                }
            }
        }

        removeVideos(remove);
    }

    private void syncVideos(List<Video> videos) {
        if (videos == null) {
            return;
        }

        for (Group group : mGroups) {
            for (Video origin : group.videos) {
                for (Video video : videos) {
                    if (origin != video && origin.equals(video)) {
                        origin.sync(video);
                    }
                }
            }
        }
    }

    /**
     * Ultimul clip din listă: când ajungi aproape de el se încarcă mai departe.<br/>
     * The last video in the list: when you get close to it, more loads.
     */
    public void checkScrollEnd(int lastVisiblePosition) {
        if (mItems.isEmpty() || lastVisiblePosition < mItems.size() - SCROLL_END_ITEMS) {
            return;
        }

        // Grupul de la capătul listei / the group at the end of the list
        for (int i = mItems.size() - 1; i >= 0; i--) {
            Item item = mItems.get(i);
            if (item.group != null) {
                requestScrollEnd(item.group);
                return;
            }
        }
    }

    void requestScrollEnd(Group group) {
        if (group == null || mCallback == null) {
            return;
        }

        Video last = group.last();

        if (last == null) {
            return;
        }

        Integer requested = mScrollEndRequested.get(group.id);

        if (requested != null && requested == group.videos.size()) {
            return; // deja cerut pentru această mărime / already asked for this size
        }

        mScrollEndRequested.put(group.id, group.videos.size());
        mCallback.onScrollEnd(last);
    }

    public List<Video> getAllVideos() {
        List<Video> result = new ArrayList<>();
        for (Group group : mGroups) {
            result.addAll(group.videos);
        }
        return result;
    }

    /**
     * Shorts-urile din același rând (sau toate, în grila de Shorts) / the Shorts from the same row (or all, in the Shorts grid)
     */
    public List<Video> shortsAround(Video video) {
        List<Video> result = new ArrayList<>();

        if (mMode == MODE_SHORTS) {
            for (Group group : mGroups) {
                for (Video item : visibleVideos(group)) {
                    if (item.isShorts || group.shorts) {
                        result.add(item);
                    }
                }
            }
            return result;
        }

        Group group = groupOf(video);

        if (group != null) {
            for (Video item : visibleVideos(group)) {
                if (item.isShorts) {
                    result.add(item);
                }
            }
        }

        return result;
    }

    public int groupIdOf(Video video) {
        Group group = groupOf(video);
        return group != null ? group.id : Integer.MIN_VALUE;
    }

    private Group groupOf(Video video) {
        for (Group group : mGroups) {
            for (Video item : group.videos) {
                if (item == video) {
                    return group;
                }
            }
        }

        for (Group group : mGroups) {
            if (group.videos.contains(video)) {
                return group;
            }
        }

        return null;
    }

    public int findPosition(Video video) {
        for (int i = 0; i < mItems.size(); i++) {
            Item item = mItems.get(i);
            if (item.video != null && (item.video == video || item.video.equals(video))) {
                return i;
            }
            if (item.type == TYPE_SHELF && item.group != null && item.group.videos.contains(video)) {
                return i;
            }
        }
        return -1;
    }

    // ===== Construirea listei / building the list =====

    private void rebuild() {
        mItems.clear();
        Set<Long> used = new HashSet<>();

        if (mTopView != null) {
            mItems.add(new Item(TYPE_TOP, null, null, null, keyId("top")));
        }

        if (mMessage != null) {
            mItems.add(new Item(TYPE_MESSAGE, null, null, null, keyId("message")));
            notifyDataSetChanged();
            return;
        }

        if (mSettings != null) {
            for (int i = 0; i < mSettings.size(); i++) {
                mItems.add(new Item(TYPE_SETTING, null, null, mSettings.get(i), keyId("setting:" + i + ":" + mSettings.get(i).title)));
            }
            notifyDataSetChanged();
            return;
        }

        boolean first = true;

        for (Group group : mGroups) {
            List<Video> visible = visibleVideos(group);

            if (visible.isEmpty()) {
                continue;
            }

            boolean shelf = group.chapters || mMode == MODE_SHELVES || (group.shorts && mMode == MODE_FEED);

            if (mMode == MODE_SHORTS) {
                for (Video video : visible) {
                    addVideo(group, video, TYPE_SHORT, used);
                }
                continue;
            }

            boolean showHeader = !TextUtils.isEmpty(group.title) && (shelf || !first || mMode != MODE_FEED || mGroups.size() > 1);

            if (showHeader) {
                mItems.add(new Item(TYPE_HEADER, null, group, null, keyId("header:" + group.id)));
            }

            if (shelf) {
                mItems.add(new Item(TYPE_SHELF, null, group, null, keyId("shelf:" + group.id)));
            } else {
                for (Video video : visible) {
                    addVideo(group, video, video.isShorts ? TYPE_SHORT : itemType(video), used);
                }
            }

            first = false;
        }

        notifyDataSetChanged();
    }

    private int itemType(Video video) {
        if (video.isChannel() && !video.hasVideo()) {
            return TYPE_CHANNEL;
        }

        return TYPE_VIDEO;
    }

    private void addVideo(Group group, Video video, int type, Set<Long> used) {
        long id = videoId(video);

        if (!used.add(id)) {
            return; // același clip de două ori / the same video twice
        }

        mItems.add(new Item(type, video, group, null, id));
    }

    static List<Video> visibleVideos(Group group) {
        List<Video> result = new ArrayList<>();

        for (Video video : group.videos) {
            // Butoanele „mai mult” fără poză nu se arată; se încarcă singure la capăt
            // The "more" buttons without a picture aren't shown; they load by themselves at the end
            if (video != null && !video.isContinuation()) {
                result.add(video);
            }
        }

        return result;
    }

    private long videoId(Video video) {
        Long id = mVideoIds.get(video);

        if (id == null) {
            id = mNextId++;
            mVideoIds.put(video, id);
        }

        return id;
    }

    private long keyId(String key) {
        Long id = mKeyIds.get(key);

        if (id == null) {
            id = mNextId++;
            mKeyIds.put(key, id);
        }

        return id;
    }

    // ===== RecyclerView =====

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @Override
    public long getItemId(int position) {
        return mItems.get(position).id;
    }

    @Override
    public int getItemViewType(int position) {
        return mItems.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());

        switch (viewType) {
            case TYPE_HEADER:
                return new SimpleHolder(inflater.inflate(R.layout.hm_item_header, parent, false));
            case TYPE_SHELF:
                return new ShelfHolder(inflater.inflate(R.layout.hm_item_shelf, parent, false));
            case TYPE_SHORT:
                return new CardHolder(inflater.inflate(R.layout.hm_item_short, parent, false));
            case TYPE_CHANNEL:
                return new CardHolder(inflater.inflate(R.layout.hm_item_channel, parent, false));
            case TYPE_SETTING:
                return new SimpleHolder(inflater.inflate(R.layout.hm_item_setting, parent, false));
            case TYPE_MESSAGE:
                return new SimpleHolder(inflater.inflate(R.layout.hm_item_message, parent, false));
            case TYPE_TOP:
                FrameHolder holder = new FrameHolder(new android.widget.FrameLayout(parent.getContext()));
                holder.itemView.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return holder;
            case TYPE_VIDEO:
            default:
                return new CardHolder(inflater.inflate(R.layout.hm_item_video, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Item item = mItems.get(position);

        switch (item.type) {
            case TYPE_HEADER:
                ((TextView) holder.itemView.findViewById(R.id.hm_title)).setText(item.group.title);
                break;
            case TYPE_SHELF:
                ((ShelfHolder) holder).bind(item.group);
                break;
            case TYPE_SETTING:
                bindSetting(holder.itemView, item.setting);
                break;
            case TYPE_MESSAGE:
                bindMessage(holder.itemView);
                break;
            case TYPE_TOP:
                bindTop((FrameHolder) holder);
                break;
            default:
                ((CardHolder) holder).bind(item.video, item.type);
                break;
        }
    }

    private void bindTop(FrameHolder holder) {
        android.widget.FrameLayout frame = (android.widget.FrameLayout) holder.itemView;

        if (mTopView == null || mTopView.getParent() == frame) {
            return;
        }

        if (mTopView.getParent() instanceof ViewGroup) {
            ((ViewGroup) mTopView.getParent()).removeView(mTopView);
        }

        frame.removeAllViews();
        frame.addView(mTopView, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void bindSetting(View view, SettingsItem setting) {
        TextView title = view.findViewById(R.id.hm_title);
        ImageView icon = view.findViewById(R.id.hm_icon);
        title.setText(setting.title);

        if (setting.imageResId > 0) {
            try {
                icon.setImageResource(setting.imageResId);
                MobileUi.tint(icon, MobileUi.color(mContext, R.color.hm_text));
                icon.setVisibility(View.VISIBLE);
            } catch (RuntimeException e) {
                icon.setVisibility(View.INVISIBLE);
            }
        } else {
            icon.setImageResource(R.drawable.hunys_ic_settings);
            MobileUi.tint(icon, MobileUi.color(mContext, R.color.hm_text));
        }

        view.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF)));
        view.setOnClickListener(v -> {
            if (setting.onClick != null) {
                setting.onClick.run();
            }
        });
    }

    private void bindMessage(View view) {
        TextView title = view.findViewById(R.id.hm_title);
        TextView action = view.findViewById(R.id.hm_action);
        title.setText(mMessage);

        if (mMessageAction != null && !TextUtils.isEmpty(mMessageActionText)) {
            action.setVisibility(View.VISIBLE);
            action.setText(mMessageActionText);
            action.setBackground(MobileUi.pill(mContext, MobileUi.color(mContext, R.color.hm_accent)));
            action.setOnClickListener(v -> {
                if (mMessageAction != null) {
                    mMessageAction.run();
                }
            });
        } else {
            action.setVisibility(View.GONE);
        }
    }

    // ===== Holders =====

    static class SimpleHolder extends RecyclerView.ViewHolder {
        SimpleHolder(@NonNull View itemView) {
            super(itemView);
        }
    }

    static class FrameHolder extends RecyclerView.ViewHolder {
        FrameHolder(@NonNull View itemView) {
            super(itemView);
        }
    }

    final class CardHolder extends RecyclerView.ViewHolder {
        private Video mVideo;

        CardHolder(@NonNull View itemView) {
            super(itemView);
        }

        void bind(Video video, int type) {
            boolean same = mVideo == video;
            mVideo = video;
            boolean wide = type == TYPE_VIDEO && mColumns > 1;
            bindCard(itemView, video, type == TYPE_CHANNEL, !same, type != TYPE_VIDEO || wide);

            if (type == TYPE_VIDEO) {
                int side = wide ? MobileUi.dp(itemView.getContext(), 8) : 0;
                itemView.setPadding(side, wide ? MobileUi.dp(itemView.getContext(), 6) : 0, side, itemView.getPaddingBottom());
            }

            itemView.setOnClickListener(v -> {
                if (mCallback != null) {
                    mCallback.onVideoClicked(video);
                }
            });
            itemView.setOnLongClickListener(v -> {
                if (mCallback != null) {
                    mCallback.onVideoLongClicked(video);
                }
                return true;
            });

            View more = itemView.findViewById(R.id.hm_more);
            if (more != null) {
                more.setBackground(MobileUi.borderlessRipple());
                more.setOnClickListener(v -> {
                    if (mCallback != null) {
                        mCallback.onVideoLongClicked(video);
                    }
                });
            }
        }
    }

    /**
     * Completează un card (oricare dintre machete) / fills a card (any of the layouts)
     */
    static void bindCard(View view, Video video, boolean circle, boolean reloadImage, boolean roundThumb) {
        Context context = view.getContext();
        TextView title = view.findViewById(R.id.hm_title);
        TextView meta = view.findViewById(R.id.hm_meta);
        TextView badge = view.findViewById(R.id.hm_badge);
        ImageView thumb = view.findViewById(R.id.hm_thumb);
        View progress = view.findViewById(R.id.hm_progress);

        if (title != null) {
            title.setText(video.getTitle());
        }

        if (meta != null) {
            CharSequence second = video.getSecondTitle();
            meta.setText(second);
            meta.setVisibility(TextUtils.isEmpty(second) ? View.GONE : View.VISIBLE);
        }

        if (badge != null) {
            String text = video.isLive ? context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.badge_live) : video.badge;
            if (TextUtils.isEmpty(text)) {
                badge.setVisibility(View.GONE);
            } else {
                badge.setVisibility(View.VISIBLE);
                badge.setText(text);
                badge.setBackground(MobileUi.rounded(video.isLive ? 0xFFD32F2F : 0xCC000000, MobileUi.dp(context, 4)));
            }
        }

        if (progress != null) {
            float percent = video.percentWatched;
            if (percent > 0) {
                progress.setVisibility(View.VISIBLE);
                setWeight(progress.findViewById(R.id.hm_progress_done), Math.min(100, percent));
                setWeight(progress.findViewById(R.id.hm_progress_left), Math.max(0, 100 - percent));
            } else {
                progress.setVisibility(View.GONE);
            }
        }

        if (thumb != null && (reloadImage || thumb.getDrawable() == null)) {
            if (circle) {
                MobileUi.loadImage(thumb, video.getCardImageUrl(), true);
            } else {
                MobileUi.loadImage(thumb, video.getCardImageUrl());
            }
        }

        View frame = view.findViewById(R.id.hm_thumb_frame);
        if (frame != null) {
            if (roundThumb) {
                frame.setClipToOutline(true);
                frame.setBackground(MobileUi.rounded(MobileUi.color(context, R.color.hm_surface), MobileUi.dp(context, 12)));
            } else {
                frame.setClipToOutline(false);
                frame.setBackgroundColor(MobileUi.color(context, R.color.hm_surface));
            }
        }
    }

    private static void setWeight(View view, float weight) {
        if (view != null && view.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
            lp.weight = weight;
            view.setLayoutParams(lp);
        }
    }

    /**
     * Rând orizontal (Shorts, capitole sau un grup întreg) / horizontal row (Shorts, chapters or a whole group)
     */
    final class ShelfHolder extends RecyclerView.ViewHolder {
        private final RecyclerView mList;
        private final ShelfAdapter mAdapter;
        private Group mGroup;

        ShelfHolder(@NonNull View itemView) {
            super(itemView);
            mList = itemView.findViewById(R.id.hm_shelf);
            mList.setLayoutManager(new LinearLayoutManager(itemView.getContext(), LinearLayoutManager.HORIZONTAL, false));
            mAdapter = new ShelfAdapter();
            mList.setAdapter(mAdapter);
            mList.setNestedScrollingEnabled(false);
            mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    LinearLayoutManager manager = (LinearLayoutManager) recyclerView.getLayoutManager();
                    if (manager != null && mGroup != null && manager.findLastVisibleItemPosition() >= mAdapter.getItemCount() - 4) {
                        requestScrollEnd(mGroup);
                    }
                }
            });
        }

        void bind(Group group) {
            boolean changed = mGroup != group;
            mGroup = group;
            mAdapter.setGroup(group);

            if (changed) {
                mList.scrollToPosition(0);
            }
        }
    }

    final class ShelfAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Video> mVideos = new ArrayList<>();
        private Group mGroup;

        void setGroup(Group group) {
            mGroup = group;
            mVideos.clear();
            mVideos.addAll(visibleVideos(group));
            notifyDataSetChanged();
        }

        @Override
        public int getItemViewType(int position) {
            if (mGroup != null && mGroup.chapters) {
                return 2;
            }
            Video video = mVideos.get(position);
            return mGroup != null && mGroup.shorts || video.isShorts ? 1 : 0;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            View view;

            if (viewType == 2) {
                view = inflater.inflate(R.layout.hm_item_chapter, parent, false);
            } else if (viewType == 1) {
                view = inflater.inflate(R.layout.hm_item_short, parent, false);
                view.setLayoutParams(new RecyclerView.LayoutParams(MobileUi.dp(parent.getContext(), 150), ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                view = inflater.inflate(R.layout.hm_item_compact, parent, false);
            }

            return new SimpleHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Video video = mVideos.get(position);
            bindCard(holder.itemView, video, false, true, true);

            if (getItemViewType(position) == 2) {
                TextView badge = holder.itemView.findViewById(R.id.hm_badge);
                String time = formatTime(video.startTimeMs);
                badge.setVisibility(View.VISIBLE);
                badge.setText(time);
                badge.setBackground(MobileUi.rounded(0xCC000000, MobileUi.dp(holder.itemView.getContext(), 4)));
            }

            holder.itemView.setOnClickListener(v -> {
                if (mCallback != null) {
                    mCallback.onVideoClicked(video);
                }
            });
            holder.itemView.setOnLongClickListener(v -> {
                if (mCallback != null) {
                    mCallback.onVideoLongClicked(video);
                }
                return true;
            });

            View more = holder.itemView.findViewById(R.id.hm_more);
            if (more != null) {
                more.setOnClickListener(v -> {
                    if (mCallback != null) {
                        mCallback.onVideoLongClicked(video);
                    }
                });
            }
        }

        @Override
        public int getItemCount() {
            return mVideos.size();
        }
    }

    static String formatTime(long ms) {
        long totalSec = Math.max(0, ms / 1000);
        long hours = totalSec / 3600;
        long minutes = (totalSec % 3600) / 60;
        long seconds = totalSec % 60;

        return hours > 0
                ? String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(java.util.Locale.US, "%d:%02d", minutes, seconds);
    }
}
