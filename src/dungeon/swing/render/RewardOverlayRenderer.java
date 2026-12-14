package dungeon.swing.render;

import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.swing.GameController;
import dungeon.swing.RewardUiState;
import dungeon.world.CurseSpec;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;

/**
 * Dedicated pixel-UI renderer for {@link OverlayMode#REWARD}.
 *
 * Strictly read-only: never modifies Game, Player, or RewardOffer state.
 * Never reads hidden card data before {@link RewardUiState#isFaceVisible(RewardOffer, int)}
 * is true, guaranteeing neutral identical card backs with zero rarity leaks before reveal.
 */
public final class RewardOverlayRenderer {

    private static final int TOP_CLEARANCE = 52;
    private static final int BOTTOM_CLEARANCE = 76;

    public void paint(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<OverlayRenderer.HitRegion> hits) {
        Game game = controller.getGame();
        Player player = game.getPlayer();
        RewardOffer offer = game.getActiveRewardOffer();
        RewardUiState uiState = controller.getRewardUiState();
        uiState.syncWithOffer(offer);

        int modalW = Math.min(980, Math.max(760, w - 48));
        int modalH = Math.min(556, Math.max(460, h - TOP_CLEARANCE - BOTTOM_CLEARANCE - 16));
        int modalX = Math.max(12, (w - modalW) / 2);
        int modalY = Math.max(TOP_CLEARANCE, TOP_CLEARANCE + (h - TOP_CLEARANCE - BOTTOM_CLEARANCE - modalH) / 2);
        Rectangle modal = new Rectangle(modalX, modalY, modalW, modalH);

        Color headerAccent = sourceAccentColor(offer != null ? offer.getSource() : RewardSource.LEVEL_UP);
        UiTheme.drawRetroFrame(g2, modal, UiTheme.BG_CARD, headerAccent);

        // Top source accent line (Gold for Level Up, Red for Equipment Chest, Green for Status Chest, Blue for Skill Chest)
        g2.setColor(headerAccent);
        g2.fillRect(modal.x + 2, modal.y + 2, modal.width - 4, 4);

        // Header title & queue counter
        String title = offer != null ? offer.getTitle() : "LEVEL UP REWARD";
        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(offer != null && offer.getSource() != RewardSource.LEVEL_UP ? headerAccent : UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, title, modal.x + 24, modal.y + 38);

        int pendingCount = game.getPendingRewardCount();
        String badgeText = offer != null && offer.getSource() == RewardSource.MASTERY
                ? "LEVEL " + offer.getSourceLevel() : pendingCount > 1
                ? "QUEUE: " + pendingCount + " PENDING"
                : (offer != null && offer.isImprovedQuality()
                        ? "IMPROVED · " + CurseSpec.formatGuaranteeHeadlineStatic(game.getRewardConfig(), game.getRiskConfig())
                        : "CHOOSE 1 OF " + (offer != null ? offer.getCardCount() : 3));
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        FontMetrics bfm = g2.getFontMetrics();
        int badgeW = UiTheme.textWidth(bfm, badgeText) + 20;
        Rectangle badgeRect = new Rectangle(modal.x + modal.width - badgeW - 22, modal.y + 14, badgeW, 30);
        Color badgeBorder = pendingCount > 1 ? UiTheme.ACCENT_GOLD : headerAccent;
        UiTheme.drawBox(g2, badgeRect, UiTheme.BG_PANE, badgeBorder);
        g2.setColor(pendingCount > 1 ? UiTheme.ACCENT_GOLD : headerAccent);
        drawCenteredString(g2, badgeText, badgeRect.x, badgeRect.width, badgeRect.y + 21);

        if (offer == null) {
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_MUTED);
            drawCenteredString(g2, "No pending reward.", modal.x, modal.width, modal.y + modal.height / 2);
            return;
        }

        if (offer.getSource() == RewardSource.MASTERY) {
            paintMasteries(g2, modal, controller, hover, hits, offer);
            return;
        }

        // Dynamic step prompt
        boolean flipping = uiState.isFlipping();
        boolean allFacesVisible = uiState.areAllFacesVisible(offer);
        int selectedIndex = offer.getSelectedIndex();

