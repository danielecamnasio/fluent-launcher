package com.jasonkung.launcher3;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

/** One left-hand feed, with a persistent two-tab bar and a lazily loaded official news page. */
public final class FluentFeedPage extends LinearLayout implements Insettable {
    private final Launcher launcher;
    private final FluentWidgetsPage overview;
    private final FrameLayout newsPanel;
    private final LinearLayout settingsPanel;
    private LinearLayout homeRow;
    private LinearLayout weatherRowRef;
    private final java.util.List<View> categoryRows = new java.util.ArrayList<>();
    private TextView settingsTitle;
    private final LinearLayout overviewTab, newsTab;
    private final LinearLayout bar;
    private final boolean dark;
    private final int foreground, accent;
    private WebView web;
    private boolean showingNews;
    private boolean failed;
    private String newsUrl;

    public FluentFeedPage(Launcher launcher) {
        super(launcher);
        this.launcher = launcher;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        foreground = dark ? 0xFFFFFFFF : 0xFF202C3A;
        accent = dark ? 0xFF4CC2FF : 0xFF0067C0;
        newsUrl = Locale.getDefault().getLanguage().equals("it")
                ? "https://www.msn.com/it-it" : "https://www.msn.com/";
        // MSN theme follows the launcher theme.
        newsUrl = newsUrl + (dark ? "?ocid=msedgntphdr&cvid=dark" : "");
        setOrientation(VERTICAL);
        setBackground(material(false, false, 0));
        setClipToPadding(true);

        FrameLayout content = new FrameLayout(launcher);
        addView(content, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        overview = new FluentWidgetsPage(launcher);
        overview.setOnSettingsClick(this::showSettings);
        content.addView(overview, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        newsPanel = new FrameLayout(launcher);
        newsPanel.setVisibility(GONE);
        content.addView(newsPanel, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        settingsPanel = buildSettingsPanel();
        android.widget.ScrollView settingsScroll = new android.widget.ScrollView(launcher);
        settingsScroll.addView(settingsPanel);
        settingsScroll.setVisibility(GONE);
        settingsPanel.setTag(settingsScroll);
        content.addView(settingsScroll, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        bar = new LinearLayout(launcher);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.setBackground(material(true, false, 0));
        overviewTab = makeTab(R.drawable.fluent_ui_overview, R.string.fluent_tab_overview, 0);
        newsTab = makeTab(R.drawable.fluent_ui_news, R.string.fluent_tab_news, 1);
        bar.addView(overviewTab, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        bar.addView(newsTab, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(68));
        bp.setMargins(0, dp(4), 0, 0);
        addView(bar, bp);
        updateTab(overviewTab, true);
        updateTab(newsTab, false);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private GradientDrawable material(boolean acrylic, boolean selected, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                selected ? (dark ? new int[]{0xFF202020, 0xFF202020} : new int[]{0xFFF8FBFF, 0xE2D9ECFA})
                : acrylic ? (dark ? new int[]{0xFF2C2C2C, 0xFF2C2C2C} : new int[]{0xF5FAFDFF, 0xE9DFECF9})
                : (dark ? new int[]{0xCC191919, 0xCC191919} : new int[]{0xB3EAF3FA, 0xCCF5F7FA}));
        d.setCornerRadius(dp(radius));
        // The bottom strip is not boxed: no outline around it.
        return d;
    }
    private LinearLayout makeTab(int glyph, int label, int tabIndex) {
        LinearLayout tab = new LinearLayout(launcher);
        tab.setOrientation(VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setContentDescription(getResources().getString(label));
        tab.setFocusable(true);
        ImageView icon = new ImageView(launcher);
        icon.setImageResource(glyph);
        tab.addView(icon, new LinearLayout.LayoutParams(dp(23), dp(23)));
        TextView text = new TextView(launcher);
        text.setText(label);
        text.setTextSize(12);
        text.setTypeface(getResources().getFont(R.font.selawik));
        text.setGravity(Gravity.CENTER);
        tab.addView(text);
        View indicator = new View(launcher);
        indicator.setBackgroundColor(accent);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(36), dp(3));
        ip.topMargin = dp(4);
        tab.addView(indicator, ip);
        tab.setOnClickListener(v -> { if (tabIndex == 1) showNews(); else if (tabIndex == 2) showSettings(); else showOverview(); });
        return tab;
    }
    private void updateTab(LinearLayout tab, boolean active) {
        tab.setSelected(active);
        tab.setBackground(null);
        tab.getChildAt(2).setVisibility(active ? VISIBLE : INVISIBLE);
        ((ImageView)tab.getChildAt(0)).setColorFilter(active ? accent : foreground);
        ((TextView)tab.getChildAt(1)).setTextColor(active ? accent : foreground);
    }

    private LinearLayout buildSettingsPanel() {
        android.app.UiModeManager ui = (android.app.UiModeManager)
                launcher.getSystemService(android.content.Context.UI_MODE_SERVICE);
        if (ui != null) ui.setApplicationNightMode(
                android.app.UiModeManager.MODE_NIGHT_AUTO);
        LinearLayout panel = new LinearLayout(launcher);
        panel.setOrientation(VERTICAL);
        panel.setPadding(dp(20), dp(24), dp(20), dp(20));
        TextView title = new TextView(launcher);
        settingsTitle = title;
        title.setText(R.string.fluent_tab_settings);
        title.setTextSize(28);
        title.setTextColor(foreground);
        title.setTypeface(getResources().getFont(R.font.selawik));
        panel.addView(title);
        homeRow = new LinearLayout(launcher);
        homeRow.setOrientation(HORIZONTAL);
        homeRow.setGravity(Gravity.CENTER_VERTICAL);
        homeRow.setPadding(dp(16), dp(14), dp(16), dp(14));
        homeRow.setBackground(material(true, false, 12));
        TextView homeLabel = new TextView(launcher);
        homeLabel.setText("Launcher predefinito");
        homeLabel.setTextSize(17);
        homeLabel.setTextColor(foreground);
        homeLabel.setTypeface(getResources().getFont(R.font.selawik));
        homeRow.addView(homeLabel,
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView homeAction = new TextView(launcher);
        homeAction.setText("Imposta");
        homeAction.setTextSize(15);
        homeAction.setTextColor(0xFFFFFFFF);
        homeAction.setGravity(Gravity.CENTER);
        homeAction.setTypeface(getResources().getFont(R.font.selawik));
        homeAction.setPadding(dp(18), dp(8), dp(18), dp(8));
        android.graphics.drawable.GradientDrawable pill =
                new android.graphics.drawable.GradientDrawable();
        pill.setColor(0xFF0067C0);
        pill.setCornerRadius(dp(20));
        homeAction.setBackground(pill);
        homeAction.setOnClickListener(v -> requestDefaultHome());
        homeRow.addView(homeAction);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(12);
        panel.addView(homeRow, hlp);
        String[][] categories = {
            {"Home", "⌂", "#F7630C", ""},
            {"Sistema", "▭", "#4CC2FF", android.provider.Settings.ACTION_SETTINGS},
            {"Bluetooth e dispositivi", "ᛒ", "#4CC2FF", android.provider.Settings.ACTION_BLUETOOTH_SETTINGS},
            {"Rete e Internet", "≋", "#4CC2FF", android.provider.Settings.ACTION_WIRELESS_SETTINGS},
            {"Personalizzazione", "✎", "#FFB900", android.provider.Settings.ACTION_DISPLAY_SETTINGS},
            {"App", "▦", "#A0A0A0", android.provider.Settings.ACTION_APPLICATION_SETTINGS},
            {"Account", "●", "#00B7C3", android.provider.Settings.ACTION_SYNC_SETTINGS},
            {"Data/ora e lingua", "◷", "#4CC2FF", android.provider.Settings.ACTION_DATE_SETTINGS},
            {"Launcher", "▦", "#4CC2FF", ""},
            {"Accessibilità", "♿", "#4CC2FF", android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS},
            {"Privacy e sicurezza", "⛨", "#A0A0A0", android.provider.Settings.ACTION_PRIVACY_SETTINGS},
            {"Aggiornamenti", "⟳", "#4CC2FF", "android.settings.SYSTEM_UPDATE_SETTINGS"},
        };
        for (int i = 0; i < categories.length; i++) {
            final String[] cat = categories[i];
            LinearLayout catRow = new LinearLayout(launcher);
            catRow.setOrientation(HORIZONTAL);
            catRow.setGravity(Gravity.CENTER_VERTICAL);
            catRow.setPadding(dp(12), dp(10), dp(12), dp(10));
            if (i == 0) {
                GradientDrawable sel = new GradientDrawable();
                sel.setColor(dark ? 0xFF2C2C2C : 0xFFE8E8E8);
                sel.setCornerRadius(dp(8));
                catRow.setBackground(sel);
            }
            View accentBar = new View(launcher);
            if (i == 0) accentBar.setBackgroundColor(accent);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(3), dp(20));
            alp.rightMargin = dp(10);
            catRow.addView(accentBar, alp);
            categoryRows.add(catRow);
            android.widget.ImageView glyph = new android.widget.ImageView(launcher);
            int[] catIcons = {R.drawable.fluent_set_home, R.drawable.fluent_set_system,
                    R.drawable.fluent_set_bluetooth, R.drawable.fluent_set_wifi,
                    R.drawable.fluent_set_personal,
                    R.drawable.fluent_set_apps,
                    R.drawable.fluent_set_account, R.drawable.fluent_set_clock,
                    R.drawable.fluent_set_launcher, R.drawable.fluent_set_access,
                    R.drawable.fluent_set_privacy, R.drawable.fluent_set_update};
            glyph.setImageResource(catIcons[i]);
            catRow.addView(glyph, new LinearLayout.LayoutParams(dp(28), dp(28)));
            TextView catLabel = new TextView(launcher);
            catLabel.setText(cat[0]);
            catLabel.setTextSize(17);
            catLabel.setTextColor(foreground);
            catLabel.setTypeface(getResources().getFont(R.font.selawik));
            catLabel.setPadding(dp(12), 0, 0, 0);
            catRow.addView(catLabel);
            final int catIndex = i;
            java.util.function.Consumer<View> selectCat = v -> {
                for (int j = 0; j < categoryRows.size(); j++) {
                    View r = categoryRows.get(j);
                    if (j == catIndex) {
                        GradientDrawable sel = new GradientDrawable();
                        sel.setColor(dark ? 0xFF2C2C2C : 0xFFE8E8E8);
                        sel.setCornerRadius(dp(8));
                        r.setBackground(sel);
                        ((LinearLayout) r).getChildAt(0).setBackgroundColor(accent);
                    } else {
                        r.setBackground(null);
                        ((LinearLayout) r).getChildAt(0).setBackgroundColor(0);
                    }
                }
            };
            if ("Launcher".equals(cat[0])) {
                catRow.setOnClickListener(v -> {
                    selectCat.accept(v);
                    for (View r : categoryRows) r.setVisibility(GONE);
                    if (homeRow != null) homeRow.setVisibility(GONE);
                    if (settingsTitle != null) settingsTitle.setText("Launcher");
                    if (weatherRowRef != null) weatherRowRef.setVisibility(VISIBLE);
                });
            } else if (!cat[3].isEmpty()) {
                catRow.setOnClickListener(v -> {
                    selectCat.accept(v);
                    v.postDelayed(() -> { try {
                        Intent intent;
                        intent = new Intent(cat[3]);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        launcher.startActivity(intent);
                    } catch (Exception ignored) {} }, 250);
                });
            }
            if (i == 0) catRow.setOnClickListener(v -> selectCat.accept(v));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            clp.topMargin = i == 0 ? dp(16) : dp(2);
            panel.addView(catRow, clp);
        }
        LinearLayout weatherRow = new LinearLayout(launcher);
        weatherRowRef = weatherRow;
        weatherRow.setVisibility(GONE);
        weatherRow.setOrientation(HORIZONTAL);
        weatherRow.setGravity(Gravity.CENTER_VERTICAL);
        weatherRow.setPadding(dp(16), dp(14), dp(16), dp(14));
        weatherRow.setBackground(material(true, false, 12));
        TextView weatherLabel = new TextView(launcher);
        weatherLabel.setText("Widget meteo");
        weatherLabel.setTextSize(17);
        weatherLabel.setTextColor(foreground);
        weatherLabel.setTypeface(getResources().getFont(R.font.selawik));
        weatherRow.addView(weatherLabel,
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        android.widget.Switch weatherToggle = new android.widget.Switch(launcher);
        weatherToggle.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        weatherToggle.setTrackTintList(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {-android.R.attr.state_checked}},
                new int[]{0xFF0067C0, 0xFF5A5A5A}));
        weatherToggle.setChecked(launcher.getSharedPreferences("fluent_settings",
                android.content.Context.MODE_PRIVATE).getBoolean("show_weather", true));
        weatherToggle.setOnCheckedChangeListener((v, checked) -> {
            launcher.getSharedPreferences("fluent_settings",
                    android.content.Context.MODE_PRIVATE).edit()
                    .putBoolean("show_weather", checked).apply();
            overview.refreshWeatherVisibility();
        });
        weatherRow.addView(weatherToggle);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(20);
        panel.addView(weatherRow, wlp);
        return panel;
    }
    private void requestDefaultHome() {
        android.app.role.RoleManager roles = (android.app.role.RoleManager)
                launcher.getSystemService(android.content.Context.ROLE_SERVICE);
        if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)
                && !roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
            launcher.startActivityForResult(
                    roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME), 4711);
        } else {
            android.content.Intent intent = new android.content.Intent(
                    android.provider.Settings.ACTION_HOME_SETTINGS);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            try { launcher.startActivity(intent); } catch (Exception ignored) { }
        }
    }
    private void showSettings() {
        if (homeRow != null) {
            android.app.role.RoleManager roles = (android.app.role.RoleManager)
                    launcher.getSystemService(android.content.Context.ROLE_SERVICE);
            boolean held = roles != null
                    && roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
            homeRow.setVisibility(held ? GONE : VISIBLE);
        }
        showingNews = false;
        if (web != null) web.onPause();
        overview.setVisibility(GONE);
        newsPanel.setVisibility(GONE);
        ((View) settingsPanel.getTag()).setVisibility(VISIBLE);
        bar.setVisibility(GONE);
        updateTab(overviewTab, false);
        updateTab(newsTab, false);
    }
    private float settingsTouchX;
    @Override
    public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
        if (((View) settingsPanel.getTag()).getVisibility() == VISIBLE) {
            if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                settingsTouchX = ev.getX();
            } else if (ev.getActionMasked() == android.view.MotionEvent.ACTION_MOVE
                    && Math.abs(ev.getX() - settingsTouchX) > dp(72)) {
                showOverview();
                return true;
            }
        }
        return super.onInterceptTouchEvent(ev);
    }
    private void showOverview() {
        showingNews = false;
        if (web != null) web.onPause();
        newsPanel.setVisibility(GONE);
        ((View) settingsPanel.getTag()).setVisibility(GONE);
        overview.setVisibility(VISIBLE);
        bar.setVisibility(VISIBLE);
        updateTab(overviewTab, true);
        updateTab(newsTab, false);
        overview.refreshGreeting();
    }
    private void showNews() {
        showingNews = true;
        overview.setVisibility(GONE);
        ((View) settingsPanel.getTag()).setVisibility(GONE);
        newsPanel.setVisibility(VISIBLE);
        bar.setVisibility(VISIBLE);
        updateTab(overviewTab, false);
        updateTab(newsTab, true);
        if (web == null && !failed) initNews();
        if (web != null) web.onResume();
    }

    private void initNews() {
        try {
            WebView view = new WebView(launcher);
            web = view;
            view.setBackgroundColor(dark ? 0xFF17212B : Color.WHITE);
            WebSettings settings = view.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            settings.setSupportMultipleWindows(false);
            settings.setJavaScriptCanOpenWindowsAutomatically(false);
            settings.setSafeBrowsingEnabled(true);
            // MSN follows the launcher theme: force dark in dark mode, light otherwise.
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                settings.setAlgorithmicDarkeningAllowed(dark);
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                settings.setForceDark(dark ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
            }
            // Reject MSN/Microsoft consent by default so the privacy prompt
            // does not appear on every open.
            CookieManager cookies = CookieManager.getInstance();
            cookies.setAcceptCookie(true);
            String consent = "MSCC=NR; Domain=.msn.com; Path=/; Max-Age=31536000";
            cookies.setCookie("https://www.msn.com", consent);
            if (dark) cookies.setCookie("https://www.msn.com",
                    "MUIDB=dark; Domain=.msn.com; Path=/; Max-Age=31536000");
            cookies.setCookie("https://www.microsoft.com", "MSCC=NR; Domain=.microsoft.com; Path=/; Max-Age=31536000");
            cookies.flush();
            CookieManager.getInstance().setAcceptThirdPartyCookies(view, false);
            view.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest request) {
                    if (!request.isForMainFrame()) return false;
                    Uri url = request.getUrl();
                    if (!"https".equalsIgnoreCase(url.getScheme())) return true;
                    // News stays in this page: every https link loads in the same WebView.
                    return false;
                }
                @Override public void onPageFinished(WebView w, String url) {
                    // Auto-reject any consent dialog that still appears.
                    w.evaluateJavascript(
                        "(function(){var b=document.querySelectorAll('button');"
                        + "for(var i=0;i<b.length;i++){var t=(b[i].innerText||'').toLowerCase();"
                        + "if(t.indexOf('rifiuta')>=0||t.indexOf('reject')>=0){b[i].click();break;}}})()",
                        null);
                    if (dark) {
                        w.evaluateJavascript(
                            "(function(){var s=document.createElement('style');"
                            + "s.innerHTML='html{color-scheme:dark!important;background:#191919!important}"
                            + "body,div,section,article,header,footer,main{background-color:#191919!important;color:#fff!important}"
                            + "a,p,span,h1,h2,h3,h4{color:#fff!important}';"
                            + "document.head.appendChild(s);})()",
                            null);
                    }
                }
                @Override public void onReceivedError(WebView w, WebResourceRequest req, WebResourceError error) {
                    if (req.isForMainFrame()) showUnavailable();
                }
                @Override public void onReceivedHttpError(WebView w, WebResourceRequest req, WebResourceResponse error) {
                    if (req.isForMainFrame() && error.getStatusCode() >= 400) showUnavailable();
                }
            });
            newsPanel.addView(view, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            view.loadUrl(newsUrl);
        } catch (RuntimeException e) {
            showUnavailable();
        }
    }
    private void showUnavailable() {
        if (failed) return;
        failed = true;
        if (web != null) web.setVisibility(GONE);
        LinearLayout box = new LinearLayout(launcher);
        box.setOrientation(VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(material(true, false, 20));
        TextView message = new TextView(launcher);
        message.setText(R.string.fluent_news_unavailable);
        message.setTextColor(foreground);
        message.setGravity(Gravity.CENTER);
        message.setTextSize(16);
        box.addView(message);
        TextView open = new TextView(launcher);
        open.setText(R.string.fluent_retry);
        open.setTextColor(accent);
        open.setTextSize(16);
        open.setGravity(Gravity.CENTER);
        open.setPadding(dp(12), dp(12), dp(12), dp(12));
        open.setOnClickListener(v -> {
            failed = false;
            newsPanel.removeAllViews();
            web = null;
            initNews();
        });
        box.addView(open);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(dp(18),0,dp(18),0);
        newsPanel.addView(box, lp);
    }
    private void openExternal(Uri uri) {
        try { launcher.startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (ActivityNotFoundException e) { Toast.makeText(launcher, R.string.fluent_no_browser, Toast.LENGTH_SHORT).show(); }
    }

    public void onPageShown(boolean fromResume) {
        if (!fromResume || !showingNews) showOverview();
        else if (web != null) web.onResume();
    }
    public void onPageHidden() { showOverview(); }
    public boolean handleBack() {
        if (weatherRowRef != null && weatherRowRef.getVisibility() == VISIBLE
                && ((View) settingsPanel.getTag()).getVisibility() == VISIBLE) {
            weatherRowRef.setVisibility(GONE);
            for (View r : categoryRows) r.setVisibility(VISIBLE);
            if (settingsTitle != null) settingsTitle.setText(R.string.fluent_tab_settings);
            showSettings();
            return true;
        }
        if (((View) settingsPanel.getTag()).getVisibility() == VISIBLE) {
            showOverview();
            return true;
        }
        if (!showingNews) return false;
        showOverview();
        return true;
    }
    public boolean handleResult(int requestCode, int resultCode, Intent data) {
        return overview.handleResult(requestCode, resultCode, data);
    }
    @Override public void setInsets(Rect insets) {
        // The bottom strip reaches the screen edge; its content stays above the gesture area.
        setPadding(0, insets.top, 0, 0);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6) + insets.bottom);
        LinearLayout.LayoutParams bp = (LinearLayout.LayoutParams) bar.getLayoutParams();
        bp.height = dp(68) + insets.bottom;
        bar.setLayoutParams(bp);
    }
    @Override protected void onDetachedFromWindow() {
        if (web != null) {
            newsPanel.removeView(web);
            web.stopLoading();
            web.destroy();
            web = null;
        }
        newsPanel.removeAllViews();
        failed = false;
        super.onDetachedFromWindow();
    }
}
