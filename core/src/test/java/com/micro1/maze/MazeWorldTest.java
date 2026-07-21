package com.micro1.maze;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.headless.HeadlessApplication;
import com.badlogic.gdx.backends.headless.HeadlessApplicationConfiguration;
import com.badlogic.gdx.math.Vector2;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless logic tests for {@link MazeWorld}: the tilt-to-gravity mapping, the death-hole and
 * goal proximity checks, the FELL_IN timer, the reset gating rules, and a grid-based reachability
 * proof that the hand-crafted labyrinth is navigable from start to goal without entering any
 * death hole's trigger radius.
 *
 * <p>A {@link HeadlessApplication} is bootstrapped once so libGDX's native libraries (gdx +
 * gdx-box2d) are loaded before any {@link MazeWorld} touches Box2D; without a running
 * Application, BufferUtils/Box2D natives are never loaded and every World call throws
 * UnsatisfiedLinkError.
 */
class MazeWorldTest {

    @BeforeAll
    static void bootstrapHeadlessGdx() {
        HeadlessApplicationConfiguration config = new HeadlessApplicationConfiguration();
        config.updatesPerSecond = -1;
        new HeadlessApplication(new ApplicationAdapter() {
        }, config);
    }

    @AfterAll
    static void shutdownHeadlessGdx() {
        Gdx.app.exit();
    }

    @Test
    void gravityIsTiltTimesSensitivity() {
        MazeWorld world = new MazeWorld();
        world.update(1f / 60f, -0.7f, 0.3f);
        Vector2 gravity = world.getGravityForTest();
        assertEquals(-0.7f * MazeWorld.SENSITIVITY, gravity.x, 1e-4f);
        assertEquals(0.3f * MazeWorld.SENSITIVITY, gravity.y, 1e-4f);
        world.dispose();
    }

    @Test
    void ballStaysResponsiveAfterRestingAtZeroTilt() {
        // Regression: a Box2D body can auto-sleep after sitting still; a sleeping body ignores a
        // later world.setGravity() until something else wakes it, so a ball at rest when the
        // device reads level would otherwise stop responding to the next real tilt.
        MazeWorld world = new MazeWorld();
        for (int i = 0; i < 300; i++) {
            world.update(1f / 60f, 0f, 0f); // ~5s at rest, long enough to fall asleep
        }
        Vector2 beforeTilt = new Vector2(world.getBallPositionPx());

        for (int i = 0; i < 30; i++) {
            world.update(1f / 60f, 5f, 0f); // ~0.5s of a real tilt
        }

        assertTrue(world.getBallPositionPx().x > beforeTilt.x + 1f,
            "ball did not move after tilting; it may still be asleep");
        world.dispose();
    }

    @Test
    void fastBallCannotTunnelPastAHoleBetweenPhysicsSteps() {
        // Regression: a single post-step point check can miss a hole/goal entirely if the ball
        // crosses it within one frame. Placing the ball well before hole[0] on the same line and
        // giving it an extreme velocity crosses the hole in one step; the swept check (segment
        // from the pre-step to the post-step position) must still catch it.
        MazeWorld world = new MazeWorld();
        float[] hole = MazeWorld.HOLE_CENTERS_PX[0];
        world.setBallPositionForTest(hole[0] - 20f, hole[1]);
        world.setBallVelocityForTest(5000f, 0f);

        world.update(1f / 30f, 0f, 0f);

        assertEquals(MazeWorld.State.FELL_IN, world.getState());
        assertFalse(world.isBallAlive());
        world.dispose();
    }

    @Test
    void ballSpawnsAliveAtStartOnConstruction() {
        MazeWorld world = new MazeWorld();
        assertTrue(world.isBallAlive());
        assertEquals(MazeWorld.START_X_PX, world.getBallPositionPx().x, 0.01f);
        assertEquals(MazeWorld.START_Y_PX, world.getBallPositionPx().y, 0.01f);
        assertEquals(MazeWorld.State.PLAYING, world.getState());
        world.dispose();
    }

    @Test
    void fallingWithinHoleRadiusKillsTheBallAndStartsTheTimer() {
        MazeWorld world = new MazeWorld();
        float[] hole = MazeWorld.HOLE_CENTERS_PX[0];
        world.setBallPositionForTest(hole[0], hole[1]);

        world.update(1f / 60f, 0f, 0f);

        assertEquals(MazeWorld.State.FELL_IN, world.getState());
        assertFalse(world.isBallAlive());
        world.dispose();
    }

    @Test
    void fellInRespawnsAtStartAfterExactlyOnePointFiveSeconds() {
        MazeWorld world = new MazeWorld();
        float[] hole = MazeWorld.HOLE_CENTERS_PX[0];
        world.setBallPositionForTest(hole[0], hole[1]);
        world.update(1f / 60f, 0f, 0f);
        assertEquals(MazeWorld.State.FELL_IN, world.getState());

        // Just under the 1.5s window: still dead.
        world.update(1.49f, 0f, 0f);
        assertEquals(MazeWorld.State.FELL_IN, world.getState());
        assertFalse(world.isBallAlive());

        // Crossing the window: respawns at the start area.
        world.update(0.02f, 0f, 0f);
        assertEquals(MazeWorld.State.PLAYING, world.getState());
        assertTrue(world.isBallAlive());
        assertEquals(MazeWorld.START_X_PX, world.getBallPositionPx().x, 0.01f);
        assertEquals(MazeWorld.START_Y_PX, world.getBallPositionPx().y, 0.01f);
        world.dispose();
    }

