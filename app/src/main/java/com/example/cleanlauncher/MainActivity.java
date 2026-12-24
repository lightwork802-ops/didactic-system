package com.example.cleanlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class App {
        String label, key;
        Drawable icon;
    }

    private static final String[] THEMES = {"Wallpaper", "Light", "Dark", "Pure black"};
    private static final String[] ACCENTS = {"Neutral", "Blue", "Green", "Coral", "Violet"};
    private static final int[] ACCENT_VALUES = {0, 0xFF4F8DF7, 0xFF3FA878, 0xFFF0705A, 0xFF9B7BEA};
    private static final String[] COLUMNS = {"3", "4", "5", "6"};
    private static final String[] SIZES = {"Small", "Medium", "Large"};
    private static final String[] CLOCKS = {"12-hour", "24-hour", "Hidden"};
    private static final String[] ALIGNS = {"Left", "Center", "Right"};

    private SharedPreferences prefs;
    private final List<App> apps = new ArrayList<>();
    private boolean drawerOpen = false;
    private boolean closing = false;
    private LinearLayout page;
    private static final String[] SPEEDS = {"Off", "Fast", "Normal", "Relaxed"};
    private static final int[] DURATIONS = {0, 160, 260, 420};

    private int duration() {
        return DURATIONS[prefs.getInt("speed", 2)];
    }

    // Slides and fades the current screen into place.
    private void enter(int fromDp) {
        if (duration() == 0) return;
        page.setAlpha(0f);
        page.setTranslationY(dp(fromDp));
        page.animate().alpha(1f).translationY(0).setDuration(duration())
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
    }

    private void closeDrawer() {
        if (closing) return;
        if (duration() == 0) {
            drawerOpen = false;
            render();
            return;
        }
        closing = true;
        page.animate().alpha(0f).translationY(dp(80)).setDuration(duration() * 2 / 3)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    drawerOpen = false;
                    render();
                    enter(-16);
                }).start();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        render();
        enter(16);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        drawerOpen = false;
        render();
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) closeDrawer();
    }

    private void loadApps() {
        apps.clear();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : getPackageManager().queryIntentActivities(main, 0)) {
            if (info.activityInfo.packageName.equals(getPackageName())) continue;
            App app = new App();
            app.label = info.loadLabel(getPackageManager()).toString();
            app.icon = info.loadIcon(getPackageManager());
            app.key = new ComponentName(info.activityInfo.packageName, info.activityInfo.name).flattenToString();
            apps.add(app);
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int foreground() {
        return prefs.getInt("theme", 0) == 1 ? 0xFF1B1B1F : 0xFFF4F4F6;
    }

    private int accent() {
        int color = ACCENT_VALUES[prefs.getInt("accent", 0)];
        return color == 0 ? foreground() : color;
    }

    private Set<String> saved(String name) {
        return new HashSet<>(prefs.getStringSet(name, new HashSet<>()));
    }

    private void toggle(String name, String key) {
        Set<String> set = saved(name);
        if (!set.remove(key)) set.add(key);
        prefs.edit().putStringSet(name, set).apply();
        render();
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(dp(8), dp(6), dp(8), dp(6));
        return view;
    }

    private void render() {
        int[] backgrounds = {0x55000000, 0xFFF6F5F2, 0xFF17181C, 0xFF000000};
        int theme = prefs.getInt("theme", 0);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | (theme == 1 ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        if (android.os.Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(backgrounds[theme]);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(24), dp(16), dp(16));
        root.addView(content, new LinearLayout.LayoutParams(-1, -1));
        page = content;
        closing = false;
        if (drawerOpen) buildDrawer(content);
        else buildHome(content);
        setContentView(root);
    }

    private void buildHome(LinearLayout root) {
        int clock = prefs.getInt("clock", 0);
        int[] gravities = {Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END};
        int gravity = gravities[prefs.getInt("align", 1)];
        if (clock != 2) {
            TextClock time = new TextClock(this);
            String format = clock == 0 ? "h:mm" : "HH:mm";
            time.setFormat12Hour(format);
            time.setFormat24Hour(format);
            time.setTextSize(76);
            time.setTypeface(android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL));
            time.setTextColor(foreground());
            time.setGravity(gravity);
            root.addView(time, new LinearLayout.LayoutParams(-1, -2));
            TextClock date = new TextClock(this);
            date.setFormat12Hour("EEEE, MMMM d");
            date.setFormat24Hour("EEEE, MMMM d");
            date.setTextSize(16);
            date.setTextColor(accent());
            date.setAlpha(0.7f);
            date.setGravity(gravity);
            root.addView(date, new LinearLayout.LayoutParams(-1, -2));
        }

        View space = new View(this);
        root.addView(space, new LinearLayout.LayoutParams(-1, 0, 1));

        List<App> pinned = new ArrayList<>();
        Set<String> keys = saved("pinned");
        for (App app : apps) if (keys.contains(app.key)) pinned.add(app);
        if (!pinned.isEmpty()) root.addView(grid(pinned), new LinearLayout.LayoutParams(-1, -2));

        TextView hint = text("⌃", 24, accent());
        hint.setAlpha(0.5f);
        hint.setContentDescription("All apps");
        hint.setGravity(Gravity.CENTER);
        hint.setOnClickListener(v -> openDrawer());
        hint.setOnLongClickListener(v -> { showSettings(); return true; });
        root.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) { return true; }

            @Override
            public boolean onFling(MotionEvent start, MotionEvent end, float vx, float vy) {
                if (vy < -800 && Math.abs(vy) > Math.abs(vx)) {
                    openDrawer();
                    return true;
                }
                return false;
            }

            @Override
            public void onLongPress(MotionEvent e) { showSettings(); }
        });
        root.setOnTouchListener((v, event) -> gestures.onTouchEvent(event));
    }

    private void openDrawer() {
        drawerOpen = true;
        render();
        enter(120);
    }

    private void buildDrawer(LinearLayout root) {
        EditText search = new EditText(this);
        search.setHint("Search apps");
        search.setSingleLine(true);
        search.setTextColor(foreground());
        search.setHintTextColor((foreground() & 0x00FFFFFF) | 0x88000000);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setColor((foreground() & 0x00FFFFFF) | 0x16000000);
        pill.setCornerRadius(dp(28));
        search.setBackground(pill);
        search.setTextSize(16);
        search.setPadding(dp(20), dp(14), dp(20), dp(14));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2);
        searchParams.bottomMargin = dp(20);
        root.addView(search, searchParams);

        List<App> visible = new ArrayList<>();
        Set<String> hidden = saved("hidden");
        for (App app : apps) if (!hidden.contains(app.key)) visible.add(app);
        GridView grid = grid(visible);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String query = s.toString().trim().toLowerCase();
                List<App> matches = new ArrayList<>();
                // Searching also finds hidden apps, so they can be restored.
                for (App app : query.isEmpty() ? visible : apps)
                    if (app.label.toLowerCase().contains(query)) matches.add(app);
                grid.setAdapter(adapter(matches));
            }
        });

        TextView settings = text("Customize", 13, accent());
        settings.setAlpha(0.6f);
        settings.setGravity(Gravity.CENTER);
        settings.setOnClickListener(v -> showSettings());
        root.addView(settings, new LinearLayout.LayoutParams(-1, -2));
    }

    private GridView grid(List<App> list) {
        GridView grid = new GridView(this);
        grid.setNumColumns(Integer.parseInt(COLUMNS[prefs.getInt("columns", 1)]));
        grid.setVerticalSpacing(dp(16));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalFadingEdgeEnabled(true);
        grid.setFadingEdgeLength(dp(24));
        grid.setAdapter(adapter(list));
        grid.setOnItemClickListener((parent, view, position, id) ->
                launch((App) parent.getItemAtPosition(position), view));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            showAppMenu((App) parent.getItemAtPosition(position));
            return true;
        });
        return grid;
    }

    private BaseAdapter adapter(List<App> list) {
        return new BaseAdapter() {
            public int getCount() { return list.size(); }
            public Object getItem(int i) { return list.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                LinearLayout cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                ImageView icon = new ImageView(MainActivity.this);
                icon.setImageDrawable(list.get(i).icon);
                int[] sizes = {40, 48, 56};
                int size = dp(sizes[prefs.getInt("size", 1)]);
                cell.addView(icon, new LinearLayout.LayoutParams(size, size));
                if (prefs.getBoolean("labels", true)) {
                    TextView label = text(list.get(i).label, 12, foreground());
                    label.setSingleLine(true);
                    label.setEllipsize(TextUtils.TruncateAt.END);
                    label.setGravity(Gravity.CENTER);
                    cell.addView(label, new LinearLayout.LayoutParams(-1, -2));
                }
                cell.setContentDescription(list.get(i).label);
                if (duration() > 0) {
                    android.animation.StateListAnimator press = new android.animation.StateListAnimator();
                    press.addState(new int[]{android.R.attr.state_pressed}, scale(cell, 0.88f));
                    press.addState(new int[]{}, scale(cell, 1f));
                    cell.setStateListAnimator(press);
                }
                return cell;
            }
        };
    }

    private android.animation.Animator scale(View view, float to) {
        return android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, to),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, to)).setDuration(100);
    }

    private void launch(App app, View source) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(ComponentName.unflattenFromString(app.key))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    duration() == 0 ? null : android.app.ActivityOptions.makeClipRevealAnimation(
                            source, 0, 0, source.getWidth(), source.getHeight()).toBundle());
            drawerOpen = false;
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppMenu(App app) {
        String[] options = {
                saved("pinned").contains(app.key) ? "Remove from home" : "Pin to home",
                saved("hidden").contains(app.key) ? "Unhide" : "Hide",
                "App info"
        };
        new AlertDialog.Builder(this).setTitle(app.label).setItems(options, (d, which) -> {
            if (which == 0) toggle("pinned", app.key);
            else if (which == 1) toggle("hidden", app.key);
            else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", ComponentName.unflattenFromString(app.key).getPackageName(), null)));
        }).show();
    }

    private void showSettings() {
        String[] items = {"Theme", "Accent color", "Grid columns", "Icon size", "Clock",
                "Clock alignment", "Show or hide labels", "Animation speed", "Set as default launcher"};
        new AlertDialog.Builder(this).setTitle("Customize").setItems(items, (d, which) -> {
            switch (which) {
                case 0: choose("theme", THEMES, 0); break;
                case 1: choose("accent", ACCENTS, 0); break;
                case 2: choose("columns", COLUMNS, 1); break;
                case 3: choose("size", SIZES, 1); break;
                case 4: choose("clock", CLOCKS, 0); break;
                case 5: choose("align", ALIGNS, 1); break;
                case 6:
                    prefs.edit().putBoolean("labels", !prefs.getBoolean("labels", true)).apply();
                    render();
                    break;
                case 7: choose("speed", SPEEDS, 2); break;
                default: startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            }
        }).show();
    }

    private void choose(String name, String[] options, int fallback) {
        new AlertDialog.Builder(this).setSingleChoiceItems(options, prefs.getInt(name, fallback), (d, which) -> {
            prefs.edit().putInt(name, which).apply();
            d.dismiss();
            render();
        }).show();
    }
}
