package com.moonglass.launcher.ui;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;
import com.moonglass.launcher.data.LaunchStore;
import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.gestures.PullDownLayout;
import com.moonglass.launcher.search.SearchRanking;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Builds and drives the app drawer: search field, grid, alphabet rail and open/close
 * animation. It never launches apps itself; taps are reported to the listener.
 */
public final class DrawerController {
    public interface Listener {
        void onLaunch(AppInfo app);
        void onLongPress(AppInfo app);
        void onWebSearch(String query);
        void onOpenChanged(boolean open);
    }

    private final Activity activity;
    private final Store store;
    private final LaunchStore launches;
    private final List<AppInfo> all;
    private final List<AppInfo> shown;
    private final Listener listener;

    private final PullDownLayout drawer;
    private final GridView grid;
    private EditText search;
    private final TextView webRow;
    private final TextView bubble;
    private final GlyphRail rail;
    private final GridAdapter adapter;
    private final int[] letterFirst = new int[27];

    private boolean open;

    public DrawerController(Activity activity, Store store, LaunchStore launches,
                            List<AppInfo> all, List<AppInfo> shown, IconProvider icons,
                            Listener listener) {
        this.activity = activity;
        this.store = store;
        this.launches = launches;
        this.all = all;
        this.shown = shown;
        this.listener = listener;

        drawer = new PullDownLayout(activity);
        drawer.setBackgroundColor(0xF2060710);
        drawer.setVisibility(View.GONE);
        drawer.setClickable(true);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(handle(), new LinearLayout.LayoutParams(-1, dp(26)));
        column.addView(buildSearch(), searchParams());

        webRow = new TextView(activity);
        webRow.setTextColor(Ui.ACCENT);
        webRow.setTypeface(Ui.mono());
        webRow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        webRow.setSingleLine(true);
        webRow.setEllipsize(TextUtils.TruncateAt.END);
        webRow.setPadding(dp(32), dp(14), dp(32), dp(6));
        webRow.setVisibility(View.GONE);
        webRow.setOnClickListener(v -> listener.onWebSearch(query()));
        column.addView(webRow, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout gridBox = new FrameLayout(activity);
        grid = new GridView(activity);
        grid.setNumColumns(store.columns());
        grid.setVerticalSpacing(dp(18));
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setVerticalScrollBarEnabled(false);
        grid.setClipToPadding(false);
        grid.setPadding(dp(12), dp(18), dp(50), dp(24));
        adapter = new GridAdapter(activity, shown, icons);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < shown.size()) listener.onLaunch(shown.get(pos));
        });
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < shown.size()) listener.onLongPress(shown.get(pos));
            return true;
        });
        gridBox.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        rail = new GlyphRail(activity);
        rail.setListener((letter, active) -> scrub(letter, active));
        FrameLayout.LayoutParams railParams = new FrameLayout.LayoutParams(dp(56), -1);
        railParams.gravity = Gravity.END;
        railParams.topMargin = dp(10);
        railParams.bottomMargin = dp(10);
        gridBox.addView(rail, railParams);

        bubble = new TextView(activity);
        bubble.setTextColor(Ui.ACCENT);
        bubble.setTypeface(Ui.thin());
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(Ui.glass(activity, 40));
        bubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams bubbleParams = new FrameLayout.LayoutParams(dp(96), dp(96));
        bubbleParams.gravity = Gravity.CENTER;
        gridBox.addView(bubble, bubbleParams);

        column.addView(gridBox, new LinearLayout.LayoutParams(-1, 0, 1f));
        drawer.addView(column, new FrameLayout.LayoutParams(-1, -1));
        drawer.setScrollTarget(grid);
        drawer.setCallback(() -> close(true));
    }

    public View view() { return drawer; }

    public boolean isOpen() { return open; }

    public void setColumns(int columns) { grid.setNumColumns(columns); }

    public void open() {
        if (open) return;
        open = true;
        listener.onOpenChanged(true);
        drawer.animate().cancel();
        drawer.setVisibility(View.VISIBLE);
        drawer.setAlpha(0f);
        drawer.setTranslationY(dp(90));
        drawer.animate().translationY(0f).alpha(1f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        grid.setSelection(0);
        if (store.keyboard()) {
            search.requestFocus();
            InputMethodManager imm =
                    (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(search, 0);
        }
    }

    public void close(boolean animate) {
        if (!open) return;
        open = false;
        hideKeyboard();
        search.setText("");
        search.clearFocus();
        listener.onOpenChanged(false);
        drawer.animate().cancel();
        if (animate) {
            drawer.animate().translationY(drawer.getHeight() * 0.35f).alpha(0f).setDuration(200)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        drawer.setVisibility(View.GONE);
                        drawer.setTranslationY(0f);
                    })
                    .start();
        } else {
            drawer.setVisibility(View.GONE);
            drawer.setTranslationY(0f);
        }
    }

    /** Applies the current query and hidden set, then refreshes rail and web row. */
    public void refilter() {
        String raw = search.getText().toString().trim();
        String q = raw.toLowerCase(Locale.getDefault());
        shown.clear();
        for (AppInfo app : all) {
            if (store.isHidden(app.key)) continue;
            if (SearchRanking.matches(app.lower, q)) shown.add(app);
        }
        if (!q.isEmpty()) {
            Collections.sort(shown, (x, y) -> SearchRanking.compare(q,
                    x.lower, x.label, launches.count(x.key),
                    y.lower, y.label, launches.count(y.key)));
        }
        adapter.notifyDataSetChanged();
        rail.setVisibility(q.isEmpty() ? View.VISIBLE : View.INVISIBLE);
        webRow.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        webRow.setText("› search the web for \"" + raw + "\"");

        for (int i = 0; i < 27; i++) letterFirst[i] = -1;
        for (int i = 0; i < shown.size(); i++) {
            int group = shown.get(i).group();
            if (letterFirst[group] < 0) letterFirst[group] = i;
        }
        boolean[] available = new boolean[27];
        for (int i = 0; i < 27; i++) available[i] = letterFirst[i] >= 0;
        rail.setAvailable(available);
    }

    /** Redraws cells after styled icons change. */
    public void refreshIcons() { adapter.notifyDataSetChanged(); }

    private void scrub(int letter, boolean active) {
        if (!active) {
            bubble.setVisibility(View.GONE);
            return;
        }
        int position = -1;
        for (int i = letter; i < 27 && position < 0; i++) position = letterFirst[i];
        for (int i = letter - 1; i >= 0 && position < 0; i--) position = letterFirst[i];
        if (position >= 0) grid.setSelection(position);
        bubble.setText(rail.glyph(letter));
        bubble.setVisibility(View.VISIBLE);
    }

    private String query() { return search.getText().toString().trim(); }

    private void hideKeyboard() {
        InputMethodManager imm =
                (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private int dp(float value) { return Ui.dp(activity, value); }

    private View handle() {
        FrameLayout box = new FrameLayout(activity);
        View pill = new View(activity);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x55FFFFFF);
        g.setCornerRadius(dp(3));
        pill.setBackground(g);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(38), dp(4));
        lp.gravity = Gravity.CENTER;
        box.addView(pill, lp);
        return box;
    }

    private View buildSearch() {
        search = new EditText(activity);
        search.setHint("search the index");
        search.setHintTextColor(0x80C9CCD6);
        search.setTextColor(Ui.TEXT);
        search.setTypeface(Ui.mono());
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setBackground(Ui.glass(activity, 28));
        search.setPadding(dp(52), dp(13), dp(20), dp(13));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) { refilter(); }
        });
        search.setOnEditorActionListener((v, id, event) -> {
            String q = query();
            if (!shown.isEmpty()) listener.onLaunch(shown.get(0));
            else if (!q.isEmpty()) listener.onWebSearch(q);
            return true;
        });

        FrameLayout box = new FrameLayout(activity);
        box.addView(search, new FrameLayout.LayoutParams(-1, -2));
        ImageView rune = new ImageView(activity);
        rune.setImageDrawable(new RuneDrawable(7, Ui.ACCENT, dp(22)));
        FrameLayout.LayoutParams runeParams = new FrameLayout.LayoutParams(dp(24), dp(24));
        runeParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        runeParams.leftMargin = dp(18);
        box.addView(rune, runeParams);
        return box;
    }

    private LinearLayout.LayoutParams searchParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = dp(16);
        lp.rightMargin = dp(16);
        return lp;
    }
}
