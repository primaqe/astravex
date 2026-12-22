package dev.astravex;

public final class Settings {
	public boolean livePrices = true;
	public boolean readyCheck = true;
	public boolean moneyHud = true;
	public boolean chests = true;
	public boolean ghosts = true;
	public boolean sounds = true;
	public boolean updates = true;
	public Style style = new Style();
	/** How large the own player is drawn, 1 is normal. */
	public float sizeX = 1;
	public float sizeY = 1;
	public float sizeZ = 1;
	/** Place of the information on the screen, 0 to 1. */
	public double hudX = 0.01;
	public double hudY = 0.3;
}
