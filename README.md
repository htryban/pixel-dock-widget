<img src="docs/icon.png" width="128" alt="Pixel Dock Widget icon">

# Pixel Dock Widget

An LSPosed module for the stock Pixel launcher on tablets. It replaces the search bar on the
left of the dock with a home-screen widget of your choice. The default is the
[Quick Search](https://play.google.com/store/apps/details?id=com.tk.quicksearch) search widget.

Tested on a Pixel Tablet running Android 17 (CP3A.261005.002.A1) with LSPosed 2.2.2 (libxposed API 102).

## How it works

On Android 17 the launcher builds the dock's search bar in `QsbWidgetFactory.createView()`, as a
`LauncherAppWidgetHostView` that hosts Google's search widget. The module hooks that method for the
dock (`Hotseat`) only. It returns an identical view bound to your widget through the module's own
`AppWidgetHost` (host id `0xD0C3`), so the dock keeps its normal size, animations and layout. The
launcher holds `BIND_APPWIDGET`, so binding the widget needs no prompt. If anything fails, the stock
search bar is used.

- The widget id is kept in the launcher's `pixel_dock_widget` shared preferences.
- Long-press the dock widget to open the widget's own settings, if it has any.
- To use a different widget, set the `provider` preference to a flattened `ComponentName`.

## Install

1. Build with `./build.sh`, which writes `build/PixelDockWidget.apk`. It needs javac 17+, d8 (`r8.jar`),
   aapt, zipalign and apksigner. Paths can be overridden through environment variables.
2. Install the APK, then enable **Pixel Dock Widget** in LSPosed. Its scope (Pixel Launcher) is set
   statically.
3. Force-stop the Pixel launcher, or reboot.

Widgets that keep settings per widget id start with their default settings. For Quick Search you can
copy an existing widget's `files/datastore/appWidget-<id>.preferences_pb` to the new id (as root),
or long-press the dock widget to set it up.

## License

Copyright (C) 2026 Henry Tryban

Pixel Dock Widget is free software: you can redistribute it and/or modify
it under the terms of the [GNU General Public License, version 3](LICENSE).
Anyone who shares this module or a version of it must share its full source
under the same license.

`app/libxposed-api` is from [libxposed](https://github.com/libxposed/api), under
the Apache License 2.0. It keeps its own license file.

### Name and icon

The license covers the code, not the Pixel Dock Widget name, icon or module
ID. Use them only to refer to this module or in unmodified builds of it. If you
publish a modified version, give it a different name, icon and module ID so it isn't
mistaken for this one.
