package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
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
    private SwipeListener mSwipeListener;
    private DragListener mDragListener;
    private float mDownX;
    private float mDownY;
    private boolean mSwiping;
    private boolean mDragging;

    /**
     * Glisare în sus sau în jos oriunde pe cadru (și peste butoane) / swipe up or down anywhere on the frame (also over buttons)
     */
    public interface SwipeListener {
        void onVerticalSwipe(boolean up, float startYFraction);
    }

    /**
     * Glisare urmărită pas cu pas (ex. volumul în dreapta) / a drag followed step by step (e.g. the volume on the right)
     */
    public interface DragListener {
        boolean onDragStart(float xFraction, float yFraction);

        void onDragMove(float dyPx);

        void onDragEnd();
    }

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

    public void setSwipeListener(SwipeListener listener) {
        mSwipeListener = listener;
    }

    public void setDragListener(DragListener listener) {
        mDragListener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (mSwipeListener == null) {
            return super.onInterceptTouchEvent(event);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = event.getY();
                mSwiping = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - mDownX;
                float dy = event.getY() - mDownY;
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2;
                if (!mSwiping && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.5f) {
                    mSwiping = true;
                    mDragging = mDragListener != null && getWidth() > 0 && getHeight() > 0
                            && mDragListener.onDragStart(mDownX / getWidth(), mDownY / getHeight());
                    return true;
                }
                break;
        }

        return super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!mSwiping || mSwipeListener == null) {
            return super.onTouchEvent(event);
        }

        int action = event.getActionMasked();

        if (mDragging) {
            if (action == MotionEvent.ACTION_MOVE) {
                mDragListener.onDragMove(event.getY() - mDownY);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mDragging = false;
                mSwiping = false;
                mDragListener.onDragEnd();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            mSwiping = false;
            float dy = event.getY() - mDownY;
            float min = 40 * getResources().getDisplayMetrics().density;
            if (Math.abs(dy) > min) {
                mSwipeListener.onVerticalSwipe(dy < 0, getHeight() > 0 ? mDownY / getHeight() : 0.5f);
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            mSwiping = false;
        }

        return true;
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
