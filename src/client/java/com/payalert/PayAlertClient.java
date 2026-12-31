package com.payalert;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class PayAlertClient implements ClientModInitializer {
    // "Name paid you $ 1.5M"  (^ nisa chat eken fake karanna ba)
    private static final Pattern PAID = Pattern.compile(
            "^(\\.?[A-Za-z0-9_]{2,16}) paid you \\$\\s?([0-9][0-9,]*(?:\\.[0-9]+)?)\\s?([KMBTkmbt]?)\\.?$");

    @Override
    public void onInitializeClient() {
        AlertHud hud = new AlertHud();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("payalert", "alerts"), hud::render);

        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.payalert.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("payalert", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) {
                boolean on = hud.toggle();
                if (client.player != null) {
                    client.player.displayClientMessage(
                            Component.literal(on ? "Pay Alert: ON" : "Pay Alert: OFF"), true);
                }
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            String text = message.getString().replaceAll("§.", "").trim();
            Matcher m = PAID.matcher(text);
            if (m.matches()) hud.add(m.group(1), parse(m.group(2), m.group(3)));
        });

        // Test: /payalert 5M
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("payalert")
                        .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                .executes(ctx -> {
                                    String a = StringArgumentType.getString(ctx, "amount");
                                    Matcher m = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)([KMBTkmbt]?)").matcher(a);
                                    if (!m.matches()) return 0;
                                    hud.add("TestPlayer", parse(m.group(1), m.group(2)));
                                    return 1;
                                }))));
    }

    private static double parse(String number, String suffix) {
        double v = Double.parseDouble(number.replace(",", ""));
        return switch (suffix.toUpperCase()) {
            case "K" -> v * 1e3;
            case "M" -> v * 1e6;
            case "B" -> v * 1e9;
            case "T" -> v * 1e12;
            default -> v;
        };
    }
}
