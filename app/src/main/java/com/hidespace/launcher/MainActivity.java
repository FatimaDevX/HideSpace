package com.hidespace.launcher;

import android.app.*;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.content.pm.*;
import android.text.*;
import android.text.InputType;

import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;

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

    private static final int PAGE_SIZE = 8;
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

        loadApps();
        showHome();
    }

    private void loadApps() {
        allApps.clear();
        visibleApps.clear();

        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        PackageManager pm = getPackageManager();

        List<ResolveInfo> found =
            pm.queryIntentActivities(intent, 0);

        Set<String> hidden = getHiddenApps();

        for (ResolveInfo app : found) {
            String pkg = app.activityInfo.packageName;

            if (pkg.equals(getPackageName())) continue;

            allApps.add(app);

            if (!hidden.contains(pkg)) {
                visibleApps.add(app);
            }
        }

        Comparator<ResolveInfo> sorter = (a, b) ->
            a.loadLabel(pm).toString().compareToIgnoreCase(
                b.loadLabel(pm).toString());

        allApps.sort(sorter);
        visibleApps.sort(sorter);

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
        List<ResolveInfo> list, String pkg) {

        for (ResolveInfo app : list) {
            if (app.activityInfo.packageName.equals(pkg))
                return true;
        }

        return false;
    }

    private ResolveInfo findApp(String pkg) {
        for (ResolveInfo app : visibleApps) {
            if (app.activityInfo.packageName.equals(pkg))
                return app;
        }
        return null;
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

    // Persistent home-screen arrangement

    private ArrayList<String> getPageApps(int page) {
        String saved = preferences.getString(
            "home_page_" + page, "");

        ArrayList<String> result = new ArrayList<>();

        if (!saved.isEmpty()) {
            for (String pkg : saved.split("\\|")) {
                if (!pkg.isEmpty() &&
                    findApp(pkg) != null &&
                    !result.contains(pkg)) {
                    result.add(pkg);
                }
            }
        }

        return result;
    }

    private void savePageApps(int page, List<String> apps) {
        StringBuilder value = new StringBuilder();

        for (String pkg : apps) {
            if (pkg != null && !pkg.isEmpty()) {
                if (value.length() > 0) value.append("|");
                value.append(pkg);
            }
        }

        preferences.edit()
            .putString("home_page_" + page,
                value.toString()).apply();
    }

    private void addToHome(String pkg) {
        ArrayList<String> first = getPageApps(0);
        ArrayList<String> second = getPageApps(1);

        if (first.contains(pkg) || second.contains(pkg)) {
            Toast.makeText(this,
                "Already on home screen",
                Toast.LENGTH_SHORT).show();
            return;
        }

        if (first.size() < PAGE_SIZE) {
            first.add(pkg);
            savePageApps(0, first);
            homePage = 0;
        } else if (second.size() < PAGE_SIZE) {
            second.add(pkg);
            savePageApps(1, second);
            homePage = 1;
        } else {
            Toast.makeText(this,
                "Both home pages are full",
                Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this,
            "Added to home screen",
            Toast.LENGTH_SHORT).show();

        showHome();
    }

    private void removeFromHome(String pkg) {
        for (int page = 0; page < 2; page++) {
            ArrayList<String> apps = getPageApps(page);
            apps.remove(pkg);
            savePageApps(page, apps);
        }

        showHome();

        Toast.makeText(this,
            "Removed from home screen",
            Toast.LENGTH_SHORT).show();
    }

    private void createSurface() {
        surface = new FrameLayout(this);

        wallpaper = new ImageView(this);
        wallpaper.setScaleType(
            ImageView.ScaleType.CENTER_CROP);

        try {
            wallpaper.setImageDrawable(
                WallpaperManager.getInstance(this).getDrawable());
        } catch (Exception e) {
            wallpaper.setBackgroundColor(
                Color.rgb(35, 28, 30));
        }

        surface.addView(wallpaper,
            new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        surface.addView(content,
            new FrameLayout.LayoutParams(-1, -1));

        setContentView(surface);
    }

    // Home screen

    private void showHome() {
        drawerOpen = false;
        loadApps();
        createSurface();

        content.setPadding(
            dp(12), dp(30), dp(12), dp(8));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER);
        top.setOrientation(LinearLayout.VERTICAL);

        TextView clock = new TextView(this);
        clock.setText(android.text.format.DateFormat.format(
            "h:mm", System.currentTimeMillis()));
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(42);

        TextView date = new TextView(this);
        date.setText(android.text.format.DateFormat.format(
            "EEEE, d MMMM", System.currentTimeMillis()));
        date.setTextColor(Color.WHITE);
        date.setTextSize(15);

        top.addView(clock);
        top.addView(date);

        content.addView(top,
            new LinearLayout.LayoutParams(-1, 0, 2));

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(COLUMNS);
        grid.setRowCount(2);
        grid.setPadding(0, dp(10), 0, dp(10));

        ArrayList<String> apps = getPageApps(homePage);

        for (int i = 0; i < PAGE_SIZE; i++) {
            String pkg = i < apps.size() ? apps.get(i) : null;

            FrameLayout cell = new FrameLayout(this);
            cell.setTag(pkg);

            GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

            params.width = 0;
            params.height = dp(105);
            params.columnSpec =
                GridLayout.spec(i % COLUMNS, 1f);
            params.rowSpec =
                GridLayout.spec(i / COLUMNS);

            View item = null;

            if (pkg != null) {
                ResolveInfo app = findApp(pkg);

                if (app != null) {
                    item = createHomeIcon(app);
                    cell.addView(item,
                        new FrameLayout.LayoutParams(-1, -1));
                }
            }

            final int target = i;

            cell.setOnDragListener((v, event) -> {
                if (event.getAction() == DragEvent.ACTION_DROP) {
                    String source = event.getClipData()
                        .getItemAt(0).getText().toString();

                    moveHomeApp(source, homePage, target);
                    return true;
                }

                return true;
            });

            grid.addView(cell, params);
        }

        content.addView(grid,
            new LinearLayout.LayoutParams(-1, 0, 1));

        // Exactly two page indicators

        LinearLayout indicators = new LinearLayout(this);
        indicators.setGravity(Gravity.CENTER);
        indicators.setPadding(0, dp(10), 0, dp(15));

        for (int i = 0; i < 2; i++) {
            TextView dot = new TextView(this);
            dot.setText("●");
            dot.setTextSize(13);
            dot.setTextColor(homePage == i
                ? Color.WHITE : 0x66FFFFFF);
            dot.setPadding(dp(12), 0, dp(12), 0);

            final int page = i;

            dot.setOnClickListener(v -> {
                homePage = page;
                showHome();
            });

            indicators.addView(dot);
        }

        content.addView(indicators);

        // Dock

        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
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

        content.addView(hint);
    }

    private void moveHomeApp(
        String pkg, int page, int position) {

        ArrayList<String> apps = getPageApps(page);

        if (!apps.contains(pkg)) return;

        apps.remove(pkg);

        if (position > apps.size()) {
            position = apps.size();
        }

        apps.add(position, pkg);
        savePageApps(page, apps);

        showHome();
    }

    private View createHomeIcon(ResolveInfo app) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(3), dp(5), dp(3), dp(5));

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(
                app.loadIcon(getPackageManager()));
        } catch (Exception ignored) {}

        item.addView(icon,
            new LinearLayout.LayoutParams(dp(55), dp(55)));

        TextView label = new TextView(this);
        label.setText(app.loadLabel(getPackageManager()));
        label.setTextColor(Color.WHITE);
        label.setTextSize(11);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(
            android.text.TextUtils.TruncateAt.END);

        item.addView(label);

        item.setOnClickListener(v -> launchApp(app));

        item.setOnLongClickListener(v -> {
            showHomeOptions(app);
            return true;
        });

        item.setOnDragListener((v, event) -> {
            if (event.getAction() == DragEvent.ACTION_DROP) {
                String source = event.getClipData()
                    .getItemAt(0).getText().toString();

                moveHomeApp(source, homePage,
                    getPageApps(homePage).indexOf(
                        app.activityInfo.packageName));
                return true;
            }
            return true;
        });

        return item;
    }

    private void addDockIcon(
        LinearLayout parent, ResolveInfo app) {

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(
                app.loadIcon(getPackageManager()));
        } catch (Exception ignored) {}

        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(dp(12), dp(7), dp(12), dp(7));

        icon.setOnClickListener(v -> launchApp(app));

        parent.addView(icon,
            new LinearLayout.LayoutParams(0, dp(78), 1));
    }

    // App drawer

    private void showDrawer() {
        drawerOpen = true;
        loadApps();
        createSurface();

        if (Build.VERSION.SDK_INT >= 31) {
            wallpaper.setRenderEffect(
                RenderEffect.createBlurEffect(
                    24f, 24f, Shader.TileMode.CLAMP));
        }

        View shade = new View(this);
        shade.setBackgroundColor(0x55000000);

        surface.addView(shade,
            new FrameLayout.LayoutParams(-1, -1));

        content.setPadding(
            dp(18), dp(16), dp(18), dp(8));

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

        ScrollView scroll = new ScrollView(this);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);

        scroll.addView(grid);

        content.addView(scroll,
            new LinearLayout.LayoutParams(-1, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(
                CharSequence s, int st, int c, int a) {}

            public void onTextChanged(
                CharSequence s, int st, int before, int count) {
                populateGrid(grid, s.toString());
            }

            public void afterTextChanged(Editable e) {}
        });

        populateGrid(grid, "");
    }

    private void populateGrid(
        GridLayout grid, String query) {

        grid.removeAllViews();

        int width = getResources()
            .getDisplayMetrics().widthPixels;

        int cell = width / 4;

        for (ResolveInfo app : visibleApps) {
            String name = app.loadLabel(getPackageManager())
                .toString();

            if (!name.toLowerCase(Locale.ROOT)
                .contains(query.toLowerCase(Locale.ROOT))) {
                continue;
            }

            View item = createDrawerIcon(app);

            GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

            params.width = cell;
            params.height = dp(112);

            grid.addView(item, params);
        }
    }

    private View createDrawerIcon(ResolveInfo app) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(4), dp(8), dp(4), dp(8));

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(
                app.loadIcon(getPackageManager()));
        } catch (Exception ignored) {}

        item.addView(icon,
            new LinearLayout.LayoutParams(dp(55), dp(55)));

        TextView label = new TextView(this);
        label.setText(app.loadLabel(getPackageManager()));
        label.setTextColor(Color.WHITE);
        label.setTextSize(11);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(
            android.text.TextUtils.TruncateAt.END);

        item.addView(label);

        item.setOnClickListener(v -> launchApp(app));

        item.setOnLongClickListener(v -> {
            showDrawerOptions(app);
            return true;
        });

        return item;
    }

    // Application menus

    private void showHomeOptions(ResolveInfo app) {
        String name = app.loadLabel(getPackageManager())
            .toString();

        new AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(new String[]{
                "Remove application",
                "Private Management"
            }, (dialog, which) -> {
                if (which == 0) {
                    removeFromHome(
                        app.activityInfo.packageName);
                } else {
                    showPasswordDialog();
                }
            })
            .show();
    }

    private void showDrawerOptions(ResolveInfo app) {
        String name = app.loadLabel(getPackageManager())
            .toString();

        new AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(new String[]{
                "Uninstall application",
                "Add to home screen",
                "Private Management"
            }, (dialog, which) -> {
                if (which == 0) {
                    uninstallApp(app);
                } else if (which == 1) {
                    addToHome(app.activityInfo.packageName);
                } else {
                    showPasswordDialog();
                }
            })
            .show();
    }

    private void uninstallApp(ResolveInfo app) {
        String pkg = app.activityInfo.packageName;

        try {
            Intent intent = new Intent(
                Intent.ACTION_DELETE,
                android.net.Uri.parse("package:" + pkg));

            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this,
                "Unable to open uninstall screen",
                Toast.LENGTH_SHORT).show();
        }
    }

    private android.graphics.drawable.GradientDrawable
        makeRoundedBackground(int color, int radius) {

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(radius);

        return bg;
    }

    // Launch applications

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

    // Private management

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
        loadApps();
        createSurface();

        content.setPadding(
            dp(20), dp(30), dp(20), dp(10));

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
            String pkg = app.activityInfo.packageName;

            String name = app.loadLabel(getPackageManager())
                .toString();

            boolean hidden = getHiddenApps().contains(pkg);

            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));

            ImageView icon = new ImageView(this);

            try {
                icon.setImageDrawable(
                    app.loadIcon(getPackageManager()));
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

                if (apps.contains(pkg)) {
                    apps.remove(pkg);
                } else {
                    apps.add(pkg);
                }

                saveHiddenApps(apps);
                loadApps();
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
