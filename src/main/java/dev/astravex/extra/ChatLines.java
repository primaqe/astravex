package dev.astravex.extra;

/** The game's chat can tell which message the mouse points at. */
public interface ChatLines {
	/** @return the message without colors, or null */
	String astravex$message(double x, double y);
}
