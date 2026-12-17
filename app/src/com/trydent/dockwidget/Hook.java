package com.trydent.dockwidget;

import android.util.Log;
import android.view.ViewGroup;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * LSPosed entry point (libxposed API 102).
 *
 * The Pixel launcher builds the tablet dock's inline search bar in QsbWidgetFactory.createView().
 * For the Hotseat only, we return our own LauncherAppWidgetHostView hosting a third-party widget
 * (see DockWidget) instead. Any failure falls back to the stock view.
 */
public class Hook extends XposedModule {
    static final String TAG = "PixelDockWidget";
    static final String LAUNCHER = "com.google.android.apps.nexuslauncher";
    static final String FACTORY = "com.android.launcher3.qsb.QsbWidgetFactory";
    static final String HOTSEAT = "com.android.launcher3.Hotseat";

    private String processName;

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        processName = param.getProcessName();
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        try {
            if (LAUNCHER.equals(param.getPackageName()) && LAUNCHER.equals(processName)) {
                install(param.getClassLoader());
            }
        } catch (Throwable t) {
            note(Log.WARN, "install failed", t);
        }
    }

    private void install(ClassLoader cl) throws Throwable {
        Method m = cl.loadClass(FACTORY).getDeclaredMethod("createView", ViewGroup.class);
        hook(m).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
            try {
                Object arg = chain.getArgs().get(0);
                String name = arg == null ? "null" : arg.getClass().getName();
                note(Log.INFO, "createView parent=" + name, null);
                if (HOTSEAT.equals(name)) {
                    Object v = DockWidget.build(this, cl, (ViewGroup) arg);
                    if (v != null) return v;
                }
            } catch (Throwable t) {
                note(Log.WARN, "falling back to stock search bar", t);
            }
            return chain.proceed();
        });
        note(Log.INFO, "createView hook installed", null);
    }

    void note(int prio, String msg, Throwable t) {
        if (t == null) {
            log(prio, TAG, msg);
            Log.println(prio, TAG, msg);
        } else {
            log(prio, TAG, msg, t);
            Log.println(prio, TAG, msg + "\n" + Log.getStackTraceString(t));
        }
    }
}
