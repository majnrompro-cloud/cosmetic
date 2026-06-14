package sweetie.evaware.client.features.modules.render.cosmetic;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;
import sweetie.evaware.api.system.interfaces.QuickImports;
import sweetie.evaware.api.utils.animation.AnimationUtil;
import sweetie.evaware.api.utils.animation.Easing;
import sweetie.evaware.api.utils.color.ColorUtil;
import sweetie.evaware.api.utils.color.UIColors;
import sweetie.evaware.api.utils.math.MouseUtil;
import sweetie.evaware.api.utils.render.RenderUtil;
import sweetie.evaware.api.utils.render.ScissorUtil;
import sweetie.evaware.api.utils.render.fonts.Fonts;
import sweetie.evaware.client.services.NotificationManager;
import sweetie.evaware.client.services.RenderService;

import java.awt.*;
import java.util.List;

public class ScreenCosmetic extends Screen implements QuickImports {

    private final AnimationUtil openAnim   = new AnimationUtil();
    private boolean open = false;

    private final AnimationUtil pvAnim     = new AnimationUtil();
    private boolean pvVisible              = false;
    private CosmeticModel previewModel     = null;

    private float previewRotY       = 25f;
    private float previewRotYTarget = 25f;
    private boolean dragging        = false;
    private double lastMouseX       = 0;

    private final AnimationUtil scrollAnim = new AnimationUtil();
    private float scroll                   = 0f;

    private CosmeticType selectedTab = CosmeticType.MODEL;

    private static final float PANEL_W_FRAC  = 0.82f;
    private static final float PANEL_H_FRAC  = 0.82f;

    private static final float CAT_BAR_W     = 52f;
    private static final float PV_TARGET_W   = 200f;
    private static final float HEADER_H      = 36f;
    private static final float CARD_H        = 32f;
    private static final float CARD_GAP      = 5f;
    private static final float CARDS_PAD     = 7f;
    private static final float COL_GAP       = 5f;

    public ScreenCosmetic() { super(Text.of("Cosmetic")); }

    @Override
    protected void init() {
        open = true;
        CosmeticManager.getInstance().init();
        pvVisible = false;
        previewModel = null;
        pvAnim.forceValue(0.0);
    }

    @Override
    public void close() {
        open = false;
        super.close();
    }

    private float s(float v) { return RenderService.getInstance().scaled(v); }

    private float panelScale() { return 0.90f + (float) openAnim.getValue() * 0.10f; }

