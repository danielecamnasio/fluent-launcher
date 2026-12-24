package com.jasonkung.launcher3;

import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Fluent contextual menu for app icons, in the drawer and on the home screen. */
public final class FluentAppMenu {
    private static int textColor = Color.WHITE;
    public static boolean plainNext;
    public static final class Action {
        final String label;
        final int iconRes;
        final Runnable run;
        public Action(String label, int iconRes, Runnable run) {
            this.label = label; this.iconRes = iconRes; this.run = run;
        }
    }

    private FluentAppMenu() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void show(final Context context, View anchor, String title, Bitmap icon,
                            String packageName, List<Action> actions) {
        show(context, anchor, title, icon, packageName, actions, false);
    }

    public static void show(final Context context, View anchor, String title, Bitmap icon,
                            String packageName, List<Action> actions, boolean cancelPill) {
        boolean dark = (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        textColor = dark ? Color.WHITE : 0xFF202020;
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(context, 6), dp(context, 8), dp(context, 6), dp(context, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xD92C2C2C : 0xE6F3F3F3); // slight acrylic transparency
        bg.setCornerRadius(dp(context, 16));
        panel.setBackground(bg);
        panel.setElevation(dp(context, 12));

        final int widthDp = cancelPill ? 216 : 232;
        final PopupWindow popup = new PopupWindow(panel, dp(context, widthDp),
                LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(context, 12));

        // Header: icon + name
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(context, 10), dp(context, 2), dp(context, 10), dp(context, 6));
        android.graphics.drawable.Drawable headerIcon = null;
        if (icon != null) {
            headerIcon = new android.graphics.drawable.BitmapDrawable(
                    context.getResources(), icon);
        } else if (packageName != null) {
            int res = FluentIconOverrides.resourceFor(packageName, null);
            if (res != 0) headerIcon = context.getDrawable(res);
            if (headerIcon == null) {
                try {
                    headerIcon = context.getPackageManager()
                            .getApplicationIcon(packageName);
                } catch (Exception ignored) {}
            }
        }
        if (headerIcon != null) {
            ImageView iv = new ImageView(context);
            iv.setImageDrawable(headerIcon);
            header.addView(iv, new LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)));
        }
        TextView name = new TextView(context);
        name.setText(title);
        name.setTextColor(textColor);
        name.setTextSize(16);
        name.setTypeface(context.getResources().getFont(R.font.selawik));
        name.setPadding(dp(context, 12), 0, 0, 0);
        header.addView(name);
        if (title != null && !title.isEmpty()) panel.addView(header);

        // Quick actions (app shortcuts)
        List<ShortcutInfo> shortcuts = new ArrayList<>();
        try {
            LauncherApps la = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (packageName != null && la != null && la.hasShortcutHostPermission()) {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery()
                        .setPackage(packageName)
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                                | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                List<ShortcutInfo> found = la.getShortcuts(q, Process.myUserHandle());
                if (found != null) shortcuts.addAll(found);
            }
        } catch (Exception ignored) {}
        shortcuts.sort((a, b) -> {
            CharSequence la2 = a.getShortLabel() != null ? a.getShortLabel() : a.getLongLabel();
            CharSequence lb2 = b.getShortLabel() != null ? b.getShortLabel() : b.getLongLabel();
            return String.valueOf(la2).compareToIgnoreCase(String.valueOf(lb2));
        });
        // App shortcuts live in the outer, transparent acrylic zone of the
        // panel; the standard actions below get the inner, lighter zone.
        // (Daniele, feedback on 0.76-beta: the two zones were inverted.)
        int shown = 0;
        for (final ShortcutInfo sc : shortcuts) {
            if (shown++ >= 4) break;
            CharSequence label = sc.getShortLabel();
            if (label == null) label = sc.getLongLabel();
            android.graphics.drawable.Drawable scIcon = null;
            try {
                LauncherApps la = (LauncherApps) context
                        .getSystemService(Context.LAUNCHER_APPS_SERVICE);
                if (la != null) {
                    scIcon = la.getShortcutIconDrawable(sc,
                            context.getResources().getDisplayMetrics().densityDpi);
                }
            } catch (Exception ignored) {}
            addRow(context, panel, String.valueOf(label), scIcon, () -> {
                try {
                    LauncherApps la = (LauncherApps) context
                            .getSystemService(Context.LAUNCHER_APPS_SERVICE);
                    la.startShortcut(sc, null, null);
                } catch (Exception ignored) {}
            }, popup);
        }

        // Standard actions (same for every app) in the inner, lighter zone.
        LinearLayout standardZone = new LinearLayout(context);
        standardZone.setOrientation(LinearLayout.VERTICAL);
        if (!plainNext) {
            GradientDrawable zoneBg = new GradientDrawable();
            zoneBg.setColor(dark ? 0xCC3D3D3D : 0xCCFFFFFF);
            zoneBg.setCornerRadius(dp(context, 12));
            standardZone.setBackground(zoneBg);
        }
        plainNext = false;
        standardZone.setPadding(dp(context, 4), dp(context, 4),
                dp(context, 4), dp(context, 4));
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        zlp.setMargins(dp(context, 2), dp(context, 4), dp(context, 2), dp(context, 2));
        panel.addView(standardZone, zlp);
        java.util.List<Action> sorted = new java.util.ArrayList<>(actions);
        sorted.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        for (final Action a : sorted) {
            addRow(context, standardZone, a.label, a.iconRes, a.run, popup);
        }
        if (cancelPill) {
            TextView cancel = new TextView(context);
            cancel.setText("Annulla");
            cancel.setTextColor(Color.WHITE);
            cancel.setTextSize(16);
            cancel.setGravity(Gravity.CENTER);
            cancel.setTypeface(context.getResources().getFont(R.font.selawik));
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(0xFF0067C0);
            pill.setCornerRadius(dp(context, 22));
            cancel.setBackground(pill);
            cancel.setOnClickListener(v -> popup.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 44));
            clp.setMargins(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 4));
            panel.addView(cancel, clp);
        }

        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int screenW = context.getResources().getDisplayMetrics().widthPixels;
        int screenH = context.getResources().getDisplayMetrics().heightPixels;
        panel.measure(View.MeasureSpec.makeMeasureSpec(dp(context, widthDp), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int x = Math.max(dp(context, 8),
                Math.min(loc[0], screenW - dp(context, widthDp) - dp(context, 8)));
        int y = loc[1] + anchor.getHeight() + dp(context, 6);
        if (y + panel.getMeasuredHeight() > screenH - dp(context, 24)) {
            y = Math.max(dp(context, 24), loc[1] - panel.getMeasuredHeight() - dp(context, 6));
        }
        popup.showAtLocation(anchor, Gravity.TOP | Gravity.START, x, y);
    }

    private static void addDivider(Context context, LinearLayout panel) {
        View d = new View(context);
        d.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 1));
        lp.setMargins(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6));
        panel.addView(d, lp);
    }

    private static void addRow(Context context, LinearLayout panel, String label,
                               android.graphics.drawable.Drawable icon,
                               final Runnable run, final PopupWindow popup) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 10), 0, dp(context, 10), 0);
        if (icon != null) {
            ImageView iv = new ImageView(context);
            iv.setImageDrawable(icon);
            row.addView(iv, new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        }
        TextView t = new TextView(context);
        t.setText(label);
        t.setTextColor(textColor);
        t.setTextSize(15);
        t.setTypeface(context.getResources().getFont(R.font.selawik));
        t.setPadding(icon != null ? dp(context, 14) : dp(context, 34), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> {
            popup.dismiss();
            if (run != null) run.run();
        });
        panel.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 40)));
    }

    private static void addRow(Context context, LinearLayout panel, String label, int iconRes,
                               final Runnable run, final PopupWindow popup) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 10), 0, dp(context, 10), 0);
        if (iconRes != 0) {
            ImageView iv = new ImageView(context);
            iv.setImageResource(iconRes);
            iv.setColorFilter(Color.WHITE);
            row.addView(iv, new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        }
        TextView t = new TextView(context);
        t.setText(label);
        t.setTextColor(textColor);
        t.setTextSize(15);
        t.setTypeface(context.getResources().getFont(R.font.selawik));
        t.setPadding(iconRes != 0 ? dp(context, 14) : dp(context, 36), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> {
            popup.dismiss();
            if (run != null) run.run();
        });
        panel.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 40)));
    }

    public static Action infoAction(final Context context, final String packageName) {
        return new Action("Informazioni", R.drawable.fluent_ui_info, () -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        });
    }

    public static Action uninstallAction(final Context context, final String packageName) {
        return new Action("Disinstalla", R.drawable.fluent_ui_delete, () -> {
            try {
                Intent intent = new Intent(Intent.ACTION_DELETE,
                        Uri.fromParts("package", packageName, null));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            } catch (Exception e) {
                try {
                    Intent intent = new Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                } catch (Exception ignored) { }
            }
        });
    }
}
