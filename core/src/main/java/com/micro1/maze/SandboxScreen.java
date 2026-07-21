package com.micro1.maze;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * The gameplay screen: HUD strip (live tilt readout + persistent reset reminder) above the Box2D
 * play field. Reads the accelerometer and ticks {@link MazeWorld} every frame; drawing only, no
 * gameplay rules live here.
 */
public class SandboxScreen extends ScreenAdapter {
    private static final Color DARK_GREY = new Color(0.25f, 0.25f, 0.25f, 1f);
    private static final Color LIGHT_GREY = new Color(0.75f, 0.75f, 0.75f, 1f);
    private static final Color FIELD_BACKGROUND = new Color(0.08f, 0.08f, 0.08f, 1f);
    private static final float HUD_MARGIN_PX = 10f;

    private final MazeGame game;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final Viewport viewport;
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont hudFont = new BitmapFont();
    private final BitmapFont messageFont = new BitmapFont();
    private final BitmapFont bigMessageFont = new BitmapFont();
    private final BitmapFont promptFont = new BitmapFont();
    private final GlyphLayout layout = new GlyphLayout();
    private final MazeWorld world = new MazeWorld();

    public SandboxScreen(MazeGame game) {
        this.game = game;
        viewport = new FitViewport(MazeGame.VIRTUAL_WIDTH, MazeGame.VIRTUAL_HEIGHT, camera);
        FontUtil.scaleTo(hudFont, 16f);
        FontUtil.scaleTo(messageFont, 32f);
        FontUtil.scaleTo(bigMessageFont, 64f);
        FontUtil.scaleTo(promptFont, 24f);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        float tiltX = Gdx.input.getAccelerometerX();
        float tiltY = Gdx.input.getAccelerometerY();
        world.update(delta, tiltX, tiltY);

        if (Gdx.input.justTouched()) {
            if (world.getState() == MazeWorld.State.PLAYING) {
                world.resetBallOnly();
            } else if (world.getState() == MazeWorld.State.WON) {
                world.resetGame();
            }
        }

        camera.update();
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        // Play field background, below the HUD strip.
        shapes.setColor(FIELD_BACKGROUND);
        shapes.rect(0, 0, MazeWorld.PLAYFIELD_WIDTH_PX, MazeWorld.PLAYFIELD_HEIGHT_PX);

        shapes.setColor(DARK_GREY);
        for (float[] wall : MazeWorld.WALL_RECTS_PX) {
            shapes.rect(wall[0], wall[1], wall[2], wall[3]);
        }

        shapes.setColor(Color.BLACK);
        for (float[] hole : MazeWorld.HOLE_CENTERS_PX) {
            shapes.circle(hole[0], hole[1], MazeWorld.HOLE_RADIUS_PX, 32);
        }

        shapes.setColor(Color.YELLOW);
        shapes.circle(MazeWorld.GOAL_X_PX, MazeWorld.GOAL_Y_PX, MazeWorld.GOAL_RADIUS_PX, 32);

        if (world.isBallAlive()) {
            Vector2 ball = world.getBallPositionPx();
            shapes.setColor(Color.WHITE);
            shapes.circle(ball.x, ball.y, MazeWorld.BALL_RADIUS_PX, 24);
        }

        // HUD strip, above the play field.
        shapes.setColor(DARK_GREY);
        shapes.rect(0, MazeWorld.PLAYFIELD_HEIGHT_PX, MazeGame.VIRTUAL_WIDTH, MazeGame.HUD_HEIGHT_PX);
        shapes.end();

        batch.setProjectionMatrix(camera.combined);
        batch.begin();

        float hudBaselineY = MazeWorld.PLAYFIELD_HEIGHT_PX + (MazeGame.HUD_HEIGHT_PX - hudFont.getCapHeight()) / 2f;
        hudFont.setColor(Color.WHITE);
        layout.setText(hudFont, String.format("TILT: %.1f, %.1f", tiltX, tiltY));
        hudFont.draw(batch, layout, HUD_MARGIN_PX, hudBaselineY + hudFont.getCapHeight());

        hudFont.setColor(LIGHT_GREY);
        layout.setText(hudFont, "TAP TO RESET");
        hudFont.draw(batch, layout, MazeGame.VIRTUAL_WIDTH - HUD_MARGIN_PX - layout.width, hudBaselineY + hudFont.getCapHeight());

        float fieldCenterX = MazeWorld.PLAYFIELD_WIDTH_PX / 2f;
        float fieldCenterY = MazeWorld.PLAYFIELD_HEIGHT_PX / 2f;
        if (world.getState() == MazeWorld.State.FELL_IN) {
            messageFont.setColor(Color.WHITE);
            FontUtil.drawCentered(batch, messageFont, layout, "FELL IN", fieldCenterX, fieldCenterY);
        } else if (world.getState() == MazeWorld.State.WON) {
            bigMessageFont.setColor(Color.WHITE);
            FontUtil.drawCentered(batch, bigMessageFont, layout, "YOU WIN", fieldCenterX, fieldCenterY);
            promptFont.setColor(Color.WHITE);
            FontUtil.drawCentered(batch, promptFont, layout, "TAP TO PLAY AGAIN", fieldCenterX, fieldCenterY - 60f);
        }
        batch.end();
    }

    @Override
    public void dispose() {
        shapes.dispose();
        batch.dispose();
        hudFont.dispose();
        messageFont.dispose();
        bigMessageFont.dispose();
        promptFont.dispose();
        world.dispose();
    }
}
