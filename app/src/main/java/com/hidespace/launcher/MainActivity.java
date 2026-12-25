package com.hidespace.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.*;
import android.content.pm.*;
import java.util.*;

public class MainActivity extends Activity {

    private final String PASSWORD = "987654321";
    private LinearLayout root;
    private SharedPreferences preferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences("HideSpace", MODE_PRIVATE);

        showLogin();
    }

    private void showLogin() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(35, 35, 35, 35);
        root.setBackgroundColor(Color.rgb(16, 24, 39));

        TextView title = new TextView(this);
        title.setText("HideSpace");
        title.setTextSize(36);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("Enter your password to continue");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(16);
        subtitle.setGravity(Gravity.CENTER);

        EditText password = new EditText(this);
        password.setHint("Enter password");
        password.setSingleLine(true);
        password.setInputType(129);
        password.setTextColor(Color.WHITE);
        password.setHintTextColor(Color.LTGRAY);

        Button unlock = new Button(this);
        unlock.setText("UNLOCK");

        unlock.setOnClickListener(v -> {
            if (PASSWORD.equals(password.getText().toString())) {
                showApplications();
            } else {
                Toast.makeText(this, "Incorrect password", Toast.LENGTH_SHORT).show();
                password.setText("");
            }
        });

        root.addView(title);
        root.addView(subtitle);
        root.addView(password);
        root.addView(unlock);

        setContentView(root);
    }

    private void showApplications() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 20, 20, 20);
        root.setBackgroundColor(Color.rgb(244, 245, 250));

        TextView heading = new TextView(this);
        heading.setText("Manage Applications");
        heading.setTextSize(25);
        heading.setTextColor(Color.BLACK);

        root.addView(heading);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(list);
        root.addView(scroll);

        Button lock = new Button(this);
        lock.setText("LOCK");
        lock.setOnClickListener(v -> showLogin());

        root.addView(lock);

        setContentView(root);

        PackageManager pm = getPackageManager();

        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> apps = pm.queryIntentActivities(intent, 0);

        apps.sort((a, b) ->
            a.loadLabel(pm).toString().compareToIgnoreCase(
                b.loadLabel(pm).toString()
            )
        );

        Set<String> hidden = preferences.getStringSet(
            "hidden_apps", new HashSet<>());

        for (ResolveInfo app : apps) {

            String packageName = app.activityInfo.packageName;

            if (packageName.equals(getPackageName())) continue;

            String name = app.loadLabel(pm).toString();

            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(5, 12, 5, 12);

            TextView label = new TextView(this);
            label.setText(name);
            label.setTextColor(Color.BLACK);
            label.setTextSize(16);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                0, -2, 1));

            Button action = new Button(this);

            boolean isHidden = hidden.contains(packageName);

            action.setText(isHidden ? "UNHIDE" : "HIDE");

            action.setOnClickListener(v -> {

                Set<String> updated = new HashSet<>(
                    preferences.getStringSet(
                        "hidden_apps", new HashSet<>()));

                if (updated.contains(packageName)) {
                    updated.remove(packageName);
                    Toast.makeText(this,
                        name + " unhidden",
                        Toast.LENGTH_SHORT).show();
                } else {
                    updated.add(packageName);
                    Toast.makeText(this,
                        name + " hidden",
                        Toast.LENGTH_SHORT).show();
                }

                preferences.edit()
                    .putStringSet("hidden_apps", updated)
                    .apply();

                showApplications();
            });

            row.addView(label);
            row.addView(action);

            list.addView(row);
        }
    }
}
