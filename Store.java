package ru.medmenu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Хранение отыгровок и настроек: config/medmenu/entries.json */
public final class Store {
    private Store() {}

    public static class Data {
        public int version = 1;
        public int delayMs = 900;
        public boolean closeOnSend = true;
        public List<Entry> entries = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static Data data = new Data();
    public static String loadError = null;

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("medmenu");
    }

    private static Path file() {
        return dir().resolve("entries.json");
    }

    public static void load() {
        loadError = null;
        Path f = file();
        try {
            Files.createDirectories(dir());
            if (!Files.exists(f)) {
                data = new Data();
                seed();
                rebuildAll();
                save();
                return;
            }
            String json = Files.readString(f, StandardCharsets.UTF_8);
            Data d = GSON.fromJson(json, Data.class);
            if (d == null) d = new Data();
            if (d.entries == null) d.entries = new ArrayList<>();
            data = d;
        } catch (Exception ex) {
            loadError = "Не удалось прочитать entries.json (копия: entries.json.bad)";
            try {
                if (Files.exists(f)) Files.copy(f, dir().resolve("entries.json.bad"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
            data = new Data();
        }
        rebuildAll();
    }

    public static void save() {
        try {
            Files.createDirectories(dir());
            Path tmp = dir().resolve("entries.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            loadError = "Не удалось сохранить: " + ex.getMessage();
        }
    }

    private static void rebuildAll() {
        for (Entry e : data.entries) e.rebuild();
    }

    private static void seed() {
        add("Положить на носилки", "Примеры", "носилки, транспортировка, пациент, уложить",
                "/me аккуратно укладывает {target} на носилки");
        add("Осмотр: пульс", "Примеры", "осмотр, пульс, диагностика, запястье",
                "/me берёт {target} за запястье и проверяет пульс\n@пауза 2\n/do Пульс прощупывается.");
        add("Перевязка", "Примеры", "перевязка, бинт, рана, повязка",
                "/me достаёт из сумки бинт и накладывает повязку {target}");
    }

    private static void add(String name, String cat, String kw, String text) {
        Entry e = new Entry();
        e.name = name;
        e.category = cat;
        e.keywords = kw;
        e.text = text;
        data.entries.add(e);
    }

    private static final String TEMPLATE = """
            ## Категория (необязательно, действует до следующей категории)
            # Название отыгровки | ключевое слово, ещё слово, третье
            /me положил человека на носилки
            /do Носилки стоят рядом.
            # Другая отыгровка | осмотр, пульс
            /me проверяет пульс {target}

            Правила: строка с одним # — новая отыгровка, ## — категория.
            Всё ниже заголовка и до следующего # — строки отыгровки (каждая уходит отдельным сообщением/командой).
            {me} — ваш ник, {target} — игрок под прицелом, @пауза 2 — дополнительная пауза 2 сек.
            Удалите этот пример и вставьте свои отыгровки, затем нажмите «Импорт».
            """;

    /** @return число добавленных отыгровок, либо -1, если файл только что создан по шаблону. */
    public static int importTxt() throws IOException {
        Files.createDirectories(dir());
        Path p = dir().resolve("import.txt");
        if (!Files.exists(p)) {
            Files.writeString(p, TEMPLATE, StandardCharsets.UTF_8);
            return -1;
        }
        List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
        String cat = "";
        Entry cur = null;
        StringBuilder sb = new StringBuilder();
        int added = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) line = line.substring(1);
            line = line.strip();
            if (line.startsWith("##")) {
                if (flush(cur, sb)) added++;
                cur = null;
                sb.setLength(0);
                cat = line.substring(2).strip();
            } else if (line.startsWith("#")) {
                if (flush(cur, sb)) added++;
                sb.setLength(0);
                String head = line.substring(1).strip();
                String name = head;
                String kw = "";
                int bar = head.indexOf('|');
                if (bar >= 0) {
                    name = head.substring(0, bar).strip();
                    kw = head.substring(bar + 1).strip();
                }
                cur = new Entry();
                cur.name = name;
                cur.keywords = kw;
                cur.category = cat;
            } else if (cur != null && !line.isEmpty()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
        }
        if (flush(cur, sb)) added++;
        if (added > 0) save();
        return added;
    }

    private static boolean flush(Entry cur, StringBuilder sb) {
        if (cur == null || cur.name.isEmpty() || sb.length() == 0) return false;
        cur.text = sb.toString();
        cur.rebuild();
        for (Entry e : data.entries) {
            if (e.name.equals(cur.name) && e.text.equals(cur.text)) return false;
        }
        data.entries.add(cur);
        return true;
    }
}
