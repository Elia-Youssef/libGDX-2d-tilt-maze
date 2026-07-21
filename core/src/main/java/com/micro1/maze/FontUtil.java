package com.micro1.maze;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Shared default-BitmapFont scaling + centered-text drawing helpers (no font asset shipped). */
final class FontUtil {
    private FontUtil() {
    }

    static void scaleTo(BitmapFont font, float targetPx) {
        font.getData().setScale(1f);
        font.getData().setScale(targetPx / font.getCapHeight());
    }

    /** Draws text horizontally and vertically centered on (cx, cy). */
    static void drawCentered(SpriteBatch batch, BitmapFont font, GlyphLayout layout, String text, float cx, float cy) {
        layout.setText(font, text);
        float x = cx - layout.width / 2f;
        // font.draw's y is the TOP of the glyph box, so offset by half the rendered height to
        // land the box's vertical center (not its baseline) on cy.
        float y = cy + layout.height / 2f;
        font.draw(batch, layout, x, y);
    }
}
