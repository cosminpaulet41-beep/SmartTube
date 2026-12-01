package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

/**
 * Ecran cu un cod mare: conectarea contului sau codul TV.<br/>
 * Screen with a big code: account sign-in or the TV code.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public abstract class CodeActivity extends BaseActivity {
    private TextView mCode;
    private TextView mOpen;
    private String mUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_code);

        mCode = findViewById(R.id.hm_code);
        mOpen = findViewById(R.id.hm_code_open);
        TextView copy = findViewById(R.id.hm_code_copy);

        View back = findViewById(R.id.hm_back);
        back.setBackground(MobileUi.borderlessRipple());
        back.setOnClickListener(v -> onBackPressed());

        mCode.setBackground(MobileUi.rounded(MobileUi.color(this, R.color.hm_surface_high), MobileUi.dp(this, 16)));
        mCode.setText(R.string.hm_loading);
        mCode.setTextSize(18);

        mOpen.setBackground(MobileUi.pill(this, MobileUi.accent(this)));
        mOpen.setOnClickListener(v -> openUrl());
        copy.setBackground(MobileUi.pill(this, MobileUi.color(this, R.color.hm_chip)));
        copy.setOnClickListener(v -> copyCode());
    }

    protected void setTexts(CharSequence title, CharSequence steps, CharSequence note) {
        ((TextView) findViewById(R.id.hm_code_title)).setText(title);
        ((TextView) findViewById(R.id.hm_code_steps)).setText(steps);
        TextView noteView = findViewById(R.id.hm_code_note);
        noteView.setText(note);
        noteView.setVisibility(TextUtils.isEmpty(note) ? View.GONE : View.VISIBLE);
    }

    protected void setCode(String code, String url) {
        if (mCode == null) {
            return;
        }

        mUrl = url;
        mCode.setText(code);
        // Codurile lungi (12 cifre) mai mici, ca să încapă pe un rând / long codes (12 digits) smaller to fit one line
        mCode.setTextSize(code != null && code.length() > 10 ? 28 : 36);
        mOpen.setVisibility(TextUtils.isEmpty(url) ? View.GONE : View.VISIBLE);
    }

    private void openUrl() {
        if (TextUtils.isEmpty(mUrl)) {
            return;
        }

        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(mUrl)));
        } catch (RuntimeException e) {
            MessageHelpers.showMessage(this, mUrl);
        }
    }

    private void copyCode() {
        CharSequence code = mCode != null ? mCode.getText() : null;

        if (TextUtils.isEmpty(code)) {
            return;
        }

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);

        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("code", code.toString().replace(" ", "")));
            MessageHelpers.showMessage(this, R.string.hm_code_copied);
        }
    }
}
