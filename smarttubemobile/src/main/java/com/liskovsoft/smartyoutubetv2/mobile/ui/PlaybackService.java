package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.IBinder;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.mobile.R;

import java.lang.ref.WeakReference;

/**
 * Redarea în fundal: notificarea cu Redă/Pauză, Următorul și Închide, și butoanele de pe ecranul blocat.<br/>
 * Background playback: the notification with Play/Pause, Next and Close, and the lock screen buttons.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class PlaybackService extends Service {
    private static final String CHANNEL_ID = "hunys_playback";
    private static final int NOTIFICATION_ID = 4107;
    private static final String ACTION_UPDATE = "hunys.mobile.UPDATE";
    private static final String ACTION_TOGGLE = "hunys.mobile.TOGGLE";
    private static final String ACTION_NEXT = "hunys.mobile.NEXT";
    private static final String ACTION_CLOSE = "hunys.mobile.CLOSE";
    private static WeakReference<Controls> sControls;
    private static boolean sRunning;
    private static volatile boolean sWanted;
    private MediaSessionCompat mSession;
    private Bitmap mArt;
    private String mArtUrl;

    /**
     * Playerul, văzut din notificare / the player, as seen from the notification
     */
    public interface Controls {
        Video getVideo();

        boolean isPlayingNow();

        long getPositionMs();

        long getDurationMs();

        void notificationToggle();

        void notificationNext();

        void notificationClose();
    }

    public static void start(Context context, Controls controls) {
        sControls = new WeakReference<>(controls);
        sWanted = true;
        Intent intent = new Intent(context, PlaybackService.class).setAction(ACTION_UPDATE);

        try {
            ContextCompat.startForegroundService(context, intent);
        } catch (RuntimeException e) {
            // Sistemul nu permite acum: sunetul merge oricum / the system doesn't allow it now: the sound goes on anyway
        }
    }

    public static void update(Context context) {
        if (sRunning) {
            try {
                context.startService(new Intent(context, PlaybackService.class).setAction(ACTION_UPDATE));
            } catch (RuntimeException e) {
                // NOP
            }
        }
    }

    public static void stop(Context context) {
        // Dacă serviciul abia pornește, se oprește singur după ce apare notificarea (altfel Android îl închide forțat)
        // If the service is just starting, it stops by itself after the notification shows (otherwise Android kills it)
        sWanted = false;

        if (sRunning) {
            try {
                context.stopService(new Intent(context, PlaybackService.class));
            } catch (RuntimeException e) {
                // NOP
            }
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sRunning = true;

        mSession = new MediaSessionCompat(this, "HunysTube");
        mSession.setCallback(new MediaSessionCompat.Callback() {
            @Override
            public void onPlay() {
                Controls controls = controls();
                if (controls != null && !controls.isPlayingNow()) {
                    controls.notificationToggle();
                }
            }

            @Override
            public void onPause() {
                Controls controls = controls();
                if (controls != null && controls.isPlayingNow()) {
                    controls.notificationToggle();
                }
            }

            @Override
            public void onSkipToNext() {
                Controls controls = controls();
                if (controls != null) {
                    controls.notificationNext();
                }
            }

            @Override
            public void onStop() {
                Controls controls = controls();
                if (controls != null) {
                    controls.notificationClose();
                }
            }
        });
        mSession.setActive(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        Controls controls = controls();

        if (ACTION_CLOSE.equals(action)) {
            if (controls != null) {
                controls.notificationClose();
            }
            stopSelfNow();
            return START_NOT_STICKY;
        }

        if (!sWanted) {
            showNotification();
            stopSelfNow();
            return START_NOT_STICKY;
        }

        if (controls != null) {
            if (ACTION_TOGGLE.equals(action)) {
                controls.notificationToggle();
            } else if (ACTION_NEXT.equals(action)) {
                controls.notificationNext();
            }
        }

        showNotification();

        if (controls == null) {
            stopSelfNow();
        }

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        sRunning = false;

        if (mSession != null) {
            mSession.setActive(false);
            mSession.release();
        }

        super.onDestroy();
    }

    private void stopSelfNow() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        stopSelf();
    }

    private static Controls controls() {
        return sControls != null ? sControls.get() : null;
    }

    private void showNotification() {
        Controls controls = controls();
        Video video = controls != null ? controls.getVideo() : null;
        boolean playing = controls != null && controls.isPlayingNow();

        createChannel();

        String title = video != null ? video.getTitle() : getString(R.string.hunys_mobile_app_name);
        String author = video != null ? video.getAuthor() : null;

        MediaMetadataCompat.Builder metadata = new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, author);

        if (controls != null && controls.getDurationMs() > 0) {
            metadata.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, controls.getDurationMs());
        }

        if (mArt != null) {
            metadata.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, mArt);
        }

        mSession.setMetadata(metadata.build());
        mSession.setPlaybackState(new PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE | PlaybackStateCompat.ACTION_PLAY_PAUSE
                        | PlaybackStateCompat.ACTION_SKIP_TO_NEXT | PlaybackStateCompat.ACTION_STOP)
                .setState(playing ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED,
                        controls != null ? controls.getPositionMs() : 0, playing ? 1f : 0f)
                .build());

        Intent open = new Intent(this, PlayerActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent content = PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_UPDATE_CURRENT | immutable());

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.hunys_ic_play_filled)
                .setContentTitle(title)
                .setContentText(author)
                .setContentIntent(content)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(playing)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDeleteIntent(serviceIntent(ACTION_CLOSE, 5))
                .addAction(playing ? R.drawable.hunys_ic_pause_filled : R.drawable.hunys_ic_play_filled,
                        getString(playing ? R.string.hm_pause : R.string.hm_play), serviceIntent(ACTION_TOGGLE, 2))
                .addAction(R.drawable.hunys_ic_next_filled, getString(R.string.hm_next), serviceIntent(ACTION_NEXT, 3))
                .addAction(R.drawable.hunys_ic_close, getString(R.string.hm_close), serviceIntent(ACTION_CLOSE, 4))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(mSession.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));

        if (mArt != null) {
            builder.setLargeIcon(mArt);
        }

        Notification notification = builder.build();

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (RuntimeException e) {
            // Fără notificare: sunetul merge oricum / no notification: the sound goes on anyway
        }

        loadArt(video);
    }

    private void loadArt(Video video) {
        String url = video != null ? video.getCardImageUrl() : null;

        if (url == null || TextUtils.equals(url, mArtUrl)) {
            return;
        }

        mArtUrl = url;
        mArt = null;

        try {
            Glide.with(getApplicationContext()).asBitmap().load(url).into(new CustomTarget<Bitmap>(320, 180) {
                @Override
                public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                    if (TextUtils.equals(url, mArtUrl) && sRunning) {
                        mArt = resource;
                        showNotification();
                    }
                }

                @Override
                public void onLoadCleared(@Nullable Drawable placeholder) {
                    // NOP
                }
            });
        } catch (RuntimeException e) {
            // fără poză / no picture
        }
    }

    private PendingIntent serviceIntent(String action, int requestCode) {
        Intent intent = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT | immutable());
    }

    private static int immutable() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, getString(R.string.hm_notification_channel), NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }
    }
}
