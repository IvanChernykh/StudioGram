package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Local workspace data. Launch parameters are encrypted and omitted from transfers. */
final class StudioGramProjects {
    static final int EXPORT_LIMIT = 65536;
    private static final int MAX_PROJECTS = 50;
    private static final String KEY = "studiogram.project.parameters.v1";
    private static final Object LOCK = new Object();
    private final SharedPreferences preferences;

    enum Environment { DEVELOPMENT, STAGING, PRODUCTION }
    record Project(String id, String title, Environment environment, String bot, String app,
                   String protectedStart, boolean favorite, long lastLaunch) {}

    StudioGramProjects(Context context) {
        preferences = context.getSharedPreferences("studiogram_projects", Context.MODE_PRIVATE);
    }

    List<Project> list() throws Exception {
        synchronized (LOCK) {
            var projects = read();
            projects.sort(Comparator.comparing(Project::favorite).reversed()
                    .thenComparing(Comparator.comparingLong(Project::lastLaunch).reversed())
                    .thenComparing(Project::title, String.CASE_INSENSITIVE_ORDER));
            return projects;
        }
    }

    void save(Project original, String title, Environment environment, String bot, String app,
              String start, boolean favorite) throws Exception {
        validate(title, bot, app, start);
        synchronized (LOCK) {
            var projects = read();
            if (original == null && projects.size() >= MAX_PROJECTS) throw new IllegalStateException("Project limit reached");
            String id = original == null ? UUID.randomUUID().toString() : original.id();
            Project current = projects.stream().filter(project -> project.id().equals(id)).findFirst().orElse(null);
            if (original != null && current == null) throw new IllegalStateException("Project no longer exists");
            projects.removeIf(project -> project.id().equals(id));
            projects.add(new Project(id, title, environment, bot, app, seal(id, start), favorite,
                    current == null ? 0 : current.lastLaunch()));
            write(projects);
        }
    }

    void remove(Project project) throws Exception {
        synchronized (LOCK) {
            var projects = read();
            projects.removeIf(row -> row.id().equals(project.id()));
            write(projects);
        }
    }

    String launch(Project project) throws Exception {
        synchronized (LOCK) {
            var projects = read();
            var current = projects.stream().filter(row -> row.id().equals(project.id())).findFirst().orElseThrow();
            String url = StudioGramLinks.miniApp(current.bot(), current.app(), start(current));
            projects.remove(current);
            projects.add(new Project(current.id(), current.title(), current.environment(), current.bot(), current.app(),
                    current.protectedStart(), current.favorite(), System.currentTimeMillis()));
            write(projects);
            return url;
        }
    }

    String start(Project project) throws Exception {
        if (project.protectedStart().isEmpty()) return "";
        String[] parts = project.protectedStart().split(":", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Invalid stored parameter");
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
        cipher.updateAAD(project.id().getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    String exportProjects() throws Exception {
        var rows = new JSONArray();
        for (Project project : list()) rows.put(encode(project, false));
        return new JSONObject().put("version", 1).put("projects", rows).toString(2);
    }

    int importProjects(String document) throws Exception {
        JSONObject data = new JSONObject(document);
        if (data.getInt("version") != 1) throw new IllegalArgumentException("Unsupported project file version");
        JSONArray rows = data.getJSONArray("projects");
        if (rows.length() > MAX_PROJECTS) throw new IllegalArgumentException("Project file is too large");
        synchronized (LOCK) {
            var projects = read();
            int previous = projects.size();
            for (int i = 0; i < rows.length(); ++i) {
                JSONObject row = rows.getJSONObject(i);
                String title = row.getString("title");
                String bot = row.getString("bot");
                String app = row.getString("app");
                Environment environment = Environment.valueOf(row.getString("environment"));
                validate(title, bot, app, "");
                boolean duplicate = projects.stream().anyMatch(project -> project.title().equals(title)
                        && project.environment() == environment && project.bot().equalsIgnoreCase(bot)
                        && project.app().equalsIgnoreCase(app));
                if (!duplicate) {
                    if (projects.size() >= MAX_PROJECTS) throw new IllegalStateException("Project limit reached");
                    projects.add(new Project(UUID.randomUUID().toString(), title, environment, bot, app, "",
                            row.optBoolean("favorite"), 0));
                }
            }
            write(projects);
            return projects.size() - previous;
        }
    }

    private static void validate(String title, String bot, String app, String start) {
        if (!title.matches("[\\p{L}\\p{N} ._-]{1,48}")) throw new IllegalArgumentException("Invalid project title");
        StudioGramLinks.miniApp(bot, app, start);
    }

    private ArrayList<Project> read() throws Exception {
        JSONArray rows = new JSONArray(preferences.getString("projects", "[]"));
        var result = new ArrayList<Project>();
        for (int i = 0; i < rows.length(); ++i) {
            JSONObject row = rows.getJSONObject(i);
            result.add(new Project(row.getString("id"), row.getString("title"),
                    Environment.valueOf(row.getString("environment")), row.getString("bot"), row.getString("app"),
                    row.optString("parameter"), row.optBoolean("favorite"), row.optLong("lastLaunch")));
        }
        return result;
    }

    private void write(List<Project> projects) throws Exception {
        var rows = new JSONArray();
        for (Project project : projects) rows.put(encode(project, true));
        if (!preferences.edit().putString("projects", rows.toString()).commit()) {
            throw new IllegalStateException("Could not save projects");
        }
    }

    private static JSONObject encode(Project project, boolean local) throws Exception {
        var row = new JSONObject().put("title", project.title()).put("environment", project.environment().name())
                .put("bot", project.bot()).put("app", project.app()).put("favorite", project.favorite());
        if (local) row.put("id", project.id()).put("parameter", project.protectedStart()).put("lastLaunch", project.lastLaunch());
        return row;
    }

    private static SecretKey key(boolean create) throws Exception {
        var store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY)) return (SecretKey) store.getKey(KEY, null);
        if (!create) throw new IllegalStateException("Stored parameter is unavailable");
        var generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    private static String seal(String id, String parameter) throws Exception {
        if (parameter.isEmpty()) return "";
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":" +
                Base64.encodeToString(cipher.doFinal(parameter.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    }
}
