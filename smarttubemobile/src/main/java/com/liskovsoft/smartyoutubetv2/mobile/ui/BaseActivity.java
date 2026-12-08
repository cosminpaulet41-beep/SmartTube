package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.appcompat.app.AppCompatActivity;

import com.liskovsoft.sharedutils.locale.LocaleUpdater;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysDimmer;

import java.util.Locale;

/**
 * Baza tuturor ecranelor de telefon: limba aleasă, întunecarea Hunys și ordinea ecranelor.<br/>
 * Base of all phone screens: the chosen language, Hunys dimming and the screen order.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public abstract class BaseActivity extends AppCompatActivity {
    private static boolean sStarted;
    private boolean mRedirected;
    private boolean mSwallowTouch;

    static void markStarted() {
        sStarted = true;
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(wrapLocale(base));
    }

    /**
     * Ocolire pentru AppCompat 1.2: altfel limba aleasă se pierde.<br/>
     * Workaround for AppCompat 1.2: otherwise the chosen language is lost.
     */
    @Override
    public void applyOverrideConfiguration(Configuration overrideConfiguration) {
        if (overrideConfiguration != null && getBaseContext() != null) {
            int uiMode = overrideConfiguration.uiMode;
            overrideConfiguration.setTo(getBaseContext().getResources().getConfiguration());
            overrideConfiguration.uiMode = uiMode;
        }
        super.applyOverrideConfiguration(overrideConfiguration);
    }

    static Context wrapLocale(Context base) {
        try {
            Locale locale = LocaleUpdater.getSavedLocale(base);

            if (locale == null) {
                return base;
            }

            Configuration config = new Configuration(base.getResources().getConfiguration());
            config.setLocale(locale);
            return base.createConfigurationContext(config);
        } catch (RuntimeException e) {
            return base;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!sStarted && !(this instanceof SplashActivity)) {
            // Sistemul a repornit aplicația direct aici: trecem întâi prin pornire
            // The system restarted the app right here: go through the start screen first
            mRedirected = true;
            Intent intent = new Intent(this, SplashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            super.finish();
        }
    }

    /**
     * Pornirea nu e un ecran adevărat (nu intră în lista de ecrane) / the start isn't a real screen (not in the screen list)
     */
    protected boolean isRealScreen() {
        return true;
    }

    /**
     * Ecranul a fost închis imediat ca să treacă prin pornire / the screen was closed right away to go through the start
     */
    protected final boolean isRedirected() {
        return mRedirected;
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mRedirected) {
            return;
        }

        if (isRealScreen()) {
            ViewManager.instance(this).addTop(this);
        }
        HunysDimmer.instance(this).attach(this);
    }

    @Override
    protected void onDestroy() {
        HunysDimmer.instance(this).detach(this);
        super.onDestroy();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (HunysDimmer.onKeyEvent(this, event)) {
            return true;
        }

        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        // Atingerea contează ca apăsare pentru „fără apăsări”: prima atingere doar reaprinde ecranul
        // A touch counts as a press for "no key presses": the first touch only brings the screen back
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            mSwallowTouch = HunysDimmer.onKeyEvent(this, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_UNKNOWN));
        }

        if (mSwallowTouch) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                HunysDimmer.onKeyEvent(this, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_UNKNOWN));
                mSwallowTouch = false;
            }
            return true;
        }

        try {
            return super.dispatchTouchEvent(event);
        } catch (IllegalStateException | IllegalArgumentException | NullPointerException e) {
            return false;
        }
    }

    /**
     * Închis de utilizator: scos din lista de ecrane / closed by the user: removed from the screen list
     */
    @Override
    public void finish() {
        if (!mRedirected && isRealScreen()) {
            ViewManager.instance(this).removeTop(this);
            returnToPlayerIfNeeded();
        }
        super.finish();
    }

    /**
     * Playerul are fereastra lui (pentru mini-player și fereastra plutitoare): când închizi un canal
     * deschis din player, revii la player.<br/>
     * The player has its own window stack (for the mini player and the floating window): when you close a channel
     * opened from the player, you go back to the player.
     */
    private void returnToPlayerIfNeeded() {
        if (this instanceof MainActivity || this instanceof PlayerActivity || this instanceof AppDialogActivity) {
            return;
        }

        PlayerActivity player = PlayerActivity.getActive();

        if (player == null || player.isMinimized() || player.isInPictureInPictureModeCompat()
                || ViewManager.instance(this).getTopView() != com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView.class) {
            return;
        }

        try {
            Intent intent = new Intent(this, PlayerActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (RuntimeException e) {
            // NOP
        }
    }

    /**
     * Folosit de prezentatoare (ex. căutarea) / used by presenters (e.g. search)
     */
    public void finishReally() {
        finish();
    }
}
