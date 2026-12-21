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
    private TextView weatherCity, weatherTemp, weatherDesc;
    private ImageView weatherIcon;
    private LinearLayout weatherCard, weatherForecast;
    private Runnable onSettingsClick;
    private android.widget.ImageView profileView;
    private static final int PROFILE_PICK = 402;
    public void refreshProfile() {
        if (profileView == null) return;
        java.io.File f = new java.io.File(launcher.getFilesDir(), "profile_avatar.png");
        if (f.exists()) {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(f.getPath());
            if (bmp != null) {
                profileView.setImageBitmap(bmp);
                profileView.setColorFilter(null);
                profileView.setPadding(0, 0, 0, 0);
                profileView.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                profileView.setBackground(null);
                profileView.setClipToOutline(true);
                profileView.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(android.view.View view,
                            android.graphics.Outline outline) {
                        outline.setOval(0, 0, view.getWidth(), view.getHeight());
                    }
                });
                return;
            }
        }
        profileView.setImageResource(R.drawable.fluent_ui_person);
        profileView.setColorFilter(Color.WHITE);
        profileView.setPadding(dp(13), dp(13), dp(13), dp(13));
        profileView.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        profileView.setBackground(shape(0xB04575B4, 36));
    }
    public void setOnSettingsClick(Runnable r) { onSettingsClick = r; }
    public void refreshWeatherVisibility() {
        boolean show = launcher.getSharedPreferences("fluent_settings",
                android.content.Context.MODE_PRIVATE).getBoolean("show_weather", true);
        if (weatherCard != null) weatherCard.setVisibility(show ? VISIBLE : GONE);
    }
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
        TextClock time = new TextClock(launcher);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextColor(textColor);
        time.setTextSize(52);
        time.setTypeface(getResources().getFont(R.font.selawik));
        time.setFontFeatureSettings("tnum");
        TextClock date = new TextClock(launcher);
        date.setFormat12Hour("EEEE d MMMM");
        date.setFormat24Hour("EEEE d MMMM");
        date.setTextColor(textColor);
        date.setTextSize(16);
        date.setTypeface(getResources().getFont(R.font.selawik));
        left.addView(date);
        left.addView(time);
        header.addView(left, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        profileView = new android.widget.ImageView(launcher);
        profileView.setContentDescription(getContext().getString(R.string.fluent_account));
        profileView.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.setType("image/*");
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            launcher.startActivityForResult(pick, PROFILE_PICK);
        });
        refreshProfile();
        android.widget.ImageView profile = profileView;
        header.addView(profile, new LinearLayout.LayoutParams(dp(54), dp(54)));
        addRow(column, header, LayoutParams.WRAP_CONTENT, 10);
        refreshGreeting();

        LinearLayout search = new LinearLayout(launcher);
        search.setOrientation(LinearLayout.HORIZONTAL);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setBackground(shape(dark ? 0xFF333333 : surface, 24));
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
        query.setTypeface(getResources().getFont(R.font.selawik));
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
        LinearLayout searchRow = new LinearLayout(launcher);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.addView(search, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        ImageView more = new ImageView(launcher);
        more.setImageResource(R.drawable.fluent_ui_more);
        more.setColorFilter(textColor);
        more.setRotation(90);
        more.setPadding(dp(6), dp(6), dp(6), dp(6));
        more.setContentDescription("Impostazioni");
        more.setOnClickListener(v -> { if (onSettingsClick != null) onSettingsClick.run(); });
        searchRow.addView(more, new LinearLayout.LayoutParams(dp(36), dp(42)));
        addRow(column, searchRow, dp(42), 10);

        // Fixed 4x2 weather widget, first in the feed, MSN style.
        LinearLayout weather = new LinearLayout(launcher);
        weather.setOrientation(LinearLayout.VERTICAL);
        weather.setPadding(dp(18), dp(14), dp(18), dp(14));
        weatherCard = weather;
        weather.setElevation(0);
        weather.setStateListAnimator(null);
        weather.setBackground(skyBackground(1));
        weatherCity = label(getContext().getString(R.string.fluent_weather), 15);
        weatherCity.setTextColor(Color.WHITE);
        weather.addView(weatherCity);
        LinearLayout weatherRow = new LinearLayout(launcher);
        weatherRow.setOrientation(LinearLayout.HORIZONTAL);
        weatherRow.setGravity(Gravity.CENTER_VERTICAL);
        weatherTemp = label("--°", 56);
        weatherTemp.setTextColor(Color.WHITE);
        weatherRow.addView(weatherTemp);
        LinearLayout weatherSide = new LinearLayout(launcher);
        weatherSide.setOrientation(LinearLayout.VERTICAL);
        weatherSide.setPadding(dp(14), 0, 0, 0);
        weatherIcon = new ImageView(launcher);
        weatherIcon.setImageResource(R.drawable.fluent_weather_partly);
        weatherSide.addView(weatherIcon, new LinearLayout.LayoutParams(dp(44), dp(44)));
        weatherDesc = label("", 16);
        weatherDesc.setTextColor(Color.WHITE);
        weatherSide.addView(weatherDesc);
        weatherRow.addView(weatherSide);
        weather.addView(weatherRow);
        weatherForecast = new LinearLayout(launcher);
        weatherForecast.setOrientation(LinearLayout.HORIZONTAL);
        weather.addView(weatherForecast, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        weather.setOnClickListener(v -> {
            if (launcher.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                launcher.requestPermissions(new String[]{
                        android.Manifest.permission.ACCESS_COARSE_LOCATION}, 401);
            } else {
                loadWeather();
                openUrl("https://www.msn.com/it-it/meteo");
            }
        });
        addRow(column, weather, dp(196), 10);
        refreshWeatherVisibility();
        loadWeather();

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
        add.setElevation(0);
        add.setStateListAnimator(null);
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
        text.setTypeface(getResources().getFont(R.font.selawik));
        return text;
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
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
                widget.setPadding(0, 0, 0, 0);
                widget.setOnLongClickListener(v -> { editWidget(entry, info, widget); return true; });
                TextView handle = label("↕", 16);
                handle.setTextColor(Color.WHITE);
                handle.setGravity(Gravity.CENTER);
                handle.setBackground(shape(0xCC0067C0, 16));
                handle.setOnClickListener(v -> editWidget(entry, info, handle));
                FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(dp(36), dp(32));
                hlp.gravity = Gravity.BOTTOM | Gravity.END;
                hlp.setMargins(0, 0, dp(8), dp(8));
                frame.addView(handle, hlp);
                addRow(widgets, frame, dp(entry.height), 10);
                frame.post(() -> {
                    int width = Math.max(1, Math.round(frame.getWidth() / getResources().getDisplayMetrics().density));
                    widget.updateAppWidgetSize(new Bundle(), width, entry.height, width, entry.height);
                });
            } catch (RuntimeException ignored) {}
        }
    }

    private void loadWeather() {
        new Thread(() -> {
            try {
                double lat = 45.4642, lon = 9.19; // fallback: Milano
                String city = "Milano";
                try {
                    android.location.LocationManager lm = (android.location.LocationManager)
                            launcher.getSystemService(android.content.Context.LOCATION_SERVICE);
                    if (launcher.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        android.location.Location loc = lm.getLastKnownLocation(
                                android.location.LocationManager.NETWORK_PROVIDER);
                        if (loc == null) loc = lm.getLastKnownLocation(
                                android.location.LocationManager.GPS_PROVIDER);
                        if (loc == null) loc = lm.getLastKnownLocation(
                                android.location.LocationManager.FUSED_PROVIDER);
                        if (loc == null) {
                            final android.location.Location[] holder =
                                    new android.location.Location[1];
                            final java.util.concurrent.CountDownLatch latch =
                                    new java.util.concurrent.CountDownLatch(1);
                            try {
                                lm.getCurrentLocation(
                                        android.location.LocationManager.NETWORK_PROVIDER,
                                        null, launcher.getMainExecutor(), l -> {
                                            holder[0] = l; latch.countDown();
                                        });
                                latch.await(8, java.util.concurrent.TimeUnit.SECONDS);
                                loc = holder[0];
                            } catch (Exception ignored2) {}
                        }
                        if (loc != null) {
                            lat = loc.getLatitude(); lon = loc.getLongitude();
                            java.util.List<android.location.Address> a = new android.location.Geocoder(
                                    launcher, java.util.Locale.getDefault())
                                    .getFromLocation(lat, lon, 1);
                            if (a != null && !a.isEmpty() && a.get(0).getLocality() != null)
                                city = a.get(0).getLocality();
                        }
                    }
                    // No permission prompt at startup: fallback city until granted.
                } catch (Exception ignored) {}
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat
                        + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code"
                        + "&daily=temperature_2m_max,temperature_2m_min,weather_code"
                        + "&timezone=auto&forecast_days=4";
                java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                        new java.net.URL(url).openConnection();
                c.setConnectTimeout(6000); c.setReadTimeout(6000);
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(c.getInputStream()))) {
                    String line; while ((line = r.readLine()) != null) sb.append(line);
                }
                JSONObject root = new JSONObject(sb.toString());
                JSONObject cur = root.getJSONObject("current");
                JSONObject daily = root.getJSONObject("daily");
                int temp = (int) Math.round(cur.getDouble("temperature_2m"));
                int code = cur.getInt("weather_code");
                String desc = weatherText(code);
                int iconRes = weatherIconRes(code);
                String[] names = new String[4];
                names[0] = "Oggi";
                names[1] = "Domani";
                java.text.SimpleDateFormat dayFmt =
                        new java.text.SimpleDateFormat("EEE", java.util.Locale.ITALIAN);
                for (int i = 2; i < 4; i++) {
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.add(java.util.Calendar.DAY_OF_YEAR, i);
                    String d = dayFmt.format(cal.getTime()).replace(".", "");
                    names[i] = d.substring(0, 1).toUpperCase() + d.substring(1);
                }
                int[] colIcons = new int[4];
                String[] cols = new String[4];
                for (int i = 0; i < 4; i++) {
                    colIcons[i] = weatherIconRes(daily.getJSONArray("weather_code").getInt(i));
                    cols[i] = names[i] + "\n"
                        + (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(i))
                        + "° / "
                        + (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(i))
                        + "°";
                }
                String cityF = city;
                post(() -> {
                    weatherCity.setText(cityF);
                    weatherTemp.setText(temp + "°");
                    weatherDesc.setText(desc);
                    weatherIcon.setImageResource(iconRes);
                    weatherCard.setBackground(skyBackground(code));
                    weatherForecast.removeAllViews();
                    for (int i = 0; i < 4; i++) {
                        LinearLayout colView = new LinearLayout(launcher);
                        colView.setOrientation(LinearLayout.VERTICAL);
                        colView.setGravity(Gravity.CENTER_HORIZONTAL);
                        String[] parts = cols[i].split("\n");
                        TextView day = label(parts[0], 14);
                        day.setTextColor(Color.WHITE);
                        day.setGravity(Gravity.CENTER);
                        colView.addView(day);
                        ImageView iv = new ImageView(launcher);
                        iv.setImageResource(colIcons[i]);
                        colView.addView(iv, new LinearLayout.LayoutParams(dp(28), dp(28)));
                        TextView temps = label(parts[1], 14);
                        temps.setTextColor(Color.WHITE);
                        temps.setGravity(Gravity.CENTER);
                        colView.addView(temps);
                        weatherForecast.addView(colView, new LinearLayout.LayoutParams(
                                0, LayoutParams.WRAP_CONTENT, 1));
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }
    private int weatherIconRes(int code) {
        if (code == 0) return R.drawable.fluent_weather_sun;
        if (code <= 2) return R.drawable.fluent_weather_partly;
        if (code == 3) return R.drawable.fluent_weather_cloud;
        if (code == 45 || code == 48) return R.drawable.fluent_weather_fog;
        if (code >= 51 && code <= 67) return R.drawable.fluent_weather_rain;
        if (code >= 71 && code <= 77) return R.drawable.fluent_weather_snow;
        if (code >= 80 && code <= 82) return R.drawable.fluent_weather_rain;
        if (code >= 95) return R.drawable.fluent_weather_storm;
        return R.drawable.fluent_weather_partly;
    }
    private GradientDrawable skyBackground(int code) {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        int top, bottom;
        boolean rainy = code >= 51;
        if (hour < 6 || hour >= 21) { top = 0xFF0B1D3A; bottom = 0xFF1D3A5F; }
        else if (hour < 9) { top = 0xFF3A6EA5; bottom = 0xFFF2A65A; }
        else if (hour < 17) { top = 0xFF2E7FC2; bottom = 0xFF7FC4E8; }
        else { top = 0xFF2C4A7C; bottom = 0xFFE8834F; }
        if (rainy) { top = 0xFF3C4A57; bottom = 0xFF5E7183; }
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(dp(16));
        return d;
    }
    private String weatherText(int code) {
        if (code == 0) return "Sereno";
        if (code <= 2) return "Poco nuvoloso";
        if (code == 3) return "Nuvoloso";
        if (code == 45 || code == 48) return "Nebbia";
        if (code >= 51 && code <= 57) return "Pioviggine";
        if (code >= 61 && code <= 67) return "Pioggia";
        if (code >= 71 && code <= 77) return "Neve";
        if (code >= 80 && code <= 82) return "Rovesci";
        if (code >= 95) return "Temporale";
        return "";
    }
    private void chooseWidget() {
        List<AppWidgetProviderInfo> providers = new ArrayList<>(manager.getInstalledProviders());
        if (providers.isEmpty()) { Toast.makeText(launcher, R.string.fluent_no_widgets, Toast.LENGTH_SHORT).show(); return; }
        // Group widgets by app, full-page picker with previews.
        java.util.TreeMap<String, List<AppWidgetProviderInfo>> groups = new java.util.TreeMap<>(
                String.CASE_INSENSITIVE_ORDER);
        for (AppWidgetProviderInfo info : providers) {
            String app;
            try {
                app = launcher.getPackageManager()
                        .getApplicationLabel(launcher.getPackageManager()
                                .getApplicationInfo(info.provider.getPackageName(), 0)).toString();
            } catch (Exception e) { app = info.provider.getPackageName(); }
            groups.computeIfAbsent(app, k -> new ArrayList<>()).add(info);
        }
        ScrollView pickerScroll = new ScrollView(launcher);
        pickerScroll.setBackgroundColor(dark ? 0xFF191919 : 0xFFF3F3F3);
        LinearLayout picker = new LinearLayout(launcher);
        picker.setOrientation(LinearLayout.VERTICAL);
        picker.setPadding(dp(16), dp(64), dp(16), dp(28));
        TextView title = label(getContext().getString(R.string.fluent_add_widget), 24);
        picker.addView(title);
        final AlertDialog[] holder = new AlertDialog[1];
        for (java.util.Map.Entry<String, List<AppWidgetProviderInfo>> group : groups.entrySet()) {
            TextView header = label(group.getKey(), 17);
            header.setPadding(0, dp(18), 0, dp(8));
            picker.addView(header);
            android.widget.HorizontalScrollView rowScroll =
                    new android.widget.HorizontalScrollView(launcher);
            rowScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(launcher);
            row.setOrientation(LinearLayout.HORIZONTAL);
            rowScroll.addView(row);
            picker.addView(rowScroll);
            for (AppWidgetProviderInfo info : group.getValue()) {
                LinearLayout card = new LinearLayout(launcher);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));
                card.setBackground(shape(surface, 16));
                ImageView preview = new ImageView(launcher);
                preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                android.graphics.drawable.Drawable img = null;
                try { img = info.loadPreviewImage(launcher, 0); } catch (Exception ignored) {}
                if (img == null) {
                    try { img = info.loadIcon(launcher, 0); } catch (Exception ignored) {}
                }
                if (img != null) preview.setImageDrawable(img);
                card.addView(preview, new LinearLayout.LayoutParams(
                        LayoutParams.MATCH_PARENT, dp(100)));
                TextView name = label(info.loadLabel(launcher.getPackageManager()).toString(), 15);
                name.setPadding(0, dp(8), 0, 0);
                card.addView(name);
                card.setOnClickListener(v -> {
                    if (holder[0] != null) holder[0].dismiss();
                    addProvider(info);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        dp(160), LayoutParams.WRAP_CONTENT);
                lp.rightMargin = dp(10);
                row.addView(card, lp);
            }
        }
        pickerScroll.addView(picker);
        AlertDialog dialog = new AlertDialog.Builder(launcher,
                android.R.style.Theme_Material_NoActionBar)
                .setView(pickerScroll).create();
        holder[0] = dialog;
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.fluent_dialog_bg);
        }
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
        int def = Math.max(min, 120);
        if (android.os.Build.VERSION.SDK_INT >= 31 && info.targetCellHeight > 0) {
            def = Math.max(min, info.targetCellHeight * 80);
        }
        entries.add(new Entry(pending, def));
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
        if (requestCode == PROFILE_PICK) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                try (java.io.InputStream in = launcher.getContentResolver()
                        .openInputStream(data.getData());
                     java.io.FileOutputStream out = new java.io.FileOutputStream(
                        new java.io.File(launcher.getFilesDir(), "profile_avatar.png"))) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                } catch (Exception ignored) {}
                refreshProfile();
            }
            return true;
        }
        if (requestCode != BIND && requestCode != CONFIGURE) return false;
        if (resultCode != Activity.RESULT_OK || pending == -1) { cancelPending(); return true; }
        if (requestCode == BIND) configureOrAdd(); else finishAdd();
        return true;
    }
    private void editWidget(Entry entry, AppWidgetProviderInfo info, View anchor) {
        int min = Math.max(64, (int) Math.ceil(Math.max(info.minResizeHeight, 1)
                / getResources().getDisplayMetrics().density));
        java.util.List<FluentAppMenu.Action> actions = new java.util.ArrayList<>();
        actions.add(new FluentAppMenu.Action(
                getContext().getString(R.string.fluent_taller), R.drawable.fluent_ui_add, () -> {
            entry.height = Math.min(800, entry.height + 48);
            persist(); renderWidgets();
        }));
        actions.add(new FluentAppMenu.Action(
                getContext().getString(R.string.fluent_shorter), R.drawable.fluent_ui_dismiss, () -> {
            entry.height = Math.max(min, entry.height - 48);
            persist(); renderWidgets();
        }));
        actions.add(new FluentAppMenu.Action(
                getContext().getString(R.string.fluent_remove), R.drawable.fluent_ui_delete, () -> {
            entries.remove(entry); host.deleteAppWidgetId(entry.id);
            persist(); renderWidgets();
        }));
        android.graphics.Bitmap bmp = null;
        try {
            android.graphics.drawable.Drawable d = info.loadIcon(launcher, 0);
            if (d instanceof android.graphics.drawable.BitmapDrawable) {
                bmp = ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
            }
        } catch (Exception ignored) {}
        FluentAppMenu.show(launcher, anchor,
                String.valueOf(info.loadLabel(launcher.getPackageManager())), bmp,
                info.provider.getPackageName(), actions, true);
    }
}
