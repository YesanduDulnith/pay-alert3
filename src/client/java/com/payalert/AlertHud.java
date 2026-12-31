package com.payalert;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public class AlertHud {
    private record Alert(String name, double amount, long start) {}

    private static final Identifier FROST = id("frost"), DISK = id("disk"), HOLE = id("hole"),
            GLOW = id("glow"), DRIP = id("drip"), POOL = id("pool"),
            COIN = id("coin"), EARTH = id("earth"), MOON = id("moon"), PLANE = id("plane"),
            ROCKET = id("rocket"), GEM = id("gem"), CRACK = id("crack"),
            CRYSTAL = id("crystal"), SWORD = id("sword"), UFO = id("ufo"), BALLOON = id("balloon");

    private final List<Alert> small = new ArrayList<>();
    private final List<Alert> history = new ArrayList<>();
    private final int[] last = {-1, -1, -1, -1, -1, -1, -1, -1};
    private final Random random = new Random();
    private Alert current;
    private int anim, cue;
    private boolean boomed;
    private boolean loaded, lowFps;
    private int particle;
    private boolean enabled = true;

    private static final String[] SOUNDS = {
        "0 entity.player.levelup 1.2;250 entity.experience_orb.pickup 1.5",
        "0 entity.firework_rocket.blast 1.4;150 entity.firework_rocket.twinkle 1.3",
        "0 block.note_block.hat 1;300 block.note_block.hat 1.2;600 block.note_block.hat 1.4;1300 block.note_block.bell 1.5;1500 entity.player.levelup 1.5",
        "0 entity.firework_rocket.launch 1;600 entity.firework_rocket.blast 1;1150 entity.firework_rocket.large_blast 1.1;1700 entity.firework_rocket.blast 1.3",
        "0 block.amethyst_block.chime 1;350 block.amethyst_block.chime 1.3;700 block.amethyst_block.chime 1.6;1100 entity.player.levelup 1.3",
        "0 entity.item.pickup 0.6;500 entity.item.pickup 0.9;900 block.note_block.chime 1.2;3000 entity.firework_rocket.blast 1.5",
        "0 block.glass.place 0.5;500 block.glass.break 0.6;1100 block.amethyst_block.chime 0.7;4700 block.glass.break 1",
        "0 item.elytra.flying 1.6;600 entity.experience_orb.pickup 0.8;1200 entity.experience_orb.pickup 1.2;1800 entity.player.levelup 1",
        "200 entity.player.attack.sweep 0.8;600 entity.player.attack.sweep 1;1000 entity.player.attack.crit 0.8;1150 block.anvil.land 1.4",
        "200 entity.lightning_bolt.thunder 1;250 entity.lightning_bolt.impact 1;900 entity.lightning_bolt.impact 0.8;1600 entity.lightning_bolt.thunder 0.7",
        "0 block.beacon.activate 1.5;800 entity.generic.explode 1.1;1200 entity.generic.explode 0.9;1600 entity.generic.explode 0.7;2000 entity.dragon_fireball.explode 0.8",
        "0 block.portal.trigger 1.5;900 entity.enderman.teleport 0.8;1500 block.end_portal.spawn 1.4",
        "0 block.portal.trigger 1.4;900 block.beacon.activate 0.5;4800 entity.warden.sonic_boom 1",
        "0 block.lava.pop 0.6;400 block.honey_block.slide 0.8;900 block.bell.use 1.2;1400 ui.toast.challenge_complete 1",
        "0 block.beacon.ambient 1.8;900 block.beacon.power_select 1.6;2200 entity.enderman.teleport 1.4;2400 ui.toast.challenge_complete 1.2",
        "0 block.beacon.ambient 0.5;1000 block.stone.break 0.5;1400 entity.lightning_bolt.thunder 0.8;2300 entity.generic.explode 0.6",
        "0 item.elytra.flying 1.3;1200 entity.firework_rocket.launch 0.6;2200 entity.generic.explode 0.8;2500 ui.toast.challenge_complete 1",
        "0 entity.blaze.shoot 0.5;1500 entity.generic.explode 0.5;1700 entity.lightning_bolt.impact 0.7;2600 entity.player.levelup 0.7",
        "0 block.bell.use 0.6;800 entity.generic.splash 0.6;900 block.bell.resonate 1;1500 ui.toast.challenge_complete 1",
        "0 block.lava.ambient 0.8;900 entity.generic.explode 0.5;1100 entity.blaze.shoot 0.6;2200 entity.ender_dragon.growl 0.8",
        "0 entity.tnt.primed 0.7;1100 entity.firework_rocket.launch 0.5;1300 entity.blaze.shoot 0.5;3000 entity.ender_dragon.growl 1.2;3200 ui.toast.challenge_complete 1",
        "0 block.beacon.power_select 0.5;1300 block.end_portal.spawn 1;1600 entity.generic.explode 0.5;2600 ui.toast.challenge_complete 1",
        "0 entity.ender_dragon.growl 0.7;800 entity.generic.explode 0.6;1400 entity.generic.explode 0.8;2000 entity.generic.explode 0.5;2600 entity.lightning_bolt.thunder 0.6;3000 ui.toast.challenge_complete 1",
        "0 block.end_portal.spawn 0.8;1000 block.beacon.activate 0.6;2000 block.bell.resonate 1.2;2500 ui.toast.challenge_complete 1",
    };

    private static Identifier id(String n) {
        return Identifier.fromNamespaceAndPath("payalert", "textures/" + n + ".png");
    }

    public boolean toggle() {
        enabled = !enabled;
        if (!enabled) {
            current = null;
            small.clear();
            history.clear();
        }
        return enabled;
    }

    public void add(String name, double amount) {
        if (!enabled) return;
        long now = System.currentTimeMillis();
        if (amount < 1e4) {
            small.add(new Alert(name, amount, now));
            if (small.size() > 4) small.remove(0);
            play("entity.experience_orb.pickup", 1f);
            return;
        }
        if (current != null && now - current.start() < duration(current.amount())) {
            history.add(current);
            if (history.size() > 5) history.remove(0);
        }
        int range = range(amount);
        // random, eth ekama eka dewarak enne na
        int v = random.nextInt(last[range] < 0 ? 3 : 2);
        if (last[range] >= 0 && v >= last[range]) v++;
        last[range] = v;
        anim = range * 3 + v;
        cue = 0;
        boomed = false;
        current = new Alert(name, amount, now);
    }

    // 10K, 100K, 500K, 1.5M, 5M, 10M, 100M, 1B
    private static int range(double v) {
        double[] from = {1e5, 5e5, 1.5e6, 5e6, 1e7, 1e8, 1e9};
        int i = 0;
        while (i < from.length && v >= from[i]) i++;
        return i;
    }

    private static long duration(double v) {
        return new long[] {3800, 4200, 5000, 5500, 6000, 6500, 7500, 8500}[range(v)];
    }

    public void render(GuiGraphics g, DeltaTracker delta) {
        preload();
        if (!enabled) return;
        particle = 0;
        int fps = Minecraft.getInstance().getFps();
        if (fps > 0 && fps < 35) lowFps = true;
        else if (fps > 55) lowFps = false;
        long now = System.currentTimeMillis();
        renderSide(g, now);
        if (current == null) return;
        long age = now - current.start();
        long total = duration(current.amount());
        String[] cues = SOUNDS[anim].split(";");
        while (cue < cues.length) {
            String[] c = cues[cue].split(" ");
            if (age < Integer.parseInt(c[0])) break;
            play(c[1], Float.parseFloat(c[2]));
            cue++;
        }
        if (age >= total) {
            current = null;
            return;
        }
        float t = age / 1000f;
        float left = (total - age) / 1000f;
        float fade = clamp(left / 0.6f);
        int w = g.guiWidth(), h = g.guiHeight();
        float cx = w / 2f, cy = h * (range(current.amount()) < 2 ? 0.24f : 0.40f);
        int main = 0xFFE266, deep = 0x8A4A00;
        float delay = 0.7f;

        switch (anim) {
            case 0 -> {
                burst(g, t, fade, cx, cy);
            }
            case 1 -> {
                main = 0xFFFFFF;
                deep = 0x6030C0;
                confetti(g, t, fade, w, h);
            }
            case 2 -> {
                main = 0x80FF90;
                deep = 0x0A6A20;
                delay = 1.5f;
                slot(g, t, fade, cx, cy);
            }
            case 3 -> {
                main = 0xFFFFFF;
                deep = 0xB0207A;
                fireworks(g, t, fade, w, h);
            }
            case 4 -> {
                main = 0xC8FBFF;
                deep = 0x0E7C99;
                gems(g, t, fade, w, h, cx, cy);
            }
            case 5 -> {
                main = 0xFFF0F8;
                deep = 0xD02060;
                balloons(g, t, fade, w, h);
            }
            case 6 -> {
                main = 0xE8FDFF;
                deep = 0x1596B8;
                freeze(g, t, left, fade, w, h, cx, cy);
            }
            case 7 -> {
                tornado(g, t, fade, w, h, cx, cy);
            }
            case 8 -> {
                main = 0xE0FFFF;
                deep = 0x106878;
                delay = 1.2f;
                slash(g, t, fade, w, h, cx, cy);
            }
            case 9 -> {
                main = 0xF0F8FF;
                deep = 0x2850D0;
                lightning(g, t, fade, w, h, cx, cy);
            }
            case 10 -> {
                main = 0xFFD8FF;
                deep = 0x8010A0;
                delay = 2.0f;
                crystals(g, t, fade, w, h, cx, cy);
            }
            case 11 -> {
                main = 0xF0C8FF;
                deep = 0x50108A;
                delay = 1.5f;
                portal(g, t, fade, w, h, cx, cy);
            }
            case 12 -> {
                main = 0xFFE9C8;
                deep = 0x8A2FD0;
                blackHole(g, t, left, fade, w, h, cx, cy);
            }
            case 13 -> {
                drip(g, t, left, fade, w, h, cx, cy);
            }
            case 14 -> {
                main = 0xC0FFD0;
                deep = 0x107848;
                delay = 2.2f;
                ufo(g, t, fade, w, h, cx, cy);
            }
            case 15 -> {
                deep = 0xA01800;
                delay = 2.4f;
                earth(g, t, fade, w, h, cx, cy);
            }
            case 16 -> {
                delay = 2.4f;
                moon(g, t, fade, w, h, cx, cy);
            }
            case 17 -> {
                deep = 0xA02800;
                delay = 1.7f;
                meteor(g, t, fade, w, h, cx, cy);
            }
            case 18 -> {
                delay = 1.3f;
                flood(g, t, fade, w, h, cx, cy);
                drip(g, t, left, fade, w, h, cx, cy);
            }
            case 19 -> {
                main = 0xFFE266;
                deep = 0x901000;
                delay = 1.4f;
                volcano(g, t, fade, w, h, cx);
            }
            case 20 -> {
                delay = 3.1f;
                rocket(g, t, fade, w, h, cx, cy);
            }
            case 21 -> {
                main = 0xFFFFFF;
                deep = 0x3048E0;
                delay = 1.8f;
                supernova(g, t, fade, w, h, cx, cy);
            }
            case 22 -> {
                main = 0xFFE266;
                deep = 0xC02000;
                delay = 2.6f;
                storm(g, t, fade, w, h, cx, cy);
            }
            case 23 -> {
                main = java.awt.Color.HSBtoRGB(t * 0.35f, 0.3f, 1f) & 0xFFFFFF;
                deep = 0x5020A0;
                delay = 1.5f;
                galaxy(g, t, fade, w, h, cx, cy);
            }
            default -> { }
        }
        int range = range(current.amount());
        float k = t - delay;
        if (range >= 1 && k >= 0 && !boomed) {
            boomed = true;
            play("entity.generic.explode", range >= 5 ? 0.7f : 1.3f);
        }
        if (range >= 1) halo(g, k, fade, w, h, cx, cy, main, range);
        words(g, current, k, fade, w, h, cx, cy, main, deep);
        if (range >= 1) finish(g, t, k, fade, w, h, cx, cy, main, range);
    }

    private void coin(GuiGraphics g, float x, float y, float size, float angle, float alpha) {
        float wide = size * Math.max(0.12f, Math.abs((float) Math.cos(angle)));
        tex(g, COIN, x + size * 0.09f, y, wide, size, 0, argb(0x8A6A30, alpha)); // coin eke ghanakama
        tex(g, COIN, x, y, wide, size, 0, argb(0xFFFFFF, alpha));
    }

    // ---- effects ----

    private void freeze(GuiGraphics g, float t, float left, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 1.3f);
        g.fill(0, 0, w, h, argb(0x0A5A8C, 0.45f * in * fade));
        // antima 0.8s eke ice kadila visirenawa
        float broke = smooth((0.8f - left) / 0.8f);
        float grow = 1.7f - 0.7f * in;
        int cols = 6, rows = 4, tw = 512 / cols, th = 512 / rows;
        Random r = new Random(11);
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                float px = ((i + 0.5f) / cols - 0.5f) * w * grow;
                float py = ((j + 0.5f) / rows - 0.5f) * h * grow;
                var pose = g.pose();
                pose.pushMatrix();
                pose.translate(w / 2f + px * (1 + broke), h / 2f + py * (1 + broke) + broke * broke * 90);
                pose.rotate((r.nextFloat() - 0.5f) * 2.5f * broke);
                pose.scale(w * grow / (cols * tw) * 1.01f, h * grow / (rows * th) * 1.01f);
                g.blit(RenderPipelines.GUI_TEXTURED, FROST, -tw / 2, -th / 2, i * tw, j * th, tw, th,
                        512, 512, argb(0xFFFFFF, in * fade));
                pose.popMatrix();
            }
        }
        tex(g, GLOW, cx, cy, w * 0.9f, h * 0.9f, 0, argb(0x40D8FF, 0.6f * in * fade));
        Random s = new Random(5);
        for (int i = 0; i < 90; i++) { // snow
            float depth = 0.4f + s.nextFloat();
            float x = (s.nextFloat() * w + (float) Math.sin(t + i) * 12 * depth + w) % w;
            float y = (s.nextFloat() * h + t * 35 * depth) % h;
            tex(g, GLOW, x, y, 7 * depth, 7 * depth, 0, argb(0xFFFFFF, in * fade));
        }
    }

    private void blackHole(GuiGraphics g, float t, float left, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 1.2f);
        float collapse = smooth((0.7f - left) / 0.7f);
        float size = h * 1.25f * in * (1 - collapse);
        g.fill(0, 0, w, h, argb(0x05000F, 0.75f * in * fade));
        Random s = new Random(9);
        for (int i = 0; i < 160; i++) { // stars sucked in, spiralling
            float life = (s.nextFloat() + t * (0.25f + s.nextFloat() * 0.25f)) % 1f;
            float rad = (1 - life * life) * w * 0.65f + 20;
            double ang = s.nextFloat() * Math.PI * 2 + life * life * 5;
            float px = cx + (float) Math.cos(ang) * rad, py = cy + (float) Math.sin(ang) * rad * 0.6f;
            tex(g, GLOW, px, py, 4 + life * 10, 2 + life * 2, (float) ang + 1.5708f,
                    argb(0xD9B8FF, life * in * fade));
        }
        tex(g, GLOW, cx, cy, size * 1.7f, size * 1.2f, 0, argb(0x7B2CFF, 0.55f * fade));
        disk(g, cx, cy, size * 1.5f, 0.34f, t * 2.2f, argb(0xFF9A3C, fade));
        tex(g, HOLE, cx, cy, size * 0.72f, size * 0.72f, 0, argb(0xFFFFFF, fade));
        disk(g, cx, cy, size * 0.95f, 0.16f, t * 3.5f, argb(0xFFD59A, 0.8f * fade));
        if (collapse > 0) {
            tex(g, GLOW, cx, cy, w * 2 * collapse, w * 2 * collapse, 0, argb(0xFFFFFF, (1 - collapse) * 2));
        }
    }

    private void drip(GuiGraphics g, float t, float left, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 1.6f);
        float out = smooth((0.9f - left) / 0.9f);
        float dh = h * 0.8f;
        float y = -dh + dh * in - dh * out;
        tex(g, GLOW, cx, cy, w, h, 0, argb(0xFFB000, 0.55f * in * fade));
        tex(g, DRIP, cx, y + dh / 2 + (float) Math.sin(t * 2) * 3, w * 1.04f, dh, 0, argb(0xFFFFFF, fade));
        sparkles(g, t, fade * in, w, h);
    }

    private void flood(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        float fall = clamp(t / 0.8f);
        if (t < 0.8f) { // gold drop ekak watenawa
            float y = -20 + (h * 0.8f) * fall * fall;
            tex(g, GLOW, cx, y - 14, 18, 60, 0, argb(0xFFC21A, 1f));
            tex(g, GLOW, cx, y, 34, 40, 0, argb(0xFFF0A0, 1f));
            return;
        }
        float s = t - 0.8f;
        for (int i = 0; i < 3; i++) { // splash rings
            float life = clamp(s * 0.8f - i * 0.18f);
            if (life > 0 && life < 1) {
                disk(g, cx, h * 0.8f, w * 1.8f * life, 0.3f, s, argb(0xFFD23F, (1 - life) * fade));
            }
        }
        float up = smooth(s / 1.8f);
        float ph = h * 0.75f;
        float wave = (float) Math.sin(t * 2.4f) * 6;
        tex(g, POOL, cx + wave, h + ph / 2 - ph * 0.62f * up, w * 1.08f, ph, 0, argb(0xFFFFFF, 0.93f * fade));
        Random r = new Random(21);
        for (int i = 0; i < 60; i++) { // splash drops
            float vx = (r.nextFloat() - 0.5f) * w * 0.8f, vy = 120 + r.nextFloat() * h;
            float x = cx + vx * s, y = h * 0.8f - vy * s + h * 0.9f * s * s;
            float size = 5 + r.nextFloat() * 9;
            if (y < h) tex(g, GLOW, x, y, size, size, 0, argb(0xFFE680, fade));
        }
    }

    private void sparkles(GuiGraphics g, float t, float alpha, int w, int h) {
        Random r = new Random(33);
        for (int i = 0; i < 45; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            float tw = (float) Math.max(0, Math.sin(t * 4 + r.nextFloat() * 6.28f));
            int c = argb(0xFFF4C0, tw * alpha);
            tex(g, GLOW, x, y, 16 * tw, 2.5f, 0, c);
            tex(g, GLOW, x, y, 2.5f, 16 * tw, 0, c);
        }
    }

    // ---- text ----

    private void words(GuiGraphics g, Alert a, float k, float fade, int w, int h,
                       float cx, float cy, int main, int deep) {
        if (k < 0) return;
        Font font = Minecraft.getInstance().font;
        String price = money(a.amount());
        float max = Math.min(2.8f + range(a.amount()) * 0.75f, w * 0.85f / font.width(price));
        float scale = max * back(clamp(k / 0.7f));
        float bob = (float) Math.sin(k * 2.2f) * 3;
        text3d(g, font, price, cx, cy - 4 * max + bob, scale, main, deep, fade, 10);
        float n = smooth((k - 0.35f) / 0.5f);
        float ny = cy + 5 * max + 6 + (1 - n) * 30 + bob;
        text3d(g, font, a.name(), cx, ny, 2.6f, 0xFFFFFF, deep, fade * n, 4);
        text3d(g, font, "PAID YOU", cx, ny + 27, 1.2f, main, deep, fade * smooth((k - 0.7f) / 0.5f), 2);
    }

    private void text3d(GuiGraphics g, Font font, String text, float x, float y, float scale,
                        int color, int deep, float alpha, int depth) {
        if (alpha < 0.05f || scale < 0.05f) return;
        var pose = g.pose();
        for (int i = depth; i >= 0; i--) {
            pose.pushMatrix();
            pose.translate(x + i * scale * 0.09f, y + i * scale * 0.16f);
            pose.scale(scale, scale);
            g.drawString(font, text, -font.width(text) / 2, 0, argb(i == 0 ? color : deep, alpha), false);
            pose.popMatrix();
        }
    }

    private void renderSide(GuiGraphics g, long now) {
        Font font = Minecraft.getInstance().font;
        small.removeIf(a -> now - a.start() > 3500);
        history.removeIf(a -> now - a.start() > 12000);
        int y = g.guiHeight() * 2 / 3;
        for (Alert a : small) {
            long age = now - a.start();
            float slide = smooth(Math.min(age, 3500 - age) / 350f);
            card(g, font, a, y, slide, age / 1000f);
            y -= 20;
        }
        y = g.guiHeight() / 4;
        for (Alert a : history) {
            card(g, font, a, y, 1f, 0f);
            y += 20;
        }
    }

    private void card(GuiGraphics g, Font font, Alert a, int y, float slide, float t) {
        String text = a.name() + "  +" + money(a.amount());
        int w = font.width(text) + 26;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(g.guiWidth() - w * slide, y);
        g.fill(0, 0, w, 17, 0xB0000000);
        g.fill(0, 0, 2, 17, 0xFFFFD54A);
        float spin = Math.max(0.15f, Math.abs((float) Math.cos(t * 5)));
        tex(g, GLOW, 11, 8.5f, 16 * spin, 16, 0, 0xFFFFD54A);
        g.drawString(font, text, 21, 5, 0xFF55FF7F, true);
        pose.popMatrix();
    }

    // ---- helpers ----

    // textures kalin load karanawa, palaweni animation eke hira wenne na
    private void preload() {
        if (loaded) return;
        loaded = true;
        for (Identifier id : new Identifier[] {FROST, DISK, HOLE, GLOW, DRIP, POOL, COIN, EARTH, MOON,
                PLANE, ROCKET, GEM, CRACK, CRYSTAL, SWORD, UFO, BALLOON}) {
            Minecraft.getInstance().getTextureManager().getTexture(id);
        }
    }

    private void tex(GuiGraphics g, Identifier id, float x, float y, float w, float h, float angle, int color) {
        if ((color >>> 24) < 4 || w < 0.5f || h < 0.5f) return;
        // lag welawata witharak podi particles bagayak skip
        if (id == GLOW && w < 14 && h < 14 && (particle++ & 1) == 1 && lowFps) return;
        // screen eken pita ewa adinne na
        float reach = Math.max(w, h) * 0.75f;
        if (x + reach < 0 || y + reach < 0 || x - reach > g.guiWidth() || y - reach > g.guiHeight()) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate(angle);
        pose.scale(w / 512f, h / 512f);
        g.blit(RenderPipelines.GUI_TEXTURED, id, -256, -256, 0f, 0f, 512, 512, 512, 512, color);
        pose.popMatrix();
    }

    // ala karapu (3D) karakena disk eka
    private void disk(GuiGraphics g, float x, float y, float size, float tilt, float spin, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate(-0.18f);
        pose.scale(1f, tilt);
        tex(g, DISK, 0, 0, size, size, spin, color);
        pose.popMatrix();
    }

    private static float clamp(float x) {
        return Math.max(0f, Math.min(1f, x));
    }

    private static float smooth(float x) {
        x = clamp(x);
        return x * x * (3 - 2 * x);
    }

    private static float back(float x) {
        float p = x - 1;
        return 1 + 2.7f * p * p * p + 1.7f * p * p;
    }

    private static int argb(int rgb, float alpha) {
        return ((int) (clamp(alpha) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static String money(double v) {
        String[] suffix = {"", "K", "M", "B", "T"};
        int i = 0;
        while (v >= 1000 && i < 4) {
            v /= 1000;
            i++;
        }
        String n = String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("\\.?0+$", "");
        return "$" + n + suffix[i];
    }

    private static void play(String sound, float pitch) {
        SoundEvent e = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(sound));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, 1.0f));
    }

    // ---- new animations ----

    private void burst(GuiGraphics g, float t, float fade, float cx, float cy) {
        float pop = back(clamp(t / 0.6f));
        tex(g, GLOW, cx, cy, 300 * pop, 130 * pop, 0, argb(0xFFB000, 0.65f * fade));
        Random r = new Random(current.start());
        for (int i = 0; i < 30; i++) {
            float vx = (r.nextFloat() - 0.5f) * 280, vy = 40 + r.nextFloat() * 130;
            coin(g, cx + vx * t, cy - vy * t + 110 * t * t, 9 + r.nextFloat() * 9, t * 7 + i, fade);
        }
        coin(g, cx, cy - 38, 34 * pop, t * 4, fade);
    }

    private void explode(GuiGraphics g, float x, float y, float s, float size, int color, float fade) {
        if (s < 0 || s > 1.4f) return;
        float a = (1 - s / 1.4f) * fade;
        tex(g, GLOW, x, y, size * (1 + s * 3), size * (1 + s * 3), 0, argb(color, a));
        Random r = new Random((long) (x * 31 + y));
        for (int i = 0; i < 50; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            float dist = (float) Math.sqrt(s) * size * (0.4f + r.nextFloat() * 1.4f);
            tex(g, GLOW, x + (float) Math.cos(ang) * dist, y + (float) Math.sin(ang) * dist + 30 * s * s,
                    14, 4, (float) ang, argb(color, a * 1.6f));
        }
    }

    private void stars(GuiGraphics g, float t, float a, int w, int h) {
        g.fill(0, 0, w, h, argb(0x02031A, 0.82f * a));
        Random r = new Random(4);
        for (int i = 0; i < 110; i++) {
            float tw = 0.6f + 0.4f * (float) Math.sin(t * 3 + i);
            tex(g, GLOW, r.nextFloat() * w, r.nextFloat() * h, 5, 5, 0, argb(0xFFFFFF, a * tw));
        }
    }

    private void fireworks(GuiGraphics g, float t, float fade, int w, int h) {
        int[] col = {0xFF4FA8, 0x50E0FF, 0xFFD23F, 0x70FF70};
        for (int i = 0; i < 4; i++) {
            float s = t - 0.6f - i * 0.55f;
            float x = w * new float[] {0.3f, 0.72f, 0.18f, 0.84f}[i], y = h * (0.2f + 0.08f * (i % 2));
            if (s < 0 && s > -0.6f) {
                tex(g, GLOW, x, y - s * h * 0.6f, 6, 30, 0, argb(col[i], fade));
            }
            explode(g, x, y, s, 55, col[i], fade);
        }
    }

    private void gems(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        tex(g, GLOW, cx, cy, 340, 150, 0, argb(0x30D0FF, 0.6f * fade * smooth(t)));
        Random r = new Random(14);
        for (int i = 0; i < 35; i++) {
            float depth = 0.5f + r.nextFloat();
            float x = r.nextFloat() * w, y = -r.nextFloat() * h * 0.7f + t * 110 * depth;
            float turn = Math.max(0.2f, Math.abs((float) Math.cos(t * 4 + i)));
            tex(g, GEM, x, y, 20 * depth * turn, 20 * depth, 0.2f, argb(0xFFFFFF, fade));
        }
        float pop = back(clamp(t / 0.6f));
        tex(g, GEM, cx, cy - 40, 44 * pop * Math.max(0.2f, Math.abs((float) Math.cos(t * 3))), 44 * pop, 0,
                argb(0xFFFFFF, fade));
    }

    private void earth(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 0.8f);
        stars(g, t, in * fade, w, h);
        float size = h * 0.85f * in;
        float split = smooth((t - 2.3f) / 1.5f);
        float shake = t > 1f && t < 2.8f ? (float) Math.sin(t * 70) * 4 : 0;
        tex(g, GLOW, cx, cy, size * 1.6f, size * 1.6f, 0, argb(t > 1.4f ? 0xFF6A10 : 0x3090FF, 0.7f * fade));
        for (int side = 0; side < 2; side++) { // earth eka deka wenawa
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(cx + shake + (side * 2 - 1) * split * w * 0.22f, cy + split * 20);
            pose.rotate((side * 2 - 1) * split * 0.3f);
            pose.scale(size / 512f, size / 512f);
            g.blit(RenderPipelines.GUI_TEXTURED, EARTH, side == 0 ? -256 : 0, -256, side * 256f, 0f,
                    256, 512, 512, 512, argb(0xFFFFFF, fade));
            pose.popMatrix();
        }
        float grow = smooth((t - 1f) / 1.3f);
        tex(g, CRACK, cx + shake, cy, size * grow, size * grow, 0, argb(0xFFFFFF, fade * (1 - split)));
        explode(g, cx, cy, t - 2.3f, h * 0.3f, 0xFF8A20, fade);
    }

    private void moon(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 0.6f);
        stars(g, t, in * fade, w, h);
        float shake = t > 2.2f && t < 3f ? (float) Math.sin(t * 80) * 5 : 0;
        float size = h * 0.7f * in;
        tex(g, MOON, cx + shake, cy, size, size, 0, argb(0xFFFFFF, fade));
        if (t < 2.2f) { // plane eka moon ekata yanawa
            float p = t / 2.2f;
            float x = -60 + (cx + 40) * p, y = h * 0.85f + (cy - h * 0.85f) * p * p;
            float ang = (float) Math.atan2((cy - h * 0.85f) * 2 * p, cx + 40);
            for (int i = 1; i < 14; i++) {
                tex(g, GLOW, x - (float) Math.cos(ang) * i * 11, y - (float) Math.sin(ang) * i * 11,
                        16 + i, 16 + i, 0, argb(0xC0C8D8, (1 - i / 14f) * 0.7f));
            }
            tex(g, PLANE, x, y, 110 * (1.3f - p * 0.6f), 110 * (1.3f - p * 0.6f), ang, argb(0xFFFFFF, 1f));
        } else {
            tex(g, CRACK, cx + shake, cy, size * 0.8f, size * 0.8f, 1f, argb(0xFFFFFF, fade));
            explode(g, cx, cy, t - 2.2f, h * 0.3f, 0xFFB030, fade);
        }
    }

    private void meteor(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        float in = smooth(t / 0.5f);
        g.fill(0, 0, w, h, argb(0x2A0500, 0.6f * in * fade));
        float ground = h * 0.78f;
        if (t < 1.5f) {
            float p = t / 1.5f * t / 1.5f;
            float x = w + (cx - w) * p, y = -40 + (ground + 40) * p;
            float ang = (float) Math.atan2(ground + 40, cx - w);
            for (int i = 14; i >= 0; i--) {
                tex(g, GLOW, x - (float) Math.cos(ang) * i * 13, y - (float) Math.sin(ang) * i * 13,
                        70 - i * 3, 70 - i * 3, 0, argb(i < 2 ? 0xFFF0A0 : 0xFF5A10, 1 - i / 16f));
            }
            tex(g, MOON, x, y, 34, 34, t * 6, argb(0x9A6048, 1f));
        } else {
            float s = t - 1.5f;
            disk(g, cx, ground, w * 1.8f * clamp(s), 0.3f, 0, argb(0xFF8A20, (1 - s / 2) * fade));
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(cx, ground);
            pose.scale(1f, 0.35f);
            tex(g, CRACK, 0, 0, w * smooth(s * 2), w * smooth(s * 2), 0, argb(0xFFFFFF, fade));
            pose.popMatrix();
            explode(g, cx, ground, s, h * 0.35f, 0xFF7010, fade);
        }
    }

    private void supernova(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        stars(g, t, smooth(t / 0.6f) * fade, w, h);
        float boom = t - 1.6f;
        if (boom < 0) {
            float size = 40 + 120 * t * (1 + 0.15f * (float) Math.sin(t * 30));
            tex(g, GLOW, cx, cy, size, size, 0, argb(0x80B0FF, 1f));
            tex(g, GLOW, cx, cy, size * 0.4f, size * 0.4f, 0, argb(0xFFFFFF, 1f));
            return;
        }
        disk(g, cx, cy, h * 2.2f * smooth(boom / 2), 0.45f, t, argb(0x60A0FF, fade));
        for (int i = 0; i < 16; i++) {
            tex(g, GLOW, cx, cy, w * 1.2f, 7, t * 0.3f + i * 0.3927f, argb(0xB0C8FF, 0.5f * fade));
        }
        explode(g, cx, cy, boom, h * 0.4f, 0xA0C0FF, fade);
        g.fill(0, 0, w, h, argb(0xFFFFFF, (1 - boom * 2.5f) * fade));
        sparkles(g, t, fade, w, h);
    }

    private void rocket(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        stars(g, t, smooth(t / 0.6f) * fade, w, h);
        float p = clamp((t - 1.1f) / 1.9f);
        float y = h * 0.8f - p * p * (h * 1.2f);
        float x = cx + (t < 1.1f ? (float) Math.sin(t * 60) * 2 : 0);
        Random r = new Random(6);
        for (int i = 0; i < 70; i++) { // gini saha duma
            float life = (r.nextFloat() + t * 1.8f) % 1f;
            float spread = (r.nextFloat() - 0.5f) * 90 * life;
            tex(g, GLOW, x + spread, y + 40 + life * 130, 12 + life * 30, 12 + life * 30, 0,
                    argb(life < 0.4f ? 0xFFB020 : 0x8890A0, (1 - life) * fade * clamp(t * 2)));
        }
        tex(g, ROCKET, x, y, 100, 100, 0, argb(0xFFFFFF, fade));
        explode(g, cx, cy, t - 3f, h * 0.35f, 0xFFD23F, fade);
        if (t > 3f) sparkles(g, t, fade, w, h);
    }

    // ---- $100K+ extra lassana ----

    // price eka pitipassen karakena rays + glow
    private void halo(GuiGraphics g, float k, float fade, int w, int h, float cx, float cy, int color, int range) {
        if (k < 0) return;
        float in = smooth(k / 0.5f) * fade;
        float pulse = 1f + 0.08f * (float) Math.sin(k * 5);
        int rays = 10 + range * 2;
        for (int i = 0; i < rays; i++) {
            float ang = k * 0.45f + i * 6.2832f / rays;
            float len = w * (0.28f + range * 0.05f) * back(clamp(k / 0.7f));
            tex(g, GLOW, cx + (float) Math.cos(ang) * len / 2, cy + (float) Math.sin(ang) * len / 2,
                    len * 1.3f, 9 + range * 2, ang, argb(color, 0.45f * in));
        }
        tex(g, GLOW, cx, cy, 340 * pulse, 170 * pulse, 0, argb(0x000000, 0.55f * in));
        tex(g, GLOW, cx, cy, 240 * pulse, 90 * pulse, 0, argb(color, 0.4f * in));
    }

    // flash, cinema bars, shockwave, diliseema
    private void finish(GuiGraphics g, float t, float k, float fade, int w, int h,
                        float cx, float cy, int color, int range) {
        g.fill(0, 0, w, h, argb(0xFFFFFF, (0.25f - t) * 2.4f));
        if (range >= 3) {
            int bar = (int) (h * 0.09f * smooth(t / 0.5f) * fade);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (k < 0) return;
        if (k < 0.8f) {
            float p = k / 0.8f;
            disk(g, cx, cy, w * 1.6f * smooth(p), 0.4f, k * 3, argb(color, (1 - p) * fade));
            tex(g, GLOW, cx, cy, w * 2f * (1 - p), 10, 0, argb(0xFFFFFF, (1 - p) * fade));
        }
        Random r = new Random(current.start() + 1);
        for (int i = 0; i < 8 + range * 5; i++) {
            float x = cx + (r.nextFloat() - 0.5f) * w * 0.7f, y = cy + (r.nextFloat() - 0.5f) * h * 0.4f;
            float tw = (float) Math.max(0, Math.sin(k * 5 + r.nextFloat() * 6.28f));
            int c = argb(0xFFFFFF, tw * fade);
            tex(g, GLOW, x, y, 22 * tw, 3, 0, c);
            tex(g, GLOW, x, y, 3, 22 * tw, 0, c);
        }
    }

    // ---- 12 more ----

    private void confetti(GuiGraphics g, float t, float fade, int w, int h) {
        Random r = new Random(current.start());
        for (int i = 0; i < 110; i++) { // paththen dekin cannon
            int side = i % 2;
            float vx = (60 + r.nextFloat() * w * 0.45f) * (side == 0 ? 1 : -1);
            float vy = h * (0.5f + r.nextFloat() * 0.8f);
            float x = side * w + vx * t * 0.8f, y = h - vy * t + h * 0.38f * t * t;
            float flip = Math.abs((float) Math.sin(t * 8 + i));
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            pose.rotate(t * 4 + i);
            pose.scale(1f, 0.2f + flip);
            g.fill(-3, -2, 3, 2, argb(java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f), fade));
            pose.popMatrix();
        }
    }

    private void slot(GuiGraphics g, float t, float fade, float cx, float cy) {
        Font font = Minecraft.getInstance().font;
        tex(g, GLOW, cx, cy - 36, 240, 90, 0, argb(0x40FF70, 0.5f * fade));
        for (int i = 0; i < 3; i++) {
            float x = cx + (i - 1) * 38, stop = 0.7f + i * 0.35f;
            g.fill((int) x - 16, (int) cy - 54, (int) x + 16, (int) cy - 18, argb(0x101010, 0.85f * fade));
            float roll = t < stop ? (t * 160) % 30 - 15 : 0;
            String sym = t < stop ? String.valueOf((int) (t * 20 + i * 3) % 10) : "$";
            text3d(g, font, sym, x, cy - 44 + roll, 2.6f, 0xFFE266, 0x8A5200, fade, 3);
        }
    }

    private void balloons(GuiGraphics g, float t, float fade, int w, int h) {
        Random r = new Random(17);
        for (int i = 0; i < 18; i++) {
            float depth = 0.6f + r.nextFloat() * 0.8f;
            float x = r.nextFloat() * w + (float) Math.sin(t * 2 + i) * 8;
            float y = h + 30 + r.nextFloat() * 90 - t * 100 * depth;
            tex(g, BALLOON, x, y, 40 * depth, 40 * depth, (float) Math.sin(t * 2 + i) * 0.15f,
                    argb(java.awt.Color.HSBtoRGB(i * 0.13f, 0.65f, 1f), fade));
        }
    }

    private void tornado(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x201000, 0.45f * smooth(t) * fade));
        for (int i = 0; i < 80; i++) {
            float level = (i / 80f + t * 0.15f) % 1f;
            float ang = t * (7 - level * 3) + i * 2.4f;
            float rad = (20 + level * w * 0.3f) * smooth(t);
            float z = (float) Math.sin(ang);
            coin(g, cx + (float) Math.cos(ang) * rad, h * 0.95f - level * h * 0.85f + z * rad * 0.18f,
                    9 + z * 4, t * 6 + i, fade);
        }
    }

    private void slash(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x001820, 0.55f * smooth(t * 3) * fade));
        float hit = smooth((t - 0.2f) / 0.9f);
        for (int side = -1; side <= 1; side += 2) { // kadu dekak
            float x = cx + side * (w * 0.6f * (1 - hit) + 45);
            tex(g, SWORD, x, cy, h * 0.55f, h * 0.55f, -side * 0.8f, argb(0xFFFFFF, fade));
        }
        for (int i = 0; i < 2; i++) {
            float a = clamp(1 - Math.abs(t - 0.5f - i * 0.4f) * 3);
            tex(g, GLOW, cx, cy, w * 1.6f * a, 14, i == 0 ? 0.5f : -0.5f, argb(0xC0FFFF, a * fade));
        }
        explode(g, cx, cy, t - 1.1f, h * 0.25f, 0x60F0FF, fade);
    }

    private void bolt(GuiGraphics g, float x1, float y1, float x2, float y2, long seed, float a) {
        Random r = new Random(seed);
        float px = x1, py = y1;
        for (int i = 1; i <= 10; i++) {
            float nx = x1 + (x2 - x1) * i / 10 + (i < 10 ? r.nextFloat() * 40 - 20 : 0);
            float ny = y1 + (y2 - y1) * i / 10;
            float len = (float) Math.hypot(nx - px, ny - py), ang = (float) Math.atan2(ny - py, nx - px);
            tex(g, GLOW, (px + nx) / 2, (py + ny) / 2, len * 1.8f, 18, ang, argb(0x60A0FF, a));
            tex(g, GLOW, (px + nx) / 2, (py + ny) / 2, len * 1.5f, 6, ang, argb(0xFFFFFF, a));
            px = nx;
            py = ny;
        }
    }

    private void lightning(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x050818, 0.65f * smooth(t * 3) * fade));
        float[] at = {0.25f, 0.9f, 1.6f, 2.4f, 3.2f};
        for (int i = 0; i < at.length; i++) {
            float s = t - at[i];
            if (s < 0 || s > 0.45f) continue;
            float a = (1 - s / 0.45f) * fade;
            bolt(g, w * (0.15f + 0.175f * i), -10, cx, cy, i * 31 + (int) (t * 20), a);
            g.fill(0, 0, w, h, argb(0xB0C8FF, 0.3f * a));
        }
    }

    private void crystals(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x14001E, 0.7f * smooth(t * 2) * fade));
        for (int i = 0; i < 6; i++) { // crystal attack: ekin eka pupuranawa
            double ang = i * Math.PI / 3 + 0.4;
            float x = cx + (float) Math.cos(ang) * w * 0.33f, y = cy + (float) Math.sin(ang) * h * 0.32f;
            float boomAt = 0.8f + i * 0.25f;
            if (t < boomAt) {
                float bob = (float) Math.sin(t * 6 + i) * 4;
                tex(g, GLOW, x, y + bob, 70, 70, 0, argb(0xD050FF, fade));
                tex(g, CRYSTAL, x, y + bob, 40, 40, t * 3, argb(0xFFFFFF, fade));
                float len = (float) Math.hypot(cx - x, cy - y);
                tex(g, GLOW, (x + cx) / 2, (y + cy) / 2, len * 1.4f, 7, (float) Math.atan2(cy - y, cx - x),
                        argb(0xFF90FF, 0.7f * fade * smooth(t)));
            }
            explode(g, x, y, t - boomAt, h * 0.16f, 0xE060FF, fade);
        }
        explode(g, cx, cy, t - 2.0f, h * 0.35f, 0xFF80F0, fade);
    }

    private void portal(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x10002A, 0.7f * smooth(t) * fade));
        for (int i = 0; i < 9; i++) { // tunnel
            float life = (i / 9f + t * 0.45f) % 1f;
            float size = h * 3f * life * life;
            tex(g, DISK, cx, cy, size, size, t * 2 + i, argb(i % 2 == 0 ? 0xB040FF : 0x6020E0, life * fade * 1.4f));
        }
        tex(g, GLOW, cx, cy, h * 0.8f, h * 0.8f, 0, argb(0xE0A0FF, 0.7f * fade));
    }

    private void ufo(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        stars(g, t, smooth(t) * fade, w, h);
        float come = smooth(t / 1.2f), go = smooth((t - 3.8f) / 0.8f);
        float x = -80 + (cx + 80) * come + go * w, y = h * 0.14f + (float) Math.sin(t * 4) * 4;
        if (t > 1f && t < 3.8f) {
            for (int i = 0; i < 9; i++) { // beam
                tex(g, GLOW, x, y + 20 + i * h * 0.08f, 50 + i * 24, h * 0.13f, 0, argb(0x60FF90, 0.4f * fade));
            }
            for (int i = 0; i < 16; i++) {
                float up = (i / 16f + t * 0.5f) % 1f;
                coin(g, x + (float) Math.sin(i * 7) * 70 * (1 - up), h - up * (h * 0.85f), 10, t * 6 + i, fade);
            }
        }
        tex(g, UFO, x, y, 130, 130, (float) Math.sin(t * 3) * 0.08f, argb(0xFFFFFF, fade));
    }

    private void volcano(GuiGraphics g, float t, float fade, int w, int h, float cx) {
        float in = smooth(t / 0.8f);
        g.fill(0, 0, w, h, argb(0x240400, 0.75f * in * fade));
        for (int i = 0; i < 60; i++) { // kanda
            int y = h - i * 2, half = (int) ((w * 0.3f - i * w * 0.0042f) * in);
            g.fill((int) cx - half, y - 2, (int) cx + half, y, argb(0x2A1810, fade));
        }
        float top = h - 120;
        tex(g, GLOW, cx, top, 180, 90, 0, argb(0xFF6A00, in * fade));
        if (t < 0.9f) return;
        Random r = new Random(2);
        for (int i = 0; i < 130; i++) {
            float s = (t - 0.9f + r.nextFloat() * 1.6f) % 1.6f;
            float vx = (r.nextFloat() - 0.5f) * w * 0.6f, vy = h * (0.5f + r.nextFloat() * 0.7f);
            float size = 6 + r.nextFloat() * 12;
            tex(g, GLOW, cx + vx * s, top - vy * s + h * 0.55f * s * s, size, size, 0,
                    argb(i % 3 == 0 ? 0xFFF080 : 0xFF5A08, fade));
        }
        explode(g, cx, top, t - 0.9f, h * 0.25f, 0xFF7010, fade);
    }

    private void storm(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        g.fill(0, 0, w, h, argb(0x300800, 0.7f * smooth(t * 2) * fade));
        Random r = new Random(12);
        for (int i = 0; i < 14; i++) { // meteor wessa
            float hitAt = 0.6f + i * 0.2f, s = t - hitAt;
            float tx = r.nextFloat() * w, ty = h * (0.65f + r.nextFloat() * 0.3f);
            if (s < 0 && s > -0.6f) {
                float p = 1 + s / 0.6f;
                float x = tx + (1 - p) * 180, y = ty * p - 30 * (1 - p);
                for (int k = 7; k >= 0; k--) {
                    tex(g, GLOW, x + k * 9, y - k * 13, 40 - k * 3, 40 - k * 3, 0,
                            argb(k < 2 ? 0xFFF0A0 : 0xFF5A10, fade * (1 - k / 9f)));
                }
            }
            explode(g, tx, ty, s, h * 0.14f, 0xFF7A10, fade);
        }
        bolt(g, 0, 0, cx, cy, (long) (t * 15), clamp(1 - Math.abs(t - 2.6f) * 3) * fade);
        explode(g, cx, cy, t - 2.6f, h * 0.4f, 0xFFC040, fade);
    }

    private void galaxy(GuiGraphics g, float t, float fade, int w, int h, float cx, float cy) {
        stars(g, t, smooth(t) * fade, w, h);
        float grow = back(clamp(t / 1.5f));
        for (int i = 0; i < 3; i++) {
            disk(g, cx, cy, w * (1.2f - i * 0.3f) * grow, 0.45f, t * (0.8f + i * 0.5f),
                    argb(java.awt.Color.HSBtoRGB(t * 0.2f + i * 0.33f, 0.7f, 1f), fade));
        }
        tex(g, GLOW, cx, cy, 200 * grow, 200 * grow, 0, argb(0xFFFFFF, 0.8f * fade));
        for (int i = 0; i < 30; i++) {
            float ang = t * 1.2f + i * 0.2094f, z = (float) Math.sin(ang);
            coin(g, cx + (float) Math.cos(ang) * w * 0.4f * grow, cy + z * h * 0.22f, 10 + z * 5, t * 5 + i, fade);
        }
        sparkles(g, t, fade, w, h);
    }
}
