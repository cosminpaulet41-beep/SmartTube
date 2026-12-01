package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

import java.util.ArrayList;
import java.util.List;

/**
 * Meniurile și setările aplicației pe telefon: o fereastră care urcă de jos, cu liste pe care le atingi.
 * Primește aceleași categorii ca dialogurile de pe TV.<br/>
 * The app menus and settings on the phone: a window that slides up from the bottom, with lists you tap.
 * It receives the same categories as the TV dialogs.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class AppDialogActivity extends BaseActivity implements AppDialogView {
    private AppDialogPresenter mPresenter;
    private final List<Page> mPages = new ArrayList<>();
    private FrameLayout mContent;
    private TextView mTitle;
    private View mBack;
    private View mSheet;
    private boolean mIsTransparent;
    private boolean mIsOverlay;
    private boolean mIsPaused;
    private boolean mFinished;
    private int mId;

    /**
     * O pagină: fie lista de categorii, fie o singură categorie / a page: either the category list or a single category
     */
    private static final class Page {
        final CharSequence title;
        final List<OptionCategory> categories;
        final OptionCategory category;

        Page(CharSequence title, List<OptionCategory> categories, OptionCategory category) {
            this.title = title;
            this.categories = categories;
            this.category = category;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_dialog);

        mContent = findViewById(R.id.hm_dialog_content);
        mTitle = findViewById(R.id.hm_dialog_title);
        mBack = findViewById(R.id.hm_dialog_back);
        mSheet = findViewById(R.id.hm_sheet);

        float radius = MobileUi.dp(this, 22);
        android.graphics.drawable.GradientDrawable sheetBg = new android.graphics.drawable.GradientDrawable();
        sheetBg.setColor(MobileUi.color(this, R.color.hm_surface));
        sheetBg.setCornerRadii(new float[] {radius, radius, radius, radius, 0, 0, 0, 0});
        mSheet.setBackground(sheetBg);
        findViewById(R.id.hm_handle).setBackground(MobileUi.rounded(0x55FFFFFF, MobileUi.dp(this, 2)));

        if (MobileUi.isTablet(this)) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mSheet.getLayoutParams();
            lp.width = MobileUi.dp(this, 560);
            mSheet.setLayoutParams(lp);
        }

        findViewById(R.id.hm_dialog_root).setOnClickListener(v -> finish());
        mBack.setBackground(MobileUi.borderlessRipple());
        mBack.setOnClickListener(v -> goBack());
        View close = findViewById(R.id.hm_dialog_close);
        close.setBackground(MobileUi.borderlessRipple());
        close.setOnClickListener(v -> finish());

        mPresenter = AppDialogPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mIsPaused = false;
    }

    @Override
    protected void onPause() {
        super.onPause();
        mIsPaused = true;
    }

    @Override
    protected void onDestroy() {
        if (!isRedirected()) {
            notifyFinish();

            if (mPresenter.getView() == this) {
                mPresenter.onViewDestroyed();
            }
        }

        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (canGoBack()) {
            goBack();
            return;
        }

        finish();
    }

    @Override
    public void finish() {
        notifyFinish();
        super.finish();
    }

    private void notifyFinish() {
        if (!mFinished && mPresenter != null) {
            mFinished = true;
            mPresenter.onFinish();
        }
    }

    // ===== AppDialogView =====

    @Override
    public void show(List<OptionCategory> categories, CharSequence title, boolean isExpandable, boolean isTransparent, boolean isOverlay, int id) {
        if (isFinishing()) {
            return;
        }

        mIsTransparent = isTransparent;
        mIsOverlay = isOverlay;
        mId = id;

        if (categories == null || categories.isEmpty()) {
            return;
        }

        Page page;

        if (isExpandable && categories.size() == 1) {
            OptionCategory category = categories.get(0);
            page = new Page(category.title != null ? category.title : title, null, category);
        } else {
            page = new Page(title, categories, null);
        }

        mPages.add(page);
        render();
    }

    @Override
    public void goBack() {
        if (canGoBack()) {
            mPages.remove(mPages.size() - 1);
            render();
        } else {
            finish();
        }
    }

    @Override
    public void clearBackstack() {
        while (mPages.size() > 1) {
            mPages.remove(0);
        }
        render();
    }

    @Override
    public boolean canGoBack() {
        return mPages.size() > 1;
    }

    @Override
    public boolean isShown() {
        return !isFinishing() && !mIsPaused;
    }

    @Override
    public boolean isTransparent() {
        return mIsTransparent;
    }

    @Override
    public boolean isOverlay() {
        return mIsOverlay;
    }

    @Override
    public boolean isPaused() {
        return mIsPaused;
    }

    @Override
    public int getViewId() {
        return mId;
    }

    // ===== Desenarea paginii / drawing the page =====

    private void render() {
        mContent.removeAllViews();

        if (mPages.isEmpty()) {
            return;
        }

        Page page = mPages.get(mPages.size() - 1);
        mTitle.setText(page.title);
        mTitle.setVisibility(TextUtils.isEmpty(page.title) ? View.INVISIBLE : View.VISIBLE);
        mBack.setVisibility(canGoBack() ? View.VISIBLE : View.GONE);

        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * (MobileUi.isLandscape(this) ? 0.86f : 0.72f));

        if (page.category != null && page.category.type == OptionCategory.TYPE_LONG_TEXT) {
            addContent(createLongText(page.category), maxHeight);
        } else if (page.category != null && page.category.type == OptionCategory.TYPE_COMMENTS) {
            addContent(createComments(page.category), maxHeight);
        } else if (page.category != null && page.category.type == OptionCategory.TYPE_CHAT) {
            TextView text = createText(getString(R.string.hm_chat_unavailable));
            addContent(text, maxHeight);
        } else {
            RecyclerView list = new RecyclerView(this);
            list.setLayoutManager(new LinearLayoutManager(this));
            list.setItemAnimator(null);
            list.setPadding(0, MobileUi.dp(this, 4), 0, MobileUi.dp(this, 16));
            list.setClipToPadding(false);
            list.setAdapter(new OptionsAdapter(page));
            addContent(list, maxHeight);
        }
    }

    private void addContent(View view, int maxHeight) {
        mContent.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // Limita de înălțime: lista se derulează înăuntru / height limit: the list scrolls inside
        mContent.post(() -> {
            ViewGroup.LayoutParams lp = mContent.getLayoutParams();
            int height = view.getHeight();
            if (height > maxHeight || view instanceof RecyclerView && ((RecyclerView) view).computeVerticalScrollRange() > maxHeight) {
                lp.height = maxHeight;
            } else {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            }
            mContent.setLayoutParams(lp);
        });
    }

    private TextView createText(CharSequence text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(15);
        view.setLineSpacing(MobileUi.dp(this, 4), 1f);
        int pad = MobileUi.dp(this, 18);
        view.setPadding(pad, pad, pad, MobileUi.dp(this, 28));
        return view;
    }

    private View createLongText(OptionCategory category) {
        CharSequence text = category.options != null && !category.options.isEmpty() ? category.options.get(0).getTitle() : null;
        TextView view = createText(text);
        view.setTextIsSelectable(true);
        view.setLinkTextColor(MobileUi.accent(this));
        Linkify.addLinks(view, Linkify.WEB_URLS);
        view.setMovementMethod(LinkMovementMethod.getInstance());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(view);
        return scroll;
    }

    // ===== Opțiuni / options =====

    private static String selectedSummary(OptionCategory category) {
        if (category.options == null || (category.type != OptionCategory.TYPE_RADIO_LIST && category.type != OptionCategory.TYPE_CHECKBOX_LIST)) {
            return null;
        }

        StringBuilder result = new StringBuilder();

        for (OptionItem item : category.options) {
            if (item.isSelected() && item.getTitle() != null) {
                if (result.length() > 0) {
                    result.append(", ");
                }
                result.append(item.getTitle().toString().split("\n")[0]);
            }
        }

        return result.length() > 0 ? result.toString() : null;
    }

    private final class OptionsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final Page mPage;

        OptionsAdapter(Page page) {
            mPage = page;
        }

        @Override
        public int getItemCount() {
            if (mPage.category != null) {
                return mPage.category.options != null ? mPage.category.options.size() : 0;
            }

            return mPage.categories != null ? mPage.categories.size() : 0;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.hm_item_option, parent, false);
            view.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
            return new RecyclerView.ViewHolder(view) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (mPage.category != null) {
                bindItem(holder.itemView, mPage.category, mPage.category.options.get(position));
            } else {
                bindCategory(holder.itemView, mPage.categories.get(position));
            }
        }

        private void bindCategory(View view, OptionCategory category) {
            TextView title = view.findViewById(R.id.hm_title);
            TextView meta = view.findViewById(R.id.hm_meta);
            Switch toggle = view.findViewById(R.id.hm_switch);
            ImageView end = view.findViewById(R.id.hm_end_icon);
            toggle.setVisibility(View.GONE);
            end.setVisibility(View.GONE);
            meta.setVisibility(View.GONE);

            OptionItem single = category.options != null && category.options.size() == 1 ? category.options.get(0) : null;

            if (category.type == OptionCategory.TYPE_SINGLE_BUTTON && single != null) {
                title.setText(single.getTitle());
                setMeta(meta, single.getDescription());
                view.setOnClickListener(v -> single.onSelect(true));
                return;
            }

            if (category.type == OptionCategory.TYPE_SINGLE_SWITCH && single != null) {
                title.setText(single.getTitle());
                setMeta(meta, single.getDescription());
                toggle.setVisibility(View.VISIBLE);
                toggle.setChecked(single.isSelected());
                view.setOnClickListener(v -> {
                    boolean checked = !single.isSelected();
                    single.onSelect(checked);
                    toggle.setChecked(single.isSelected());
                });
                return;
            }

            title.setText(category.title);
            setMeta(meta, selectedSummary(category));
            end.setVisibility(View.VISIBLE);
            end.setImageResource(R.drawable.hunys_ic_chevron_right);
            MobileUi.tint(end, MobileUi.color(view.getContext(), R.color.hm_text_secondary));
            view.setOnClickListener(v -> {
                mPages.add(new Page(category.title, null, category));
                render();
            });
        }

        private void bindItem(View view, OptionCategory category, OptionItem item) {
            TextView title = view.findViewById(R.id.hm_title);
            TextView meta = view.findViewById(R.id.hm_meta);
            Switch toggle = view.findViewById(R.id.hm_switch);
            ImageView end = view.findViewById(R.id.hm_end_icon);
            toggle.setVisibility(View.GONE);

            title.setText(item.getTitle());
            setMeta(meta, item.getDescription());

            boolean showCheck = category.type == OptionCategory.TYPE_RADIO_LIST || category.type == OptionCategory.TYPE_CHECKBOX_LIST;

            if (showCheck && item.isSelected()) {
                end.setVisibility(View.VISIBLE);
                end.setImageResource(R.drawable.hunys_ic_check);
                MobileUi.tint(end, MobileUi.accent(view.getContext()));
                title.setTextColor(MobileUi.accent(view.getContext()));
            } else {
                end.setVisibility(showCheck ? View.INVISIBLE : View.GONE);
                title.setTextColor(Color.WHITE);
            }

            view.setOnClickListener(v -> onItemClicked(category, item));
        }

        private void onItemClicked(OptionCategory category, OptionItem item) {
            switch (category.type) {
                case OptionCategory.TYPE_RADIO_LIST:
                    item.onSelect(true);
                    break;
                case OptionCategory.TYPE_SINGLE_SWITCH:
                    item.onSelect(!item.isSelected());
                    break;
                case OptionCategory.TYPE_SINGLE_BUTTON:
                    item.onSelect(true);
                    break;
                case OptionCategory.TYPE_CHECKBOX_LIST:
                case OptionCategory.TYPE_STRING_LIST:
                default:
                    toggleMulti(item);
                    break;
            }

            notifyDataSetChanged();
        }

        /**
         * Ca listele cu bife de pe TV: elementele „necesare” și cele care se exclud.<br/>
         * Like the TV checkbox lists: "required" items and mutually exclusive ones.
         */
        private void toggleMulti(OptionItem item) {
            boolean select = !item.isSelected();

            if (select) {
                OptionItem[] required = item.getRequired();

                if (required != null) {
                    for (OptionItem requiredItem : required) {
                        if (!requiredItem.isSelected()) {
                            MessageHelpers.showMessage(AppDialogActivity.this,
                                    getString(com.liskovsoft.smartyoutubetv2.common.R.string.require_checked, requiredItem.getTitle()));
                        }
                    }
                }

                OptionItem[] radio = item.getRadio();

                if (radio != null) {
                    for (OptionItem radioItem : radio) {
                        radioItem.onSelect(false);
                    }
                }
            }

            item.onSelect(select);
        }

        private void setMeta(TextView meta, CharSequence text) {
            meta.setText(text);
            meta.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
        }
    }

    // ===== Comentarii / comments =====

    private View createComments(OptionCategory category) {
        OptionItem item = category.options != null && !category.options.isEmpty() ? category.options.get(0) : null;
        CommentsReceiver receiver = item != null ? item.getCommentsReceiver() : null;

        if (receiver == null) {
            return createText(getString(R.string.hm_empty));
        }

        RecyclerView list = new RecyclerView(this);
        LinearLayoutManager manager = new LinearLayoutManager(this);
        list.setLayoutManager(manager);
        list.setItemAnimator(null);
        list.setPadding(0, 0, 0, MobileUi.dp(this, 16));
        list.setClipToPadding(false);
        list.setMinimumHeight((int) (getResources().getDisplayMetrics().heightPixels * 0.5f));

        CommentsAdapter adapter = new CommentsAdapter(receiver);
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (manager.findLastVisibleItemPosition() >= adapter.getItemCount() - 4) {
                    adapter.loadMore();
                }
            }
        });

        receiver.setCallback(new CommentsReceiver.Callback() {
            @Override
            public void onCommentGroup(CommentGroup commentGroup) {
                adapter.addGroup(commentGroup);
            }

            @Override
            public void onBackup(CommentsReceiver.Backup backup) {
                // Pe telefon pornim mereu de la capăt / on the phone we always start fresh
            }

            @Override
            public void onSync(CommentItem commentItem) {
                adapter.sync(commentItem);
            }
        });

        adapter.setMessage(receiver.getLoadingMessage());
        receiver.onStart();

        return list;
    }

    private final class CommentsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final CommentsReceiver mReceiver;
        private final List<CommentItem> mComments = new ArrayList<>();
        private CommentGroup mCurrentGroup;
        private String mMessage;
        private String mRequestedKey;

        CommentsAdapter(CommentsReceiver receiver) {
            mReceiver = receiver;
        }

        void setMessage(String message) {
            mMessage = message;
            notifyDataSetChanged();
        }

        void addGroup(CommentGroup group) {
            if (group == null || group.getComments() == null) {
                if (mComments.isEmpty()) {
                    setMessage(mReceiver.getErrorMessage());
                }
                return;
            }

            for (CommentItem item : group.getComments()) {
                if (item != null && !item.isEmpty()) {
                    mComments.add(item);
                }
            }

            mCurrentGroup = group;
            mMessage = mComments.isEmpty() ? mReceiver.getErrorMessage() : null;
            notifyDataSetChanged();

            // Liste scurte de răspunsuri: încărcăm continuarea singuri / short reply lists: load the rest ourselves
            if (mComments.size() <= 10 && group.getNextCommentsKey() != null) {
                loadMore();
            }
        }

        void loadMore() {
            if (mCurrentGroup == null || mCurrentGroup.getNextCommentsKey() == null) {
                return;
            }

            String key = mCurrentGroup.getNextCommentsKey();

            if (key.equals(mRequestedKey)) {
                return;
            }

            mRequestedKey = key;
            mReceiver.onLoadMore(mCurrentGroup);
        }

        void sync(CommentItem item) {
            if (item == null || item.getId() == null) {
                return;
            }

            for (int i = 0; i < mComments.size(); i++) {
                if (item.getId().equals(mComments.get(i).getId())) {
                    mComments.set(i, item);
                    notifyItemChanged(i);
                    return;
                }
            }
        }

        @Override
        public int getItemCount() {
            return mComments.isEmpty() ? (mMessage != null ? 1 : 0) : mComments.size();
        }

        @Override
        public int getItemViewType(int position) {
            return mComments.isEmpty() ? 1 : 0;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = viewType == 1 ? createText("") : LayoutInflater.from(parent.getContext()).inflate(R.layout.hm_item_comment, parent, false);
            view.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new RecyclerView.ViewHolder(view) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (mComments.isEmpty()) {
                ((TextView) holder.itemView).setText(mMessage);
                return;
            }

            CommentItem item = mComments.get(position);
            View view = holder.itemView;
            Context context = view.getContext();
            TextView meta = view.findViewById(R.id.hm_meta);
            TextView message = view.findViewById(R.id.hm_title);
            TextView footer = view.findViewById(R.id.hm_badge);
            ImageView avatar = view.findViewById(R.id.hm_thumb);

            String author = item.getAuthorName() != null ? item.getAuthorName() : "";
            String date = item.getPublishedDate();
            meta.setText(TextUtils.isEmpty(date) ? author : author + " • " + date);
            message.setText(item.getMessage());

            StringBuilder info = new StringBuilder();
            if (!TextUtils.isEmpty(item.getLikeCount())) {
                info.append(item.isLiked() ? "♥ " : "♡ ").append(item.getLikeCount());
            }
            if (!TextUtils.isEmpty(item.getReplyCount())) {
                if (info.length() > 0) {
                    info.append("    ");
                }
                info.append(getString(R.string.hm_replies)).append(": ").append(item.getReplyCount());
            }
            footer.setText(info);
            footer.setVisibility(info.length() > 0 ? View.VISIBLE : View.GONE);
            footer.setTextColor(item.getReplyCount() != null ? MobileUi.accent(context) : MobileUi.color(context, R.color.hm_text_secondary));

            MobileUi.loadImage(avatar, item.getAuthorPhoto(), true);

            view.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
            view.setOnClickListener(v -> mReceiver.onCommentClicked(item));
            view.setOnLongClickListener(v -> {
                mReceiver.onCommentLongClicked(item);
                return true;
            });
        }
    }
}
