package ru.medmenu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class MedMenu implements ClientModInitializer {
    public static KeyBinding OPEN;
    public static KeyBinding CANCEL;

    @Override
    public void onInitializeClient() {
        Store.load();

        OPEN = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.medmenu.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.medmenu"));
        CANCEL = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.medmenu.cancel", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.medmenu"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    Sender.lockTarget(client);
                    client.setScreen(new MenuScreen());
                }
            }
            while (CANCEL.wasPressed()) {
                Sender.cancel(client);
            }
            Sender.tick(client);
        });
    }
}
