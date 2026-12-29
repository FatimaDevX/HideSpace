package com.hidespace.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.os.Bundle;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import android.content.*;
import android.content.pm.*;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;

import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;
import android.graphics.RenderEffect;
import android.graphics.Shader;

public class MainActivity extends Activity {

    private FrameLayout surface;
    private ImageView wallpaper;
    private LinearLayout content;
    private SharedPreferences preferences;

    private boolean drawerOpen = false;
    private int homePage = 0;
    private int homePageCount = 2;
    private boolean selectionMode = false;
    private boolean drawerSelectionMode = false;
    private Runnable drawerRefresh;
    private LinearLayout drawerSelectionBar;
    private TextView drawerSelectionCount;
    private Set<String> drawerSelectedApps = new HashSet<>();
    private Set<String> selectedApps = new HashSet<>();
    private Set<String> homeRemovedApps = new HashSet<>();
    private List<String> homeAppOrder = new ArrayList<>();

    private List<ResolveInfo> allApps = new ArrayList<>();
    private List<ResolveInfo> visibleApps = new ArrayList<>();
    private List<ResolveInfo> dockApps = new ArrayList<>();

    private static final int COLUMNS = 4;

    private static final String SALT =
        "SGlkZVNwYWNlLXYxLUZhdGltYQ==";

    private static final String PASSWORD_HASH =
        "zk0Hf3Wv7bGBBTpk3yoK6YEAmTllH66f+NPWDQNh5Uk=";

    private int dp(float value) {
        return (int)(value * getResources()
            .getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        preferences = getSharedPreferences(
            "HideSpace", MODE_PRIVATE);

        homeRemovedApps = new HashSet<>(
            preferences.getStringSet("home_removed_apps",
                new HashSet<>()));

        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.BLACK);

        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS,
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        }

