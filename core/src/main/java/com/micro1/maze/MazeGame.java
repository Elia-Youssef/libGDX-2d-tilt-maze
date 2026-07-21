package com.micro1.maze;

import com.badlogic.gdx.Game;

/** Top-level Game: launches straight into the title screen. */
public class MazeGame extends Game {
    public static final int VIRTUAL_WIDTH = MazeWorld.PLAYFIELD_WIDTH_PX;
    public static final int HUD_HEIGHT_PX = 40;
    public static final int VIRTUAL_HEIGHT = MazeWorld.PLAYFIELD_HEIGHT_PX + HUD_HEIGHT_PX;

    @Override
    public void create() {
        setScreen(new TitleScreen(this));
    }
}
