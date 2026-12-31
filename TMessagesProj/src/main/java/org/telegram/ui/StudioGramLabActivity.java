package org.telegram.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class StudioGramLabActivity extends Activity {
    private int background, panel, line, ink, muted, accent, onAccent, iconSurface, heroStart, heroEnd;
    private boolean dark;
    private Typeface regular, strong;
    private LinearLayout content;
    private final java.util.concurrent.ExecutorService projectWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private StudioGramProjects projects;
    private boolean projectBusy;
    private boolean russian;
    private String screen = "home", botDraft = "", appDraft = "", startDraft = "";

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        projects = new StudioGramProjects(this);
        final var config = getResources().getConfiguration();
        russian = "ru".equals((Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ? config.getLocales().get(0) : config.locale).getLanguage());
        applyAppearance();
        showHome();
    }

    private void applyAppearance() {
        var settings = getSharedPreferences("studiogram_appearance", MODE_PRIVATE);
        boolean systemDark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        dark = settings.getBoolean("dark", systemDark);
        background = dark ? 0xff11121a : 0xfff4f4f9;
        panel = dark ? 0xff1a1b27 : 0xfffdfdff;
        line = dark ? 0xff2e3041 : 0xffe4e6f0;
        ink = dark ? 0xfff0eff8 : 0xff1a1a2e;
        muted = dark ? 0xffb0b0c7 : 0xff56586d;
        accent = dark ? 0xffc4b8ff : 0xff5143a3;
        onAccent = dark ? 0xff201a43 : Color.WHITE;
        iconSurface = dark ? 0xff28253d : 0xffeeecfa;
        heroStart = dark ? 0xff28253c : 0xffece9f9;
        heroEnd = dark ? 0xff201f30 : 0xfff9f8ff;
        regular = face(500, "sans-serif");
        strong = face(720, "sans-serif-medium");
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && decor.getWindowInsetsController() != null) {
            var controller = decor.getWindowInsetsController();
            int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(dark ? 0 : mask, mask);
        }
    }

    private Typeface face(int weight, String fallback) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Typeface font = new Typeface.Builder(getAssets(), "studiogram/fonts/Manrope-Variable.ttf")
                    .setFontVariationSettings("'wght' " + weight).setWeight(weight).build();
            if (font != null) return font;
        }
        return Typeface.create(fallback, Typeface.NORMAL);
    }

    private void showHome() {
        frame("home", "StudioGram", false);
        add(projectCard(), 4, 25);
        var heading = text(t("Инструменты", "Tools"), 18, ink, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) heading.setAccessibilityHeading(true);
        add(heading, 0, 10);
        var tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setBackground(surface(panel, line, 22));
        tools.setClipToOutline(true);
        tool(tools, Glyph.WINDOW, t("Мини-приложения", "Mini Apps"),
                t("Собрать и открыть ссылку", "Build and open a test link"), this::showMiniApp);
        tool(tools, Glyph.BOT, t("Боты", "Bots"),
                t("Найти чат по имени", "Open a bot by username"), this::showBot);
        tool(tools, Glyph.KEY, "BotFather",
                t("Создать и настроить бота", "Create and configure bots"), this::showBotFather);
        tool(tools, Glyph.TERMINAL, "MCP",
                t("Подключить устройство и тесты", "Connect a device and run tests"), this::showMcp);
        tool(tools, Glyph.PLAY, t("Демонстрация", "Demo"),
                t("Проверить тестовый WebView", "Test the bundled WebView"), () -> startActivity(new Intent(this, StudioGramDemoActivity.class)));
        add(tools, 0, 7);
        footer(t("Независимый клиент. Использует Telegram API.", "Independent client powered by the Telegram API."));
    }

    private View projectCard() {
        var card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20), dp(21), dp(18), dp(20));
        card.setMinimumHeight(dp(134));
        var fill = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { heroStart, heroEnd });
        fill.setCornerRadius(dp(24));
        fill.setStroke(dp(1), line);
        card.setBackground(ripple(fill, 24));
        String title = t("Проекты", "Projects");
        String description = t("Мини-приложения и среды запуска", "Mini Apps and launch environments");
        var labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        var name = text(title, 30, ink, true);
        name.setLetterSpacing(-0.035f);
        labels.addView(name);
        var subtitle = text(description, 13, muted, false);
        subtitle.setPadding(0, dp(7), dp(10), 0);
        labels.addView(subtitle);
        card.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        var symbol = icon(Glyph.FOLDER, accent);
        symbol.setBackground(surface(panel, line, 19));
        card.addView(symbol, new LinearLayout.LayoutParams(dp(54), dp(54)));
        card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        card.setContentDescription(title + ". " + description);
        makeAction(card, this::showProjects);
        return card;
    }

    private void tool(LinearLayout group, Glyph glyph, String name, String caption, Runnable action) {
        if (group.getChildCount() != 0) {
            View rule = new View(this);
            rule.setBackgroundColor(line);
            var position = new LinearLayout.LayoutParams(-1, dp(1));
            position.setMarginStart(dp(64));
            position.setMarginEnd(dp(14));
            group.addView(rule, position);
        }
        group.addView(actionRow(name, caption, glyph, action, false));
    }

    private void showProjects() {
        frame("projects", t("Проекты", "Projects"), true);
        button(t("Новый проект", "New project"), true, () -> showProject(null, ""));
        projectTask(projects::list, rows -> {
            for (var project : rows) {
                String subtitle = environmentLabel(project.environment()) + " · @" +
                        project.bot().replaceFirst("^@", "") + "/" + project.app();
                if (project.lastLaunch() != 0) {
                    var date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
                    subtitle += "\n" + t("Последний запуск ", "Last launch ") + date.format(new java.util.Date(project.lastLaunch()));
                }
                row((project.favorite() ? "★ " : "") + project.title(), subtitle, () ->
                        projectTask(() -> projects.start(project), start -> showProject(project, start)));
            }
            button(t("Импортировать", "Import projects"), false, () -> selectProjectFile(false));
            if (!rows.isEmpty()) button(t("Экспортировать", "Export projects"), false, () -> selectProjectFile(true));
        });
    }

    private void showProject(StudioGramProjects.Project project, String parameter) {
        frame("project", project == null ? t("Новый проект", "New project") : project.title(), true);
        if (project != null) {
            button(t("Открыть мини-приложение", "Open Mini App"), true,
                    () -> projectTask(() -> projects.launch(project), this::openTelegram));
        }
        var title = field(t("Название", "Name"), t("Название проекта", "Project name"), project == null ? "" : project.title(), 48);
        var bot = field(t("Имя бота", "Bot username"), "@example_bot", project == null ? "" : project.bot(), 33);
        var app = field(t("Короткое имя приложения", "App short name"), "example_app", project == null ? "" : project.app(), 30);
        var start = field(t("Параметр запуска", "Start parameter"), t("Необязательно", "Optional"), parameter, 512);
        start.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        var environment = new android.widget.RadioGroup(this);
        for (var item : StudioGramProjects.Environment.values()) {
            var option = new android.widget.RadioButton(this);
            option.setId(View.generateViewId());
            option.setTag(item);
            option.setText(environmentLabel(item));
            option.setTextColor(ink);
            environment.addView(option);
            if (item == (project == null ? StudioGramProjects.Environment.DEVELOPMENT : project.environment())) {
                environment.check(option.getId());
            }
        }
        add(environment, 5, 6);
        var favorite = new android.widget.CheckBox(this);
        favorite.setText(t("Избранное", "Favorite"));
        favorite.setTextColor(ink);
        favorite.setChecked(project != null && project.favorite());
        add(favorite, 4, 18);
        button(t("Сохранить", "Save"), true, () -> {
            if (miniLink(bot, app, start) == null) return;
            String name = value(title);
            if (!name.matches("[\\p{L}\\p{N} ._-]{1,48}")) {
                title.setError(t("Проверьте название", "Check the project name"));
                return;
            }
            View choice = environment.findViewById(environment.getCheckedRadioButtonId());
            var selected = (StudioGramProjects.Environment) choice.getTag();
            String username = value(bot);
            String shortName = value(app);
            String launchParameter = value(start);
            boolean starred = favorite.isChecked();
            clearKeyboard();
            projectTask(() -> {
                projects.save(project, name, selected, username, shortName, launchParameter, starred);
                return true;
            }, ignored -> showProjects());
        });
        if (project != null) {
            button(t("Удалить проект", "Delete project"), false, () -> new android.app.AlertDialog.Builder(this)
                    .setMessage(t("Удалить этот проект?", "Delete this project?"))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(t("Удалить", "Delete"), (dialog, which) -> projectTask(() -> {
                        projects.remove(project);
                        return true;
                    }, ignored -> showProjects()))
                    .show());
        }
    }

    private String environmentLabel(StudioGramProjects.Environment environment) {
        return switch (environment) {
            case DEVELOPMENT -> t("Разработка", "Development");
            case STAGING -> t("Тестирование", "Staging");
            case PRODUCTION -> t("Продакшн", "Production");
        };
    }

    private void selectProjectFile(boolean export) {
        var intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("application/json");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "studiogram-projects.json");
        startActivityForResult(intent, export ? 441 : 440);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == 441) {
            projectTask(() -> {
                byte[] json = projects.exportProjects().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (var stream = getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream == null) throw new java.io.IOException();
                    stream.write(json);
                }
                return true;
            }, ignored -> projectNotice(t("Проекты экспортированы", "Projects exported")));
        } else if (requestCode == 440) {
            projectTask(() -> {
                try (var stream = getContentResolver().openInputStream(uri)) {
                    if (stream == null) throw new java.io.IOException();
                    var bytes = new java.io.ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    for (int count; (count = stream.read(buffer)) != -1; ) {
                        if (bytes.size() + count > StudioGramProjects.EXPORT_LIMIT) throw new java.io.IOException();
                        bytes.write(buffer, 0, count);
                    }
                    return projects.importProjects(bytes.toString("UTF-8"));
                }
            }, count -> {
                projectNotice(t("Добавлено проектов: ", "Projects added: ") + count);
                showProjects();
            });
        }
    }

    private <T> void projectTask(java.util.concurrent.Callable<T> action, java.util.function.Consumer<T> success) {
        if (projectBusy || isDestroyed()) return;
        projectBusy = true;
        View current = content;
        projectWorker.execute(() -> {
            try {
                T result = action.call();
                runOnUiThread(() -> {
                    projectBusy = false;
                    if (!isDestroyed() && content == current) success.accept(result);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    projectBusy = false;
                    if (!isDestroyed() && content == current) {
                        projectNotice(t("Не удалось выполнить действие с проектом", "Could not complete the project action"));
                    }
                });
            }
        });
    }

    private void projectNotice(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        projectWorker.shutdown();
        super.onDestroy();
    }

    private void showMiniApp() {
        frame("mini", t("Мини-приложения", "Mini Apps"), true);
        EditText bot = field(t("Имя бота", "Bot username"), "@example_bot", botDraft, 33);
        EditText app = field(t("Короткое имя приложения", "App short name"), "example_app", appDraft, 30);
        EditText start = field(t("Параметр запуска", "Start parameter"), t("Необязательно", "Optional"), startDraft, 512);
        Runnable save = () -> {
            botDraft = value(bot);
            appDraft = value(app);
            startDraft = value(start);
            clearKeyboard();
        };
        button(t("Открыть в StudioGram", "Open in StudioGram"), true, () -> {
            save.run();
            String link = miniLink(bot, app, start);
            if (link != null) openTelegram(link);
        });
        button(t("Скопировать ссылку", "Copy link"), false, () -> {
            save.run();
            String link = miniLink(bot, app, start);
            if (link != null) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("StudioGram Mini App", link));
            }
        });
    }

    private String miniLink(EditText bot, EditText app, EditText start) {
        try {
            return StudioGramLinks.miniApp(value(bot), value(app), value(start));
        } catch (IllegalArgumentException error) {
            switch (error.getMessage()) {
                case "bot":
                    bot.setError(t("Введите имя бота", "Enter a bot username"));
                    break;
                case "app":
                    app.setError(t("Проверьте короткое имя в BotFather", "Check the short name in BotFather"));
                    break;
                default:
                    start.setError(t("Допустимы латиница, цифры, дефис и подчёркивание", "Use letters, numbers, hyphens and underscores"));
            }
            return null;
        }
    }

    private void showBot() {
        frame("bot", t("Боты", "Bots"), true);
        EditText bot = field(t("Имя бота", "Bot username"), "@example_bot", botDraft, 33);
        button(t("Открыть чат", "Open chat"), true, () -> {
            botDraft = value(bot);
            try {
                clearKeyboard();
                openTelegram(StudioGramLinks.bot(botDraft));
            } catch (IllegalArgumentException error) {
                bot.setError(t("Введите имя бота", "Enter a bot username"));
            }
        });
        button(t("Открыть BotFather", "Open BotFather"), false, this::showBotFather);
    }

    private void showBotFather() {
        frame("botfather", "BotFather", true);
        row(t("Мои боты", "My bots"), "/mybots", () -> draftBotFather("mybots"));
        row(t("Создать бота", "Create a bot"), "/newbot", () -> draftBotFather("newbot"));
        row(t("Мои мини-приложения", "My Mini Apps"), "/myapps", () -> draftBotFather("myapps"));
        button(t("Открыть чат", "Open chat"), false, () -> openTelegram("https://t.me/BotFather"));
    }

    private void draftBotFather(String command) {
        openTelegram("https://t.me/BotFather?text=" + Uri.encode("/" + command));
    }

    private void showMcp() {
        frame("mcp", "MCP", true);
        TextView note = text(t(
                "Запустите сервер StudioGram на компьютере с Android Platform Tools. Он проверяет подключённое устройство, открывает мини-приложения тестовых ботов и читает их статус.",
                "Run the StudioGram server on the computer with Android Platform Tools. It checks the connected device, opens Mini Apps for test bots and reads their status."),
                16, muted, false);
        note.setLineSpacing(dp(4), 1);
        add(note, 8, 18);
        button(t("Инструкция на GitHub", "Open GitHub guide"), false, () -> {
            Intent guide = new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/IvanChernykh/StudioGram#mcp-tools"));
            try {
                startActivity(guide);
            } catch (android.content.ActivityNotFoundException ignored) {
                footer("github.com/IvanChernykh/StudioGram");
            }
        });
    }

    private void openTelegram(String link) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
        intent.setClass(this, LaunchActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
    }

    private void frame(String next, String title, boolean back) {
        screen = next;
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);
        content = new LinearLayout(this);
        content.setFocusableInTouchMode(true);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            content.setOnApplyWindowInsetsListener((view, insets) -> {
                var system = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                var keyboard = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(dp(20) + system.left, dp(12) + system.top, dp(20) + system.right, dp(28) + Math.max(system.bottom, keyboard.bottom));
                return WindowInsets.CONSUMED;
            });
        } else {
            scroll.setFitsSystemWindows(true);
        }
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        if (back) {
            View arrow = icon(Glyph.BACK, ink);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            arrow.setContentDescription(t("Назад", "Back"));
            arrow.setBackground(ripple(surface(panel, line, 16), 16));
            makeAction(arrow, this::onBackPressed);
            bar.addView(arrow, new LinearLayout.LayoutParams(dp(48), dp(48)));
        } else {
            var mark = new android.widget.ImageView(this);
            mark.setImageResource(org.telegram.messenger.R.drawable.studiogram_app_icon);
            mark.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            mark.setBackground(surface(0xff151823, line, 13));
            mark.setClipToOutline(true);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bar.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(42)));
        }
        TextView name = text(title, back ? 24 : 27, ink, true);
        name.setLetterSpacing(-0.037f);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) name.setAccessibilityHeading(true);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
        nameParams.setMarginStart(dp(12));
        bar.addView(name, nameParams);
        if (!back) {
            View mode = icon(dark ? Glyph.SUN : Glyph.MOON, ink);
            mode.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            mode.setBackground(ripple(surface(panel, line, 16), 16));
            mode.setContentDescription(dark ? t("Включить светлую тему", "Switch to light theme")
                    : t("Включить тёмную тему", "Switch to dark theme"));
            makeAction(mode, () -> {
                getSharedPreferences("studiogram_appearance", MODE_PRIVATE).edit().putBoolean("dark", !dark).apply();
                applyAppearance();
                showHome();
            });
            bar.addView(mode, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        add(bar, 0, back ? 20 : 22);
        setContentView(scroll);
        content.requestFocus();
    }

    private void row(String name, String caption, Runnable action) {
        add(actionRow(name, caption, null, action, true), 0, 8);
    }

    private View actionRow(String name, String caption, Glyph glyph, Runnable action, boolean standalone) {
        var row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(10), dp(14), dp(10));
        row.setMinimumHeight(dp(65));
        row.setBackground(ripple(surface(standalone ? panel : Color.TRANSPARENT,
                standalone ? line : Color.TRANSPARENT, standalone ? 18 : 0), standalone ? 18 : 0));
        row.setContentDescription(name + ". " + caption);
        if (glyph != null) {
            var symbol = icon(glyph, accent);
            symbol.setBackground(surface(iconSurface, Color.TRANSPARENT, 12));
            var position = new LinearLayout.LayoutParams(dp(38), dp(38));
            position.setMarginEnd(dp(12));
            row.addView(symbol, position);
        }
        var labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        labels.addView(text(name, 16, ink, true));
        var subtitle = text(caption, 12, muted, false);
        subtitle.setPadding(0, dp(3), dp(8), 0);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(icon(Glyph.NEXT, muted), new LinearLayout.LayoutParams(dp(18), dp(22)));
        makeAction(row, action);
        return row;
    }

    private void makeAction(View view, Runnable action) {
        view.setFocusable(true);
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        view.setOnClickListener(clicked -> {
            clicked.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            action.run();
        });
    }

    private android.graphics.drawable.RippleDrawable ripple(GradientDrawable fill, int radius) {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(dark ? 0x24f7f2ff : 0x1c5547aa),
                fill, surface(Color.WHITE, Color.TRANSPARENT, radius));
    }

    private enum Glyph {
        FOLDER("M3 7 Q3 5 5 5 H9 L11 7 H19 Q21 7 21 9 V18 Q21 20 19 20 H5 Q3 20 3 18 Z M3 11 H21"),
        WINDOW("M4 5 H20 Q21 5 21 6 V18 Q21 19 20 19 H4 Q3 19 3 18 V6 Q3 5 4 5 Z M3 9 H21 M8 14 H16 M12 11 V17"),
        BOT("M6 9 H18 Q20 9 20 11 V17 Q20 19 18 19 H6 Q4 19 4 17 V11 Q4 9 6 9 Z M12 9 V5 M9 13 V15 M15 13 V15 M2 13 V15 M22 13 V15"),
        KEY("M13 6 A4 4 0 1 1 13 14 A4 4 0 0 1 13 6 Z M10 13 L3 20 M6 17 L8 19"),
        TERMINAL("M4 5 H20 Q21 5 21 6 V18 Q21 19 20 19 H4 Q3 19 3 18 V6 Q3 5 4 5 Z M7 9 L10 12 L7 15 M13 15 H17"),
        PLAY("M9 5 L19 12 L9 19 Z M4 8 V16"),
        BACK("M14 6 L8 12 L14 18"),
        NEXT("M10 6 L16 12 L10 18"),
        MOON("M19 15 A8 8 0 0 1 9 5 A8 8 0 1 0 19 15 Z"),
        SUN("M12 8 A4 4 0 1 1 12 16 A4 4 0 0 1 12 8 Z M12 2 V5 M12 19 V22 M2 12 H5 M19 12 H22 M5 5 L7 7 M17 17 L19 19 M19 5 L17 7 M7 17 L5 19");

        final android.graphics.Path path;

        Glyph(String vector) {
            path = androidx.core.graphics.PathParser.createPathFromPathData(vector);
        }
    }

    private View icon(Glyph glyph, int color) {
        var image = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                float size = Math.min(Math.min(getWidth(), getHeight()), dp(glyph == Glyph.FOLDER ? 28 : 23));
                canvas.save();
                canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
                canvas.scale(size / 24f, size / 24f);
                paint.setColor(color);
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(1.7f);
                paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                canvas.drawPath(glyph.path, paint);
                canvas.restore();
            }
        };
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private EditText field(String label, String hint, String initial, int maxLength) {
        TextView labelView = text(label, 13, muted, true);
        add(labelView, 5, 6);
        EditText edit = new EditText(this);
        edit.setId(View.generateViewId());
        labelView.setLabelFor(edit.getId());
        edit.setTextColor(ink);
        edit.setHintTextColor(muted);
        edit.setTextSize(16);
        edit.setTypeface(regular);
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setFilters(new InputFilter[] { new InputFilter.LengthFilter(maxLength) });
        edit.setHint(hint);
        edit.setText(initial);
        edit.setPadding(dp(13), 0, dp(13), 0);
        edit.setMinHeight(dp(52));
        edit.setBackground(surface(panel, line, 16));
        add(edit, 0, 12);
        return edit;
    }

    private void button(String label, boolean primary, Runnable action) {
        android.widget.Button button = new android.widget.Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(primary ? onAccent : ink);
        button.setTypeface(strong);
        button.setBackgroundTintList(null);
        button.setStateListAnimator(null);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(49));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setBackground(ripple(surface(primary ? accent : panel, primary ? accent : line, 17), 17));
        makeAction(button, action);
        add(button, 4, 6);
    }

    private void footer(String caption) {
        add(text(caption, 12, muted, false), 12, 0);
    }

    private void add(View view, int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(top), 0, dp(bottom));
        content.addView(view, lp);
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(bold ? strong : regular);
        return view;
    }

    private GradientDrawable surface(int fill, int edge, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(1), edge);
        return shape;
    }

    private void clearKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focused.getWindowToken(), 0);
        focused.clearFocus();
    }

    private String value(EditText input) {
        return input.getText().toString();
    }

    private String t(String ru, String en) {
        return russian ? ru : en;
    }

    private int dp(int px) {
        return Math.round(px * getResources().getDisplayMetrics().density);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if ("project".equals(screen)) showProjects();
        else if (!"home".equals(screen)) showHome();
        else super.onBackPressed();
    }
}