        // Card row geometry
        int cardCount = offer.getCardCount();
        int outerPad = 26;
        int cardGap = 20;
        int totalGap = cardGap * Math.max(0, cardCount - 1);
        int cardW = Math.min(286, (modal.width - outerPad * 2 - totalGap) / Math.max(1, cardCount));
        int totalCardsW = cardW * cardCount + totalGap;
        int startX = modal.x + (modal.width - totalCardsW) / 2;
        int cardY = modal.y + 84;
        int cardH = modal.height - 186;

        for (int i = 0; i < cardCount; i++) {
            boolean faceVisible = uiState.isFaceVisible(offer, i);
            boolean isSelected = allFacesVisible && selectedIndex == i;
            int yOffset = isSelected ? -6 : 0;
            Rectangle slotRect = new Rectangle(startX + i * (cardW + cardGap), cardY + yOffset, cardW, cardH);

            double scaleX = uiState.getHorizontalScale(i);
            int drawW = Math.max(12, (int) Math.round(slotRect.width * scaleX));
            int drawX = slotRect.x + (slotRect.width - drawW) / 2;
            Rectangle drawRect = new Rectangle(drawX, slotRect.y, drawW, slotRect.height);

            boolean hovered = !flipping && isHovered(slotRect, hover);
            boolean interactive = !flipping && (!offer.isRevealed(i) || allFacesVisible);

            if (!faceVisible) {
                paintNeutralCardBack(g2, drawRect, i, hovered && interactive, flipping && uiState.getFlippingCardIndex() == i);
            } else {
                RewardCard card = offer.getRevealedCard(i);
                if (card != null) {
                    paintRevealedCardFace(
                            g2,
                            drawRect,
                            slotRect,
                            card,
                            player,
                            i,
                            isSelected,
                            hovered && interactive,
                            allFacesVisible,
                            uiState.getFaceRevealAge(i),
                            uiState.getPulseTime()
                    );
                }
            }

            if (interactive) {
                final int cardIndex = i;
                hits.add(new OverlayRenderer.HitRegion(slotRect, () -> controller.interactRewardCard(cardIndex), null));
            }
        }

        Rectangle leave=new Rectangle(modal.x+24,modal.y+modal.height-38,160,28);
        UiTheme.drawFlatButton(g2,leave,"[Esc] Close",isHovered(leave,hover),false,UiTheme.BORDER_SUBTLE,UiTheme.FONT_PIXEL_SMALL);
        hits.add(new OverlayRenderer.HitRegion(leave,()->controller.dispatchKey("ESCAPE"),null));

        // Explicit Confirm button (NEVER enabled until all cards are revealed & one is selected)
        boolean canConfirm = allFacesVisible && selectedIndex >= 0 && offer.getSelectedCard() != null;
        int btnW = Math.min(340, modal.width - 80);
        int btnH = 44;
        Rectangle confirmBtn = new Rectangle(
                modal.x + (modal.width - btnW) / 2,
                modal.y + modal.height - 84,
                btnW,
                btnH
        );

        if (canConfirm) {
            RewardCard chosen = offer.getSelectedCard();
            Color accent = rarityBorderColor(chosen.getRarity());
            UiTheme.drawFlatButton(
                    g2,
                    confirmBtn,
                    "[Enter] Confirm",
                    isHovered(confirmBtn, hover),
                    false,
                    accent,
                    UiTheme.FONT_PIXEL_MED
            );
            hits.add(new OverlayRenderer.HitRegion(confirmBtn, controller::confirmRewardSelection, null));
        } else if (!flipping && !offer.areAllRevealed()) {
            UiTheme.drawFlatButton(g2, confirmBtn, "[R] Reveal All", isHovered(confirmBtn, hover), false,
                    headerAccent, UiTheme.FONT_PIXEL_MED);
            hits.add(new OverlayRenderer.HitRegion(confirmBtn, controller::revealAllRewardCards, null));
        } else {
            String disabledLabel = !allFacesVisible ? "Reveal cards" : "Select a card";
            UiTheme.drawBox(g2, confirmBtn, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
            g2.setFont(UiTheme.FONT_PIXEL_MED);
            g2.setColor(UiTheme.TEXT_MUTED);
            drawCenteredString(g2, disabledLabel, confirmBtn.x, confirmBtn.width, confirmBtn.y + 29);
        }


    }

