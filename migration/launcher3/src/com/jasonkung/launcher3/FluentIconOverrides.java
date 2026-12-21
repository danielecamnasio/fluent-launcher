package com.jasonkung.launcher3;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Drawable;
import java.util.Locale;

/** Built-in Fluent artwork replaces only explicitly supported app identities. */
public final class FluentIconOverrides {
    private FluentIconOverrides() {}

    static Drawable get(Context context, ComponentName component) {
        if (component == null) return null;
        final int res = resourceFor(component.getPackageName(), component.getClassName());
        return res == 0 ? null : context.getDrawable(res);
    }

    /** Default display names shipped with the launcher. */
    public static String nameFor(String pkg) {
        if (pkg == null) return null;
        switch (pkg) {
            case "com.android.vending":
                return "Store";
            case "com.microsoft.translator":
                return "Traduttore";
            case "com.android.contacts":
            case "com.samsung.android.contacts":
            case "com.samsung.android.app.contacts":
            case "com.google.android.contacts":
                return "Contatti";
            case "com.sec.android.gallery3d":
            case "com.google.android.apps.photos":
            case "com.android.gallery3d":
                return "Foto";
            case "app.comaps.google":
            case "app.comaps.fdroid":
            case "com.google.android.apps.maps":
                return "Maps";
            case "com.sec.android.app.myfiles":
            case "com.google.android.documentsui":
            case "com.android.documentsui":
                return "Files";
            default:
                return null;
        }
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

            case "com.azure.authenticator":
                return R.drawable.fluent_authenticator;
            case "com.microsoft.azure":
                return R.drawable.fluent_azure;
            case "com.microsoft.bing":
                return R.drawable.fluent_bing;
            case "com.sec.android.app.popupcalculator":
            case "com.google.android.calculator":
            case "com.android.calculator2":
                return R.drawable.fluent_calculator;
            case "com.sec.android.app.camera":
            case "com.google.android.GoogleCamera":
            case "com.android.camera":
            case "com.android.camera2":
                return R.drawable.fluent_camera;
            case "com.sec.android.app.clockpackage":
            case "com.google.android.deskclock":
            case "com.android.deskclock":
                return R.drawable.fluent_clock;
            case "com.microsoft.copilot":
                return R.drawable.fluent_copilot;
            case "com.microsoft.emmx":
                return R.drawable.fluent_edge;
            case "com.microsoft.office.excel":
                return R.drawable.fluent_excel;
            case "com.sec.android.app.myfiles":
            case "com.google.android.documentsui":
            case "com.android.documentsui":
                return R.drawable.fluent_explorer;
            case "com.microsoft.office.officehubrow":
                // Microsoft 365 app is now branded Copilot.
                return R.drawable.fluent_copilot;
            case "com.google.android.apps.maps":
            case "app.comaps.google":
            case "app.comaps.fdroid":
                return R.drawable.fluent_maps;
            case "com.microsoft.amp.apps.bingnews":
                return R.drawable.fluent_msn;
            case "com.microsoft.skydrive":
                return R.drawable.fluent_onedrive;
            case "com.microsoft.office.onenote":
                return R.drawable.fluent_onenote;
            case "com.microsoft.office.outlook":
                return R.drawable.fluent_outlook;
            case "com.paypal.android.p2pmobile":
                return R.drawable.fluent_paypal;
            case "com.sec.android.gallery3d":
            case "com.google.android.apps.photos":
            case "com.android.gallery3d":
                return R.drawable.fluent_photos;
            case "com.samsung.android.video":
            case "com.sec.android.app.music":
                return R.drawable.fluent_player;
            case "com.microsoft.flow":
                return R.drawable.fluent_powerautomate;
            case "com.microsoft.office.powerpoint":
                return R.drawable.fluent_powerpoint;
            case "com.sec.android.app.voicenote":
            case "com.google.android.apps.recorder":
                return R.drawable.fluent_recorder;
            case "com.microsoft.sharepoint":
                return R.drawable.fluent_sharepoint;
            case "com.microsoft.microsoftsolitairecollection":
                return R.drawable.fluent_solitaire;
            case "com.android.vending":
            case "com.sec.android.app.samsungapps":
                return R.drawable.fluent_store;
            case "com.microsoft.teams":
                return R.drawable.fluent_teams;
            case "com.microsoft.amp.apps.bingweather":
                return R.drawable.fluent_weather;
            case "com.microsoft.office.word":
                return R.drawable.fluent_word;
            case "com.microsoft.designer":
                return R.drawable.fluent_designer;
            case "com.github.android":
                return R.drawable.fluent_github;
            case "com.shazam.android":
                return R.drawable.fluent_shazam;
            case "com.touchtype.swiftkey":
                return R.drawable.fluent_swiftkey;
            case "com.temp.mail":
            case "org.tempmail":
                return R.drawable.fluent_tempmail;
            case "com.microsoft.translator":
                return R.drawable.fluent_translator;
            case "com.whatsapp":
                return R.drawable.fluent_whatsapp;
            case "com.whatsapp.w4b":
                return R.drawable.fluent_whatsappbusiness;
            default:
                return 0;
        }
    }
}
