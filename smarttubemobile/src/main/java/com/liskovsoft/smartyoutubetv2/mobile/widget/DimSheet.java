package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.hunys.HunysData;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysDimmer;
import com.liskovsoft.smartyoutubetv2.mobile.R;

/**
 * Luna: bara de întunecare pentru atingere, jos pe ecran.<br/>
 * The moon: the touch dimming bar, at the bottom of the screen.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public final class DimSheet {
    private DimSheet() {
    }

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }

        HunysData data = HunysData.instance(activity);
        HunysDimmer dimmer = HunysDimmer.instance(activity);
        int steps = HunysData.DIM_LEVEL_MAX / HunysData.DIM_LEVEL_STEP;

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = MobileUi.dp(activity, 20);
        root.setPadding(pad, MobileUi.dp(activity, 18), pad, MobileUi.dp(activity, 26));
        root.setBackground(MobileUi.rounded(MobileUi.color(activity, R.color.hm_surface_high), MobileUi.dp(activity, 22)));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText(com.liskovsoft.smartyoutubetv2.common.R.string.hunys_dimming);
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        MobileUi.font(title, 600);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView value = new TextView(activity);
        value.setTextColor(MobileUi.accent(activity));
        value.setTextSize(16);
        MobileUi.font(value, 600);
        header.addView(value);
        root.addView(header);

        SeekBar bar = new SeekBar(activity);
        bar.setMax(steps);
        bar.setProgress(Math.min(steps, dimmer.getEffectiveLevel() / HunysData.DIM_LEVEL_STEP));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MobileUi.accent(activity)));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(MobileUi.accent(activity)));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MobileUi.dp(activity, 44));
        barParams.topMargin = MobileUi.dp(activity, 12);
        root.addView(bar, barParams);

        updateValue(activity, value, bar.getProgress() * HunysData.DIM_LEVEL_STEP);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    int level = progress * HunysData.DIM_LEVEL_STEP;
                    dimmer.setLevelByUser(level);
                    updateValue(activity, value, level);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        Switch auto = new Switch(activity);
        auto.setText(R.string.hm_dim_auto);
        auto.setTextColor(Color.WHITE);
        auto.setTextSize(15);
        auto.setChecked(data.isAutoDimEnabled());
        auto.setOnCheckedChangeListener((CompoundButton button, boolean checked) -> data.setAutoDimEnabled(checked));
        LinearLayout.LayoutParams autoParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MobileUi.dp(activity, 48));
        autoParams.topMargin = MobileUi.dp(activity, 8);
        root.addView(auto, autoParams);

        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            int side = MobileUi.dp(activity, 8);
            window.getDecorView().setPadding(side, 0, side, side);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = MobileUi.isTablet(activity) ? MobileUi.dp(activity, 480) : ViewGroup.LayoutParams.MATCH_PARENT;
            lp.dimAmount = 0.2f; // ca să vezi cât de întunecat e / so you can see how dark it is
            window.setAttributes(lp);
        }

        dialog.show();
    }

    private static void updateValue(Activity activity, TextView value, int level) {
        value.setText(level <= 0 ? activity.getString(R.string.hm_dim_off) : level + "%");
    }
}
