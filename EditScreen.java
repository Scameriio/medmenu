package ru.medmenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class EditScreen extends Screen {
    private static final int C_PANEL = 0xF0121A20;
    private static final int C_ACCENT = 0xFF3FB8AF;
    private static final int C_ACCENT_DIM = 0xFF245A57;
    private static final int C_TEXT = 0xFFEAF2F5;
    private static final int C_DIM = 0xFF8FA1AD;
    private static final int C_RED = 0xFFE5534B;

    private final Screen parent;
    private final Entry entry;

    private String name;
    private String cat;
    private String kw;
    private String text;
    private boolean pinned;
    private String error = "";

    private TextFieldWidget nameF;
    private TextFieldWidget catF;
    private TextFieldWidget kwF;
    private EditBoxWidget textF;
    private ButtonWidget pinBtn;

    private int x0, y0, w;

    public EditScreen(Screen parent, Entry entry, String defaultCategory) {
        super(Text.literal(entry == null ? "Новая отыгровка" : "Правка отыгровки"));
        this.parent = parent;
        this.entry = entry;
        if (entry == null) {
            name = "";
            cat = defaultCategory == null ? "" : defaultCategory;
            kw = "";
            text = "";
            pinned = false;
        } else {
            name = entry.name;
            cat = entry.category;
            kw = entry.keywords;
            text = entry.text;
            pinned = entry.pinned;
        }
    }

    @Override
    protected void init() {
        w = Math.min(width - 20, 440);
        x0 = (width - w) / 2;
        y0 = Math.max(6, (height - 286) / 2);
        int half = (w - 20 - 8) / 2;

        nameF = new TextFieldWidget(textRenderer, x0 + 10, y0 + 34, w - 20, 20, Text.literal("Название"));
        nameF.setMaxLength(80);
        nameF.setText(name);
        nameF.setChangedListener(s -> name = s);
        addDrawableChild(nameF);

        catF = new TextFieldWidget(textRenderer, x0 + 10, y0 + 70, half, 20, Text.literal("Категория"));
        catF.setMaxLength(40);
        catF.setText(cat);
        catF.setChangedListener(s -> cat = s);
        addDrawableChild(catF);

        pinBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            pinned = !pinned;
            updatePin();
        }).dimensions(x0 + 10 + half + 8, y0 + 70, half, 20).build());
        updatePin();

        kwF = new TextFieldWidget(textRenderer, x0 + 10, y0 + 106, w - 20, 20, Text.literal("Ключевые слова"));
        kwF.setMaxLength(500);
        kwF.setText(kw);
        kwF.setChangedListener(s -> kw = s);
        addDrawableChild(kwF);

        textF = new EditBoxWidget(textRenderer, x0 + 10, y0 + 142, w - 20, 84,
                Text.literal("/me делает что-то"), Text.empty());
        textF.setText(text);
        textF.setChangeListener(s -> text = s);
        addDrawableChild(textF);

        int bw = (w - 20 - 8) / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить (Ctrl+Enter)"), b -> save())
                .dimensions(x0 + 10, y0 + 256, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), b -> close())
                .dimensions(x0 + 10 + bw + 8, y0 + 256, bw, 20).build());

        setInitialFocus(nameF);
    }

    private void updatePin() {
        pinBtn.setMessage(Text.literal(pinned ? "\u2605 Закреплена" : "\u2606 Не закреплена"));
    }

    private void save() {
        String n = name.strip();
        String t = text.strip();
        if (n.isEmpty()) {
            error = "Введите название";
            return;
        }
        if (t.isEmpty()) {
            error = "Введите текст отыгровки";
            return;
        }
        String[] lines = t.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].strip();
            if (l.startsWith("@")) continue;
            if (l.length() > 256) {
                error = "Строка " + (i + 1) + " длиннее 256 символов (" + l.length() + ") — сервер её не примет";
                return;
            }
            if (l.indexOf('\u00A7') >= 0) {
                error = "Строка " + (i + 1) + ": символ § в чате запрещён";
                return;
            }
        }
        Entry e = entry != null ? entry : new Entry();
        e.name = n;
        e.category = cat.strip();
        e.keywords = kw.strip();
        e.text = t;
        e.pinned = pinned;
        e.rebuild();
        if (entry == null) Store.data.entries.add(e);
        Store.save();
        client.setScreen(parent);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && Screen.hasControlDown()) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        super.renderBackground(c, mx, my, delta);
        c.fill(x0, y0, x0 + w, y0 + 286, C_PANEL);
        c.drawBorder(x0, y0, w, 286, C_ACCENT_DIM);
        c.fill(x0, y0, x0 + w, y0 + 2, C_ACCENT);

        c.drawText(textRenderer, title.getString(), x0 + 10, y0 + 10, C_TEXT, false);
        c.drawText(textRenderer, "Название", x0 + 10, y0 + 24, C_DIM, false);
        c.drawText(textRenderer, "Категория", x0 + 10, y0 + 60, C_DIM, false);
        c.drawText(textRenderer, "Ключевые слова (через запятую — по ним ищется)", x0 + 10, y0 + 96, C_DIM, false);
        c.drawText(textRenderer, "Текст: каждая строка — отдельное сообщение или /команда", x0 + 10, y0 + 132, C_DIM, false);
        c.drawText(textRenderer, "{me} ваш ник · {target} игрок под прицелом · @пауза 2 — ждать 2 с", x0 + 10, y0 + 230, C_DIM, false);
        if (!error.isEmpty()) {
            String e = textRenderer.getWidth(error) > w - 20
                    ? textRenderer.trimToWidth(error, w - 30) + "…" : error;
            c.drawText(textRenderer, e, x0 + 10, y0 + 242, C_RED, false);
        }
    }
}
