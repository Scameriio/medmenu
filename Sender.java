package ru.medmenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayDeque;
import java.util.Locale;

/** Очередь отправки: строки уходят по одной с задержкой, чтобы не ловить антиспам. */
public final class Sender {
    private Sender() {}

    private record Step(String line, long waitMs) {}

    private static final ArrayDeque<Step> QUEUE = new ArrayDeque<>();
    private static long nextAt = 0;
    private static String lockedTarget = null;
    public static String lastError = "";

    private static String liveTarget(MinecraftClient mc) {
        HitResult h = mc.crosshairTarget;
        if (h instanceof EntityHitResult ehr && ehr.getEntity() instanceof PlayerEntity p) {
            return p.getName().getString();
        }
        return null;
    }

    /** Запомнить игрока под прицелом в момент открытия меню. */
    public static void lockTarget(MinecraftClient mc) {
        lockedTarget = liveTarget(mc);
    }

    public static int pending() {
        return QUEUE.size();
    }

    public static void cancel(MinecraftClient mc) {
        boolean had = !QUEUE.isEmpty();
        QUEUE.clear();
        if (had && mc.inGameHud != null) {
            mc.inGameHud.setOverlayMessage(Text.literal("Отправка остановлена"), false);
        }
    }

    public static boolean enqueue(MinecraftClient mc, Entry e) {
        if (mc.player == null || mc.getNetworkHandler() == null) {
            lastError = "Вы не в игре";
            return false;
        }
        String text = e.text == null ? "" : e.text;
        String me = mc.player.getName().getString();
        String target = null;
        boolean needsTarget = text.contains("{target}") || text.contains("{цель}");
        if (needsTarget) {
            target = lockedTarget != null ? lockedTarget : liveTarget(mc);
            if (target == null) {
                lastError = "Наведите прицел на игрока (до 3 блоков) и откройте меню";
                return false;
            }
        }
        text = text.replace("{me}", me).replace("{я}", me);
        if (target != null) text = text.replace("{target}", target).replace("{цель}", target);

        for (String raw : text.split("\n")) {
            String line = raw.strip();
            if (line.isEmpty()) continue;
            String low = line.toLowerCase(Locale.ROOT);
            if (low.startsWith("@пауза") || low.startsWith("@wait") || low.startsWith("@pause")) {
                double sec = 1;
                try {
                    String arg = line.substring(line.indexOf(' ') + 1).trim().replace(',', '.');
                    sec = Double.parseDouble(arg);
                } catch (Exception ignored) {
                }
                sec = Math.max(0, Math.min(60, sec));
                QUEUE.add(new Step(null, (long) (sec * 1000)));
            } else {
                QUEUE.add(new Step(line, 0));
            }
        }
        return true;
    }

    public static void tick(MinecraftClient mc) {
        if (QUEUE.isEmpty()) return;
        ClientPlayNetworkHandler h = mc.getNetworkHandler();
        if (mc.player == null || h == null) {
            QUEUE.clear();
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextAt) return;
        Step s = QUEUE.poll();
        if (s == null) return;
        if (s.line() == null) {
            nextAt = now + s.waitMs();
            return;
        }
        String line = s.line();
        if (line.length() > 256) line = line.substring(0, 256);
        if (line.startsWith("/")) {
            if (line.length() > 1) h.sendChatCommand(line.substring(1));
        } else {
            h.sendChatMessage(line);
        }
        nextAt = now + Store.data.delayMs;
    }
}
