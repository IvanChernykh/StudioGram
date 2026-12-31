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
    private int background, panel, line, ink, muted, accent, onAccent;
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
        boolean dark = (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        background = dark ? 0xff0f1116 : 0xfff6f7fa;
        panel = dark ? 0xff191c25 : Color.WHITE;
        line = dark ? 0xff2b3140 : 0xffdce0e8;
        ink = dark ? 0xfff1f3f8 : 0xff171b25;
        muted = dark ? 0xffa4aec0 : 0xff555f71;
        accent = dark ? 0xffa6bcff : 0xff2849bd;
        onAccent = dark ? 0xff0c173c : Color.WHITE;
        showHome();
    }

    private void showHome() {
        frame("home", "StudioGram", false);
        TextView heading = text(t("Инструменты", "Developer tools"), 30, ink, true);
        add(heading, 8, 24);
        row(t("Проекты", "Projects"), t("Сохранённые мини-приложения", "Saved Mini Apps"), this::showProjects);
        row(t("Мини-приложения", "Mini Apps"), t("Собрать ссылку и открыть", "Build and open a test link"), this::showMiniApp);
        row(t("Боты", "Bots"), t("Открыть чат по имени бота", "Open a bot by username"), this::showBot);
        row("BotFather", t("Создать и настроить бота", "Create and configure bots"), this::showBotFather);
        row("MCP", t("Подключить ADB и диагностику бота", "Connect ADB and bot diagnostics"), this::showMcp);
        row(t("Демонстрация", "Demo"), t("Проверить тестовый WebView", "Run a test WebView"), () -> startActivity(new Intent(this, StudioGramDemoActivity.class)));
        footer(t("Клиент использует Telegram API.", "This client uses the Telegram API."));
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
            TextView arrow = text("‹", 29, ink, false);
            arrow.setContentDescription(t("Назад", "Back"));
            arrow.setGravity(Gravity.CENTER);
            arrow.setBackground(surface(panel, line, 22));
            arrow.setOnClickListener(v -> onBackPressed());
            bar.addView(arrow, new LinearLayout.LayoutParams(dp(46), dp(46)));
        }
        TextView name = text(title, back ? 23 : 21, ink, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) name.setAccessibilityHeading(true);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
        nameParams.setMarginStart(back ? dp(13) : 0);
        bar.addView(name, nameParams);
        add(bar, 0, back ? 19 : 12);
        setContentView(scroll);
        content.requestFocus();
    }

    private void row(String name, String caption, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(15), dp(12), dp(13), dp(12));
        row.setMinimumHeight(dp(75));
        row.setBackground(surface(panel, line, 19));
        row.setFocusable(true);
        row.setContentDescription(name + ". " + caption);
        row.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            action.run();
        });
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(name, 16, ink, true);
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        labels.addView(title);
        TextView subtitle = text(caption, 13, muted, false);
        subtitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        subtitle.setPadding(0, dp(4), 0, 0);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chevron = text("›", 23, accent, false);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(chevron);
        add(row, 0, 8);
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
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setFilters(new InputFilter[] { new InputFilter.LengthFilter(maxLength) });
        edit.setHint(hint);
        edit.setText(initial);
        edit.setPadding(dp(13), 0, dp(13), 0);
        edit.setMinHeight(dp(52));
        edit.setBackground(surface(panel, line, 13));
        add(edit, 0, 12);
        return edit;
    }

    private void button(String label, boolean primary, Runnable action) {
        TextView button = text(label, 15, primary ? onAccent : ink, true);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(49));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setBackground(surface(primary ? accent : panel, primary ? accent : line, 14));
        button.setFocusable(true);
        button.setOnClickListener(v -> action.run());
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
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
