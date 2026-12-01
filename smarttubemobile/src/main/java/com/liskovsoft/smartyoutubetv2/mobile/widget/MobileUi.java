package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.liskovsoft.smartyoutubetv2.mobile.R;

/**
 * Mici ajutoare pentru ecranele de telefon: dp, culori, colțuri rotunjite, poze.<br/>
 * Small helpers for the phone screens: dp, colors, rounded corners, pictures.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public final class MobileUi {
    private static Typeface sRegular;
    private static Typeface sMedium;
    private static Typeface sSemiBold;
    private static Typeface sBold;
    private static boolean sFontsFailed;

    private MobileUi() {
    }

    public static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    public static int color(Context context, int resId) {
        return ContextCompat.getColor(context, resId);
    }

    /**
     * Tabletă sau ecran lat (cel puțin 600 dp pe latura mică) / tablet or wide screen (at least 600 dp on the short side)
     */
    public static boolean isTablet(Context context) {
        return context.getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    public static boolean isLandscape(Context context) {
        return context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /**
     * Câte carduri mari încap pe un rând / how many big cards fit in a row
     */
    public static int feedColumns(Context context) {
        int widthDp = context.getResources().getConfiguration().screenWidthDp;
        if (widthDp >= 1100) {
            return 4;
        }
        if (widthDp >= 820) {
            return 3;
        }
        if (widthDp >= 560) {
            return 2;
        }
        return 1;
    }

    public static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusPx);
        return drawable;
    }

    public static GradientDrawable rounded(int color, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable drawable = rounded(color, radiusPx);
        if (strokePx > 0) {
            drawable.setStroke(strokePx, strokeColor);
        }
        return drawable;
    }

    public static GradientDrawable oval(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    /**
     * Fundal cu undă la atingere / background with a touch ripple
     */
    public static Drawable ripple(Drawable content, Drawable mask) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }

    public static Drawable pill(Context context, int color) {
        float radius = dp(context, 18);
        return ripple(rounded(color, radius), rounded(Color.WHITE, radius));
    }

    public static Drawable roundedRipple(Context context, int color, float radiusDp) {
        float radius = dp(context, radiusDp);
        return ripple(rounded(color, radius), rounded(Color.WHITE, radius));
    }

    public static Drawable borderlessRipple() {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null);
    }

    public static void font(TextView view, int weight) {
        if (view == null) {
            return;
        }

        Typeface typeface = typeface(view.getContext(), weight);

        if (typeface != null) {
            view.setTypeface(typeface);
        }
    }

    public static Typeface typeface(Context context, int weight) {
        if (sRegular == null && !sFontsFailed) {
            try {
                sRegular = ResourcesCompat.getFont(context, com.liskovsoft.smartyoutubetv2.common.R.font.inter_regular);
                sMedium = ResourcesCompat.getFont(context, com.liskovsoft.smartyoutubetv2.common.R.font.inter_medium);
                sSemiBold = ResourcesCompat.getFont(context, com.liskovsoft.smartyoutubetv2.common.R.font.inter_semibold);
                sBold = ResourcesCompat.getFont(context, com.liskovsoft.smartyoutubetv2.common.R.font.inter_bold);
            } catch (RuntimeException e) {
                sFontsFailed = true;
            }
            if (sRegular == null) {
                sFontsFailed = true;
            }
        }

        if (sFontsFailed) {
            return null;
        }

        return weight >= 700 ? sBold : weight >= 600 ? sSemiBold : weight >= 500 ? sMedium : sRegular;
    }

    public static void tint(ImageView view, int color) {
        view.setImageTintList(ColorStateList.valueOf(color));
    }

    public static void loadImage(ImageView view, String url) {
        loadImage(view, url, false);
    }

    public static void loadImage(ImageView view, String url, boolean circle) {
        if (view == null) {
            return;
        }

        try {
            if (TextUtils.isEmpty(url)) {
                Glide.with(view.getContext().getApplicationContext()).clear(view);
                view.setImageDrawable(null);
                return;
            }

            if (circle) {
                Glide.with(view.getContext().getApplicationContext())
                        .load(url)
                        .apply(RequestOptions.circleCropTransform())
                        .into(view);
            } else {
                Glide.with(view.getContext().getApplicationContext())
                        .load(url)
                        .centerCrop()
                        .into(view);
            }
        } catch (RuntimeException e) {
            // fără poză / no picture
        }
    }

    public static void setVisible(View view, boolean visible) {
        if (view != null) {
            view.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    public static int accent(Context context) {
        return color(context, R.color.hm_accent);
    }
}
