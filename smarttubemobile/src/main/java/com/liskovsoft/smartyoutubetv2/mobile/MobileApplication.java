package com.liskovsoft.smartyoutubetv2.mobile;

import androidx.annotation.NonNull;
import androidx.multidex.MultiDexApplication;
import androidx.work.Configuration;

import com.liskovsoft.smartyoutubetv2.common.app.views.AddDeviceView;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelUploadsView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.NetworkData;
import com.liskovsoft.smartyoutubetv2.mobile.ui.AddDeviceActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.AppDialogActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.ChannelActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.ChannelUploadsActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.MainActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.PlayerActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.SearchActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.SignInActivity;
import com.liskovsoft.smartyoutubetv2.mobile.ui.SplashActivity;

import org.conscrypt.Conscrypt;

import java.security.Provider;
import java.security.Security;

/**
 * SmartTube Hunys Mobile: aceleași prezentatoare ca pe TV, cu ecrane făcute pentru atingere.<br/>
 * SmartTube Hunys Mobile: the same presenters as on TV, with screens made for touch.<br/>
 * Mod de/by Hunys with Claude AI, bazat pe SmartTube de yuliskov (MIT).
 */
public class MobileApplication extends MultiDexApplication implements Configuration.Provider {
    static {
        System.setProperty("http.keepAlive", "false");
    }

    @Override
    public void onCreate() {
        super.onCreate();

        Provider conscryptProvider = null;
        try {
            conscryptProvider = Conscrypt.newProvider();
        } catch (Throwable e) {
            // UnsatisfiedLinkError
        }

        if (conscryptProvider != null && NetworkData.instance(this).isConscryptEnabled()) {
            try {
                Security.insertProviderAt(conscryptProvider, 1);
            } catch (Throwable e) {
                // UnsatisfiedLinkError
            }
        }

        setupViewManager();
    }

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder().build();
    }

    private void setupViewManager() {
        ViewManager viewManager = ViewManager.instance(this);

        viewManager.setRoot(MainActivity.class);
        viewManager.register(SplashView.class, SplashActivity.class);
        viewManager.register(BrowseView.class, MainActivity.class);
        viewManager.register(PlaybackView.class, PlayerActivity.class, MainActivity.class);
        viewManager.register(AppDialogView.class, AppDialogActivity.class, MainActivity.class);
        viewManager.register(SearchView.class, SearchActivity.class, MainActivity.class);
        viewManager.register(SignInView.class, SignInActivity.class, MainActivity.class);
        viewManager.register(AddDeviceView.class, AddDeviceActivity.class, MainActivity.class);
        viewManager.register(ChannelView.class, ChannelActivity.class, MainActivity.class);
        viewManager.register(ChannelUploadsView.class, ChannelUploadsActivity.class, MainActivity.class);
    }
}
