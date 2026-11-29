package com.liskovsoft.smartyoutubetv2.common.hunys;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;

import java.util.List;

import io.reactivex.Observable;

/**
 * Secțiunea Podcasturi: pagina de podcasturi a YouTube (ca youtube.com/podcasts).<br/>
 * Dacă YouTube nu o trimite aplicației, arată episoade de podcast din căutare.<br/>
 * The Podcasts section: YouTube's podcasts page (like youtube.com/podcasts).<br/>
 * If YouTube doesn't send it to the app, shows podcast episodes from search.<br/>
 * SmartTube mod de/by Hunys with Claude AI (MIT).
 */
public final class HunysPodcasts {
    /** Id-ul secțiunii (în afara celor din SmartTube) / section id (outside SmartTube's own ones) */
    public static final int SECTION_ID = 90;
    private static final String BROWSE_ID = "FEpodcasts_destination";
    private static final String SEARCH_QUERY = "podcast";

    private HunysPodcasts() {
    }

    public static Observable<List<MediaGroup>> observe(ContentService service) {
        Observable<List<MediaGroup>> search = Observable.defer(() -> service.getSearchObserve(SEARCH_QUERY));

        return Observable.defer(() -> service.getChannelObserve(BROWSE_ID))
                .filter(HunysPodcasts::hasItems)
                .switchIfEmpty(search)
                .onErrorResumeNext(search);
    }

    private static boolean hasItems(List<MediaGroup> groups) {
        if (groups == null) {
            return false;
        }

        for (MediaGroup group : groups) {
            if (group != null && !group.isEmpty()) {
                return true;
            }
        }

        return false;
    }
}
