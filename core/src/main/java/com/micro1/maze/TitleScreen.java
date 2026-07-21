package com.micro1.maze;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

/** First screen shown on launch: MAZE title + TAP TO START. Tapping anywhere starts the sandbox. */
public class TitleScreen extends ScreenAdapter {
    private final MazeGame game;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final Viewport viewport;
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont titleFont = new BitmapFont();
    private final BitmapFont promptFont = new BitmapFont();
    private final GlyphLayout layout = new GlyphLayout();

    public TitleScreen(MazeGame game) {
        this.game = game;
        viewport = new FitViewport(MazeGame.VIRTUAL_WIDTH, MazeGame.VIRTUAL_HEIGHT, camera);
        titleFont.setColor(Color.WHITE);
        promptFont.setColor(Color.WHITE);
        FontUtil.scaleTo(titleFont, 64f);
        FontUtil.scaleTo(promptFont, 24f);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        if (Gdx.input.justTouched()) {
            // Game.setScreen only calls hide() on the outgoing screen, never dispose(), and
            // nothing ever routes back to the title screen, so this screen must free its own
            // GL resources (batch + fonts) here or they leak for the rest of the app's lifetime.
            game.setScreen(new SandboxScreen(game));
            dispose();
            return;
        }

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        camera.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        float centerX = MazeGame.VIRTUAL_WIDTH / 2f;
        float centerY = MazeGame.VIRTUAL_HEIGHT / 2f;
        FontUtil.drawCentered(batch, titleFont, layout, "MAZE", centerX, centerY);
        FontUtil.drawCentered(batch, promptFont, layout, "TAP TO START", centerX, centerY - 50f);
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose();
        titleFont.dispose();
        promptFont.dispose();
    }
}
