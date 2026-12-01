package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.os.Bundle;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.AddDevicePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AddDeviceView;
import com.liskovsoft.smartyoutubetv2.mobile.R;

/**
 * Codul TV: alt dispozitiv cu YouTube se poate lega de această aplicație.<br/>
 * The TV code: another device with YouTube can link to this app.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class AddDeviceActivity extends CodeActivity implements AddDeviceView {
    private AddDevicePresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setTexts(getString(R.string.hm_add_device_title), getString(R.string.hm_add_device_steps), null);

        mPresenter = AddDevicePresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (mPresenter != null && mPresenter.getView() == this) {
            mPresenter.onViewDestroyed();
        }
    }

    @Override
    public void showCode(String userCode) {
        setCode(userCode, null);
    }

    @Override
    public void close() {
        finish();
    }
}
