package ru.medmenu;

import java.util.UUID;

/** Одна отыгровка. Поля без transient сохраняются в entries.json. */
public class Entry {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    public String category = "";
    public String keywords = "";
    public String text = "";
    public boolean pinned = false;
    public int uses = 0;

    private transient String[] nameWords;
    private transient String[] kwWords;
    private transient String[] catWords;
    private transient String[] textWords;

    /** Пересчитать кэш для поиска (вызывать после загрузки и правки). */
    public void rebuild() {
        if (id == null || id.isEmpty()) id = UUID.randomUUID().toString();
        if (name == null) name = "";
        if (category == null) category = "";
        if (keywords == null) keywords = "";
        if (text == null) text = "";
        nameWords = Search.words(name);
        kwWords = Search.words(keywords);
        catWords = Search.words(category);
        textWords = Search.words(text);
    }

    public String[] nameWords() { if (nameWords == null) rebuild(); return nameWords; }
    public String[] kwWords() { if (kwWords == null) rebuild(); return kwWords; }
    public String[] catWords() { if (catWords == null) rebuild(); return catWords; }
    public String[] textWords() { if (textWords == null) rebuild(); return textWords; }
}
