package com.trydent.dockwidget;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.util.SizeF;
import android.view.View;
import android.view.ViewGroup;

import java.util.List;

/**
 * Builds the replacement dock view: a launcher-class LauncherAppWidgetHostView (so Hotseat's
 * casts and ids keep working) bound to a widget allocated from our own AppWidgetHost.
 * The launcher holds BIND_APPWIDGET, so binding needs no user prompt.
 */
final class DockWidget {
    static final int HOST_ID = 0x0D0C3;
    static final int REQ_CONFIGURE = 0xD0C;
    static final String PREFS = "pixel_dock_widget";
    static final String DEFAULT_PROVIDER =
            "com.tk.quicksearch/com.tk.quicksearch.widgets.searchWidget.SearchWidgetReceiver";

    /** Host whose views come from {@link #pending}, so we can supply a launcher-class view. */
    static final class DockHost extends AppWidgetHost {
        static DockHost instance;
        volatile AppWidgetHostView pending;

        DockHost(Context appCtx) {
            super(appCtx, HOST_ID);
        }

        @Override
        protected AppWidgetHostView onCreateView(Context c, int id, AppWidgetProviderInfo info) {
            AppWidgetHostView v = pending;
            return v != null ? v : super.onCreateView(c, id, info);
        }

        static synchronized DockHost get(Context ctx) {
            if (instance == null) {
                Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
                DockHost h = new DockHost(app);
                h.startListening();
                instance = h;
            }
            return instance;
        }
    }

    private DockWidget() {}

    /** Returns the widget view, or null to fall back to stock. */
    static View build(Hook hook, ClassLoader cl, ViewGroup parent) throws Throwable {
        Context ctx = parent.getContext();
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ComponentName provider = ComponentName.unflattenFromString(
                prefs.getString("provider", DEFAULT_PROVIDER));
        if (provider == null) throw new IllegalStateException("bad provider pref");

        AppWidgetManager awm = AppWidgetManager.getInstance(app);
        DockHost host = DockHost.get(ctx);
        int id = prefs.getInt("widget_id", AppWidgetManager.INVALID_APPWIDGET_ID);
        AppWidgetProviderInfo info = id == AppWidgetManager.INVALID_APPWIDGET_ID
                ? null : awm.getAppWidgetInfo(id);
        if (info == null || !provider.equals(info.provider) || !hostHas(host, id)) {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id);
            id = host.allocateAppWidgetId();
            if (!awm.bindAppWidgetIdIfAllowed(id, provider)) {
                host.deleteAppWidgetId(id);
                prefs.edit().remove("widget_id").apply();
                throw new IllegalStateException("bind refused for " + provider);
            }
            prefs.edit().putInt("widget_id", id).apply();
            info = awm.getAppWidgetInfo(id);
            if (info == null) throw new IllegalStateException("no provider info for " + provider);
            hook.note(Log.INFO, "bound widget id " + id + " to " + provider, null);
        } else {
            hook.note(Log.INFO, "using widget id " + id, null);
        }

        Class<?> vc = cl.loadClass("com.android.launcher3.widget.LauncherAppWidgetHostView");
        AppWidgetHostView view = (AppWidgetHostView) vc.getConstructor(Context.class).newInstance(ctx);
        view.setPadding(0, 0, 0, 0);
        int rid = ctx.getResources().getIdentifier("search_container_hotseat", "id", Hook.LAUNCHER);
        if (rid != 0) view.setId(rid);
        view.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AppWidgetHostView created;
        synchronized (host) {
            host.pending = view;
            try {
                created = host.createView(ctx, id, info);
            } finally {
                host.pending = null;
            }
        }
        if (created != view) throw new IllegalStateException("host returned a different view");

        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            if (w > 0 && h > 0 && (w != or - ol || h != ob - ot)) {
                float d = v.getResources().getDisplayMetrics().density;
                ((AppWidgetHostView) v).updateAppWidgetSize(new Bundle(),
                        List.of(new SizeF(w / d, h / d)));
            }
        });
        final int wid = id;
        final AppWidgetProviderInfo winfo = info;
        view.setOnLongClickListener(v -> configure(hook, host, v.getContext(), wid, winfo));
        return view;
    }

    private static boolean hostHas(AppWidgetHost host, int id) {
        try {
            int[] ids = (int[]) AppWidgetHost.class.getMethod("getAppWidgetIds").invoke(host);
            for (int i : ids) if (i == id) return true;
            return false;
        } catch (Throwable t) {
            return true;  // can't verify; rely on getAppWidgetInfo
        }
    }

    private static boolean configure(Hook hook, AppWidgetHost host, Context ctx, int id,
                                     AppWidgetProviderInfo info) {
        if (info.configure == null) return true;
        try {
            Context c = ctx;
            while (c instanceof ContextWrapper && !(c instanceof Activity)) {
                c = ((ContextWrapper) c).getBaseContext();
            }
            if (c instanceof Activity) {
                host.startAppWidgetConfigureActivityForResult((Activity) c, id, 0, REQ_CONFIGURE, null);
            } else {
                ctx.startActivity(new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .setComponent(info.configure)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        } catch (Throwable t) {
            hook.note(Log.WARN, "configure failed", t);
        }
        return true;
    }
}
