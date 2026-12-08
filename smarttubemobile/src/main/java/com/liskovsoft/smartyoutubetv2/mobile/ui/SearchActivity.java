package com.liskovsoft.smartyoutubetv2.mobile.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView;
import com.liskovsoft.smartyoutubetv2.mobile.R;
import com.liskovsoft.smartyoutubetv2.mobile.feed.FeedAdapter;
import com.liskovsoft.smartyoutubetv2.mobile.widget.MobileUi;

import java.util.ArrayList;
import java.util.List;

/**
 * Căutarea: scrii sus, primești sugestii, apoi rezultatele ca pe Acasă.<br/>
 * Search: type at the top, get suggestions, then the results like on Home.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public class SearchActivity extends BaseActivity implements SearchView, FeedAdapter.Callback {
    private static final int REQUEST_VOICE = 41;
    private SearchPresenter mPresenter;
    private EditText mSearchBox;
    private View mClear;
    private RecyclerView mList;
    private RecyclerView mTagsList;
    private GridLayoutManager mLayoutManager;
    private View mProgress;
    private FeedAdapter mAdapter;
    private final TagsAdapter mTagsAdapter = new TagsAdapter();
    private MediaServiceSearchTagProvider mTagsProvider;
    private boolean mIgnoreTextChange;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (isRedirected()) {
            return;
        }

        setContentView(R.layout.hm_activity_search);

        mSearchBox = findViewById(R.id.hm_search_box);
        mClear = findViewById(R.id.hm_clear);
        mList = findViewById(R.id.hm_list);
        mTagsList = findViewById(R.id.hm_tags);
        mProgress = findViewById(R.id.hm_progress);

        View back = findViewById(R.id.hm_back);
        back.setBackground(MobileUi.borderlessRipple());
        back.setOnClickListener(v -> onBackPressed());
        mClear.setBackground(MobileUi.borderlessRipple());
        mClear.setOnClickListener(v -> {
            mSearchBox.setText("");
            showKeyboard();
        });

        mSearchBox.setBackground(MobileUi.rounded(MobileUi.color(this, R.color.hm_chip), MobileUi.dp(this, 21)));
        mSearchBox.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                submit(mSearchBox.getText().toString());
                return true;
            }
            return false;
        });
        mSearchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                mClear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);

                if (!mIgnoreTextChange) {
                    loadTags(s.toString());
                }
            }
        });
        mSearchBox.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                loadTags(mSearchBox.getText().toString());
            }
        });

        mAdapter = new FeedAdapter(this, this);
        mAdapter.setColumns(MobileUi.feedColumns(this));
        mLayoutManager = new GridLayoutManager(this, mAdapter.getSpanCount());
        mLayoutManager.setSpanSizeLookup(mAdapter.getSpanSizeLookup());
        mList.setLayoutManager(mLayoutManager);
        mList.setAdapter(mAdapter);
        mList.setItemAnimator(null);
        mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                mAdapter.checkScrollEnd(mLayoutManager.findLastVisibleItemPosition());
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    hideKeyboard();
                }
            }
        });

        mTagsList.setLayoutManager(new LinearLayoutManager(this));
        mTagsList.setAdapter(mTagsAdapter);

        mPresenter = SearchPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (mAdapter != null) {
            mAdapter.setColumns(MobileUi.feedColumns(this));
            mLayoutManager.setSpanCount(mAdapter.getSpanCount());
            mAdapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mPresenter != null) {
            mPresenter.setView(this);
            mPresenter.onViewResumed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (mPresenter != null && mPresenter.getView() == this) {
            mPresenter.onViewDestroyed();
        }
    }

    @Override
    public void onBackPressed() {
        if (mTagsList.getVisibility() == View.VISIBLE && !mAdapter.isEmpty()) {
            // Întâi închide sugestiile / first close the suggestions
            mTagsList.setVisibility(View.GONE);
            hideKeyboard();
            mSearchBox.clearFocus();
            return;
        }

        if (mPresenter != null) {
            mPresenter.onFinish();
        }

        finish();
    }

    private void submit(String text) {
        if (TextUtils.isEmpty(text) || TextUtils.isEmpty(text.trim())) {
            return;
        }

        hideKeyboard();
        mSearchBox.clearFocus();
        mTagsList.setVisibility(View.GONE);
        mPresenter.onSearch(text.trim());
    }

    private void loadTags(String query) {
        if (mTagsProvider == null) {
            return;
        }

        mTagsProvider.search(query, results -> {
            if (isFinishing() || !mSearchBox.hasFocus()) {
                return;
            }

            mTagsAdapter.setTags(results);
            mTagsList.setVisibility(results != null && !results.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void showKeyboard() {
        mSearchBox.requestFocus();
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            mSearchBox.post(() -> manager.showSoftInput(mSearchBox, InputMethodManager.SHOW_IMPLICIT));
        }
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(mSearchBox.getWindowToken(), 0);
        }
    }

    // ===== FeedAdapter.Callback =====

    @Override
    public void onVideoClicked(Video video) {
        if (video != null && video.isShorts) {
            // Shorts pe tot ecranul / full-screen Shorts
            com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.start(mAdapter.shortsAround(video), video, mAdapter.groupIdOf(video), mPresenter::onScrollEnd);
        } else {
            com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.clear();
        }

        mPresenter.onVideoItemSelected(video);
        mPresenter.onVideoItemClicked(video);
    }

    @Override
    public void onVideoLongClicked(Video video) {
        mPresenter.onVideoItemSelected(video);
        mPresenter.onVideoItemLongClicked(video);
    }

    @Override
    public void onScrollEnd(Video lastVideo) {
        mPresenter.onScrollEnd(lastVideo);
    }

    // ===== SearchView =====

    @Override
    public void updateSearch(VideoGroup group) {
        mAdapter.update(group);
        com.liskovsoft.smartyoutubetv2.mobile.feed.ShortsQueue.offer(group);
    }

    @Override
    public void clearSearch() {
        mAdapter.clear();
    }

    @Override
    public void clearSearchTags() {
        mTagsAdapter.setTags(null);
    }

    @Override
    public void removeSearchTag(Tag tag) {
        mTagsAdapter.remove(tag);
    }

    @Override
    public void setTagsProvider(MediaServiceSearchTagProvider provider) {
        mTagsProvider = provider;
    }

    @Override
    public void showProgressBar(boolean show) {
        mProgress.setVisibility(show && mAdapter.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void startSearch(String searchText) {
        if (TextUtils.isEmpty(searchText)) {
            showKeyboard();
            loadTags("");
            return;
        }

        mIgnoreTextChange = true;
        mSearchBox.setText(searchText);
        mSearchBox.setSelection(searchText.length());
        mIgnoreTextChange = false;
        submit(searchText);
    }

    @Override
    public String getSearchText() {
        return mSearchBox != null ? mSearchBox.getText().toString() : null;
    }

    @Override
    public void startVoiceRecognition() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);

        try {
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (ActivityNotFoundException | SecurityException e) {
            // Fără recunoaștere vocală: tastatura / no voice recognition: the keyboard
            showKeyboard();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VOICE && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                startSearch(results.get(0));
            }
        }
    }

    // ===== Sugestii / suggestions =====

    private final class TagsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Tag> mTags = new ArrayList<>();

        void setTags(List<Tag> tags) {
            mTags.clear();
            if (tags != null) {
                mTags.addAll(tags);
            }
            notifyDataSetChanged();
        }

        void remove(Tag tag) {
            if (mTags.remove(tag)) {
                notifyDataSetChanged();
            }
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.hm_item_option, parent, false);
            view.setBackground(MobileUi.ripple(null, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF)));
            return new RecyclerView.ViewHolder(view) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Tag tag = mTags.get(position);
            View view = holder.itemView;
            ImageView icon = view.findViewById(R.id.hm_icon);
            TextView title = view.findViewById(R.id.hm_title);
            ImageView end = view.findViewById(R.id.hm_end_icon);

            icon.setVisibility(View.VISIBLE);
            icon.setImageResource(R.drawable.hunys_ic_search);
            MobileUi.tint(icon, MobileUi.color(view.getContext(), R.color.hm_text_secondary));
            title.setText(tag.tag);
            end.setVisibility(View.GONE);

            view.setOnClickListener(v -> startSearch(tag.tag));
            view.setOnLongClickListener(v -> {
                mPresenter.onTagLongClicked(tag);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return mTags.size();
        }
    }
}
