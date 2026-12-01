package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.Intent;
import android.os.Bundle;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;

/**
 * Pornirea: pregătește serviciile, apoi deschide Acasă sau linkul primit.<br/>
 * Start: prepares the services, then opens Home or the received link.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class SplashActivity extends BaseActivity implements SplashView {
    private Intent mNewIntent;
    private SplashPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        markStarted();
        mNewIntent = getIntent();

        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mNewIntent = intent;
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    @Override
    protected boolean isRealScreen() {
        return false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    @Override
    public Intent getNewIntent() {
        return mNewIntent;
    }

    @Override
    public void finishView() {
        try {
            super.finish();
        } catch (NullPointerException e) {
            // NOP
        }
    }
}
