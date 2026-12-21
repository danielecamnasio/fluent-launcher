package com.jasonkung.launcher3;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ActivityNotFoundException;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.graphics.Typeface;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Left-hand widget feed. Widgets are real Android app widgets, stored in insertion order. */
public class FluentWidgetsPage extends ScrollView implements Insettable {
    private static final int HOST_ID = 7001, BIND = 301, CONFIGURE = 302;
    private final Launcher launcher;
    private final AppWidgetManager manager;
    private final AppWidgetHost host;
    private final SharedPreferences prefs;
    private final LinearLayout column, widgets;
    private final TextView greeting;
    private final boolean dark;
    private final int textColor, surface, border;
    private int pending = -1;
    private final ArrayList<Entry> entries = new ArrayList<>();

    private static final class Entry {
        final int id;
        int height;
        Entry(int id, int height) { this.id = id; this.height = height; }
    }

    public FluentWidgetsPage(Launcher launcher) {
        super(launcher);
        this.launcher = launcher;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        textColor = dark ? Color.WHITE : 0xFF20272E;
        surface = dark ? 0xE6202020 : 0xE8EDF5FC;
        border = dark ? 0x50FFFFFF : 0x30000000;
        manager = AppWidgetManager.getInstance(launcher);
        host = new AppWidgetHost(launcher, HOST_ID);
        prefs = launcher.getSharedPreferences("fluent_widget_feed", Activity.MODE_PRIVATE);
        pending = prefs.getInt("pending", -1);
        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        column = new LinearLayout(launcher);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(12), dp(16), dp(28));
        addView(column, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(launcher);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = new LinearLayout(launcher);
        left.setOrientation(LinearLayout.VERTICAL);
        greeting = label("", 17);
        greeting.setTextColor(textColor);
        left.addView(greeting);
        TextClock time = new TextClock(launcher);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextColor(textColor);
        time.setTextSize(52);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        time.setFontFeatureSettings("tnum");
        left.addView(time);
        TextClock date = new TextClock(launcher);
        date.setFormat12Hour("EEEE d MMMM");
        date.setFormat24Hour("EEEE d MMMM");
        date.setTextColor(textColor);
        date.setTextSize(16);
        date.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        left.addView(date);
        header.addView(left, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        android.widget.ImageView profile = new android.widget.ImageView(launcher);
        profile.setImageResource(R.drawable.fluent_ui_person);
        profile.setColorFilter(Color.WHITE);
        profile.setPadding(dp(13), dp(13), dp(13), dp(13));
        profile.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        profile.setBackground(shape(0xB04575B4, 36));
        profile.setContentDescription(getContext().getString(R.string.fluent_account));
        profile.setOnClickListener(v -> openUrl("https://account.microsoft.com/"));
        header.addView(profile, new LinearLayout.LayoutParams(dp(54), dp(54)));
        addRow(column, header, LayoutParams.WRAP_CONTENT, 10);
        refreshGreeting();

        LinearLayout search = new LinearLayout(launcher);
        search.setOrientation(LinearLayout.HORIZONTAL);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setBackground(shape(dark ? 0xFF1C1C1C : surface, 24));
        search.setPadding(dp(14), 0, dp(14), 0);
        ImageView lens = new ImageView(launcher);
        lens.setImageResource(R.drawable.fluent_ui_search);
        lens.setColorFilter(textColor);
        lens.setContentDescription(getContext().getString(R.string.fluent_search_web));
        search.addView(lens, new LinearLayout.LayoutParams(dp(24), dp(24)));
        EditText query = new EditText(launcher);
        query.setSingleLine(true);
        query.setHint(null);
        query.setTextColor(textColor);
        query.setTextSize(16);
        query.setBackgroundColor(Color.TRANSPARENT);
        query.setPadding(dp(10), 0, dp(8), 0);
        query.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        query.setContentDescription(getContext().getString(R.string.fluent_search_web));
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                String q = query.getText().toString().trim();
                if (!q.isEmpty()) openUrl("https://www.bing.com/search?q=" + Uri.encode(q));
                query.clearFocus();
                return true;
            }
            return false;
        });
        search.addView(query, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        ImageView bing = new ImageView(launcher);
        bing.setImageResource(R.drawable.fluent_bing);
        bing.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        bing.setPadding(dp(6), dp(6), dp(6), dp(6));
        bing.setContentDescription("Bing");
        bing.setOnClickListener(v -> {
            String q = query.getText().toString().trim();
            openUrl(q.isEmpty() ? "https://www.bing.com/" : "https://www.bing.com/search?q=" + Uri.encode(q));
        });
        search.addView(bing, new LinearLayout.LayoutParams(dp(40), LayoutParams.MATCH_PARENT));
        FrameLayout searchWrap = new FrameLayout(launcher);
        searchWrap.addView(search, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        View underline = new View(launcher);
        underline.setBackgroundColor(dark ? 0xFF4CC2FF : 0xFF0067C0);
        FrameLayout.LayoutParams ulp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(2), Gravity.BOTTOM);
        ulp.leftMargin = dp(18); ulp.rightMargin = dp(18);
        searchWrap.addView(underline, ulp);
        addRow(column, searchWrap, dp(42), 10);

        widgets = new LinearLayout(launcher);
        widgets.setOrientation(LinearLayout.VERTICAL);
        column.addView(widgets, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LinearLayout add = new LinearLayout(launcher);
        add.setGravity(Gravity.CENTER);
        ImageView plus = new ImageView(launcher);
        plus.setImageResource(R.drawable.fluent_ui_add);
        plus.setColorFilter(Color.WHITE);
        add.addView(plus, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView addLabel = label(getContext().getString(R.string.fluent_add_widget), 17);
        addLabel.setTextColor(Color.WHITE);
        addLabel.setPadding(dp(8), 0, 0, 0);
        add.addView(addLabel);
        add.setBackground(shape(0xFF0067C0, 24));
        add.setPadding(dp(20), 0, dp(20), 0);
        add.setOnClickListener(v -> chooseWidget());
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, dp(44));
        addLp.gravity = Gravity.CENTER_HORIZONTAL;
        addLp.bottomMargin = dp(12);
        column.addView(add, addLp);
        restore();
        renderWidgets();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView label(String value, int size) {
        TextView text = new TextView(launcher);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(textColor);
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        return text;
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        if (color == surface) {
            d.setOrientation(GradientDrawable.Orientation.TL_BR);
            d.setColors(new int[] {dark ? 0xE62C2C2C : 0xF5F5FAFF, surface});
        }
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), border);
        return d;
    }
    private void addRow(LinearLayout parent, View view, int height, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, height);
        lp.bottomMargin = dp(margin);
        parent.addView(view, lp);
    }

    @Override public void setInsets(Rect insets) {
        setPadding(0, insets.top, 0, insets.bottom);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        try { host.startListening(); } catch (RuntimeException ignored) {}
    }
    @Override protected void onDetachedFromWindow() {
        try { host.stopListening(); } catch (RuntimeException ignored) {}
        super.onDetachedFromWindow();
    }
    public void refreshGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greeting.setText(hour < 12 ? R.string.fluent_morning : hour < 18 ? R.string.fluent_afternoon : R.string.fluent_evening);
    }
    private void openUrl(String url) {
        try { launcher.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (ActivityNotFoundException e) { Toast.makeText(launcher, R.string.fluent_no_browser, Toast.LENGTH_SHORT).show(); }
    }
    private void restore() {
        try {
            JSONArray a = new JSONArray(prefs.getString("entries", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                int id = o.getInt("id");
                if (manager.getAppWidgetInfo(id) != null) entries.add(new Entry(id, o.getInt("height")));
            }
        } catch (Exception ignored) {}
    }
    private void persist() {
        JSONArray a = new JSONArray();
        for (Entry entry : entries) {
            JSONObject o = new JSONObject();
            try { o.put("id", entry.id); o.put("height", entry.height); a.put(o); }
            catch (Exception ignored) {}
        }
        prefs.edit().putString("entries", a.toString()).putInt("pending", pending).apply();
    }

    private void renderWidgets() {
        widgets.removeAllViews();
        for (Entry entry : entries) {
            AppWidgetProviderInfo info = manager.getAppWidgetInfo(entry.id);
            if (info == null) continue;
            try {
                AppWidgetHostView widget = host.createView(launcher, entry.id, info);
                FrameLayout frame = new FrameLayout(launcher);
                frame.addView(widget, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
                // The small menu remains accessible even when a provider consumes long presses.
                ImageView menu = new ImageView(launcher);
                menu.setImageResource(R.drawable.fluent_ui_more);
                menu.setColorFilter(Color.WHITE);
                menu.setPadding(dp(5), dp(5), dp(5), dp(5));
                menu.setBackground(shape(0xB02B3544, 18));
                menu.setContentDescription(getContext().getString(R.string.fluent_edit_widget));
                menu.setOnClickListener(v -> editWidget(entry, info));
                FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP | Gravity.END);
                frame.addView(menu, mp);
                widget.setPadding(0, 0, 0, 0);
                widget.setOnLongClickListener(v -> { editWidget(entry, info); return true; });
                addRow(widgets, frame, dp(entry.height), 10);
                frame.post(() -> {
                    int width = Math.max(1, Math.round(frame.getWidth() / getResources().getDisplayMetrics().density));
                    widget.updateAppWidgetSize(new Bundle(), width, entry.height, width, entry.height);
                });
            } catch (RuntimeException ignored) {}
        }
    }

    private void chooseWidget() {
        List<AppWidgetProviderInfo> providers = new ArrayList<>(manager.getInstalledProviders());
        Collections.sort(providers, (a, b) -> a.loadLabel(launcher.getPackageManager()).compareToIgnoreCase(b.loadLabel(launcher.getPackageManager())));
        if (providers.isEmpty()) { Toast.makeText(launcher, R.string.fluent_no_widgets, Toast.LENGTH_SHORT).show(); return; }
        CharSequence[] labels = new CharSequence[providers.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = providers.get(i).loadLabel(launcher.getPackageManager());
        new AlertDialog.Builder(launcher).setTitle(R.string.fluent_add_widget)
                .setItems(labels, (dialog, index) -> addProvider(providers.get(index)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }
    private void addProvider(AppWidgetProviderInfo info) {
        if (pending != -1) { host.deleteAppWidgetId(pending); pending = -1; }
        pending = host.allocateAppWidgetId();
        persist();
        try {
            if (manager.bindAppWidgetIdIfAllowed(pending, info.provider)) {
                configureOrAdd();
            } else {
                Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
                launcher.startActivityForResult(intent, BIND);
            }
        } catch (RuntimeException e) { cancelPending(); }
    }
    private void configureOrAdd() {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(pending);
        if (info == null) { cancelPending(); return; }
        if (info.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(launcher, pending, 0, CONFIGURE, null);
                return;
            } catch (RuntimeException e) { cancelPending(); return; }
        }
        finishAdd();
    }
    private void finishAdd() {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(pending);
        if (info == null) { cancelPending(); return; }
        int min = Math.max(80, (int) Math.ceil(info.minHeight / getResources().getDisplayMetrics().density));
        entries.add(new Entry(pending, Math.max(min, 120)));
        pending = -1;
        persist();
        renderWidgets();
        post(() -> fullScroll(FOCUS_DOWN));
    }
    private void cancelPending() {
        if (pending != -1) host.deleteAppWidgetId(pending);
        pending = -1;
        persist();
    }
    public boolean handleResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != BIND && requestCode != CONFIGURE) return false;
        if (resultCode != Activity.RESULT_OK || pending == -1) { cancelPending(); return true; }
        if (requestCode == BIND) configureOrAdd(); else finishAdd();
        return true;
    }
    private void editWidget(Entry entry, AppWidgetProviderInfo info) {
        String[] options = {getContext().getString(R.string.fluent_taller), getContext().getString(R.string.fluent_shorter), getContext().getString(R.string.fluent_remove)};
        new AlertDialog.Builder(launcher)
                .setTitle(info.loadLabel(launcher.getPackageManager()))
                .setItems(options, (d, index) -> {
                    int min = Math.max(64, (int) Math.ceil(Math.max(info.minResizeHeight, 1) / getResources().getDisplayMetrics().density));
                    if (index == 0) entry.height = Math.min(800, entry.height + 48);
                    else if (index == 1) entry.height = Math.max(min, entry.height - 48);
                    else { entries.remove(entry); host.deleteAppWidgetId(entry.id); }
                    persist();
                    renderWidgets();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }
}
