package com.micro1.maze;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.CircleShape;
import com.badlogic.gdx.physics.box2d.FixtureDef;
import com.badlogic.gdx.physics.box2d.PolygonShape;
import com.badlogic.gdx.physics.box2d.World;

/**
 * GL-free Box2D simulation for the tilt maze: static boundary + interior walls, a dynamic ball
 * body, death-hole and goal proximity checks (both are pure distance checks, not Box2D bodies,
 * per the spec), and the PLAYING / FELL_IN / WON state machine. All positions are exposed in
 * pixels; Box2D itself works in meters via {@link #PIXELS_PER_METER}.
 */
public class MazeWorld {

    public static final float PIXELS_PER_METER = 32f;
    public static final float SENSITIVITY = 12f;

    public static final int PLAYFIELD_WIDTH_PX = 800;
    public static final int PLAYFIELD_HEIGHT_PX = 440;
    public static final int WALL_THICKNESS_PX = 16;
    public static final float BALL_RADIUS_PX = 10f;
    public static final float HOLE_RADIUS_PX = 16f;
    public static final float GOAL_RADIUS_PX = 16f;
    public static final float FELL_IN_DURATION = 1.5f;
    private static final float MAX_STEP_DELTA = 1f / 30f;

    public static final float START_X_PX = 60f;
    public static final float START_Y_PX = 390f;
    public static final float GOAL_X_PX = 704f;
    public static final float GOAL_Y_PX = 52f;

    // Bottom-left x, y, width, height in pixels. The first 4 rows are the outer boundary; the
    // rest are the >=6 required interior wall segments (a 4-band vertical snake plus 3 short
    // obstacle nubs), all static Box2D bodies.
    public static final float[][] WALL_RECTS_PX = {
        {0, 0, 800, 16},
        {0, 424, 800, 16},
        {0, 0, 16, 440},
        {784, 0, 16, 440},
        {16, 340, 634, 8},
        {150, 256, 634, 8},
        {16, 172, 634, 8},
        {150, 88, 634, 8},
        {350, 380, 80, 8},
        {300, 204, 80, 8},
        {450, 125, 80, 8},
    };

    // Center x, y in pixels. At least 3 required; 4 supplied for margin.
    public static final float[][] HOLE_CENTERS_PX = {
        {560, 365},
        {400, 300},
        {550, 220},
        {300, 140},
    };

    public enum State { PLAYING, FELL_IN, WON }

    private final World world;
    private final Vector2 gravity = new Vector2();
    private final Vector2 ballPositionPx = new Vector2(START_X_PX, START_Y_PX);
    private Body ballBody;
    private State state = State.PLAYING;
    private float fellInTimer;

    public MazeWorld() {
        world = new World(new Vector2(0, 0), true);
        buildWalls();
        spawnBall();
    }

    private void buildWalls() {
        BodyDef wallDef = new BodyDef();
        wallDef.type = BodyDef.BodyType.StaticBody;
        for (float[] rect : WALL_RECTS_PX) {
            float x = rect[0], y = rect[1], w = rect[2], h = rect[3];
            wallDef.position.set((x + w / 2f) / PIXELS_PER_METER, (y + h / 2f) / PIXELS_PER_METER);
            Body body = world.createBody(wallDef);
            PolygonShape shape = new PolygonShape();
            shape.setAsBox((w / 2f) / PIXELS_PER_METER, (h / 2f) / PIXELS_PER_METER);
            body.createFixture(shape, 0f);
            shape.dispose();
        }
    }

    private void spawnBall() {
        if (ballBody != null) {
            world.destroyBody(ballBody);
        }
        BodyDef def = new BodyDef();
        def.type = BodyDef.BodyType.DynamicBody;
        def.position.set(START_X_PX / PIXELS_PER_METER, START_Y_PX / PIXELS_PER_METER);
        def.bullet = true;
        // A sleeping body ignores a subsequent world.setGravity() until something else wakes it,
        // so a ball at rest when tilt briefly reads ~0 would stop responding to later tilts.
        def.allowSleep = false;
        ballBody = world.createBody(def);

        CircleShape shape = new CircleShape();
        shape.setRadius(BALL_RADIUS_PX / PIXELS_PER_METER);
        FixtureDef fixture = new FixtureDef();
        fixture.shape = shape;
        fixture.density = 1.0f;
        fixture.friction = 0.3f;
        fixture.restitution = 0.2f;
        ballBody.createFixture(fixture);
        shape.dispose();

        ballPositionPx.set(START_X_PX, START_Y_PX);
    }