    private float[] panelMouse(double mx, double my) {
        float sw = mc.getWindow().getScaledWidth();
        float sh = mc.getWindow().getScaledHeight();
        float sc = panelScale();
        return new float[]{
                (float) ((mx - sw / 2.0) / sc + sw / 2.0),
                (float) ((my - sh / 2.0) / sc + sh / 2.0)
        };
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        openAnim.update();
        openAnim.run(open ? 1.0 : 0.0, 280, Easing.EXPO_OUT);
        if (!open && openAnim.getValue() < 0.05) { mc.setScreen(null); return; }

        pvAnim.update();
        pvAnim.run(pvVisible ? 1.0 : 0.0, 320, Easing.EXPO_OUT);

        scrollAnim.update();
        scrollAnim.run(scroll, 350, Easing.EXPO_OUT);

        previewRotY += (previewRotYTarget - previewRotY) * 0.12f;

        float anim = (float) openAnim.getValue();
        int   a    = (int)(255 * anim);

        MatrixStack ms = ctx.getMatrices();
        float sw = mc.getWindow().getScaledWidth();
        float sh = mc.getWindow().getScaledHeight();

        RenderUtil.BLUR_RECT.draw(ms, 0, 0, sw, sh, 0,
                new Color(6, 6, 10, (int)(220 * anim)));

        float panelW = sw * PANEL_W_FRAC;
        float panelH = sh * PANEL_H_FRAC;
        float panelX = (sw - panelW) / 2f;
        float panelY = (sh - panelH) / 2f;

        float scale = panelScale();
        ms.push();
        ms.translate(sw / 2f, sh / 2f, 0);
        ms.scale(scale, scale, 1f);
        ms.translate(-sw / 2f, -sh / 2f, 0);

        RenderUtil.BLUR_RECT.draw(ms, panelX, panelY, panelW, panelH, s(10f),
                UIColors.backgroundBlur(a));
        RenderUtil.RECT.draw(ms, panelX, panelY, panelW, panelH, s(10f),
                new Color(14, 14, 20, (int)(195 * anim)));

        float headerH  = s(HEADER_H);
        float catBarW  = s(CAT_BAR_W);
        float pvW      = (float)(pvAnim.getValue() * s(PV_TARGET_W));
        float catBarX  = panelX + panelW - catBarW;
        float contentX = panelX + pvW;
        float contentW = catBarX - contentX;
        float contentY = panelY + headerH;
        float contentH = panelH - headerH;

        drawHeader(ms, mouseX, mouseY, panelX, panelY, panelW, headerH, a, anim);

        if (pvW > s(4f)) {
            drawPreviewPanel(ms, mouseX, mouseY,
                    panelX, contentY, pvW, contentH, a, anim, delta);
        }

        drawCardsArea(ms, mouseX, mouseY,
                contentX, contentY, contentW, contentH, a);

        drawCategoryBar(ms, mouseX, mouseY,
                catBarX, contentY, catBarW, contentH, a, anim);

        ms.pop();
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawHeader(MatrixStack ms, int mouseX, int mouseY,
                            float panelX, float panelY, float panelW,
                            float headerH, int a, float anim) {

        RenderUtil.RECT.draw(ms, panelX, panelY, panelW, headerH, s(10f),
                new Color(18, 18, 26, (int)(230 * anim)));
        RenderUtil.RECT.draw(ms, panelX, panelY + headerH - s(10f), panelW, s(10f), 0,
                new Color(18, 18, 26, (int)(230 * anim)));

        float titleSize = s(9f);
        String title = "✦  Cosmetics";
        Fonts.PS_BOLD.drawGradientText(ms, title,
                panelX + s(14f), panelY + headerH / 2f - titleSize / 2f,
                titleSize, UIColors.primary(a), UIColors.secondary(a),
                Fonts.PS_BOLD.getWidth(title, titleSize) / 2.5f);

        float crumbSize = s(5.5f);
        String crumb = selectedTab.getDisplayName();
        float crumbX = panelX + s(14f) + Fonts.PS_BOLD.getWidth(title, titleSize) + s(8f);
        float crumbY = panelY + headerH / 2f - crumbSize / 2f + s(0.5f);
        RenderUtil.RECT.draw(ms, crumbX - s(5f), crumbY - s(3f),
                Fonts.PS_MEDIUM.getWidth(crumb, crumbSize) + s(10f), crumbSize + s(6f),
                s(3f), new Color(40, 35, 60, (int)(180 * anim)));
        Fonts.PS_MEDIUM.drawText(ms, crumb, crumbX, crumbY, crumbSize,
                ColorUtil.setAlpha(UIColors.primary(), (int)(200 * anim)));

        float closeSize = s(7f);
        float closeX = panelX + panelW - s(16f) - closeSize;
        float closeY = panelY + headerH / 2f - closeSize / 2f;
        boolean hoverClose = MouseUtil.isHovered(mouseX, mouseY,
                closeX - s(3f), closeY - s(3f), closeSize + s(6f), closeSize + s(6f));
        Color closeCol = hoverClose ? UIColors.negativeColor() : UIColors.inactiveTextColor();
        Fonts.PS_BOLD.drawText(ms, "×", closeX, closeY, closeSize + s(3f),
                ColorUtil.setAlpha(closeCol, a));
    }

    private void drawPreviewPanel(MatrixStack ms, int mouseX, int mouseY,
                                  float x, float y, float w, float h,
                                  int a, float anim, float delta) {

        float pvF = (float) pvAnim.getValue();
        int   pvA = (int)(a * pvF);

        RenderUtil.RECT.draw(ms, x, y, w, h, 0,
                new Color(12, 12, 18, (int)(220 * pvF)));
        RenderUtil.RECT.draw(ms, x + w - s(1f), y, s(1f), h, 0,
                new Color(255, 255, 255, (int)(14 * pvF)));

        if (pvA < 10 || previewModel == null) return;

        CosmeticModel model  = previewModel;
        CosmeticModel equip  = CosmeticManager.getInstance().getActive(selectedTab);
        boolean       worn   = equip != null && equip.getId().equals(model.getId());
        float         cx     = x + w / 2f;

        float closeSize = s(5.5f);
        float closeX = x + w - s(10f) - closeSize;
        float closeY = y + s(10f);
        boolean hvClose = MouseUtil.isHovered(mouseX, mouseY,
                closeX - s(3f), closeY - s(3f), closeSize + s(6f), closeSize + s(6f));
        Fonts.PS_BOLD.drawText(ms, "×", closeX, closeY, closeSize + s(2f),
                ColorUtil.setAlpha(hvClose ? UIColors.negativeColor() : UIColors.inactiveTextColor(), pvA));

        float nameSize = s(7.5f);
        float nameY = y + s(24f);
        Fonts.PS_BOLD.drawCenteredText(ms, model.getName(),
                cx, nameY, nameSize, ColorUtil.setAlpha(UIColors.textColor(), pvA));

        float lineW = Fonts.PS_BOLD.getWidth(model.getName(), nameSize) + s(8f);
        float lineY = nameY + nameSize + s(3f);
        RenderUtil.GRADIENT_RECT.draw(ms,
                cx - lineW / 2f, lineY, lineW, s(1.5f), 0,
                ColorUtil.setAlpha(UIColors.primary(), (int)(180 * pvF)),
                ColorUtil.setAlpha(UIColors.secondary(), (int)(180 * pvF)),
                ColorUtil.setAlpha(UIColors.primary(), 0),
                ColorUtil.setAlpha(UIColors.secondary(), 0));

        float btnH     = s(18f);
        float btnY     = y + h - s(8f) - btnH;
        float descBoxH = !model.getDescription().isEmpty() ? s(5.5f) + s(10f) : 0f;
        float descY    = btnY - s(6f) - descBoxH;
        float workTop  = lineY + s(10f);
        float workBot  = descY - s(6f);
        float workH    = Math.max(s(40f), workBot - workTop);

        float modelScale = workH * 0.50f / 1.8f;
        float modelY     = workTop + workH * 0.70f;

        ScissorUtil.start(ms, x + s(4f), workTop, w - s(8f), workH);
        try {
            ms.push();
            ms.translate(cx, modelY, 200f);
            ms.scale(modelScale, modelScale, modelScale);
            ms.multiply(new Quaternionf().rotationY((float) Math.toRadians(previewRotY)));
            if (model.getType() != CosmeticType.MODEL)
                CosmeticAttachmentTransforms.applyPreview(ms, model);

            VertexConsumerProvider.Immediate consumers =
                    mc.getBufferBuilders().getEntityVertexConsumers();
            CosmeticAnimator animator = CosmeticManager.getInstance().getAnimator();

            if (model.hasBbAnimations()) {
                CosmeticBbAnimation idle = model.findBbAnimation(
                        "idling", "idle", "idle_arms", "idleMonsBob", "defaultstate");
                if (idle != null) {
                    for (CosmeticBone root : model.getRootBones()) root.resetAnim();
                    CosmeticBbAnimation.apply(model, idle, 0f);
                } else {
                    animator.apply(model, delta, 0f, 0f, 0.02f);
                }
            } else {
                animator.apply(model, delta, 0f, 0f, 0.02f);
            }

            CosmeticManager.getInstance().getRenderer()
                    .render(ms, consumers, model,
                            LightmapTextureManager.MAX_LIGHT_COORDINATE,
                            OverlayTexture.DEFAULT_UV, true, CosmeticRenderSpace.PREVIEW);
            consumers.draw();
            ms.pop();
        } catch (Exception ignored) {}
        ScissorUtil.stop(ms);

        Fonts.PS_MEDIUM.drawCenteredText(ms, "↔ drag to rotate",
                cx, workTop + s(3f), s(4.5f),
                ColorUtil.setAlpha(UIColors.inactiveTextColor(), (int)(80 * pvF)));

        if (!model.getDescription().isEmpty()) {
            RenderUtil.RECT.draw(ms, x + s(8f), descY,
                    w - s(16f), descBoxH, s(4f),
                    new Color(20, 18, 28, (int)(160 * pvF)));
            Fonts.PS_MEDIUM.drawCenteredText(ms, model.getDescription(),
                    cx, descY + s(4f), s(5.5f),
                    ColorUtil.setAlpha(UIColors.inactiveTextColor(), pvA));
        }

        String src = model.getSource();
        if (src != null && !src.isBlank()) {
            float tagS = s(4.5f);
            float tagW = Fonts.PS_MEDIUM.getWidth(src, tagS) + s(8f);
            RenderUtil.RECT.draw(ms, cx - tagW / 2f, descY - s(14f),
                    tagW, s(11f), s(3f),
                    new Color(35, 30, 50, (int)(160 * pvF)));
            Fonts.PS_MEDIUM.drawCenteredText(ms, src,
                    cx, descY - s(14f) + s(2f), tagS,
                    ColorUtil.setAlpha(UIColors.inactiveTextColor(), pvA));
        }

        float btnW   = w - s(16f);
        float btnX   = x + s(8f);
        Color btnCol = worn ? UIColors.negativeColor() : UIColors.primary();
        String label = worn ? "Снять" : "Надеть";
        boolean hvBtn = MouseUtil.isHovered(mouseX, mouseY, btnX, btnY, btnW, btnH);

        RenderUtil.BLUR_RECT.draw(ms, btnX, btnY, btnW, btnH, s(5f),
                ColorUtil.setAlpha(btnCol, (int)((hvBtn ? 70 : 45) * pvF)));
        RenderUtil.RECT.draw(ms, btnX, btnY, btnW, btnH, s(5f),
                ColorUtil.setAlpha(btnCol, (int)((hvBtn ? 55 : 35) * pvF)));
        float btnFont = s(7f);
        Fonts.PS_BOLD.drawCenteredText(ms, label,
                cx, btnY + btnH / 2f - btnFont / 2f, btnFont,
                ColorUtil.setAlpha(Color.WHITE, pvA));
    }

    private void drawCardsArea(MatrixStack ms, int mouseX, int mouseY,
                               float x, float y, float w, float h, int a) {

        List<CosmeticModel> models = CosmeticRepository.getInstance().byType(selectedTab);
        CosmeticModel active = CosmeticManager.getInstance().getActive(selectedTab);

        ScissorUtil.start(ms, x, y, w, h);

        float pad     = s(CARDS_PAD);
        float colGap  = s(COL_GAP);
        float itemH   = s(CARD_H);
        float rowGap  = s(CARD_GAP);
        float colW    = (w - pad * 2f - colGap) / 2f;
        float scrollY = (float) scrollAnim.getValue();

        float startY = y + pad - scrollY;

        if (models.isEmpty()) {
            float cy = y + h / 2f - s(16f);
            Fonts.PS_MEDIUM.drawCenteredText(ms, "Встроенные assets/.../cosmetic/" + selectedTab.getId().toLowerCase(),
                    x + w / 2f, cy, s(5.5f), UIColors.inactiveTextColor(a));
            Fonts.PS_MEDIUM.drawCenteredText(ms, "Клиентские EvaWare/cosmetics/" + selectedTab.getId().toLowerCase(),
                    x + w / 2f, cy + s(9f), s(5f), UIColors.inactiveTextColor(a));
            Fonts.PS_MEDIUM.drawCenteredText(ms, "avatar.json + model.bbmodel",
                    x + w / 2f, cy + s(18f), s(5f), UIColors.inactiveTextColor(a));
        }

        for (int i = 0; i < models.size(); i++) {
            CosmeticModel model = models.get(i);
            int col = i % 2;
            int row = i / 2;

            float cardX = x + pad + col * (colW + colGap);
            float cardY = startY + row * (itemH + rowGap);

            boolean isActive  = model == active;
            boolean isPreview = model == previewModel;
            boolean inView    = cardY + itemH > y && cardY < y + h;

            if (!inView) continue;

            boolean isHovered = MouseUtil.isHovered(mouseX, mouseY, cardX, cardY, colW, itemH);

            Color cardBg = isActive || isPreview
                    ? new Color(32, 26, 46, (int)(180 * a / 255f))
                    : isHovered
                      ? new Color(26, 26, 36, (int)(160 * a / 255f))
                      : new Color(18, 18, 26, (int)(130 * a / 255f));
            RenderUtil.RECT.draw(ms, cardX, cardY, colW, itemH, s(5f), cardBg);

            if (isActive || isPreview) {
                RenderUtil.RECT.draw(ms, cardX, cardY, s(2f), itemH, s(1f),
                        ColorUtil.setAlpha(UIColors.primary(), a));
            }

            float swR   = s(10f);
            float swCX  = cardX + s(8f) + swR;
            float swCY  = cardY + itemH / 2f;
            try {
                Color accent = Color.decode(model.getAccentColor());
                RenderUtil.RECT.draw(ms, swCX - swR - s(2f), swCY - swR - s(2f),
                        swR * 2 + s(4f), swR * 2 + s(4f), swR + s(2f),
                        new Color(accent.getRed(), accent.getGreen(), accent.getBlue(),
                                (int)(20 * a / 255f)));
                RenderUtil.RECT.draw(ms, swCX - swR, swCY - swR,
                        swR * 2, swR * 2, swR,
                        new Color(accent.getRed(), accent.getGreen(), accent.getBlue(),
                                (int)(160 * a / 255f)));
            } catch (Exception ignored) {
                RenderUtil.RECT.draw(ms, swCX - swR, swCY - swR,
                        swR * 2, swR * 2, swR,
                        new Color(60, 60, 80, (int)(120 * a / 255f)));
            }

            float textX     = swCX + swR + s(6f);
            float maxTextW  = colW - (textX - cardX) - s(12f);
            float nameSize  = s(6.5f);
            float descSize  = s(5f);
            float nameY     = cardY + s(6.5f);
            float descY     = nameY + nameSize + s(2.5f);

            Color nameCol = isActive ? UIColors.primary() : UIColors.textColor();
            String name = model.getName();
            while (name.length() > 2 && Fonts.PS_BOLD.getWidth(name, nameSize) > maxTextW)
                name = name.substring(0, name.length() - 1);
            if (!name.equals(model.getName())) name += "…";
            Fonts.PS_BOLD.drawText(ms, name, textX, nameY, nameSize,
                    ColorUtil.setAlpha(nameCol, a));

            if (!model.getDescription().isEmpty()) {
                String desc = model.getDescription();
                while (desc.length() > 2 && Fonts.PS_MEDIUM.getWidth(desc, descSize) > maxTextW)
                    desc = desc.substring(0, desc.length() - 1);
                if (!desc.equals(model.getDescription())) desc += "…";
                Fonts.PS_MEDIUM.drawText(ms, desc, textX, descY, descSize,
                        ColorUtil.setAlpha(UIColors.inactiveTextColor(), (int)(170 * a / 255f)));
            }

            String src = model.getSource();
            if (src != null && !src.isBlank()) {
                float tagS = s(4f);
                float tagW = Fonts.PS_MEDIUM.getWidth(src, tagS) + s(5f);
                float tagX = cardX + colW - s(5f) - tagW;
                float tagY = cardY + itemH - s(4f) - s(9f);
                RenderUtil.RECT.draw(ms, tagX, tagY, tagW, s(9f), s(2.5f),
                        new Color(38, 35, 55, (int)(130 * a / 255f)));
                Fonts.PS_MEDIUM.drawText(ms, src, tagX + s(2.5f), tagY + s(1.5f), tagS,
                        ColorUtil.setAlpha(UIColors.inactiveTextColor(), (int)(190 * a / 255f)));
            }

            if (isActive) {
                float chkSize = s(6f);
                Fonts.PS_BOLD.drawText(ms, "✓",
                        cardX + colW - s(8f) - chkSize,
                        cardY + s(4f),
                        chkSize, ColorUtil.setAlpha(UIColors.primary(), a));
            }
        }

        ScissorUtil.stop(ms);

        float rows   = (float) Math.ceil(models.size() / 2.0);
        float totalH = rows * (itemH + rowGap) + pad * 2f;
        float maxSc  = Math.max(0, totalH - h);
        scroll = MathHelper.clamp(scroll, 0, maxSc);
    }

    private void drawCategoryBar(MatrixStack ms, int mouseX, int mouseY,
                                 float x, float y, float w, float h,
                                 int a, float anim) {

        RenderUtil.RECT.draw(ms, x, y, w, h, 0,
                new Color(16, 16, 22, (int)(220 * anim)));
        RenderUtil.RECT.draw(ms, x, y, s(1f), h, 0,
                new Color(255, 255, 255, (int)(14 * anim)));

        CosmeticType[] types = CosmeticType.values();
        float btnH  = s(52f);
        float btnW  = w - s(8f);
        float btnX  = x + s(4f);
        float topPad = s(8f);

        for (int i = 0; i < types.length; i++) {
            CosmeticType type    = types[i];
            boolean selected     = type == selectedTab;
            float btnY           = y + topPad + i * (btnH + s(3f));
            boolean hov          = MouseUtil.isHovered(mouseX, mouseY, btnX, btnY, btnW, btnH);

            if (selected) {
                RenderUtil.RECT.draw(ms, btnX, btnY, btnW, btnH, s(5f),
                        new Color(32, 26, 52, (int)(200 * anim)));
                RenderUtil.RECT.draw(ms, btnX, btnY + s(8f), s(2f), btnH - s(16f), s(1f),
                        ColorUtil.setAlpha(UIColors.primary(), a));
            } else if (hov) {
                RenderUtil.RECT.draw(ms, btnX, btnY, btnW, btnH, s(5f),
                        new Color(24, 24, 34, (int)(140 * anim)));
            }

            float iconSize = s(8f);
            String icon = type.getDisplayName().substring(0, Math.min(2, type.getDisplayName().length()));
            float iconY = btnY + s(10f);
            Color iconCol = selected ? UIColors.primary() : UIColors.inactiveTextColor();
            Fonts.PS_BOLD.drawCenteredText(ms, icon,
                    btnX + btnW / 2f, iconY, iconSize,
                    ColorUtil.setAlpha(iconCol, a));

            float labelSize = s(4.8f);
            String label = type.getDisplayName();
            Fonts.PS_MEDIUM.drawCenteredText(ms, label,
                    btnX + btnW / 2f, iconY + iconSize + s(3f), labelSize,
                    ColorUtil.setAlpha(selected ? UIColors.textColor() : UIColors.inactiveTextColor(),
                            (int)(selected ? a : 170 * a / 255f)));

            int cnt = CosmeticRepository.getInstance().byType(type).size();
            if (cnt > 0) {
                String cntStr = String.valueOf(cnt);
                float badgeS = s(4f);
                float badgeW = Fonts.PS_MEDIUM.getWidth(cntStr, badgeS) + s(5f);
                float badgeX = btnX + btnW / 2f - badgeW / 2f;
                float badgeY = iconY + iconSize + labelSize + s(6f);
                RenderUtil.RECT.draw(ms, badgeX, badgeY, badgeW, s(8f), s(4f),
                        new Color(40, 35, 65, (int)(160 * anim)));
                Fonts.PS_MEDIUM.drawCenteredText(ms, cntStr,
                        btnX + btnW / 2f, badgeY + s(1.5f), badgeS,
                        ColorUtil.setAlpha(UIColors.inactiveTextColor(), (int)(200 * anim)));
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float[] pm = panelMouse(mouseX, mouseY);
        double mx  = pm[0];
        double my  = pm[1];

        float sw     = mc.getWindow().getScaledWidth();
        float sh     = mc.getWindow().getScaledHeight();
        float panelW = sw * PANEL_W_FRAC;
        float panelH = sh * PANEL_H_FRAC;
        float panelX = (sw - panelW) / 2f;
        float panelY = (sh - panelH) / 2f;
        float headerH = s(HEADER_H);
        float catBarW = s(CAT_BAR_W);
        float catBarX = panelX + panelW - catBarW;
        float pvW     = (float)(pvAnim.getValue() * s(PV_TARGET_W));
        float contentY= panelY + headerH;
        float contentH= panelH - headerH;

        float closeSize = s(7f);
        float closeX = panelX + panelW - s(16f) - closeSize;
        float closeY = panelY + headerH / 2f - closeSize / 2f;
        if (MouseUtil.isHovered(mx, my, closeX - s(3f), closeY - s(3f),
                closeSize + s(6f), closeSize + s(6f))) {
            close(); return true;
        }

        if (pvVisible && pvW > s(8f)) {
            float pvCloseX = panelX + pvW - s(10f) - s(5.5f);
            float pvCloseY = contentY + s(10f);
            if (MouseUtil.isHovered(mx, my,
                    pvCloseX - s(3f), pvCloseY - s(3f), s(5.5f) + s(6f), s(5.5f) + s(6f))) {
                pvVisible = false;
                previewModel = null;
                return true;
            }

            if (previewModel != null) {
                float btnH  = s(18f);
                float btnY  = contentY + contentH - s(8f) - btnH;
                float btnW  = pvW - s(16f);
                float btnBX = panelX + s(8f);
                if (MouseUtil.isHovered(mx, my, btnBX, btnY, btnW, btnH)) {
                    CosmeticModel equip = CosmeticManager.getInstance().getActive(selectedTab);
                    boolean worn = equip != null && equip.getId().equals(previewModel.getId());
                    if (worn) {
                        CosmeticManager.getInstance().clear(selectedTab);
                    } else {
                        equip(previewModel);
                    }
                    return true;
                }
            }

            if (MouseUtil.isHovered(mx, my, panelX, contentY, pvW, contentH)) {
                dragging  = true;
                lastMouseX = mouseX;
                return true;
            }
        }

        if (clickCategoryBar(mx, my, catBarX, contentY, catBarW, contentH)) return true;

        float contentX = panelX + pvW;
        float contentW = catBarX - contentX;
        CosmeticModel clicked = findCardAt(mx, my, contentX, contentY, contentW, contentH);
        if (clicked != null && button == 0) {
            previewModel = clicked;
            pvVisible    = true;
            previewRotYTarget = 25f;
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean clickCategoryBar(double mx, double my,
                                     float barX, float barY, float barW, float barH) {
        CosmeticType[] types = CosmeticType.values();
        float btnH  = s(52f);
        float btnW  = barW - s(8f);
        float btnX  = barX + s(4f);
        float topPad = s(8f);

        for (int i = 0; i < types.length; i++) {
            float btnY = barY + topPad + i * (btnH + s(3f));
            if (MouseUtil.isHovered(mx, my, btnX, btnY, btnW, btnH)) {
                if (selectedTab != types[i]) {
                    selectedTab   = types[i];
                    scroll        = 0f;
                    previewModel  = null;
                    pvVisible     = false;
                }
                return true;
            }
        }
        return false;
    }

    private CosmeticModel findCardAt(double mx, double my,
                                     float x, float y, float w, float h) {
        List<CosmeticModel> models = CosmeticRepository.getInstance().byType(selectedTab);
        float pad    = s(CARDS_PAD);
        float colGap = s(COL_GAP);
        float itemH  = s(CARD_H);
        float rowGap = s(CARD_GAP);
        float colW   = (w - pad * 2f - colGap) / 2f;
        float scrollY= (float) scrollAnim.getValue();
        float startY = y + pad - scrollY;

        for (int i = 0; i < models.size(); i++) {
            int col  = i % 2;
            int row  = i / 2;
            float cx = x + pad + col * (colW + colGap);
            float cy = startY + row * (itemH + rowGap);
            if (cy + itemH > y && cy < y + h
                    && MouseUtil.isHovered(mx, my, cx, cy, colW, itemH)) {
                return models.get(i);
            }
        }
        return null;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (dragging) {
            previewRotYTarget += (float)(mouseX - lastMouseX) * 0.6f;
            lastMouseX = mouseX;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double hAmount, double vAmount) {
        float sw     = mc.getWindow().getScaledWidth();
        float sh     = mc.getWindow().getScaledHeight();
        float panelW = sw * PANEL_W_FRAC;
        float panelX = (sw - panelW) / 2f;
        float catBarX= panelX + panelW - s(CAT_BAR_W);
        float pvW    = (float)(pvAnim.getValue() * s(PV_TARGET_W));

        if (mouseX > panelX + pvW && mouseX < catBarX) {
            scroll -= (float)(vAmount * s(18f));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void equip(CosmeticModel model) {
        CosmeticModule module = CosmeticModule.getInstance();
        if (!module.isEnabled()) {
            module.setEnabled(true, true);
            NotificationManager.getInstance().notify(
                    "Модель загружена и надета",
                    NotificationManager.NotificationType.MODULE
            );
        }
        CosmeticManager.getInstance().setActive(selectedTab, model);
        previewModel = CosmeticManager.getInstance().getActive(selectedTab);
        if (previewModel == null) {
            NotificationManager.getInstance().notify(
                    "Не удалось надеть / Refresh catalog",
                    NotificationManager.NotificationType.MODULE
            );
        }
    }

    @Override public boolean shouldPause()        { return false; }
    @Override public boolean shouldCloseOnEsc()   { return false; }
    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {}
}