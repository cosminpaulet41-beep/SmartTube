package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.liskovsoft.smartyoutubetv2.mobile.R;

/**
 * Cadru cu înălțimea după lățime (16:9 pentru clipuri, 16:9 inversat pentru Shorts).<br/>
 * Frame whose height follows its width (16:9 for videos, inverted for Shorts).<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class RatioFrameLayout extends FrameLayout {
    private float mRatio = 9f / 16f;
    private boolean mEnabled = true;

    public RatioFrameLayout(Context context) {
        super(context);
    }

    public RatioFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public RatioFrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    private void init(Context context, AttributeSet attrs) {
        if (attrs == null) {
            return;
        }

        TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.RatioFrameLayout);
        mRatio = array.getFloat(R.styleable.RatioFrameLayout_hmRatio, mRatio);
        array.recycle();
    }

    public void setRatio(float ratio) {
        if (mRatio != ratio) {
            mRatio = ratio;
            requestLayout();
        }
    }

    /**
     * Oprit = ocupă tot locul primit (ex. pe tot ecranul) / off = takes all the given space (e.g. full screen)
     */
    public void setRatioEnabled(boolean enabled) {
        if (mEnabled != enabled) {
            mEnabled = enabled;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!mEnabled || MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }

        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Math.round(width * mRatio);

        int maxHeight = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightMeasureSpec) : Integer.MAX_VALUE;

        if (height > maxHeight && maxHeight > 0) {
            height = maxHeight;
        }

        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

}