    public void update(float delta, float tiltX, float tiltY) {
        if (state == State.WON) {
            return;
        }
        if (state == State.FELL_IN) {
            fellInTimer -= delta;
            if (fellInTimer <= 0f) {
                spawnBall();
                state = State.PLAYING;
            }
            return;
        }

        float prevX = ballPositionPx.x;
        float prevY = ballPositionPx.y;

        gravity.set(tiltX * SENSITIVITY, tiltY * SENSITIVITY);
        world.setGravity(gravity);
        // Clamped so a frame hitch (e.g. the first frame after screen construction) cannot hand
        // Box2D an oversized step; the hazard/goal check below is swept anyway, but an
        // oversized step also degrades the solver itself.
        world.step(Math.min(delta, MAX_STEP_DELTA), 6, 2);

        Vector2 posMeters = ballBody.getPosition();
        ballPositionPx.set(posMeters.x * PIXELS_PER_METER, posMeters.y * PIXELS_PER_METER);

        // Swept check: a fast ball can cross a hole/goal's trigger disk entirely within one step,
        // landing outside it on both sides, so test the segment travelled this frame rather than
        // just the post-step point.
        for (float[] hole : HOLE_CENTERS_PX) {
            if (distancePointToSegment(hole[0], hole[1], prevX, prevY, ballPositionPx.x, ballPositionPx.y) <= HOLE_RADIUS_PX) {
                world.destroyBody(ballBody);
                ballBody = null;
                state = State.FELL_IN;
                fellInTimer = FELL_IN_DURATION;
                return;
            }
        }

        if (distancePointToSegment(GOAL_X_PX, GOAL_Y_PX, prevX, prevY, ballPositionPx.x, ballPositionPx.y) <= GOAL_RADIUS_PX) {
            state = State.WON;
        }
    }

    private static float distancePointToSegment(float px, float py, float ax, float ay, float bx, float by) {
        float abx = bx - ax;
        float aby = by - ay;
        float abLenSq = abx * abx + aby * aby;
        float t = abLenSq > 0f ? ((px - ax) * abx + (py - ay) * aby) / abLenSq : 0f;
        t = Math.max(0f, Math.min(1f, t));
        float closestX = ax + t * abx;
        float closestY = ay + t * aby;
        float dx = px - closestX;
        float dy = py - closestY;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Manual tap-to-reset during active gameplay only; a no-op during FELL_IN or WON. */
    public void resetBallOnly() {
        if (state == State.PLAYING) {
            spawnBall();
        }
    }

    /** Full reset for TAP TO PLAY AGAIN after a win: fresh ball, simulation restarts. */
    public void resetGame() {
        spawnBall();
        state = State.PLAYING;
        fellInTimer = 0f;
    }

    public boolean isBallAlive() {
        return ballBody != null;
    }

    /** Test-only: teleports the live ball so hazard/goal/gravity checks can be verified deterministically. */
    void setBallPositionForTest(float xPx, float yPx) {
        if (ballBody != null) {
            ballBody.setTransform(xPx / PIXELS_PER_METER, yPx / PIXELS_PER_METER, 0f);
            ballBody.setLinearVelocity(0f, 0f);
            ballPositionPx.set(xPx, yPx);
        }
    }

    /** Test-only: exposes the live Box2D world gravity to verify the tilt*sensitivity mapping. */
    Vector2 getGravityForTest() {
        return world.getGravity();
    }

    /** Test-only: sets the ball's velocity directly to verify the swept hazard/goal check. */
    void setBallVelocityForTest(float vxMps, float vyMps) {
        if (ballBody != null) {
            ballBody.setLinearVelocity(vxMps, vyMps);
        }
    }

    public Vector2 getBallPositionPx() {
        return ballPositionPx;
    }

    public State getState() {
        return state;
    }

    public void dispose() {
        world.dispose();
    }
}
