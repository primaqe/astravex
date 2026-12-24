package dev.astravex.extra;

/** Carries the pet's size from the entity to where it is drawn. */
public interface SizedPet {
	float astravex$size();

	void astravex$size(float size);

	/** Whether only what it wears is to be seen, not the outline of its body. */
	boolean astravex$headOnly();

	void astravex$headOnly(boolean headOnly);
}
