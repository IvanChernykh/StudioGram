package org.telegram.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCell;

public final class StudioGramLabFragment extends BaseFragment {
    private final java.util.concurrent.ExecutorService projectWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Runnable closeHost;
    private android.widget.FrameLayout page;
    private Context context;
    private StudioGramProjects projects;
    private LinearLayout content;
    private int background, panel, line, ink, muted, accent;
    private boolean russian, projectBusy, closed;
    private String screen = "home", botDraft = "", appDraft = "", startDraft = "";

    public StudioGramLabFragment() {
        this(null);
    }

    StudioGramLabFragment(Runnable closeHost) {
        this.closeHost = closeHost;
    }

    @Override
    public View createView(Context context) {
        this.context = context;
        projects = new StudioGramProjects(context);
        russian = "ru".equals(LocaleController.getInstance().getCurrentLocale().getLanguage());
        background = getThemedColor(Theme.key_windowBackgroundGray);
        panel = getThemedColor(Theme.key_windowBackgroundWhite);
        line = getThemedColor(Theme.key_divider);
        ink = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
        muted = getThemedColor(Theme.key_windowBackgroundWhiteGrayText2);
        accent = getThemedColor(Theme.key_windowBackgroundWhiteBlueText4);
        page = new android.widget.FrameLayout(context);
        fragmentView = page;
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) {
                    if (closeHost != null) closeHost.run();
                    else finishFragment();
                }
            }
        });
        showHome();
        return fragmentView;
    }

    private void showHome() {
        frame("home", "StudioGram", false);
        var workspace = section();
        nativeRow(workspace, t("Проекты", "Projects"), R.drawable.msg_folders, true, this::showProjects);
        nativeRow(workspace, t("Мини-приложения", "Mini Apps"), R.drawable.msg_link, false, this::showMiniApp);
        add(workspace, 12, 12);

        var telegram = section();
        nativeRow(telegram, t("Боты", "Bots"), R.drawable.msg_bot, true, this::showBot);
        String controller = org.telegram.messenger.BuildConfig.STUDIOGRAM_CONTROL_BOT_USERNAME;
        nativeRow(telegram, "BotFather", R.drawable.msg_permissions, !controller.isEmpty(), this::showBotFather);
        if (!controller.isEmpty()) {
            nativeRow(telegram, t("Бот StudioGram", "StudioGram bot"), R.drawable.studiogram_control_mark, false,
                    () -> openTelegram("https://t.me/" + controller + "?start=studio"));
        }
        add(telegram, 0, 12);

        var testing = section();
        nativeRow(testing, "MCP", R.drawable.msg_settings, true, this::showMcp);
        nativeRow(testing, t("Демонстрация", "Demo"), R.drawable.msg_openin, false,
                () -> launch(new Intent(context, StudioGramDemoActivity.class)));
        add(testing, 0, 10);
        footer(t("Независимый клиент. Использует Telegram API.", "Independent client powered by the Telegram API."));
    }

    private LinearLayout section() {
        var group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackgroundColor(panel);
        return group;
    }

    private void nativeRow(LinearLayout group, String title, int icon, boolean divider, Runnable action) {
        var cell = new TextCell(context, getResourceProvider());
        cell.setTextAndIcon(title, icon, divider);
        cell.setColors(Theme.key_windowBackgroundWhiteGrayIcon, Theme.key_windowBackgroundWhiteBlackText);
        cell.setBackground(Theme.createSelectorWithBackgroundDrawable(panel, getThemedColor(Theme.key_listSelector)));
        cell.setOnClickListener(v -> action.run());
        cell.setContentDescription(title);
        group.addView(cell, new LinearLayout.LayoutParams(-1, -2));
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
        var environment = new android.widget.RadioGroup(context);
        for (var item : StudioGramProjects.Environment.values()) {
            var option = new android.widget.RadioButton(context);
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
        var favorite = new android.widget.CheckBox(context);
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
            button(t("Удалить проект", "Delete project"), false, () -> new org.telegram.ui.ActionBar.AlertDialog.Builder(context)
                    .setMessage(t("Удалить этот проект?", "Delete this project?"))
                    .setNegativeButton(context.getString(android.R.string.cancel), null)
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
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == 441) {
            projectTask(() -> {
                byte[] json = projects.exportProjects().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (var stream = context.getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream == null) throw new java.io.IOException();
                    stream.write(json);
                }
                return true;
            }, ignored -> projectNotice(t("Проекты экспортированы", "Projects exported")));
        } else if (requestCode == 440) {
            projectTask(() -> {
                try (var stream = context.getContentResolver().openInputStream(uri)) {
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
        if (projectBusy || closed) return;
        projectBusy = true;
        View current = content;
        projectWorker.execute(() -> {
            try {
                T result = action.call();
                AndroidUtilities.runOnUIThread(() -> {
                    projectBusy = false;
                    if (!closed && content == current) success.accept(result);
                });
            } catch (Exception error) {
                AndroidUtilities.runOnUIThread(() -> {
                    projectBusy = false;
                    if (!closed && content == current) {
                        projectNotice(t("Не удалось выполнить действие с проектом", "Could not complete the project action"));
                    }
                });
            }
        });
    }

    private void projectNotice(String message) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onFragmentDestroy() {
        closed = true;
        projectWorker.shutdown();
        super.onFragmentDestroy();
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
                ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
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
                launch(guide);
            } catch (android.content.ActivityNotFoundException ignored) {
                footer("github.com/IvanChernykh/StudioGram");
            }
        });
    }

    private void openTelegram(String link) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
        intent.setClass(context, LaunchActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        launch(intent);
    }

    private void launch(Intent intent) {
        var activity = getParentActivity();
        if (activity != null) activity.startActivity(intent);
    }

    private void frame(String next, String title, boolean back) {
        screen = next;
        actionBar.setTitle(title);
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);
        content = new LinearLayout(context);
        content.setFocusableInTouchMode(true);
        content.setOrientation(LinearLayout.VERTICAL);
        if (back) content.setPadding(dp(16), dp(12), dp(16), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        page.removeAllViews();
        page.addView(scroll, new android.widget.FrameLayout.LayoutParams(-1, -1));
        content.requestFocus();
    }

    private void row(String name, String caption, Runnable action) {
        var row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(9), dp(16), dp(9));
        row.setMinimumHeight(dp(60));
        row.setBackground(Theme.createSelectorWithBackgroundDrawable(panel, getThemedColor(Theme.key_listSelector)));
        row.setContentDescription(name + ". " + caption);
        var text = text(name, 16, ink, true);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(text);
        var support = text(caption, 13, muted, false);
        support.setPadding(0, dp(4), 0, 0);
        support.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(support);
        makeAction(row, action);
        add(row, 0, 1);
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
        view.setOnClickListener(v -> action.run());
    }

    private android.graphics.drawable.RippleDrawable ripple(GradientDrawable fill, int radius) {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(getThemedColor(Theme.key_listSelector)),
                fill, surface(Color.WHITE, Color.TRANSPARENT, radius));
    }

    private EditText field(String label, String hint, String initial, int maxLength) {
        TextView labelView = text(label, 13, muted, true);
        add(labelView, 5, 6);
        EditText edit = new EditText(context);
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
        edit.setBackground(surface(panel, line, 16));
        add(edit, 0, 12);
        return edit;
    }

    private void button(String label, boolean primary, Runnable action) {
        android.widget.Button button = new android.widget.Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(primary ? getThemedColor(Theme.key_featuredStickers_buttonText) : ink);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
        TextView view = new TextView(context);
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
        var activity = getParentActivity();
        View focused = activity == null ? null : activity.getCurrentFocus();
        if (focused == null) return;
        AndroidUtilities.hideKeyboard(focused);
        focused.clearFocus();
    }
    private String value(EditText input) {
        return input.getText().toString();
    }

    private String t(String ru, String en) {
        return russian ? ru : en;
    }

    private int dp(int px) {
        return AndroidUtilities.dp(px);
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (!super.onBackPressed(invoked)) return false;
        if ("home".equals(screen)) return true;
        if (invoked) {
            if ("project".equals(screen)) showProjects();
            else showHome();
        }
        return false;
    }
}
