package com.liskovsoft.smartyoutubetv2.mobile.feed;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lista de Shorts prin care glisezi pe tot ecranul (din fila Shorts, un rând de pe Acasă, căutare sau canal).<br/>
 * The list of Shorts you swipe through in full screen (from the Shorts tab, a Home row, search or a channel).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public final class ShortsQueue {
    public interface Listener {
        void onQueueChanged();
    }

    public interface MoreLoader {
        void loadMore(Video lastVideo);
    }

    private static final List<Video> sVideos = new ArrayList<>();
    private static final Set<String> sIds = new HashSet<>();
    private static int sGroupId = Integer.MIN_VALUE;
    private static int sStartIndex;
    private static MoreLoader sLoader;
    private static Listener sListener;
    private static Video sRequestedFor;
    private static boolean sAcceptAll;

    private ShortsQueue() {
    }

    public static void start(List<Video> videos, Video current, int groupId, MoreLoader loader) {
        start(videos, current, groupId, loader, false);
    }

    /**
     * @param acceptAll din fila Shorts: tot ce se mai încarcă în secțiune intră în listă /
     *                  from the Shorts tab: everything loaded later in the section joins the list
     */
    public static void start(List<Video> videos, Video current, int groupId, MoreLoader loader, boolean acceptAll) {
        sAcceptAll = acceptAll;
        sVideos.clear();
        sIds.clear();
        sRequestedFor = null;
        sGroupId = groupId;
        sLoader = loader;

        if (videos != null) {
            for (Video video : videos) {
                add(video);
            }
        }

        if (current != null && indexOf(current) < 0) {
            sVideos.add(0, current);
            sIds.add(key(current));
        }

        sStartIndex = Math.max(0, indexOf(current));
        notifyChanged();
    }

    public static void clear() {
        sVideos.clear();
        sIds.clear();
        sGroupId = Integer.MIN_VALUE;
        sLoader = null;
        sRequestedFor = null;
        sAcceptAll = false;
    }

    public static boolean isEmpty() {
        return sVideos.isEmpty();
    }

    public static List<Video> get() {
        return sVideos;
    }

    public static int getStartIndex() {
        return sStartIndex;
    }

    public static int size() {
        return sVideos.size();
    }

    public static Video get(int index) {
        return index >= 0 && index < sVideos.size() ? sVideos.get(index) : null;
    }

    public static int indexOf(Video video) {
        if (video == null) {
            return -1;
        }

        String key = key(video);

        if (key == null || !sIds.contains(key)) {
            return -1;
        }

        for (int i = 0; i < sVideos.size(); i++) {
            if (key.equals(key(sVideos.get(i)))) {
                return i;
            }
        }

        return -1;
    }

    public static boolean contains(Video video) {
        return indexOf(video) >= 0;
    }

    public static void setListener(Listener listener) {
        sListener = listener;
    }

    public static void removeListener(Listener listener) {
        if (sListener == listener) {
            sListener = null;
        }
    }

    /**
     * Continuarea rândului din care a pornit lista / the continuation of the row the list started from
     */
    public static void offer(VideoGroup group) {
        if (sVideos.isEmpty() || group == null || group.getVideos() == null) {
            return;
        }

        if (!sAcceptAll && group.getId() != sGroupId && !group.isShorts()) {
            return;
        }

        if (group.getAction() == VideoGroup.ACTION_REMOVE || group.getAction() == VideoGroup.ACTION_REMOVE_AUTHOR) {
            return;
        }

        boolean changed = false;

        for (Video video : new ArrayList<>(group.getVideos())) {
            if (video != null && (video.isShorts || sAcceptAll)) {
                changed |= add(video);
            }
        }

        if (changed) {
            notifyChanged();
        }
    }

    /**
     * Shorts din sugestiile playerului, ca lista să nu se termine / Shorts from the player suggestions so the list doesn't end
     */
    public static void offerSuggestions(List<Video> videos) {
        if (sVideos.isEmpty() || videos == null) {
            return;
        }

        boolean changed = false;

        for (Video video : new ArrayList<>(videos)) {
            if (video != null && video.isShorts) {
                changed |= add(video);
            }
        }

        if (changed) {
            notifyChanged();
        }
    }

    public static void remove(Video video) {
        int index = indexOf(video);

        if (index >= 0) {
            sIds.remove(key(sVideos.remove(index)));
            notifyChanged();
        }
    }

    /**
     * Cere mai multe Shorts când ajungi aproape de capăt / asks for more Shorts when you get close to the end
     */
    public static void requestMore() {
        if (sVideos.isEmpty() || sLoader == null) {
            return;
        }

        Video last = sVideos.get(sVideos.size() - 1);

        if (last == sRequestedFor) {
            return;
        }

        sRequestedFor = last;
        sLoader.loadMore(last);
    }

    private static boolean add(Video video) {
        String key = key(video);

        if (video == null || key == null || video.isContinuation() || sIds.contains(key)) {
            return false;
        }

        sIds.add(key);
        sVideos.add(video);
        return true;
    }

    private static String key(Video video) {
        if (video == null) {
            return null;
        }

        return video.videoId != null ? video.videoId : video.getTitle();
    }

    private static void notifyChanged() {
        if (sListener != null) {
            sListener.onQueueChanged();
        }
    }
}