    private void paintMasteries(Graphics2D g, Rectangle modal, GameController controller, Point hover,
                                List<OverlayRenderer.HitRegion> hits, RewardOffer offer) {
        Player player = controller.getGame().getPlayer();
        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g.setColor(UiTheme.TEXT_SECONDARY);
        drawCenteredString(g, player.getAdventurerClass().title() + " · Choose one permanent rank",
                modal.x, modal.width, modal.y + 75);
        int gap = 24;
        int width = Math.min(350, (modal.width - 72 - gap) / 2);
        int left = modal.x + (modal.width - (2 * width + gap)) / 2;
        for (int i = 0; i < offer.getCardCount(); i++) {
            RewardCard card = offer.getRevealedCard(i);
            Rectangle bounds = new Rectangle(left + i * (width + gap), modal.y + 106, width, modal.height - 208);
            boolean chosen = offer.getSelectedIndex() == i;
            Color accent = UiTheme.ACCENT_GOLD;
            UiTheme.drawRetroFrame(g, bounds, chosen ? UiTheme.BG_BUTTON_HOVER : UiTheme.BG_PANE,
                    chosen || isHovered(bounds, hover) ? accent : UiTheme.BORDER_SUBTLE);
            g.setFont(UiTheme.FONT_PIXEL_TITLE);
            g.setColor(accent);
            drawCenteredString(g, card.getTitle(), bounds.x, bounds.width, bounds.y + 42);
            g.setFont(UiTheme.FONT_PIXEL_BODY);
            g.setColor(UiTheme.TEXT_PRIMARY);
            drawCenteredString(g, "Rank " + card.preview(player).formatTransition(),
                    bounds.x, bounds.width, bounds.y + 82);
            int y = bounds.y + 124;
            for (String line : UiTheme.wrapText(card.getDescription(), g.getFontMetrics(), bounds.width - 48)) {
                drawCenteredString(g, line, bounds.x, bounds.width, y);
                y += 23;
            }
            g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g.setColor(chosen ? accent : UiTheme.TEXT_SECONDARY);
            drawCenteredString(g, "[" + (i + 1) + "] " + (chosen ? "Selected" : "Select"),
                    bounds.x, bounds.width, bounds.y + bounds.height - 22);
            int index = i;
            hits.add(new OverlayRenderer.HitRegion(bounds, () -> controller.interactRewardCard(index), null));
        }
        Rectangle pause = new Rectangle(modal.x + 24, modal.y + modal.height - 50, 132, 30);
        UiTheme.drawFlatButton(g, pause, "[Esc] Pause", isHovered(pause, hover), false,
                UiTheme.BORDER_SUBTLE, UiTheme.FONT_PIXEL_SMALL);
        hits.add(new OverlayRenderer.HitRegion(pause, controller::openPause, null));
        Rectangle confirm = new Rectangle(modal.x + (modal.width - 300) / 2, modal.y + modal.height - 72, 300, 44);
        if (offer.getSelectedIndex() >= 0) {
            UiTheme.drawFlatButton(g, confirm, "[Enter] Learn Mastery", isHovered(confirm, hover), false,
                    UiTheme.ACCENT_GOLD, UiTheme.FONT_PIXEL_MED);
            hits.add(new OverlayRenderer.HitRegion(confirm, controller::confirmRewardSelection, null));
        } else {
            UiTheme.drawBox(g, confirm, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
            g.setColor(UiTheme.TEXT_MUTED);
            g.setFont(UiTheme.FONT_PIXEL_MED);
            drawCenteredString(g, "Select a mastery", confirm.x, confirm.width, confirm.y + 28);
        }
    }

    /**
     * Paints a strictly neutral, identical card back. Never queries RewardCard or rarity.
     */
    private void paintNeutralCardBack(
            Graphics2D g2,
            Rectangle rect,
            int index,
            boolean hovered,
            boolean isFlipping) {
        Color border = hovered || isFlipping ? UiTheme.CARD_BACK_BORDER_HOVER : UiTheme.CARD_BACK_BORDER;
        UiTheme.drawRetroFrame(g2, rect, UiTheme.CARD_BACK_BG, border);

        Shape oldClip = g2.getClip();
        g2.clipRect(rect.x + 3, rect.y + 3, Math.max(0, rect.width - 6), Math.max(0, rect.height - 6));
        try {
            // Subtle neutral pixel inset border and diamond grid motif
            Rectangle inner = new Rectangle(rect.x + 10, rect.y + 10, Math.max(0, rect.width - 20), Math.max(0, rect.height - 20));
            if (inner.width > 8 && inner.height > 8) {
                g2.setColor(UiTheme.CARD_BACK_PATTERN);
                g2.drawRect(inner.x, inner.y, inner.width - 1, inner.height - 1);

                // Neutral geometric pixel pattern (identical for every hidden card)
                int step = 20;
                for (int y = inner.y + 14; y < inner.y + inner.height - 14; y += step) {
                    for (int x = inner.x + 14; x < inner.x + inner.width - 14; x += step) {
                        g2.fillRect(x, y, 4, 4);
                    }
                }
            }

            if (rect.width >= 90) {
                // Neutral center emblem
                int crestW = Math.min(84, rect.width - 30);
                int crestH = 84;
                Rectangle crest = new Rectangle(
                        rect.x + (rect.width - crestW) / 2,
                        rect.y + (rect.height - crestH) / 2 - 14,
                        crestW,
                        crestH
                );
                UiTheme.drawBox(g2, crest, UiTheme.BG_PANE, border);
                g2.setFont(UiTheme.FONT_PIXEL_HERO);
                g2.setColor(hovered ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY);
                drawCenteredString(g2, "?", crest.x, crest.width, crest.y + 52);

                Rectangle promptBar = new Rectangle(rect.x + 18, rect.y + rect.height - 46, rect.width - 36, 30);
                UiTheme.drawBox(
                        g2,
                        promptBar,
                        hovered ? UiTheme.BG_BUTTON_HOVER : UiTheme.BG_BUTTON,
                        hovered ? UiTheme.CARD_BACK_BORDER_HOVER : UiTheme.BORDER_SUBTLE
                );
                g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                g2.setColor(hovered ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY);
                drawCenteredString(g2, "[" + (index + 1) + "] Reveal", promptBar.x, promptBar.width, promptBar.y + 21);
            }
        } finally {
            g2.setClip(oldClip);
        }
    }

    /**
     * Paints a revealed card face with its rarity palette, before/after stat preview,
     * selection highlight, and post-reveal Legendary red burst/glow.
     */
    private void paintRevealedCardFace(
            Graphics2D g2,
            Rectangle drawRect,
            Rectangle fullSlotRect,
            RewardCard card,
            Player player,
            int index,
            boolean selected,
            boolean hovered,
            boolean canSelect,
            double revealAge,
            double pulseTime) {
        RewardRarity rarity = card.getRarity();
        Color rarityColor = rarityBorderColor(rarity);
        Color cardFill = rarityBackgroundColor(rarity);

        // Legendary red glow & burst ONLY AFTER the face is revealed!
        if (rarity.isLegendary()) {
            paintLegendaryEffects(g2, drawRect, revealAge, pulseTime);
        }

        // Selection outer halo when selected
        if (selected) {
            g2.setColor(rarityColor);
            g2.drawRect(drawRect.x - 3, drawRect.y - 3, drawRect.width + 5, drawRect.height + 5);
            g2.drawRect(drawRect.x - 2, drawRect.y - 2, drawRect.width + 3, drawRect.height + 3);
        } else if (hovered && canSelect) {
            g2.setColor(UiTheme.withAlpha(rarityColor, 0.65f));
            g2.drawRect(drawRect.x - 2, drawRect.y - 2, drawRect.width + 3, drawRect.height + 3);
        }

        UiTheme.drawRetroFrame(g2, drawRect, cardFill, rarityColor);

        Shape oldClip = g2.getClip();
        g2.clipRect(drawRect.x + 2, drawRect.y + 2, Math.max(0, drawRect.width - 4), Math.max(0, drawRect.height - 4));
        try {
            // Top rarity stripe
            int stripeH = rarity.isLegendary() ? 6 : 4;
            g2.setColor(rarityColor);
            g2.fillRect(drawRect.x + 2, drawRect.y + 2, Math.max(0, drawRect.width - 4), stripeH);

            if (drawRect.width < 110) {
                return;
            }

            // Rarity badge + Category tag
            int badgeW = RarityStyle.badgeWidth(g2, rarity);
            RarityStyle.paintBadge(g2, drawRect.x + Math.max(8, (drawRect.width - badgeW) / 2),
                    drawRect.y + 18, 26, drawRect.width - 16, rarity);
            RarityStyle.paintCardCorners(g2, drawRect, rarity);

            boolean equipmentFace=card instanceof dungeon.reward.EquipmentRewardCard;
            boolean accessory=card instanceof dungeon.reward.EquipmentRewardCard gear && gear.getItemDefinition().accessory()!=null;

            // Card Title
            g2.setFont(UiTheme.FONT_PIXEL_LARGE);
            g2.setColor(UiTheme.TEXT_PRIMARY);
            drawCenteredClipped(g2, card.getTitle(), drawRect.x + 12, drawRect.width - 24, drawRect.y + (equipmentFace ? (drawRect.height<330 ? 66 : 78) : 98));

            if(equipmentFace) {
                int top=drawRect.height<330 ? 71 : 89;
                int bottom=drawRect.height-(accessory ? 128 : 118);
                ItemArtPainter.paint(g2,((dungeon.reward.EquipmentRewardCard)card).getItemDefinition().getId(),
                        new Rectangle(drawRect.x+18,drawRect.y+top,drawRect.width-36,Math.max(16,bottom-top)));
            }

            // Prominent Delta Headline (player-aware so duplicate skills show actual +half-base gain)
            g2.setFont(accessory ? UiTheme.FONT_PIXEL_LARGE : UiTheme.FONT_PIXEL_HERO);
            g2.setColor(rarityColor);
            String headline = (accessory ? ((dungeon.reward.EquipmentRewardCard)card).getSlot().getLabel()+"   " : "")
                    + card.getHeadlineDeltaForPlayer(player);
            drawCenteredClipped(g2, headline, drawRect.x + 12, drawRect.width - 24,
                    drawRect.y + (equipmentFace ? drawRect.height-(accessory?108:84) : 138));

            if(equipmentFace) {
                var definition = ((dungeon.reward.EquipmentRewardCard)card).getItemDefinition();
                String desc = definition.accessory() == null ? definition.getDescription() : card.getDescriptionForPlayer(player);
                if(desc!=null && !desc.trim().isEmpty()) {
                    g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                    g2.setColor(UiTheme.TEXT_SECONDARY);
                    int textW=drawRect.width-28;
                    List<String> descLines=UiTheme.wrapText(desc.trim(),g2.getFontMetrics(),textW);
                    int lineCount=Math.min(accessory?3:2,descLines.size());
                    int descY=drawRect.y+drawRect.height-(accessory?85:lineCount>1?66:58);
                    for(int li=0;li<lineCount;li++) {
                        String line=descLines.get(li);
                        if(li==lineCount-1 && descLines.size()>lineCount) {
                            line=line+"..";
                        }
                        drawCenteredClipped(g2,line,drawRect.x+14,textW,descY+li*(accessory?16:14));
                    }
                }
            }

            if (card instanceof dungeon.reward.SkillRewardCard skillCard) {
                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_PRIMARY);
                drawCenteredClipped(g2, skillCard.getManaLabel(player),
                        drawRect.x + 14, drawRect.width - 28, drawRect.y + 167);
                g2.setColor(UiTheme.TEXT_SECONDARY);
                List<String> lines = UiTheme.wrapText(skillCard.getDescriptionForPlayer(player),
                        g2.getFontMetrics(), drawRect.width - 36);
                int baseline = drawRect.y + 195;
                for (String line : lines) {
                    if (baseline >= drawRect.y + drawRect.height - 47) break;
                    drawCenteredString(g2, line, drawRect.x + 18, drawRect.width - 36, baseline);
                    baseline += 18;
                }
            } else if (dungeon.reward.CapacityRewardDefinition.isCapacityCard(card)) {
                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_SECONDARY);
                int baseline = drawRect.y + 170;
                for (String line : UiTheme.wrapText(card.getDescription(), g2.getFontMetrics(), drawRect.width - 36)) {
                    if (baseline >= drawRect.y + drawRect.height - 47) break;
                    drawCenteredString(g2, line, drawRect.x + 18, drawRect.width - 36, baseline);
                    baseline += 18;
                }
            } else if (!equipmentFace) {
                // Before -> After Stat Preview box (pure read-only preview)
                RewardPreview preview = card.preview(player);
                Rectangle previewBox = new Rectangle(drawRect.x + 14, drawRect.y + 156, drawRect.width - 28, 66);
                UiTheme.drawBox(g2, previewBox, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);

                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_SECONDARY);
                drawCenteredClipped(g2, preview.statLabel(), previewBox.x + 6, previewBox.width - 12, previewBox.y + 23);

                g2.setFont(UiTheme.FONT_PIXEL_MED);
                g2.setColor(UiTheme.TEXT_PRIMARY);
                drawCenteredClipped(g2, preview.formatTransition(), previewBox.x + 6, previewBox.width - 12, previewBox.y + 52);

                // Description text (wrapped cleanly)
                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_SECONDARY);
                List<String> lines = UiTheme.wrapText(card.getDescriptionForPlayer(player), g2.getFontMetrics(), drawRect.width - 30);
                int dy = previewBox.y + previewBox.height + 24;
                int maxDescY = drawRect.y + drawRect.height - 54;
                for (String line : lines) {
                    if (dy > maxDescY) {
                        break;
                    }
                    drawCenteredString(g2, line, drawRect.x + 14, drawRect.width - 28, dy);
                    dy += 20;
                }

            }

            // Bottom selection bar
            Rectangle footerBar = new Rectangle(drawRect.x + 14, drawRect.y + drawRect.height - 44, drawRect.width - 28, 30);
            if (selected) {
                UiTheme.drawBox(g2, footerBar, rarityBadgeFill(rarity), rarityColor);
                g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                g2.setColor(rarityColor);
                drawCenteredString(g2, "SELECTED [" + (index + 1) + "]", footerBar.x, footerBar.width, footerBar.y + 21);
            } else if (canSelect) {
                UiTheme.drawBox(
                        g2,
                        footerBar,
                        hovered ? UiTheme.BG_BUTTON_HOVER : UiTheme.BG_BUTTON,
                        hovered ? rarityColor : UiTheme.BORDER_SUBTLE
                );
                g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                g2.setColor(hovered ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY);
                drawCenteredString(g2, "[" + (index + 1) + "] Select", footerBar.x, footerBar.width, footerBar.y + 21);
            } else {
                UiTheme.drawBox(g2, footerBar, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_MUTED);
                drawCenteredString(g2, "Revealed", footerBar.x, footerBar.width, footerBar.y + 21);
            }
        } finally {
            g2.setClip(oldClip);
        }
    }

    /**
     * Draws red pixel glow halo + expanding post-reveal red burst rays around a revealed Legendary card.
     */
    private void paintLegendaryEffects(Graphics2D g2, Rectangle rect, double revealAge, double pulseTime) {
        double pulse = 0.72 + 0.28 * Math.sin(pulseTime * 5.0);

        // Layered red outer pixel glow rings
        for (int ring = 1; ring <= 4; ring++) {
            int pad = ring * 3;
            float alpha = (float) ((0.42 - ring * 0.08) * pulse);
            if (alpha <= 0.02f) {
                continue;
            }
            g2.setColor(UiTheme.withAlpha(UiTheme.RARITY_LEGENDARY, alpha));
            g2.drawRect(rect.x - pad, rect.y - pad, rect.width + pad * 2 - 1, rect.height + pad * 2 - 1);
            g2.drawRect(rect.x - pad - 1, rect.y - pad - 1, rect.width + pad * 2 + 1, rect.height + pad * 2 + 1);
        }

        // Corner pixel flares (always visible on revealed Legendary)
        g2.setColor(UiTheme.RARITY_LEGENDARY_BRIGHT);
        int cs = 6;
        g2.fillRect(rect.x - 2, rect.y - 2, cs, 2);
        g2.fillRect(rect.x - 2, rect.y - 2, 2, cs);
        g2.fillRect(rect.x + rect.width - cs + 2, rect.y - 2, cs, 2);
        g2.fillRect(rect.x + rect.width, rect.y - 2, 2, cs);
        g2.fillRect(rect.x - 2, rect.y + rect.height, cs, 2);
        g2.fillRect(rect.x - 2, rect.y + rect.height - cs + 2, 2, cs);
        g2.fillRect(rect.x + rect.width - cs + 2, rect.y + rect.height, cs, 2);
        g2.fillRect(rect.x + rect.width, rect.y + rect.height - cs + 2, 2, cs);

        // Initial post-reveal red burst rays/sparks (fades over LEGENDARY_BURST_DURATION_SECONDS)
        if (revealAge >= 0.0 && revealAge < RewardUiState.LEGENDARY_BURST_DURATION_SECONDS) {
            double t = revealAge / RewardUiState.LEGENDARY_BURST_DURATION_SECONDS;
            float burstAlpha = (float) Math.max(0.0, 1.0 - t);
            int cx = rect.x + rect.width / 2;
            int cy = rect.y + rect.height / 2;
            int expand = (int) Math.round(6 + t * 24);

            // Expanding bright red burst frame
            g2.setColor(UiTheme.withAlpha(UiTheme.RARITY_LEGENDARY_BRIGHT, burstAlpha * 0.9f));
            g2.drawRect(rect.x - expand, rect.y - expand, rect.width + expand * 2 - 1, rect.height + expand * 2 - 1);

            // 8 pixel burst sparks radiating from perimeter
            int[] dx = {-1, 0, 1, 1, 1, 0, -1, -1};
            int[] dy = {-1, -1, -1, 0, 1, 1, 1, 0};
            for (int k = 0; k < dx.length; k++) {
                int sx = cx + dx[k] * (rect.width / 2 + expand);
                int sy = cy + dy[k] * (rect.height / 2 + expand);
                g2.setColor(UiTheme.withAlpha(
                        (k % 2 == 0) ? UiTheme.RARITY_LEGENDARY_BRIGHT : UiTheme.RARITY_LEGENDARY,
                        burstAlpha
                ));
                g2.fillRect(sx - 3, sy - 3, 6, 6);
            }
        }
    }

    public static Color sourceAccentColor(RewardSource source) {
        if (source == null) {
            return UiTheme.ACCENT_GOLD;
        }
        switch (source) {
            case EQUIPMENT_CHEST:
                return UiTheme.CHEST_EQUIPMENT_RED;
            case STATUS_CHEST:
                return UiTheme.CHEST_STATUS_GREEN;
            case SKILL_CHEST:
                return UiTheme.CHEST_SKILL_BLUE;
            case LEVEL_UP:
            default:
                return UiTheme.ACCENT_GOLD;
        }
    }

    public static Color rarityBorderColor(RewardRarity rarity) {
        if (rarity == null) {
            return UiTheme.RARITY_NORMAL;
        }
        switch (rarity) {
            case RARE:
                return UiTheme.RARITY_RARE;
            case EPIC:
                return UiTheme.RARITY_EPIC;
            case LEGENDARY:
                return UiTheme.RARITY_LEGENDARY;
            case NORMAL:
            default:
                return UiTheme.RARITY_NORMAL;
        }
    }

    public static Color rarityBackgroundColor(RewardRarity rarity) {
        if (rarity == null) {
            return UiTheme.RARITY_NORMAL_BG;
        }
        switch (rarity) {
            case RARE:
                return UiTheme.RARITY_RARE_BG;
            case EPIC:
                return UiTheme.RARITY_EPIC_BG;
            case LEGENDARY:
                return UiTheme.RARITY_LEGENDARY_BG;
            case NORMAL:
            default:
                return UiTheme.RARITY_NORMAL_BG;
        }
    }

    static Color rarityBadgeFill(RewardRarity rarity) {
        if (rarity == null) {
            return new Color(46, 52, 66);
        }
        switch (rarity) {
            case RARE:
                return new Color(20, 48, 86);
            case EPIC:
                return new Color(56, 24, 88);
            case LEGENDARY:
                return new Color(96, 16, 20);
            case NORMAL:
            default:
                return new Color(46, 52, 66);
        }
    }

    private static boolean isHovered(Rectangle r, Point hover) {
        return hover != null && r.contains(hover);
    }

    private static void drawCenteredString(Graphics2D g2, String text, int x, int width, int baselineY) {
        FontMetrics fm = g2.getFontMetrics();
        int tx = x + (width - UiTheme.textWidth(fm, text)) / 2;
        UiTheme.drawText(g2, text, tx, baselineY);
    }

    private static void drawCenteredClipped(Graphics2D g2, String text, int x, int maxWidth, int baselineY) {
        FontMetrics fm = g2.getFontMetrics();
        if (UiTheme.textWidth(fm, text) <= maxWidth) {
            drawCenteredString(g2, text, x, maxWidth, baselineY);
            return;
        }
        drawClippedString(g2, text, x, baselineY, maxWidth);
    }

    private static void drawClippedString(Graphics2D g2, String text, int x, int y, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (UiTheme.textWidth(fm, text) <= maxWidth) {
            UiTheme.drawText(g2, text, x, y);
            return;
        }
        String ellipsis = "..";
        int limit = maxWidth - UiTheme.textWidth(fm, ellipsis);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (UiTheme.textWidth(fm, sb.toString() + text.charAt(i)) > limit) {
                break;
            }
            sb.append(text.charAt(i));
        }
        UiTheme.drawText(g2, sb.append(ellipsis).toString(), x, y);
    }
}
