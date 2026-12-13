package ru.medmenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;

public class MenuScreen extends Screen {
    private static final int ROW_H = 28;
    private static final int CAT_H = 16;
    private static final int SIDE_W = 124;
    private static final int[] DELAYS = {300, 600, 900, 1500, 2500, 4000};

    private static final int C_PANEL = 0xF0121A20;
    private static final int C_SIDE = 0xFF0E1419;
    private static final int C_LIST = 0xFF0E1419;
    private static final int C_ROW = 0xFF18222A;
    private static final int C_ROW_HOVER = 0xFF223039;
    private static final int C_ACCENT = 0xFF3FB8AF;
    private static final int C_ACCENT_DIM = 0xFF245A57;
    private static final int C_TEXT = 0xFFEAF2F5;
    private static final int C_DIM = 0xFF8FA1AD;
    private static final int C_HINT = 0xFF56656F;
    private static final int C_GOLD = 0xFFFFC94D;
    private static final int C_RED = 0xFFE5534B;

    /** Ключ фильтра «закреплённые» (не может совпасть с названием категории). */
    private static final String PIN = "\u0000pin";

    private record Cat(String label, String key, int count) {}

    // Состояние переживает перерисовку при изменении размера окна и возврат из редактора.
    private String query = "";
    private String catFilter = null; // null — все
    private int selected = 0;
    private double scroll = 0;
    private double sideScroll = 0;

    private final List<Entry> shown = new ArrayList<>();
    private final List<Cat> cats = new ArrayList<>();

    private TextFieldWidget search;
    private ButtonWidget closeBtn;
    private ButtonWidget delayBtn;

    private int px, py, pw, ph;
    private int sideX1, sideY1, sideX2, sideY2;
    private int listX1, listY1, listX2, listY2;
    private int detY1, detY2;

    private String status = "";
    private boolean statusError = false;
    private long statusUntil = 0;
    private int hoverIdx = -1;

    public MenuScreen() {
        super(Text.literal("Отыгровки"));
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 680);
        ph = Math.min(height - 16, 380);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int pr = px + pw;
        int pb = py + ph;

        sideX1 = px + 10;
        sideY1 = py + 38;
        sideX2 = sideX1 + SIDE_W;
        sideY2 = pb - 58;
        listX1 = sideX2 + 8;
        listY1 = sideY1;
        listX2 = pr - 10;
        listY2 = sideY2;
        detY1 = pb - 54;
        detY2 = pb - 30;

        search = new TextFieldWidget(textRenderer, px + 10, py + 10, pw - 20 - 100, 20, Text.literal("Поиск"));
        search.setMaxLength(100);
        search.setText(query);
        search.setChangedListener(s -> {
            query = s;
            selected = 0;
            scroll = 0;
            refresh();
        });
        addDrawableChild(search);
        setInitialFocus(search);

        addDrawableChild(ButtonWidget.builder(Text.literal("+ Добавить"), b -> openEditor(null))
                .dimensions(pr - 10 - 96, py + 10, 96, 20).build());

        int n = 6;
        int gap = 4;
        int bw = (pw - 20 - gap * (n - 1)) / n;
        int by = pb - 26;
        int bx = px + 10;

        closeBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            Store.data.closeOnSend = !Store.data.closeOnSend;
            Store.save();
            updateLabels();
        }).dimensions(bx, by, bw, 20).build());

        delayBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            int cur = Store.data.delayMs;
            int next = DELAYS[0];
            for (int d : DELAYS) {
                if (d > cur) {
                    next = d;
                    break;
                }
            }
            Store.data.delayMs = next;
            Store.save();
            updateLabels();
        }).dimensions(bx + (bw + gap), by, bw, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Импорт"), b -> doImport())
                .dimensions(bx + 2 * (bw + gap), by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Папка"), b -> Util.getOperatingSystem().open(Store.dir().toFile()))
                .dimensions(bx + 3 * (bw + gap), by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Обновить"), b -> {
            Store.load();
            refresh();
            setStatus("Файл перечитан", false);
        }).dimensions(bx + 4 * (bw + gap), by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Стоп"), b -> {
            Sender.cancel(client);
            setStatus("Очередь очищена", false);
        }).dimensions(bx + 5 * (bw + gap), by, bw, 20).build());

        updateLabels();
        refresh();
        if (Store.loadError != null) setStatus(Store.loadError, true);
    }

    private void updateLabels() {
        closeBtn.setMessage(Text.literal("Закрывать: " + (Store.data.closeOnSend ? "да" : "нет")));
        delayBtn.setMessage(Text.literal(String.format(Locale.ROOT, "Пауза: %.1f с", Store.data.delayMs / 1000.0)));
    }

    private void setStatus(String s, boolean error) {
        status = s;
        statusError = error;
        statusUntil = System.currentTimeMillis() + 3500;
    }

    private void doImport() {
        try {
            int n = Store.importTxt();
            if (n < 0) {
                setStatus("Создан import.txt — вставьте отыгровки и нажмите «Импорт» снова", false);
                Util.getOperatingSystem().open(Store.dir().toFile());
            } else {
                setStatus("Импортировано: " + n, false);
            }
        } catch (Exception ex) {
            setStatus("Ошибка импорта: " + ex.getMessage(), true);
        }
        refresh();
    }

    // ---------- данные ----------

    private void refresh() {
        String[] toks = Search.tokens(query);
        List<Entry> all = Store.data.entries;

        // категории
        cats.clear();
        TreeMap<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        int pinned = 0;
        int noCat = 0;
        for (Entry e : all) {
            if (e.pinned) pinned++;
            String c = e.category == null ? "" : e.category;
            if (c.isEmpty()) noCat++;
            else counts.merge(c, 1, Integer::sum);
        }
        cats.add(new Cat("Все", null, all.size()));
        cats.add(new Cat("\u2605 Закреплённые", PIN, pinned));
        for (var en : counts.entrySet()) cats.add(new Cat(en.getKey(), en.getKey(), en.getValue()));
        if (noCat > 0) cats.add(new Cat("Без категории", "", noCat));

        boolean known = false;
        for (Cat c : cats) if (Objects.equals(c.key(), catFilter)) known = true;
        if (!known) catFilter = null;

        // список
        shown.clear();
        java.util.Map<Entry, Integer> scores = new java.util.IdentityHashMap<>();
        for (Entry e : all) {
            if (PIN.equals(catFilter)) {
                if (!e.pinned) continue;
            } else if (catFilter != null) {
                String c = e.category == null ? "" : e.category;
                if (!c.equalsIgnoreCase(catFilter)) continue;
            }
            int s = Search.score(e, toks);
            if (toks.length > 0 && s == 0) continue;
            scores.put(e, s);
            shown.add(e);
        }
        Comparator<Entry> byName = Comparator.comparing(e -> e.name, String.CASE_INSENSITIVE_ORDER);
        if (toks.length > 0) {
            shown.sort(Comparator.<Entry>comparingInt(e -> -scores.get(e))
                    .thenComparingInt(e -> e.pinned ? 0 : 1)
                    .thenComparingInt(e -> -e.uses)
                    .thenComparing(byName));
        } else {
            shown.sort(Comparator.<Entry>comparingInt(e -> e.pinned ? 0 : 1).thenComparing(byName));
        }
        if (selected >= shown.size()) selected = Math.max(0, shown.size() - 1);
        clampScroll();
    }

    private int viewH() {
        return listY2 - listY1;
    }

    private void clampScroll() {
        double max = Math.max(0, shown.size() * ROW_H - viewH());
        scroll = Math.max(0, Math.min(max, scroll));
        double smax = Math.max(0, cats.size() * CAT_H + 4 - (sideY2 - sideY1));
        sideScroll = Math.max(0, Math.min(smax, sideScroll));
    }

    private void move(int delta) {
        if (shown.isEmpty()) return;
        selected = Math.max(0, Math.min(shown.size() - 1, selected + delta));
        int top = selected * ROW_H;
        if (top < scroll) scroll = top;
        if (top + ROW_H > scroll + viewH()) scroll = top + ROW_H - viewH();
        clampScroll();
    }

    // ---------- действия ----------

    private void send(Entry e) {
        if (Sender.enqueue(client, e)) {
            e.uses++;
            Store.save();
            if (Store.data.closeOnSend) {
                close();
            } else {
                setStatus("Отправляю: " + e.name, false);
            }
        } else {
            setStatus(Sender.lastError, true);
        }
    }

    private void openEditor(Entry e) {
        String defCat = (catFilter == null || PIN.equals(catFilter)) ? "" : catFilter;
        client.setScreen(new EditScreen(this, e, defCat));
    }

    private void askDelete(Entry e) {
        client.setScreen(new ConfirmScreen(ok -> {
            if (ok) {
                Store.data.entries.remove(e);
                Store.save();
            }
            client.setScreen(this);
        }, Text.literal("Удалить отыгровку?"), Text.literal("«" + e.name + "» будет удалена без возможности восстановления.")));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- ввод ----------

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_DOWN -> {
                move(1);
                return true;
            }
            case GLFW.GLFW_KEY_UP -> {
                move(-1);
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_DOWN -> {
                move(5);
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_UP -> {
                move(-5);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (selected >= 0 && selected < shown.size()) send(shown.get(selected));
                return true;
            }
            case GLFW.GLFW_KEY_N -> {
                if (Screen.hasControlDown()) {
                    openEditor(null);
                    return true;
                }
            }
            default -> {
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    private boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;

        if (inside(mx, my, sideX1, sideY1, sideX2, sideY2)) {
            int i = (int) ((my - sideY1 - 2 + sideScroll) / CAT_H);
            if (i >= 0 && i < cats.size()) {
                catFilter = cats.get(i).key();
                selected = 0;
                scroll = 0;
                refresh();
            }
            return true;
        }

        if (inside(mx, my, listX1, listY1, listX2, listY2)) {
            int idx = (int) ((my - listY1 + scroll) / ROW_H);
            if (idx >= 0 && idx < shown.size()) {
                Entry e = shown.get(idx);
                selected = idx;
                int rx1 = listX1 + 4;
                int rx2 = listX2 - 8;
                if (mx < rx1 + 22) {
                    e.pinned = !e.pinned;
                    Store.save();
                    refresh();
                } else if (mx >= rx2 - 20) {
                    askDelete(e);
                } else if (mx >= rx2 - 40) {
                    openEditor(e);
                } else {
                    send(e);
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (inside(mx, my, sideX1, sideY1, sideX2, sideY2)) {
            sideScroll -= vertical * CAT_H * 2;
        } else {
            scroll -= vertical * ROW_H * 1.5;
        }
        clampScroll();
        return true;
    }

    // ---------- отрисовка ----------

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        super.renderBackground(c, mx, my, delta);
        int pr = px + pw;
        int pb = py + ph;
        c.fill(px, py, pr, pb, C_PANEL);
        c.drawBorder(px, py, pw, ph, C_ACCENT_DIM);
        c.fill(px, py, pr, py + 2, C_ACCENT);
        c.fill(sideX1, sideY1, sideX2, sideY2, C_SIDE);
        c.fill(listX1, listY1, listX2, listY2, C_LIST);
        c.fill(px + 10, detY1, pr - 10, detY2, C_SIDE);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);

        if (search.getText().isEmpty()) {
            c.drawText(textRenderer, "Поиск: носилки, пульс, перелом…", search.getX() + 4, search.getY() + 6, C_HINT, false);
        }

        drawSidebar(c, mx, my);
        drawList(c, mx, my);
        drawDetail(c);
    }

    private String fit(String s, int w) {
        if (textRenderer.getWidth(s) <= w) return s;
        return textRenderer.trimToWidth(s, Math.max(0, w - textRenderer.getWidth("…"))) + "…";
    }

    private void drawSidebar(DrawContext c, int mx, int my) {
        c.enableScissor(sideX1, sideY1, sideX2, sideY2);
        int y = sideY1 + 2 - (int) sideScroll;
        for (Cat cat : cats) {
            if (y + CAT_H > sideY1 && y < sideY2) {
                boolean sel = Objects.equals(cat.key(), catFilter);
                boolean hov = inside(mx, my, sideX1, sideY1, sideX2, sideY2) && my >= y && my < y + CAT_H;
                if (sel) c.fill(sideX1 + 2, y, sideX2 - 2, y + CAT_H, C_ACCENT_DIM);
                else if (hov) c.fill(sideX1 + 2, y, sideX2 - 2, y + CAT_H, C_ROW_HOVER);
                if (sel) c.fill(sideX1 + 2, y, sideX1 + 4, y + CAT_H, C_ACCENT);
                String cnt = String.valueOf(cat.count());
                int cw = textRenderer.getWidth(cnt);
                int color = PIN.equals(cat.key()) ? C_GOLD : (sel ? C_TEXT : C_DIM);
                c.drawText(textRenderer, fit(cat.label(), SIDE_W - 14 - cw - 8), sideX1 + 8, y + 4, color, false);
                c.drawText(textRenderer, cnt, sideX2 - 6 - cw, y + 4, C_HINT, false);
            }
            y += CAT_H;
        }
        c.disableScissor();
    }

    private void drawList(DrawContext c, int mx, int my) {
        hoverIdx = -1;
        boolean inList = inside(mx, my, listX1, listY1, listX2, listY2);
        if (inList) {
            int idx = (int) ((my - listY1 + scroll) / ROW_H);
            if (idx >= 0 && idx < shown.size()) hoverIdx = idx;
        }

        c.enableScissor(listX1, listY1, listX2, listY2);
        int rx1 = listX1 + 4;
        int rx2 = listX2 - 8;

        if (shown.isEmpty()) {
            String msg = Store.data.entries.isEmpty()
                    ? "Пока пусто. Нажмите «+ Добавить» или «Импорт»."
                    : "Ничего не найдено";
            c.drawText(textRenderer, msg, listX1 + 10, listY1 + 10, C_DIM, false);
        }

        for (int i = 0; i < shown.size(); i++) {
            int y = listY1 + i * ROW_H - (int) scroll;
            if (y + ROW_H < listY1 || y > listY2) continue;
            Entry e = shown.get(i);
            boolean hov = i == hoverIdx;
            c.fill(rx1, y, rx2, y + ROW_H - 2, hov ? C_ROW_HOVER : C_ROW);
            if (i == selected) {
                c.fill(rx1, y, rx1 + 2, y + ROW_H - 2, C_ACCENT);
                c.drawBorder(rx1, y, rx2 - rx1, ROW_H - 2, C_ACCENT_DIM);
            }

            boolean starHov = hov && mx < rx1 + 22;
            String star = e.pinned ? "\u2605" : "\u2606";
            int starColor = e.pinned ? C_GOLD : (starHov ? C_TEXT : C_HINT);
            c.drawText(textRenderer, star, rx1 + 7, y + 9, starColor, false);

            boolean editHov = hov && mx >= rx2 - 40 && mx < rx2 - 20;
            boolean delHov = hov && mx >= rx2 - 20;
            c.drawText(textRenderer, "\u270E", rx2 - 34, y + 9, editHov ? C_ACCENT : C_HINT, false);
            c.drawText(textRenderer, "\u2715", rx2 - 14, y + 9, delHov ? C_RED : C_HINT, false);

            int tw = rx2 - 44 - (rx1 + 26);
            c.drawText(textRenderer, fit(e.name, tw), rx1 + 26, y + 5, C_TEXT, false);
            String cat = e.category == null || e.category.isEmpty() ? "" : e.category + "  \u00B7  ";
            String prev = cat + e.text.replace("\n", "  |  ");
            c.drawText(textRenderer, fit(prev, tw), rx1 + 26, y + 16, C_DIM, false);
        }
        c.disableScissor();

        int total = shown.size() * ROW_H;
        int view = viewH();
        if (total > view) {
            int tx = listX2 - 5;
            c.fill(tx, listY1, tx + 3, listY2, 0xFF1A252D);
            int th = Math.max(16, view * view / total);
            int ty = listY1 + (int) ((view - th) * (scroll / (total - view)));
            c.fill(tx, ty, tx + 3, ty + th, C_ACCENT_DIM);
        }
    }

    private void drawDetail(DrawContext c) {
        int x = px + 16;
        int w = pw - 32;
        String cnt = shown.size() + " из " + Store.data.entries.size();
        int cw = textRenderer.getWidth(cnt);
        c.drawText(textRenderer, cnt, px + pw - 16 - cw, detY1 + 3, C_HINT, false);

        if (System.currentTimeMillis() < statusUntil) {
            c.drawText(textRenderer, fit(status, w - cw - 12), x, detY1 + 8, statusError ? C_RED : C_ACCENT, false);
            return;
        }
        int idx = hoverIdx >= 0 ? hoverIdx : selected;
        if (idx < 0 || idx >= shown.size()) return;
        String[] lines = shown.get(idx).text.split("\n");
        int shownLines = Math.min(2, lines.length);
        for (int i = 0; i < shownLines; i++) {
            String l = lines[i];
            if (i == 1 && lines.length > 2) l = l + "   (+" + (lines.length - 2) + ")";
            c.drawText(textRenderer, fit(l, w - cw - 12), x, detY1 + 3 + i * 10, C_TEXT, false);
        }
    }
}
