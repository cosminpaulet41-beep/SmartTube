package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Graficul datelor pe ultimele 30 de zile: o bară pe zi, atingi una ca s-o alegi.<br/>
 * The data chart for the last 30 days: one bar per day, tap one to choose it.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class DataChartView extends View {
    public interface Listener {
        void onDaySelected(int index);
    }

    private final Paint mBar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private long[] mValues = new long[0];
    private int mSelected = -1;
    private int mAccent = 0xFF8FB4F5;
    private Listener mListener;

    public DataChartView(Context context) {
        super(context);
        init();
    }

    public DataChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        mLine.setColor(0x1FFFFFFF);
        mLine.setStrokeWidth(Math.max(1, getResources().getDisplayMetrics().density));
    }

    public void setAccent(int color) {
        mAccent = color;
        invalidate();
    }

    public void setValues(long[] values) {
        mValues = values != null ? values : new long[0];
        if (mSelected < 0 || mSelected >= mValues.length) {
            mSelected = mValues.length - 1;
        }
        invalidate();
    }

    public int getSelected() {
        return mSelected;
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int count = mValues.length;

        if (count == 0) {
            return;
        }

        long max = 1;
        for (long value : mValues) {
            max = Math.max(max, value);
        }

        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() - getPaddingTop() - getPaddingBottom();
        float left = getPaddingLeft();
        float top = getPaddingTop();
        float step = width / count;
        float barWidth = step * 0.62f;
        float radius = barWidth / 2.5f;

        for (int i = 1; i <= 3; i++) {
            float y = top + height - height * i / 3f;
            canvas.drawLine(left, y, left + width, y, mLine);
        }

        for (int i = 0; i < count; i++) {
            float value = mValues[i] / (float) max;
            float barHeight = Math.max(getResources().getDisplayMetrics().density * 3, height * value);
            float x = left + step * i + (step - barWidth) / 2f;
            mRect.set(x, top + height - barHeight, x + barWidth, top + height);
            mBar.setColor(i == mSelected ? mAccent : (mAccent & 0x00FFFFFF) | 0x59000000);
            canvas.drawRoundRect(mRect, radius, radius, mBar);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int count = mValues.length;

        if (count == 0) {
            return super.onTouchEvent(event);
        }

        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float width = getWidth() - getPaddingLeft() - getPaddingRight();
            int index = (int) ((event.getX() - getPaddingLeft()) / (width / count));
            index = Math.max(0, Math.min(count - 1, index));

            if (index != mSelected) {
                mSelected = index;
                invalidate();
                if (mListener != null) {
                    mListener.onDaySelected(index);
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            performClick();
        }

        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
