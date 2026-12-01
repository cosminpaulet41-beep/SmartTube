package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.os.Bundle;
import android.text.TextUtils;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.SignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.mobile.R;

/**
 * Conectarea contului cu cod (yt.be/activate), fără serviciile Google Play.<br/>
 * Account sign-in with a code (yt.be/activate), without Google Play services.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class SignInActivity extends CodeActivity implements SignInView {
    private SignInPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setTexts(getString(R.string.hm_sign_in_title), getString(R.string.hm_sign_in_steps, "yt.be/activate"), getString(R.string.hm_sign_in_note));

        mPresenter = SignInPresenter.instance(this);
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
    public void showCode(String userCode, String signInUrl) {
        showCode(userCode, signInUrl, null);
    }

    @Override
    public void showCode(String userCode, String signInUrl, String fullSignInUrl) {
        if (!TextUtils.isEmpty(signInUrl)) {
            String shortUrl = signInUrl.replace("https://", "").replace("http://", "");
            setTexts(getString(R.string.hm_sign_in_title), getString(R.string.hm_sign_in_steps, shortUrl), getString(R.string.hm_sign_in_note));
        }

        setCode(userCode, !TextUtils.isEmpty(fullSignInUrl) ? fullSignInUrl : signInUrl);
    }

    @Override
    public void close() {
        finish();
    }
}