        loadApps();
        showHome();
    }

    private void loadApps() {
        allApps.clear();

        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        PackageManager pm = getPackageManager();

        List<ResolveInfo> found =
            pm.queryIntentActivities(intent, 0);

        for (ResolveInfo app : found) {
            if (!app.activityInfo.packageName.equals(getPackageName())) {
                allApps.add(app);
            }
        }

        allApps.sort((a, b) ->
            a.loadLabel(pm).toString().compareToIgnoreCase(
                b.loadLabel(pm).toString()));

        visibleApps.clear();

        Set<String> hidden = getHiddenApps();

        for (ResolveInfo app : allApps) {
            if (!hidden.contains(app.activityInfo.packageName)) {
                visibleApps.add(app);
            }
        }

        buildDock();
    }

    private void buildDock() {
        dockApps.clear();

        String[] preferred = {
            "phone", "browser", "messages", "camera"
        };

        for (String target : preferred) {
            for (ResolveInfo app : visibleApps) {
                String name = app.loadLabel(getPackageManager())
                    .toString().toLowerCase(Locale.ROOT);

                if (name.contains(target) &&
                    !containsPackage(dockApps,
                        app.activityInfo.packageName)) {

                    dockApps.add(app);
                    break;
                }
            }
        }

        for (ResolveInfo app : visibleApps) {
            if (dockApps.size() >= 4) break;

            if (!containsPackage(dockApps,
                app.activityInfo.packageName)) {
                dockApps.add(app);
            }
        }
    }

    private boolean containsPackage(
        List<ResolveInfo> list, String packageName) {

        for (ResolveInfo app : list) {
            if (app.activityInfo.packageName.equals(packageName))
                return true;
        }

        return false;
    }

    private boolean verifyPassword(String password) {
        try {
            byte[] salt = Base64.decode(SALT, Base64.DEFAULT);

            PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(), salt, 120000, 256);

            SecretKeyFactory factory =
                SecretKeyFactory.getInstance(
                    "PBKDF2WithHmacSHA256");

            byte[] result =
                factory.generateSecret(spec).getEncoded();

            String hash = Base64.encodeToString(
                result, Base64.NO_WRAP);

            spec.clearPassword();

            return hash.equals(PASSWORD_HASH);

        } catch (Exception e) {
            return false;
        }
    }

    private Set<String> getHiddenApps() {
        return new HashSet<>(
            preferences.getStringSet(
                "hidden_apps", new HashSet<>()));
    }

    private void saveHiddenApps(Set<String> apps) {
        preferences.edit()
            .putStringSet("hidden_apps",
                new HashSet<>(apps)).apply();
    }

    private void createSurface() {
        surface = new FrameLayout(this);

        wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);

        try {
            Drawable image = WallpaperManager.getInstance(this)
                .getDrawable();

            wallpaper.setImageDrawable(image);

        } catch (Exception e) {
            wallpaper.setBackgroundColor(Color.rgb(35, 28, 30));
        }

        surface.addView(wallpaper,
            new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        surface.addView(content,
            new FrameLayout.LayoutParams(-1, -1));

        surface.setOnTouchListener(new View.OnTouchListener() {

            float startX, startY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {

                switch (event.getAction()) {

                    case MotionEvent.ACTION_DOWN:
                        startX = event.getX();
                        startY = event.getY();
                        return true;

                    case MotionEvent.ACTION_UP:

                        float dx = event.getX() - startX;
                        float dy = event.getY() - startY;

                        if (Math.abs(dy) > dp(65) &&
                            Math.abs(dy) > Math.abs(dx)) {

                            if (dy < 0 && !drawerOpen) {
                                showDrawer();
                            } else if (dy > 0 && drawerOpen) {
                                showHome();
                            }

                            return true;
                        }

                        if (Math.abs(dx) > dp(65) &&
                            Math.abs(dx) > Math.abs(dy)) {

                            if (!drawerOpen) {
                                if (dx < 0) {
                                    homePage = (homePage + 1)
                                        % homePageCount;
                                } else {
                                    homePage = (homePage - 1
                                        + homePageCount)
                                        % homePageCount;
                                }

                                showHome();
                            }

                            return true;
                        }

                        return true;
                }

                return true;
            }
        });

        setContentView(surface);
    }

    private void showHome() {
        drawerOpen = false;
        loadApps();
        createSurface();

        content.setPadding(
            dp(12), dp(30), dp(12), dp(8));

        // Upper widget area
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER);
        top.setOrientation(LinearLayout.VERTICAL);

        TextView clock = new TextView(this);
        clock.setText(android.text.format.DateFormat.format(
            "h:mm", System.currentTimeMillis()));
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(42);
        clock.setTypeface(null, Typeface.NORMAL);

        TextView date = new TextView(this);
        date.setText(android.text.format.DateFormat.format(
            "EEEE, d MMMM", System.currentTimeMillis()));
        date.setTextColor(Color.WHITE);
        date.setTextSize(15);

        top.addView(clock);
        top.addView(date);

        content.addView(top,
            new LinearLayout.LayoutParams(-1, 0, 2));

        // Freely positioned home application area.
        List<ResolveInfo> homeApps = new ArrayList<>();

        for (ResolveInfo app : visibleApps) {
            if (!homeRemovedApps.contains(
                app.activityInfo.packageName)) {
                homeApps.add(app);
            }
        }

        // Preserve existing saved application ordering.
        String savedOrder = preferences.getString(
            "home_app_order", "");

        if (!savedOrder.isEmpty()) {
            List<String> saved = Arrays.asList(
                savedOrder.split("\\n"));

            homeApps.sort((a, b) -> {
                int ia = saved.indexOf(
                    a.activityInfo.packageName);
                int ib = saved.indexOf(
                    b.activityInfo.packageName);

                if (ia < 0) ia = Integer.MAX_VALUE;
                if (ib < 0) ib = Integer.MAX_VALUE;

                return Integer.compare(ia, ib);
            });
        }

        homeAppOrder.clear();

        for (ResolveInfo app : homeApps) {
            homeAppOrder.add(app.activityInfo.packageName);
        }

        // Determine each app's home-screen page.
        int perPage = 4;
        Map<String, Integer> assignedPages = new HashMap<>();

        // Always start with two pages.
        // Additional pages are created only when assigned apps
        // actually occupy them.
        int requiredPages = 2;

        for (int i = 0; i < homeApps.size(); i++) {
            String pkg = homeApps.get(i).activityInfo.packageName;

            int page = preferences.getInt(
                "home_page_" + pkg, i / perPage);

            page = Math.max(0, page);

            assignedPages.put(pkg, page);
        }

        // Keep enough pages for manually assigned apps,
        // while retaining the original two-page minimum.
        int maxAssignedPage = 0;

        for (int page : assignedPages.values()) {
            maxAssignedPage = Math.max(maxAssignedPage, page);
        }

        homePageCount = Math.max(
            requiredPages, maxAssignedPage + 1);

        if (homePage >= homePageCount) {
            homePage = homePageCount - 1;
        }

        List<ResolveInfo> currentPageApps = new ArrayList<>();

        for (ResolveInfo app : homeApps) {
            if (assignedPages.get(
                app.activityInfo.packageName) == homePage) {
                currentPageApps.add(app);
            }
        }

        homeApps = currentPageApps;

        int start = 0;
        int end = homeApps.size();

        FrameLayout homeArea = new FrameLayout(this);
        homeArea.setClipChildren(false);
        homeArea.setClipToPadding(false);

        homeArea.setOnDragListener((parent, event) -> {
            switch (event.getAction()) {

                case android.view.DragEvent.ACTION_DRAG_STARTED:
                    return true;

                case android.view.DragEvent.ACTION_DROP:

                    String movedPackage =
                        (String) event.getLocalState();

                    if (movedPackage == null) {
                        return true;
                    }

                    View movedView = null;

                    for (int i = 0;
                         i < homeArea.getChildCount(); i++) {

                        View child = homeArea.getChildAt(i);

                        if (movedPackage.equals(
                            child.getTag())) {
                            movedView = child;
                            break;
                        }
                    }

                    if (movedView != null) {

                        FrameLayout.LayoutParams lp =
                            (FrameLayout.LayoutParams)
                                movedView.getLayoutParams();

                        float newX = event.getX()
                            - movedView.getWidth() / 2f;

                        float newY = event.getY()
                            - movedView.getHeight() / 2f;

                        newX = Math.max(0,
                            Math.min(newX,
                                homeArea.getWidth()
                                - movedView.getWidth()));

                        newY = Math.max(0,
                            Math.min(newY,
                                homeArea.getHeight()
                                - movedView.getHeight()));

                        lp.leftMargin = (int) newX;
                        lp.topMargin = (int) newY;

                        movedView.setLayoutParams(lp);

                        String key = "home_position_"
                            + movedPackage;

                        preferences.edit()
                            .putFloat(key + "_x",
                                newX / getResources()
                                    .getDisplayMetrics().density)
                            .putFloat(key + "_y",
                                newY / getResources()
                                    .getDisplayMetrics().density)
                            .apply();
                    }

                    return true;

                case android.view.DragEvent.ACTION_DRAG_ENDED:
                    return true;
            }

            return true;
        });

        content.addView(homeArea,
            new LinearLayout.LayoutParams(-1, 0, 1));

        int iconWidth = dp(100);
        int iconHeight = dp(115);

        for (int i = start; i < end; i++) {

            ResolveInfo app = homeApps.get(i);

            View icon = createAppIcon(app, true);

            String packageName =
                app.activityInfo.packageName;

            icon.setTag(packageName);

            icon.setBackground(selectionMode &&
                selectedApps.contains(packageName)
                ? makeRoundedBackground(
                    0x665B8DEF, dp(16))
                : null);

            FrameLayout.LayoutParams lp =
                new FrameLayout.LayoutParams(
                    iconWidth, iconHeight);

            String positionKey =
                "home_position_" + packageName;

            boolean hasPosition =
                preferences.contains(positionKey + "_x") &&
                preferences.contains(positionKey + "_y");

            if (hasPosition) {

                float savedX = preferences.getFloat(
                    positionKey + "_x", 0);

                float savedY = preferences.getFloat(
                    positionKey + "_y", 0);

                lp.leftMargin = dp(savedX);
                lp.topMargin = dp(savedY);

            } else {

                int column = (i - start) % 2;
                int row = (i - start) / 2;

                int screenWidth = getResources()
                    .getDisplayMetrics().widthPixels;

                int gap = Math.max(dp(12),
                    (screenWidth - dp(24) - 2 * iconWidth) / 3);

                lp.leftMargin = gap +
                    column * (iconWidth + gap);

                lp.topMargin = dp(30) +
                    row * dp(155);
            }

            homeArea.addView(icon, lp);

            icon.setOnClickListener(v -> {
                if (selectionMode) {
                    if (selectedApps.contains(packageName)) {
                        selectedApps.remove(packageName);
                    } else {
                        selectedApps.add(packageName);
                    }
                    showHome();
                } else {
                    launchApp(app);
                }
            });

            icon.setOnTouchListener(new View.OnTouchListener() {

                float downX, downY;
                boolean dragging = false;
                boolean optionsShown = false;

                final android.os.Handler handler =
                    new android.os.Handler(
                        android.os.Looper.getMainLooper());

                final Runnable longPress = () -> {
                    if (!dragging) {
                        optionsShown = true;
                        showAppOptions(app);
                    }
                };

                @Override
                public boolean onTouch(
                    View v, MotionEvent event) {

                    switch (event.getAction()) {

                        case MotionEvent.ACTION_DOWN:

                            downX = event.getRawX();
                            downY = event.getRawY();

                            dragging = false;
                            optionsShown = false;

                            handler.postDelayed(
                                longPress, 2000);

                            return true;

                        case MotionEvent.ACTION_MOVE:

                            float dx = event.getRawX() - downX;
                            float dy = event.getRawY() - downY;

                            float distance = (float)
                                Math.sqrt(dx * dx + dy * dy);

                            if (!dragging &&
                                distance > android.view.ViewConfiguration
                                    .get(v.getContext())
                                    .getScaledTouchSlop()) {

                                handler.removeCallbacks(longPress);

                                if (optionsShown ||
                                    selectionMode) {
                                    return true;
                                }

                                dragging = true;

                                android.content.ClipData clip =
                                    android.content.ClipData
                                        .newPlainText(
                                            "HideSpace app",
                                            packageName);

                                View.DragShadowBuilder shadow =
                                    new View.DragShadowBuilder(v);

                                if (Build.VERSION.SDK_INT >= 24) {
                                    v.startDragAndDrop(
                                        clip, shadow,
                                        packageName, 0);
                                } else {
                                    v.startDrag(
                                        clip, shadow,
                                        packageName, 0);
                                }
                            }

                            return true;

                        case MotionEvent.ACTION_UP:

                            handler.removeCallbacks(longPress);

                            if (!dragging && !optionsShown) {
                                v.performClick();
                            }

                            return true;

                        case MotionEvent.ACTION_CANCEL:

                            handler.removeCallbacks(longPress);
                            return true;
                    }

                    return true;
                }
            });
        }

        // Page indicators
        LinearLayout indicators = new LinearLayout(this);
        indicators.setGravity(Gravity.CENTER);
        indicators.setPadding(0, dp(10), 0, dp(15));

        for (int i = 0; i < homePageCount; i++) {
            final int targetPage = i;

            TextView dot = new TextView(this);
            dot.setText("●");
            dot.setTextSize(13);
            dot.setTextColor(i == homePage
                ? Color.WHITE : 0x99FFFFFF);
            dot.setPadding(dp(9), dp(8), dp(9), dp(8));

            dot.setOnClickListener(v -> {
                homePage = targetPage;
                showHome();
            });

            dot.setOnDragListener((v, event) -> {
                switch (event.getAction()) {

                    case android.view.DragEvent.ACTION_DRAG_STARTED:
                        return event.getLocalState() instanceof String;

                    case android.view.DragEvent.ACTION_DRAG_ENTERED:
                        dot.setTextColor(0xFF5B8DEF);
                        return true;

                    case android.view.DragEvent.ACTION_DRAG_EXITED:
                        dot.setTextColor(targetPage == homePage
                            ? Color.WHITE : 0x99FFFFFF);
                        return true;

                    case android.view.DragEvent.ACTION_DROP:

                        String movedPackage =
                            (String) event.getLocalState();

                        if (movedPackage != null) {
                            preferences.edit()
                                .putInt(
                                    "home_page_" + movedPackage,
                                    targetPage)
                                .apply();

                            homePage = targetPage;
                            showHome();
                        }

                        return true;

                    case android.view.DragEvent.ACTION_DRAG_ENDED:
                        return true;
                }

                return true;
            });

            indicators.addView(dot);
        }

        content.addView(indicators);

        // Multi-app selection toolbar
        if (selectionMode) {
            LinearLayout toolbar = new LinearLayout(this);
            toolbar.setGravity(Gravity.CENTER);
            toolbar.setOrientation(LinearLayout.HORIZONTAL);
            toolbar.setPadding(dp(8), dp(8), dp(8), dp(8));
            toolbar.setBackground(makeRoundedBackground(
                0xDD252525, dp(28)));

            TextView remove = new TextView(this);
            remove.setText("Remove (" + selectedApps.size() + ")");
            remove.setTextColor(Color.WHITE);
            remove.setGravity(Gravity.CENTER);
            remove.setPadding(dp(16), dp(12), dp(16), dp(12));

            remove.setOnClickListener(v -> {
                if (!selectedApps.isEmpty()) {
                    removeSelectedApps();
                }
            });

            TextView cancel = new TextView(this);
            cancel.setText("Cancel");
            cancel.setTextColor(Color.WHITE);
            cancel.setGravity(Gravity.CENTER);
            cancel.setPadding(dp(16), dp(12), dp(16), dp(12));

            cancel.setOnClickListener(v -> {
                selectionMode = false;
                selectedApps.clear();
                showHome();
            });

            toolbar.addView(remove,
                new LinearLayout.LayoutParams(0, -2, 1));

            toolbar.addView(cancel,
                new LinearLayout.LayoutParams(0, -2, 1));

            content.addView(toolbar,
                new LinearLayout.LayoutParams(-1, -2));
        }

        // Samsung-inspired dock
        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(0, dp(8), 0, dp(12));

        for (ResolveInfo app : dockApps) {
            addDockIcon(dock, app);
        }

        content.addView(dock,
            new LinearLayout.LayoutParams(-1, dp(95)));

        TextView hint = new TextView(this);
        hint.setText("Swipe up for apps");
        hint.setTextColor(0x99FFFFFF);
        hint.setTextSize(11);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(4), 0, dp(5));

        content.addView(hint);
    }

    private void addHomeIcon(
        GridLayout parent, ResolveInfo app,
        int position, int cellWidth) {

        View appIcon = createAppIcon(app, true);

        String packageName = app.activityInfo.packageName;

        appIcon.setBackground(selectionMode &&
            selectedApps.contains(packageName)
            ? makeRoundedBackground(0x665B8DEF, dp(16))
            : null);

        appIcon.setOnClickListener(v -> {
            if (selectionMode) {
                if (selectedApps.contains(packageName)) {
                    selectedApps.remove(packageName);
                } else {
                    selectedApps.add(packageName);
                }
                showHome();
            } else {
                launchApp(app);
            }
        });

        appIcon.setOnLongClickListener(v -> {
            if (selectionMode) {
                return true;
            }

            android.content.ClipData clip =
                android.content.ClipData.newPlainText(
                    "HideSpace app", packageName);

            View.DragShadowBuilder shadow =
                new View.DragShadowBuilder(v);

            if (Build.VERSION.SDK_INT >= 24) {
                v.startDragAndDrop(
                    clip, shadow, packageName, 0);
            } else {
                v.startDrag(
                    clip, shadow, packageName, 0);
            }

            return true;
        });

        appIcon.setOnDragListener((v, event) -> {

            switch (event.getAction()) {

                case android.view.DragEvent.ACTION_DRAG_STARTED:
                    return true;

                case android.view.DragEvent.ACTION_DRAG_ENTERED:
                    v.setBackground(makeRoundedBackground(
                        0x665B8DEF, dp(16)));
                    return true;

                case android.view.DragEvent.ACTION_DRAG_EXITED:
                    v.setBackground(null);
                    return true;

                case android.view.DragEvent.ACTION_DROP:

                    String draggedPackage =
                        (String) event.getLocalState();

                    if (draggedPackage == null ||
                        draggedPackage.equals(packageName)) {
                        return true;
                    }

                    int from = homeAppOrder.indexOf(
                        draggedPackage);

                    int to = homeAppOrder.indexOf(
                        packageName);

                    if (from >= 0 && to >= 0) {

                        String moved =
                            homeAppOrder.remove(from);

                        homeAppOrder.add(to, moved);

                        preferences.edit()
                            .putString(
                                "home_app_order",
                                String.join("\n", homeAppOrder))
                            .apply();

                        showHome();
                    }

                    return true;

                case android.view.DragEvent.ACTION_DRAG_ENDED:
                    v.setBackground(selectionMode &&
                        selectedApps.contains(packageName)
                        ? makeRoundedBackground(
                            0x665B8DEF, dp(16))
                        : null);
                    return true;
            }

            return true;
        });

        GridLayout.LayoutParams params =
            new GridLayout.LayoutParams();

        params.width = cellWidth;
        params.height = dp(115);
        params.setGravity(Gravity.CENTER);

        parent.addView(appIcon, params);
    }

    private void addDockIcon(
        LinearLayout parent, ResolveInfo app) {

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(app.loadIcon(getPackageManager()));
        } catch (Exception ignored) {}

        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(dp(12), dp(7), dp(12), dp(7));

        icon.setOnClickListener(v -> launchApp(app));

        parent.addView(icon,
            new LinearLayout.LayoutParams(0, dp(78), 1));
    }

    private View createAppIcon(
        ResolveInfo app, boolean showLabel) {

        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(4), dp(8), dp(4), dp(8));

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(app.loadIcon(getPackageManager()));
        } catch (Exception ignored) {}

        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);

        item.addView(icon,
            new LinearLayout.LayoutParams(dp(60), dp(60)));

        if (showLabel) {
            TextView label = new TextView(this);

            label.setText(app.loadLabel(getPackageManager()));
            label.setTextColor(Color.WHITE);
            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            label.setMinLines(1);
            label.setEllipsize(
                android.text.TextUtils.TruncateAt.END);

            item.addView(label,
                new LinearLayout.LayoutParams(-1, -2));
        }

        item.setOnClickListener(v -> launchApp(app));

        item.setOnLongClickListener(v -> {
            showAppOptions(app);
            return true;
        });

        return item;
    }

    private View createDrawerAppIcon(ResolveInfo app) {

        View item = createAppIcon(app, true);

        String packageName = app.activityInfo.packageName;

        updateDrawerSelectionAppearance(item, packageName);

        item.setOnClickListener(v -> {
            if (drawerSelectionMode) {
                if (drawerSelectedApps.contains(packageName)) {
                    drawerSelectedApps.remove(packageName);
                } else {
                    drawerSelectedApps.add(packageName);
                }

                if (drawerRefresh != null) {
                    drawerRefresh.run();
                }
            } else {
                launchApp(app);
            }
        });

        item.setOnLongClickListener(v -> {
            showDrawerAppOptions(app);
            return true;
        });

        return item;
    }

    private void updateDrawerSelectionAppearance(
        View item, String packageName) {

        item.setBackground(
            drawerSelectionMode &&
            drawerSelectedApps.contains(packageName)
            ? makeRoundedBackground(0x665B8DEF, dp(16))
            : null);
    }

    private void uninstallSelectedDrawerApps() {

        if (drawerSelectedApps.isEmpty()) {
            Toast.makeText(this,
                "Select applications first",
                Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
            .setTitle("Uninstall applications")
            .setMessage(
                "Android will ask you to confirm each uninstall. "
                + "Some system applications cannot be uninstalled.")
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CONTINUE", (dialog, which) -> {

                List<String> packages =
                    new ArrayList<>(drawerSelectedApps);

                drawerSelectionMode = false;
                drawerSelectedApps.clear();

                if (drawerRefresh != null) {
                    drawerRefresh.run();
                }

                if (!packages.isEmpty()) {
                    uninstallAppByPackage(packages.get(0));
                }
            })
            .show();
    }

    private void uninstallAppByPackage(String packageName) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE);
            intent.setData(android.net.Uri.parse(
                "package:" + packageName));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this,
                "Unable to open uninstall screen",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void showDrawerAppOptions(ResolveInfo app) {

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(12), dp(8), dp(12), dp(8));
        menu.setBackground(makeRoundedBackground(
            Color.WHITE, dp(18)));

        PopupWindow popup = new PopupWindow(
            menu, dp(270), -2, true);

        popup.setBackgroundDrawable(
            new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT));

        popup.setElevation(dp(20));
        popup.setOutsideTouchable(true);

        addPopupOption(menu, "Add to home", () -> {
            popup.dismiss();
            addAppToHome(app);
        });

        addPopupOption(menu, "Select", () -> {
            popup.dismiss();

            drawerSelectionMode = true;
            drawerSelectedApps.add(
                app.activityInfo.packageName);

            if (drawerRefresh != null) drawerRefresh.run();
        });

        addPopupOption(menu, "Uninstall", () -> {
            popup.dismiss();
            uninstallApp(app);
        });

        addPopupOption(menu, "Private management", () -> {
            popup.dismiss();
            showPasswordDialog();
        });

        popup.showAtLocation(
            getWindow().getDecorView(),
            Gravity.CENTER, 0, 0);
    }

    private void showDrawer() {
        drawerOpen = true;
        loadApps();
        createSurface();

        // Blur wallpaper on Android 12 and newer.
        if (Build.VERSION.SDK_INT >= 31) {
            wallpaper.setRenderEffect(
                RenderEffect.createBlurEffect(
                    24f, 24f, Shader.TileMode.CLAMP));
        }

        // Dark translucent overlay
        View shade = new View(this);
        shade.setBackgroundColor(0x55000000);

        surface.addView(shade,
            new FrameLayout.LayoutParams(-1, -1));

        content.setPadding(
            dp(18), dp(16), dp(18), dp(8));

        // Search bar
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search");
        search.setTextSize(17);
        search.setHintTextColor(0xCCFFFFFF);
        search.setTextColor(Color.WHITE);
        search.setPadding(dp(20), 0, dp(15), 0);
        search.setBackground(makeRoundedBackground(
            0x665E5656, dp(35)));

        content.addView(search,
            new LinearLayout.LayoutParams(-1, dp(55)));

        // Samsung One UI-inspired selection toolbar
        drawerSelectionBar = new LinearLayout(this);
        drawerSelectionBar.setGravity(Gravity.CENTER_VERTICAL);
        drawerSelectionBar.setOrientation(LinearLayout.HORIZONTAL);
        drawerSelectionBar.setPadding(
            dp(14), dp(8), dp(14), dp(8));

        drawerSelectionBar.setBackground(
            makeRoundedBackground(0xEE292929, dp(24)));

        drawerSelectionCount = new TextView(this);
        drawerSelectionCount.setTextColor(Color.WHITE);
        drawerSelectionCount.setTextSize(14);
        drawerSelectionCount.setTypeface(null, Typeface.BOLD);

        drawerSelectionBar.addView(
            drawerSelectionCount,
            new LinearLayout.LayoutParams(0, -2, 1));

        TextView uninstall = new TextView(this);
        uninstall.setText("Uninstall");
        uninstall.setTextColor(Color.WHITE);
        uninstall.setTextSize(14);
        uninstall.setGravity(Gravity.CENTER);
        uninstall.setPadding(dp(14), dp(10), dp(14), dp(10));
        uninstall.setBackground(
            makeRoundedBackground(0xFF454545, dp(20)));

        uninstall.setOnClickListener(v ->
            uninstallSelectedDrawerApps());

        drawerSelectionBar.addView(uninstall);

        TextView cancel = new TextView(this);
        cancel.setText("Cancel");
        cancel.setTextColor(0xFFBBBBBB);
        cancel.setTextSize(14);
        cancel.setPadding(dp(14), dp(10), dp(4), dp(10));

        cancel.setOnClickListener(v -> {
            drawerSelectionMode = false;
            drawerSelectedApps.clear();
            if (drawerRefresh != null) drawerRefresh.run();
        });

        drawerSelectionBar.addView(cancel);

        drawerSelectionBar.setVisibility(View.GONE);

        LinearLayout.LayoutParams selectionParams =
            new LinearLayout.LayoutParams(-1, -2);

        selectionParams.topMargin = dp(10);
        selectionParams.bottomMargin = dp(8);

        content.addView(drawerSelectionBar, selectionParams);

        // Horizontally swipeable application pages
        HorizontalScrollView pager = new HorizontalScrollView(this);
        pager.setHorizontalScrollBarEnabled(false);
        pager.setFillViewport(true);
        pager.setSmoothScrollingEnabled(true);
        pager.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout pagesContainer = new LinearLayout(this);
        pagesContainer.setOrientation(LinearLayout.HORIZONTAL);

        pager.addView(pagesContainer);

        content.addView(pager,
            new LinearLayout.LayoutParams(-1, 0, 1));

        // Page indicators
        LinearLayout indicators = new LinearLayout(this);
        indicators.setGravity(Gravity.CENTER);
        indicators.setPadding(0, dp(12), 0, dp(10));

        content.addView(indicators);

        drawerRefresh = () -> {

            if (drawerSelectionBar != null) {
                drawerSelectionBar.setVisibility(
                    drawerSelectionMode ? View.VISIBLE : View.GONE);

                drawerSelectionCount.setText(
                    drawerSelectedApps.size() + " selected");
            }

            String query = search.getText().toString()
                .toLowerCase(Locale.ROOT).trim();

            List<ResolveInfo> filtered = new ArrayList<>();

            for (ResolveInfo app : visibleApps) {
                String name = app.loadLabel(getPackageManager())
                    .toString();

                if (name.toLowerCase(Locale.ROOT).contains(query)) {
                    filtered.add(app);
                }
            }

            pagesContainer.removeAllViews();
            indicators.removeAllViews();

            int perPage = 16;
            int pageCount = Math.max(1,
                (filtered.size() + perPage - 1) / perPage);

            int screenWidth = getResources()
                .getDisplayMetrics().widthPixels;

            int pageWidth = screenWidth - dp(36);
            int columns = 4;

            for (int page = 0; page < pageCount; page++) {

                GridLayout grid = new GridLayout(this);
                grid.setColumnCount(columns);
                grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);

                LinearLayout pageLayout = new LinearLayout(this);
                pageLayout.setOrientation(LinearLayout.VERTICAL);
                pageLayout.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);

                int first = page * perPage;
                int last = Math.min(first + perPage, filtered.size());

                for (int i = first; i < last; i++) {
                    ResolveInfo app = filtered.get(i);

                    View item = createDrawerAppIcon(app);

                    GridLayout.LayoutParams params =
                        new GridLayout.LayoutParams();

                    params.width = pageWidth / columns;
                    params.height = dp(105);
                    params.setGravity(Gravity.CENTER);

                    grid.addView(item, params);
                }

                pageLayout.addView(grid);

                pagesContainer.addView(pageLayout,
                    new LinearLayout.LayoutParams(pageWidth, -1));

                TextView dot = new TextView(this);
                dot.setText("●");
                dot.setTextSize(12);
                dot.setTextColor(page == 0
                    ? Color.WHITE : 0x99FFFFFF);
                dot.setPadding(dp(6), 0, dp(6), 0);

                final int targetPage = page;

                dot.setOnClickListener(v ->
                    pager.smoothScrollTo(targetPage * pageWidth, 0));

                indicators.addView(dot);
            }

            pager.scrollTo(0, 0);

            pager.setOnScrollChangeListener(
                (View v, int x, int y, int oldX, int oldY) -> {
                    int current = Math.min(
                        pageCount - 1,
                        Math.max(0, (x + pageWidth / 2) / pageWidth));

                    for (int i = 0; i < indicators.getChildCount(); i++) {
                        TextView dot = (TextView) indicators.getChildAt(i);
                        dot.setTextColor(i == current
                            ? Color.WHITE : 0x99FFFFFF);
                    }
                });
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(
                CharSequence s, int st, int before, int count) {
                if (drawerRefresh != null) drawerRefresh.run();
            }

            @Override
            public void afterTextChanged(Editable e) {}
        });

        if (drawerRefresh != null) drawerRefresh.run();
    }

    private android.graphics.drawable.GradientDrawable
        makeRoundedBackground(int color, int radius) {

        android.graphics.drawable.GradientDrawable bg =
            new android.graphics.drawable.GradientDrawable();

        bg.setColor(color);
        bg.setCornerRadius(radius);

        return bg;
    }

    private void launchApp(ResolveInfo app) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);

            intent.setComponent(new ComponentName(
                app.activityInfo.packageName,
                app.activityInfo.name));

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            startActivity(intent);

        } catch (Exception e) {
            Toast.makeText(this,
                "Unable to open application",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void showDrawerAppOptions(ResolveInfo app) {

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(12), dp(8), dp(12), dp(8));
        menu.setBackground(makeRoundedBackground(
            Color.WHITE, dp(18)));

        PopupWindow popup = new PopupWindow(
            menu, dp(270), -2, true);

        popup.setBackgroundDrawable(
            new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT));

        popup.setElevation(dp(20));
        popup.setOutsideTouchable(true);

        addPopupOption(menu, "Select", () -> {
            popup.dismiss();

            drawerSelectionMode = true;
            drawerSelectedApps.add(
                app.activityInfo.packageName);

            if (drawerRefresh != null) drawerRefresh.run();
        });

        addPopupOption(menu, "Uninstall", () -> {
            popup.dismiss();
            uninstallApp(app);
        });

        addPopupOption(menu, "Private management", () -> {
            popup.dismiss();
            showPasswordDialog();
        });

        popup.showAtLocation(
            getWindow().getDecorView(),
            Gravity.CENTER, 0, 0);
    }

    private void showDrawer() {
        drawerOpen = true;
        loadApps();
        createSurface();

        // Blur wallpaper on Android 12 and newer.
        if (Build.VERSION.SDK_INT >= 31) {
            wallpaper.setRenderEffect(
                RenderEffect.createBlurEffect(
                    24f, 24f, Shader.TileMode.CLAMP));
        }

        // Dark translucent overlay
        View shade = new View(this);
        shade.setBackgroundColor(0x55000000);

        surface.addView(shade,
            new FrameLayout.LayoutParams(-1, -1));

        content.setPadding(
            dp(18), dp(16), dp(18), dp(8));

        // Search bar
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search");
        search.setTextSize(17);
        search.setHintTextColor(0xCCFFFFFF);
        search.setTextColor(Color.WHITE);
        search.setPadding(dp(20), 0, dp(15), 0);
        search.setBackground(makeRoundedBackground(
            0x665E5656, dp(35)));

        content.addView(search,
            new LinearLayout.LayoutParams(-1, dp(55)));

        // Samsung One UI-inspired selection toolbar
        drawerSelectionBar = new LinearLayout(this);
        drawerSelectionBar.setGravity(Gravity.CENTER_VERTICAL);
        drawerSelectionBar.setOrientation(LinearLayout.HORIZONTAL);
        drawerSelectionBar.setPadding(
            dp(14), dp(8), dp(14), dp(8));

        drawerSelectionBar.setBackground(
            makeRoundedBackground(0xEE292929, dp(24)));

        drawerSelectionCount = new TextView(this);
        drawerSelectionCount.setTextColor(Color.WHITE);
        drawerSelectionCount.setTextSize(14);
        drawerSelectionCount.setTypeface(null, Typeface.BOLD);

        drawerSelectionBar.addView(
            drawerSelectionCount,
            new LinearLayout.LayoutParams(0, -2, 1));

        TextView uninstall = new TextView(this);
        uninstall.setText("Uninstall");
        uninstall.setTextColor(Color.WHITE);
        uninstall.setTextSize(14);
        uninstall.setGravity(Gravity.CENTER);
        uninstall.setPadding(dp(14), dp(10), dp(14), dp(10));
        uninstall.setBackground(
            makeRoundedBackground(0xFF454545, dp(20)));

        uninstall.setOnClickListener(v ->
            uninstallSelectedDrawerApps());

        drawerSelectionBar.addView(uninstall);

        TextView cancel = new TextView(this);
        cancel.setText("Cancel");
        cancel.setTextColor(0xFFBBBBBB);
        cancel.setTextSize(14);
        cancel.setPadding(dp(14), dp(10), dp(4), dp(10));

        cancel.setOnClickListener(v -> {
            drawerSelectionMode = false;
            drawerSelectedApps.clear();
            if (drawerRefresh != null) drawerRefresh.run();
        });

        drawerSelectionBar.addView(cancel);

        drawerSelectionBar.setVisibility(View.GONE);

        LinearLayout.LayoutParams selectionParams =
            new LinearLayout.LayoutParams(-1, -2);

        selectionParams.topMargin = dp(10);
        selectionParams.bottomMargin = dp(8);

        content.addView(drawerSelectionBar, selectionParams);

        // Horizontally swipeable application pages
        HorizontalScrollView pager = new HorizontalScrollView(this);
        pager.setHorizontalScrollBarEnabled(false);
        pager.setFillViewport(true);
        pager.setSmoothScrollingEnabled(true);
        pager.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout pagesContainer = new LinearLayout(this);
        pagesContainer.setOrientation(LinearLayout.HORIZONTAL);

        pager.addView(pagesContainer);

        content.addView(pager,
            new LinearLayout.LayoutParams(-1, 0, 1));

        // Page indicators
        LinearLayout indicators = new LinearLayout(this);
        indicators.setGravity(Gravity.CENTER);
        indicators.setPadding(0, dp(12), 0, dp(10));

        content.addView(indicators);

        drawerRefresh = () -> {

            if (drawerSelectionBar != null) {
                drawerSelectionBar.setVisibility(
                    drawerSelectionMode ? View.VISIBLE : View.GONE);

                drawerSelectionCount.setText(
                    drawerSelectedApps.size() + " selected");
            }

            String query = search.getText().toString()
                .toLowerCase(Locale.ROOT).trim();

            List<ResolveInfo> filtered = new ArrayList<>();

            for (ResolveInfo app : visibleApps) {
                String name = app.loadLabel(getPackageManager())
                    .toString();

                if (name.toLowerCase(Locale.ROOT).contains(query)) {
                    filtered.add(app);
                }
            }

            pagesContainer.removeAllViews();
            indicators.removeAllViews();

            int perPage = 16;
            int pageCount = Math.max(1,
                (filtered.size() + perPage - 1) / perPage);

            int screenWidth = getResources()
                .getDisplayMetrics().widthPixels;

            int pageWidth = screenWidth - dp(36);
            int columns = 4;

            for (int page = 0; page < pageCount; page++) {

                GridLayout grid = new GridLayout(this);
                grid.setColumnCount(columns);
                grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);

                LinearLayout pageLayout = new LinearLayout(this);
                pageLayout.setOrientation(LinearLayout.VERTICAL);
                pageLayout.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);

                int first = page * perPage;
                int last = Math.min(first + perPage, filtered.size());

                for (int i = first; i < last; i++) {
                    ResolveInfo app = filtered.get(i);

                    View item = createDrawerAppIcon(app);

                    GridLayout.LayoutParams params =
                        new GridLayout.LayoutParams();

                    params.width = pageWidth / columns;
                    params.height = dp(105);
                    params.setGravity(Gravity.CENTER);

                    grid.addView(item, params);
                }

                pageLayout.addView(grid);

                pagesContainer.addView(pageLayout,
                    new LinearLayout.LayoutParams(pageWidth, -1));

                TextView dot = new TextView(this);
                dot.setText("●");
                dot.setTextSize(12);
                dot.setTextColor(page == 0
                    ? Color.WHITE : 0x99FFFFFF);
                dot.setPadding(dp(6), 0, dp(6), 0);

                final int targetPage = page;

                dot.setOnClickListener(v ->
                    pager.smoothScrollTo(targetPage * pageWidth, 0));

                indicators.addView(dot);
            }

            pager.scrollTo(0, 0);

            pager.setOnScrollChangeListener(
                (View v, int x, int y, int oldX, int oldY) -> {
                    int current = Math.min(
                        pageCount - 1,
                        Math.max(0, (x + pageWidth / 2) / pageWidth));

                    for (int i = 0; i < indicators.getChildCount(); i++) {
                        TextView dot = (TextView) indicators.getChildAt(i);
                        dot.setTextColor(i == current
                            ? Color.WHITE : 0x99FFFFFF);
                    }
                });
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(
                CharSequence s, int st, int before, int count) {
                if (drawerRefresh != null) drawerRefresh.run();
            }

            @Override
            public void afterTextChanged(Editable e) {}
        });

        if (drawerRefresh != null) drawerRefresh.run();
    }

    private android.graphics.drawable.GradientDrawable
        makeRoundedBackground(int color, int radius) {

        android.graphics.drawable.GradientDrawable bg =
            new android.graphics.drawable.GradientDrawable();

        bg.setColor(color);
        bg.setCornerRadius(radius);

        return bg;
    }

    private void launchApp(ResolveInfo app) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);

            intent.setComponent(new ComponentName(
                app.activityInfo.packageName,
                app.activityInfo.name));

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            startActivity(intent);

        } catch (Exception e) {
            Toast.makeText(this,
                "Unable to open application",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppOptions(ResolveInfo app) {

        String name = app.loadLabel(getPackageManager()).toString();

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(12), dp(8), dp(12), dp(8));
        menu.setBackground(makeRoundedBackground(
            Color.WHITE, dp(12)));

        PopupWindow popup = new PopupWindow(
            menu, dp(260), -2, true);

        popup.setBackgroundDrawable(
            new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT));

        popup.setElevation(dp(16));
        popup.setOutsideTouchable(true);

        addPopupOption(menu, "Uninstall", () -> {
            popup.dismiss();
            uninstallApp(app);
        });

        addPopupOption(menu, "Select", () -> {
            popup.dismiss();
            selectionMode = true;
            selectedApps.clear();
            selectedApps.add(app.activityInfo.packageName);
            showHome();
        });

        addPopupOption(menu, "Remove", () -> {
            popup.dismiss();
            removeHomeApp(app);
        });

        addPopupOption(menu, "Private management", () -> {
            popup.dismiss();
            showPasswordDialog();
        });

        View anchor = getWindow().getDecorView();

        popup.showAtLocation(
            anchor, Gravity.CENTER, 0, 0);
    }

    private void addAppToHome(ResolveInfo app) {

        String packageName = app.activityInfo.packageName;

        homeRemovedApps.remove(packageName);

        int perPage = 4;
        Map<Integer, Integer> pageCounts = new HashMap<>();

        List<ResolveInfo> installed = new ArrayList<>();

        for (ResolveInfo item : visibleApps) {
            if (!homeRemovedApps.contains(
                item.activityInfo.packageName)) {
                installed.add(item);
            }
        }

        for (int i = 0; i < installed.size(); i++) {
            String pkg = installed.get(i).activityInfo.packageName;

            if (pkg.equals(packageName)) continue;

            int page = preferences.getInt(
                "home_page_" + pkg, i / perPage);

            pageCounts.put(page,
                pageCounts.getOrDefault(page, 0) + 1);
        }

        // Always retain two pages initially.
        int targetPage = 0;

        while (pageCounts.getOrDefault(targetPage, 0) >= perPage) {
            targetPage++;
        }

        preferences.edit()
            .putStringSet(
                "home_removed_apps",
                new HashSet<>(homeRemovedApps))
            .putInt(
                "home_page_" + packageName,
                targetPage)
            .remove("home_position_" + packageName + "_x")
            .remove("home_position_" + packageName + "_y")
            .apply();

        homePage = targetPage;

        selectionMode = false;
        selectedApps.clear();

        showHome();

        Toast.makeText(this,
            "App added to home screen",
            Toast.LENGTH_SHORT).show();
    }

    private void addPopupOption(
        LinearLayout menu, String title, Runnable action) {

        TextView option = new TextView(this);
        option.setText(title);
        option.setTextColor(Color.rgb(35, 35, 35));
        option.setTextSize(16);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setPadding(dp(18), dp(16), dp(18), dp(16));

        option.setOnClickListener(v -> action.run());

        menu.addView(option);
    }

    private void uninstallApp(ResolveInfo app) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE);
            intent.setData(android.net.Uri.parse(
                "package:" + app.activityInfo.packageName));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this,
                "Unable to uninstall application",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void removeHomeApp(ResolveInfo app) {
        homeRemovedApps.add(app.activityInfo.packageName);

        preferences.edit()
            .putStringSet("home_removed_apps",
                new HashSet<>(homeRemovedApps))
            .apply();

        selectedApps.remove(app.activityInfo.packageName);
        showHome();
    }

    private void removeSelectedApps() {
        homeRemovedApps.addAll(selectedApps);

        preferences.edit()
            .putStringSet("home_removed_apps",
                new HashSet<>(homeRemovedApps))
            .apply();

        selectedApps.clear();
        selectionMode = false;
        showHome();

        Toast.makeText(this,
            "Selected apps removed from home",
            Toast.LENGTH_SHORT).show();
    }

    private void showPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Enter password");
        input.setSingleLine(true);
        input.setInputType(
            InputType.TYPE_CLASS_NUMBER |
            InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        new AlertDialog.Builder(this)
            .setTitle("Private Management")
            .setMessage("Enter your password to continue.")
            .setView(input)
            .setPositiveButton("UNLOCK", (dialog, which) -> {
                if (verifyPassword(
                    input.getText().toString())) {
                    showManager();
                } else {
                    Toast.makeText(this,
                        "Incorrect password",
                        Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    private void showManager() {
        drawerOpen = false;
        createSurface();

        content.setPadding(dp(20), dp(30), dp(20), dp(10));

        TextView title = new TextView(this);
        title.setText("Private Management");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setPadding(0, 0, 0, dp(15));

        content.addView(title);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(list);

        content.addView(scroll,
            new LinearLayout.LayoutParams(-1, 0, 1));

        for (ResolveInfo app : allApps) {

            String packageName = app.activityInfo.packageName;
            String name = app.loadLabel(getPackageManager())
                .toString();

            boolean hidden = getHiddenApps().contains(packageName);

            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));

            ImageView icon = new ImageView(this);

            try {
                icon.setImageDrawable(app.loadIcon(getPackageManager()));
            } catch (Exception ignored) {}

            row.addView(icon,
                new LinearLayout.LayoutParams(dp(45), dp(45)));

            TextView label = new TextView(this);
            label.setText(name);
            label.setTextColor(Color.WHITE);
            label.setPadding(dp(12), 0, 0, 0);

            row.addView(label,
                new LinearLayout.LayoutParams(0, -2, 1));

            Button action = new Button(this);
            action.setText(hidden ? "UNHIDE" : "HIDE");

            action.setOnClickListener(v -> {
                Set<String> apps = getHiddenApps();

                if (apps.contains(packageName)) {
                    apps.remove(packageName);
                } else {
                    apps.add(packageName);
                }

                saveHiddenApps(apps);
                showManager();
            });

            row.addView(action);
            list.addView(row);
        }

        Button back = new Button(this);
        back.setText("BACK TO HOME");
        back.setOnClickListener(v -> showHome());

        content.addView(back);
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            showHome();
        } else {
            showHome();
        }
    }
}
