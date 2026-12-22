package dev.astravex.ui;

record Area(int x, int y, int width, int height) {
	int right() {
		return x + width;
	}

	int bottom() {
		return y + height;
	}

	boolean contains(double px, double py) {
		return px >= x && px < right() && py >= y && py < bottom();
	}

	Area inset(int margin) {
		return new Area(x + margin, y + margin, width - margin * 2, height - margin * 2);
	}
}
