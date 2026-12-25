package com.hidespace.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.*;
import android.content.pm.*;
import android.text.InputType;

import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;

public class MainActivity extends Activity {

    private LinearLayout root;
    private SharedPreferences preferences;

    private static final String SALT =
        "SGlkZVNwYWNlLXYxLUZhdGltYQ==";

    private static final String PASSWORD_HASH =
        "zk0Hf3Wv7bGBBTpk3yoK6YEAmTllH66f+NPWDQNh5Uk=";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(
            "HideSpace", MODE_PRIVATE);

        showHome();
    }

    private boolean verifyPassword(String password) {
        try {
            byte[] salt = Base64.decode(SALT, Base64.DEFAULT);

            PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(),
                salt,
                120000,
                256
            );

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
            .putStringSet("hidden_apps", new HashSet<>(apps))
            .apply();
    }

    private List<ResolveInfo> getInstalledApps() {

        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        PackageManager pm = getPackageManager();

        List<ResolveInfo> apps =
            pm.queryIntentActivities(intent, 0);

        apps.sort((a, b) ->
            a.loadLabel(pm).toString()
            .compareToIgnoreCase(
                b.loadLabel(pm).toString()));

        return apps;
    }

    private void setupRoot(String title) {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(245, 246, 250));
        root.setPadding(20, 20, 20, 20);

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(27);
        heading.setTextColor(Color.rgb(20, 28, 45));
        heading.setPadding(5, 15, 5, 20);

        root.addView(heading);

        setContentView(root);
    }

    private void showHome() {

        setupRoot("HideSpace");

        TextView subtitle = new TextView(this);
        subtitle.setText("Your privacy. Your control.");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.DKGRAY);

        root.addView(subtitle);

        Button manager = new Button(this);
        manager.setText("PRIVATE MANAGEMENT");

        manager.setOnClickListener(v -> showPasswordDialog());

        root.addView(manager);

        TextView label = new TextView(this);
        label.setText("YOUR APPLICATIONS");
        label.setTextSize(17);
        label.setTextColor(Color.BLACK);
        label.setPadding(5, 25, 5, 15);

        root.addView(label);

        ScrollView scroll = new ScrollView(this);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(list);

        root.addView(scroll, new LinearLayout.LayoutParams(
            -1, 0, 1));

        Set<String> hidden = getHiddenApps();

        for (ResolveInfo app : getInstalledApps()) {

            String packageName = app.activityInfo.packageName;

            if (packageName.equals(getPackageName())) continue;

            if (hidden.contains(packageName)) continue;

            addAppRow(list, app, false);
        }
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

        setupRoot("Application Manager");

        TextView subtitle = new TextView(this);
        subtitle.setText(
            "Hide or unhide applications on your device.");
        subtitle.setTextColor(Color.DKGRAY);

        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(list);

        root.addView(scroll, new LinearLayout.LayoutParams(
            -1, 0, 1));

        for (ResolveInfo app : getInstalledApps()) {

            if (app.activityInfo.packageName.equals(
                getPackageName())) continue;

            addAppRow(list, app, true);
        }

        Button back = new Button(this);
        back.setText("BACK TO HOME");

        back.setOnClickListener(v -> showHome());

        root.addView(back);
    }

    private void addAppRow(
        LinearLayout list,
        ResolveInfo app,
        boolean management) {

        PackageManager pm = getPackageManager();

        String packageName = app.activityInfo.packageName;
        String name = app.loadLabel(pm).toString();

        boolean hidden = getHiddenApps().contains(packageName);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(5, 10, 5, 10);

        ImageView icon = new ImageView(this);

        try {
            icon.setImageDrawable(app.loadIcon(pm));
        } catch (Exception ignored) {}

        row.addView(icon, new LinearLayout.LayoutParams(
            48, 48));

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(16);
        label.setTextColor(Color.BLACK);
        label.setPadding(15, 0, 5, 0);

        label.setLayoutParams(new LinearLayout.LayoutParams(
            0, -2, 1));

        row.addView(label);

        if (management) {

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

                Toast.makeText(this,
                    name + (hidden ? " unhidden" : " hidden"),
                    Toast.LENGTH_SHORT).show();
            });

            row.addView(action);

        } else {

            row.setOnClickListener(v -> launchApp(app));
        }

        list.addView(row);

        View divider = new View(this);
        divider.setBackgroundColor(Color.LTGRAY);

        list.addView(divider, new LinearLayout.LayoutParams(
            -1, 1));
    }

    private void launchApp(ResolveInfo app) {

        String packageName = app.activityInfo.packageName;

        Intent launch = getPackageManager()
            .getLaunchIntentForPackage(packageName);

        if (launch != null) {
            try {
                startActivity(launch);
            } catch (Exception e) {
                Toast.makeText(this,
                    "Unable to open application",
                    Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onBackPressed() {
        showHome();
    }
}
