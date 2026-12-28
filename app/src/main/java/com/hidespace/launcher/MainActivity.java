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
                                if (dx < 0) homePage++;
                                else homePage = Math.max(0, homePage - 1);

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

        // Home application area
        LinearLayout homeGrid = new LinearLayout(this);
        homeGrid.setOrientation(LinearLayout.VERTICAL);
        homeGrid.setGravity(Gravity.CENTER);

        int start = homePage * 4;
        int end = Math.min(start + 4, visibleApps.size());

        if (start >= visibleApps.size() && homePage > 0) {
            homePage = 0;
            start = 0;
            end = Math.min(4, visibleApps.size());
        }

        for (int i = start; i < end; i++) {
            addHomeIcon(homeGrid, visibleApps.get(i));
        }

        content.addView(homeGrid,
            new LinearLayout.LayoutParams(-1, 0, 1));

        // Page indicators
        LinearLayout indicators = new LinearLayout(this);
        indicators.setGravity(Gravity.CENTER);
        indicators.setPadding(0, dp(10), 0, dp(15));

        int pages = Math.max(1,
            (visibleApps.size() + 3) / 4);

        for (int i = 0; i < pages; i++) {
            TextView dot = new TextView(this);
            dot.setText(i == homePage ? "●" : "●");
            dot.setTextSize(13);
            dot.setTextColor(i == homePage
                ? Color.WHITE : 0x99FFFFFF);
            dot.setPadding(dp(7), 0, dp(7), 0);

            final int page = i;

            dot.setOnClickListener(v -> {
                homePage = page;
                showHome();
            });

            indicators.addView(dot);
        }

        content.addView(indicators);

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
        LinearLayout parent, ResolveInfo app) {

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setOrientation(LinearLayout.HORIZONTAL);

        row.addView(createAppIcon(app, true),
            new LinearLayout.LayoutParams(0, -2, 1));

        parent.addView(row,
            new LinearLayout.LayoutParams(-1, -2));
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
            label.setTextSize(12);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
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

        // Application grid
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);

        scroll.addView(grid);

        content.addView(scroll,
            new LinearLayout.LayoutParams(-1, 0, 1));

        TextView pageLabel = new TextView(this);
        pageLabel.setText("●  ●  ●  ●  ●  ●");
        pageLabel.setTextColor(0xCCFFFFFF);
        pageLabel.setGravity(Gravity.CENTER);
        pageLabel.setPadding(0, dp(12), 0, dp(10));

        content.addView(pageLabel);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(
                CharSequence s, int st, int before, int count) {
                populateGrid(grid, s.toString());
            }

            @Override
            public void afterTextChanged(Editable e) {}
        });

        populateGrid(grid, "");
    }

    private void populateGrid(
        GridLayout grid, String query) {

        grid.removeAllViews();

        int width = getResources().getDisplayMetrics().widthPixels;
        int cell = width / 4;

        for (ResolveInfo app : visibleApps) {

            String name = app.loadLabel(getPackageManager())
                .toString();

            if (!name.toLowerCase(Locale.ROOT)
                .contains(query.toLowerCase(Locale.ROOT))) {
                continue;
            }

            View item = createAppIcon(app, true);

            GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

            params.width = cell;
            params.height = dp(112);
            params.setGravity(Gravity.CENTER);

            grid.addView(item, params);
        }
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
        String name = app.loadLabel(getPackageManager())
            .toString();

        new AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(new String[]{
                "Open application",
                "Private management"
            }, (dialog, which) -> {
                if (which == 0) {
                    launchApp(app);
                } else {
                    showPasswordDialog();
                }
            })
            .show();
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
