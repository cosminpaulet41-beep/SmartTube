package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.HunysSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysData;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysStableVolume;
import com.liskovsoft.smartyoutubetv2.common.hunys.HunysTraffic;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.widget.DataChartView;
import com.liskovsoft.smartyoutubetv2.mobile.widget.DimSheet;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobilePrefs;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Setările Hunys pentru telefon: graficul de date, gesturile, redarea și ecranul.<br/>
 * Hunys settings for the phone: the data chart, gestures, playback and screen.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class HunysSettingsActivity extends BaseActivity {
    private LinearLayout mContent;
    private DataChartView mChart;
    private TextView mDayLabel;
    private TextView mDayValue;
    private TextView mToday;
    private TextView mMonth;
    private TextView mAverage;
    private long[] mDays;

    @Override
    protected boolean isRealScreen() {
        return false; // nu e un ecran al prezentatoarelor / not a presenter screen
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MobileUi.color(this, R.color.hm_background));

        // Bara de sus / top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), 0, dp(6), 0);
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.hunys_ic_arrow_left);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setBackground(MobileUi.borderlessRipple());
        back.setContentDescription(getString(R.string.hm_back));
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text(getString(R.string.hm_settings_title), 19, Color.WHITE, 600);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        titleParams.leftMargin = dp(6);
        bar.addView(title, titleParams);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        ScrollView scroll = new ScrollView(this);
        mContent = new LinearLayout(this);
        mContent.setOrientation(LinearLayout.VERTICAL);
        mContent.setPadding(dp(14), dp(4), dp(14), dp(28));
        scroll.addView(mContent);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshData();
    }

    private void build() {
        mContent.removeAllViews();
        addDataCard();

        // Gesturi / gestures
        addSection(R.string.hm_section_gestures);
        LinearLayout gestures = card();
        addSwitch(gestures, R.string.hm_double_tap_seek, R.string.hm_double_tap_seek_desc,
                MobilePrefs.isDoubleTapSeek(this), checked -> MobilePrefs.setDoubleTapSeek(this, checked));
        addSwitch(gestures, R.string.hm_volume_swipe, R.string.hm_volume_swipe_desc,
                MobilePrefs.isVolumeSwipe(this), checked -> MobilePrefs.setVolumeSwipe(this, checked));

        // Redare / playback
        addSection(R.string.hm_section_playback);
        LinearLayout playback = card();
        addSwitch(playback, R.string.hm_background_play, R.string.hm_background_play_desc,
                MobilePrefs.isBackgroundPlay(this), checked -> MobilePrefs.setBackgroundPlay(this, checked));
        addSwitch(playback, R.string.hm_auto_pip, R.string.hm_auto_pip_desc,
                MobilePrefs.isAutoPip(this), checked -> MobilePrefs.setAutoPip(this, checked));

        HunysData data = HunysData.instance(this);
        addChoice(playback, R.string.hm_start_quality, new String[] {"480p", "720p", "1080p"},
                indexOf(new int[] {480, 720, 1080}, data.getStartQuality(), 1),
                index -> data.setStartQuality(new int[] {480, 720, 1080}[index]));
        addChoice(playback, R.string.hm_stable_volume,
                new String[] {getString(R.string.hm_off), getString(R.string.hm_normal), getString(R.string.hm_strong)},
                indexOf(new int[] {HunysStableVolume.OFF, HunysStableVolume.NORMAL, HunysStableVolume.STRONG}, data.getStableVolumeLevel(), 0),
                index -> data.setStableVolumeLevel(new int[] {HunysStableVolume.OFF, HunysStableVolume.NORMAL, HunysStableVolume.STRONG}[index]));

        // Ecran / screen
        addSection(R.string.hm_section_screen);
        LinearLayout screen = card();
        addButton(screen, R.drawable.hunys_ic_moon, getString(R.string.hm_dimming), null, () -> DimSheet.show(this));

        LinearLayout more = card();
        LinearLayout.LayoutParams moreParams = (LinearLayout.LayoutParams) more.getLayoutParams();
        moreParams.topMargin = dp(18);
        addButton(more, R.drawable.hunys_ic_settings, getString(R.string.hm_all_hunys_settings), getString(R.string.hm_all_hunys_settings_desc),
                () -> HunysSettingsPresenter.instance(this).show());

        TextView credit = text(getString(R.string.hm_credit), 12, MobileUi.color(this, R.color.hm_text_secondary), 400);
        credit.setGravity(Gravity.CENTER);
        credit.setAlpha(0.7f);
        LinearLayout.LayoutParams creditParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        creditParams.topMargin = dp(26);
        mContent.addView(credit, creditParams);
    }

    // ===== Datele / the data =====

    private void addDataCard() {
        LinearLayout card = card();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text(getString(R.string.hm_data_title), 16, Color.WHITE, 600), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        mDayValue = text("", 16, MobileUi.accent(this), 700);
        header.addView(mDayValue);
        card.addView(header);

        mDayLabel = text("", 13, MobileUi.color(this, R.color.hm_text_secondary), 400);
        card.addView(mDayLabel);

        mChart = new DataChartView(this);
        mChart.setAccent(MobileUi.accent(this));
        mChart.setPadding(0, dp(10), 0, dp(4));
        mChart.setListener(index -> showDay(index));
        card.addView(mChart, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));

        TextView hint = text(getString(R.string.hm_data_hint), 12, MobileUi.color(this, R.color.hm_text_secondary), 400);
        hint.setAlpha(0.8f);
        card.addView(hint);

        mToday = infoRow(card, R.string.hm_data_today);
        mMonth = infoRow(card, R.string.hm_data_month);
        mAverage = infoRow(card, R.string.hm_data_average);

        TextView reset = text(getString(R.string.hm_data_reset), 14, MobileUi.accent(this), 600);
        reset.setPadding(0, dp(12), 0, dp(2));
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(R.string.hm_data_reset_confirm)
                .setPositiveButton(R.string.hm_yes, (dialog, which) -> {
                    HunysTraffic.reset(this);
                    refreshData();
                })
                .setNegativeButton(R.string.hm_no, null)
                .show());
        card.addView(reset);
    }

    private TextView infoRow(LinearLayout card, int labelRes) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, 0);
        row.addView(text(getString(labelRes), 14.5f, Color.WHITE, 400), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = text("", 14.5f, Color.WHITE, 600);
        row.addView(value);
        card.addView(row);
        return value;
    }

    private void refreshData() {
        if (mChart == null) {
            return;
        }

        try {
            HunysTraffic.sample(this);
            mDays = HunysTraffic.getLastDays(this);
            mChart.setValues(mDays);
            mToday.setText(HunysTraffic.format(HunysTraffic.getTodayBytes(this)));
            mMonth.setText(HunysTraffic.format(HunysTraffic.getMonthBytes(this)));
            mAverage.setText(HunysTraffic.format(HunysTraffic.getMonthlyAverageBytes(this)));
            showDay(mChart.getSelected());
        } catch (RuntimeException e) {
            // fără date / no data
        }
    }

    private void showDay(int index) {
        if (mDays == null || index < 0 || index >= mDays.length) {
            return;
        }

        Calendar day = HunysTraffic.chartEndDay(this);
        day.add(Calendar.DAY_OF_MONTH, index - (mDays.length - 1));
        String label = index == mDays.length - 1 ? getString(R.string.hm_data_today)
                : new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(day.getTime());
        mDayLabel.setText(capitalize(label));
        mDayValue.setText(HunysTraffic.format(mDays[index]));
    }

    private static String capitalize(String text) {
        return TextUtils.isEmpty(text) ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    // ===== Rânduri / rows =====

    private interface OnChecked {
        void onChecked(boolean checked);
    }

    private interface OnChoice {
        void onChoice(int index);
    }

    private void addSection(int titleRes) {
        TextView section = text(getString(titleRes).toUpperCase(Locale.getDefault()), 12.5f, MobileUi.accent(this), 600);
        section.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(8);
        lp.leftMargin = dp(4);
        mContent.addView(section, lp);
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(MobileUi.rounded(MobileUi.color(this, R.color.hm_surface), dp(16)));
        card.setClipToOutline(true);
        mContent.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void addSwitch(LinearLayout card, int titleRes, int descRes, boolean checked, OnChecked listener) {
        LinearLayout row = row(card);
        LinearLayout texts = texts(row, getString(titleRes), getString(descRes));
        Switch toggle = new Switch(this);
        toggle.setChecked(checked);
        toggle.setClickable(false);
        toggle.setFocusable(false);
        row.addView(toggle);
        row.setOnClickListener(v -> {
            toggle.setChecked(!toggle.isChecked());
            listener.onChecked(toggle.isChecked());
        });
        texts.setTag(toggle);
    }

    private void addChoice(LinearLayout card, int titleRes, String[] options, int selected, OnChoice listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(14));
        row.addView(text(getString(titleRes), 15.5f, Color.WHITE, 400));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(10), 0, 0);
        TextView[] views = new TextView[options.length];

        for (int i = 0; i < options.length; i++) {
            TextView chip = text(options[i], 14, Color.WHITE, 500);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            lp.rightMargin = dp(8);
            chips.addView(chip, lp);
            views[i] = chip;
            final int index = i;
            chip.setOnClickListener(v -> {
                styleChips(views, index);
                listener.onChoice(index);
            });
        }

        styleChips(views, selected);
        row.addView(chips);
        addDivider(card);
        card.addView(row);
    }

    private void styleChips(TextView[] chips, int selected) {
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == selected;
            chips[i].setTextColor(on ? MobileUi.color(this, R.color.hm_ink) : Color.WHITE);
            chips[i].setBackground(MobileUi.roundedRipple(this, on ? Color.WHITE : MobileUi.color(this, R.color.hm_chip), 17));
            MobileUi.font(chips[i], on ? 600 : 500);
        }
    }

    private void addButton(LinearLayout card, int iconRes, String title, String desc, Runnable action) {
        LinearLayout row = row(card);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        MobileUi.tint(icon, Color.WHITE);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        iconParams.rightMargin = dp(14);
        row.addView(icon, 0, iconParams);
        texts(row, title, desc);
        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.hunys_ic_chevron_right);
        chevron.setAlpha(0.5f);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(20), dp(20)));
        row.setOnClickListener(v -> action.run());
    }

    private LinearLayout row(LinearLayout card) {
        addDivider(card);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(60));
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        row.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private LinearLayout texts(LinearLayout row, String title, String desc) {
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title, 15.5f, Color.WHITE, 400));
        if (!TextUtils.isEmpty(desc)) {
            TextView description = text(desc, 12.5f, MobileUi.color(this, R.color.hm_text_secondary), 400);
            description.setPadding(0, dp(2), 0, 0);
            texts.addView(description);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return texts;
    }

    private void addDivider(LinearLayout card) {
        if (card.getChildCount() == 0) {
            return;
        }

        View divider = new View(this);
        divider.setBackgroundColor(MobileUi.color(this, R.color.hm_line));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
        lp.leftMargin = dp(16);
        card.addView(divider, lp);
    }

    private TextView text(String value, float sizeSp, int color, int weight) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        MobileUi.font(view, weight);
        return view;
    }

    private static int indexOf(int[] values, int value, int fallback) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return fallback;
    }

    private int dp(float value) {
        return MobileUi.dp(this, value);
    }
}
