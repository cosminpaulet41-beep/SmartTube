package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.mobile.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Meniu simplu care urcă de jos (⋮ din Shorts) / simple menu that slides up from the bottom (⋮ in Shorts).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public final class SheetMenu {
    private final Activity mActivity;
    private final List<Object[]> mItems = new ArrayList<>();

    public SheetMenu(Activity activity) {
        mActivity = activity;
    }

    public SheetMenu add(int iconRes, CharSequence title, Runnable action) {
        mItems.add(new Object[] {iconRes, title, action});
        return this;
    }

    public void show() {
        if (mActivity == null || mActivity.isFinishing()) {
            return;
        }

        Dialog dialog = new Dialog(mActivity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout list = new LinearLayout(mActivity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, MobileUi.dp(mActivity, 10), 0, MobileUi.dp(mActivity, 14));

        for (Object[] item : mItems) {
            LinearLayout row = new LinearLayout(mActivity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int pad = MobileUi.dp(mActivity, 20);
            row.setPadding(pad, 0, pad, 0);
            row.setMinimumHeight(MobileUi.dp(mActivity, 52));
            row.setBackground(MobileUi.ripple(null, new ColorDrawable(Color.WHITE)));

            ImageView icon = new ImageView(mActivity);
            icon.setImageResource((Integer) item[0]);
            MobileUi.tint(icon, Color.WHITE);
            int size = MobileUi.dp(mActivity, 22);
            row.addView(icon, new LinearLayout.LayoutParams(size, size));

            TextView text = new TextView(mActivity);
            text.setText((CharSequence) item[1]);
            text.setTextColor(Color.WHITE);
            text.setTextSize(15.5f);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            textParams.leftMargin = MobileUi.dp(mActivity, 18);
            row.addView(text, textParams);

            Runnable action = (Runnable) item[2];
            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (action != null) {
                    action.run();
                }
            });

            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        ScrollView scroll = new ScrollView(mActivity);
        scroll.addView(list);
        float radius = MobileUi.dp(mActivity, 22);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(MobileUi.color(mActivity, R.color.hm_surface_high));
        bg.setCornerRadii(new float[] {radius, radius, radius, radius, 0, 0, 0, 0});
        scroll.setBackground(bg);

        dialog.setContentView(scroll);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.getDecorView().setPadding(0, 0, 0, 0);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = MobileUi.isTablet(mActivity) ? MobileUi.dp(mActivity, 480) : ViewGroup.LayoutParams.MATCH_PARENT;
            window.setAttributes(lp);
        }

        dialog.show();
    }
}
