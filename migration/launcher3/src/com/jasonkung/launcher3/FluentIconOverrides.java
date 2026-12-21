package com.jasonkung.launcher3;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Drawable;
import java.util.Locale;

/** Built-in Fluent artwork replaces only explicitly supported app identities. */
final class FluentIconOverrides {
    private FluentIconOverrides() {}

    static Drawable get(Context context, ComponentName component) {
        if (component == null) return null;
        final int res = resourceFor(component.getPackageName(), component.getClassName());
        return res == 0 ? null : context.getDrawable(res);
    }

    static int resourceFor(String pkg, String cls) {
        if (pkg == null) return 0;
        switch (pkg) {
            case "com.samsung.android.dialer":
            case "com.android.dialer":
            case "com.google.android.dialer":
                return R.drawable.fluent_icon_phone;
            case "com.samsung.android.messaging":
            case "com.android.mms":
            case "com.google.android.apps.messaging":
                return R.drawable.fluent_icon_messages;
            case "com.android.contacts":
            case "com.samsung.android.contacts":
            case "com.samsung.android.app.contacts":
                // Older Android/Samsung Contacts packages can expose a separate Phone activity.
                String activity = cls == null ? "" : cls.toLowerCase(Locale.ROOT);
                if (activity.contains("dialtacts") || activity.contains("dialer")
                        || activity.contains("phoneactivity")) {
                    return R.drawable.fluent_icon_phone;
                }
                return R.drawable.fluent_icon_people;
            case "com.google.android.contacts":
                return R.drawable.fluent_icon_people;
            case "com.android.settings":
                return R.drawable.fluent_icon_settings;
            default:
                return 0;
        }
    }
}