    @Test
    void manualResetIsIgnoredWhileFellIn() {
        MazeWorld world = new MazeWorld();
        float[] hole = MazeWorld.HOLE_CENTERS_PX[0];
        world.setBallPositionForTest(hole[0], hole[1]);
        world.update(1f / 60f, 0f, 0f);
        assertEquals(MazeWorld.State.FELL_IN, world.getState());

        world.resetBallOnly();

        assertEquals(MazeWorld.State.FELL_IN, world.getState());
        assertFalse(world.isBallAlive());
        world.dispose();
    }

    @Test
    void manualResetRespawnsBallDuringActiveGameplay() {
        MazeWorld world = new MazeWorld();
        world.setBallPositionForTest(400f, 400f); // open band1 area, clear of every wall/hole
        world.update(1f / 60f, 0f, 0f);
        assertEquals(MazeWorld.State.PLAYING, world.getState());

        world.resetBallOnly();

        assertEquals(MazeWorld.State.PLAYING, world.getState());
        assertTrue(world.isBallAlive());
        assertEquals(MazeWorld.START_X_PX, world.getBallPositionPx().x, 0.01f);
        assertEquals(MazeWorld.START_Y_PX, world.getBallPositionPx().y, 0.01f);
        world.dispose();
    }

    @Test
    void reachingGoalRadiusTriggersWinAndFreezesPhysics() {
        MazeWorld world = new MazeWorld();
        world.setBallPositionForTest(MazeWorld.GOAL_X_PX, MazeWorld.GOAL_Y_PX);

        world.update(1f / 60f, 0f, 0f);
        assertEquals(MazeWorld.State.WON, world.getState());

        Vector2 posAtWin = new Vector2(world.getBallPositionPx());
        world.update(1f / 60f, 10f, 10f); // strong tilt must not move a frozen ball
        assertEquals(posAtWin, world.getBallPositionPx());
        world.dispose();
    }

    @Test
    void playAgainFullyResetsAfterAWin() {
        MazeWorld world = new MazeWorld();
        world.setBallPositionForTest(MazeWorld.GOAL_X_PX, MazeWorld.GOAL_Y_PX);
        world.update(1f / 60f, 0f, 0f);
        assertEquals(MazeWorld.State.WON, world.getState());

        world.resetGame();

        assertEquals(MazeWorld.State.PLAYING, world.getState());
        assertTrue(world.isBallAlive());
        assertEquals(MazeWorld.START_X_PX, world.getBallPositionPx().x, 0.01f);
        assertEquals(MazeWorld.START_Y_PX, world.getBallPositionPx().y, 0.01f);
        world.dispose();
    }

    @Test
    void labyrinthHasAtLeastSixInteriorWallsAndThreeDeathHoles() {
        int boundaryWalls = 4;
        assertTrue(MazeWorld.WALL_RECTS_PX.length - boundaryWalls >= 6,
            "expected >=6 interior wall segments");
        assertTrue(MazeWorld.HOLE_CENTERS_PX.length >= 3, "expected >=3 death holes");
    }

    /**
     * Proves a safe route exists from the start area to the goal: a fine grid flood fill where
     * walls are dilated by the ball's physical radius (its center cannot get closer to a wall
     * than that) and every death hole's exact 16px trigger disk is forbidden, matching the
     * spec's literal "ball center within 16px of a hole center" rule.
     */
    @Test
    void labyrinthIsSolvableWithoutEnteringAnyDeathHole() {
        float cellPx = 2f;
        int cols = (int) (MazeWorld.PLAYFIELD_WIDTH_PX / cellPx);
        int rows = (int) (MazeWorld.PLAYFIELD_HEIGHT_PX / cellPx);

        boolean[][] blocked = new boolean[cols][rows];
        for (int cx = 0; cx < cols; cx++) {
            for (int cy = 0; cy < rows; cy++) {
                float px = (cx + 0.5f) * cellPx;
                float py = (cy + 0.5f) * cellPx;
                blocked[cx][cy] = isBlocked(px, py);
            }
        }

        int startCol = (int) (MazeWorld.START_X_PX / cellPx);
        int startRow = (int) (MazeWorld.START_Y_PX / cellPx);
        int goalCol = (int) (MazeWorld.GOAL_X_PX / cellPx);
        int goalRow = (int) (MazeWorld.GOAL_Y_PX / cellPx);

        assertFalse(blocked[startCol][startRow], "start cell must be open");
        assertFalse(blocked[goalCol][goalRow], "goal cell must be open");

        boolean[][] visited = new boolean[cols][rows];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        queue.add(new int[]{startCol, startRow});
        visited[startCol][startRow] = true;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        boolean reached = false;

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == goalCol && cur[1] == goalRow) {
                reached = true;
                break;
            }
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue;
                if (visited[nx][ny] || blocked[nx][ny]) continue;
                visited[nx][ny] = true;
                queue.add(new int[]{nx, ny});
            }
        }

        assertTrue(reached, "no safe path found from start to goal avoiding walls and death holes");
    }

    private static boolean isBlocked(float px, float py) {
        if (px < 0 || py < 0 || px > MazeWorld.PLAYFIELD_WIDTH_PX || py > MazeWorld.PLAYFIELD_HEIGHT_PX) {
            return true;
        }
        float r = MazeWorld.BALL_RADIUS_PX;
        for (float[] wall : MazeWorld.WALL_RECTS_PX) {
            float minX = wall[0] - r;
            float minY = wall[1] - r;
            float maxX = wall[0] + wall[2] + r;
            float maxY = wall[1] + wall[3] + r;
            if (px >= minX && px <= maxX && py >= minY && py <= maxY) {
                return true;
            }
        }
        for (float[] hole : MazeWorld.HOLE_CENTERS_PX) {
            float dx = px - hole[0];
            float dy = py - hole[1];
            if (Math.sqrt(dx * dx + dy * dy) <= MazeWorld.HOLE_RADIUS_PX) {
                return true;
            }
        }
        return false;
    }
}
