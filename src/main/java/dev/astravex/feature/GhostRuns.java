package dev.astravex.feature;

import java.util.ArrayList;
import java.util.List;

/** Times a route from its start to its finish and keeps the best run to race against. */
public final class GhostRuns {
	public static final double RADIUS = 1.8;
	private static final long LONGEST_MS = 30 * 60_000;

	/** Where the player was, in milliseconds since the start. */
	public record Sample(int time, float x, float y, float z, float yaw) {
		double distance(double px, double py, double pz) {
			return Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
		}
	}

	public static final class Course {
		public String name;
		public String area;
		public double[] start;
		/** null until the player has set it */
		public double[] finish;
		public List<Sample> best = new ArrayList<>();
		public int runs;

		public int bestTime() {
			return best.isEmpty() ? -1 : best.getLast().time;
		}
	}

	/** @param previous the best time before, or -1 */
	public record Result(Course course, int time, int previous) {
		public boolean record() {
			return previous < 0 || time < previous;
		}
	}

	private Course armed;
	private Course running;
	private long startTime;
	private List<Sample> samples = new ArrayList<>();
	private int nearest;

	private static boolean near(double[] point, double x, double y, double z) {
		double dx = x - point[0];
		double dy = y - point[1];
		double dz = z - point[2];
		return dx * dx + dz * dz <= RADIUS * RADIUS && Math.abs(dy) < 2.5;
	}

	/** Call every tick. @return the result when a run ends, else null */
	public Result tick(List<Course> courses, String area, double x, double y, double z, float yaw, long now) {
		for (Course course : courses) {
			if (course.finish == null || !course.area.equals(area) || !near(course.start, x, y, z)) continue;
			// Standing at the start always means: from the beginning. On a round trip the finish may be right here, so only once there was a run.
			if (running == course && near(course.finish, x, y, z) && farthest() > RADIUS * 3) break;
			armed = course;
			running = null;
			return null;
		}
		if (armed != null) {
			running = armed;
			armed = null;
			startTime = now;
			samples = new ArrayList<>();
			nearest = 0;
		}
		if (running == null) return null;
		int time = (int) (now - startTime);
		if (time > LONGEST_MS || !courses.contains(running) || !running.area.equals(area)) {
			running = null;
			return null;
		}
		samples.add(new Sample(time, (float) x, (float) y, (float) z, yaw));
		if (!near(running.finish, x, y, z) || farthest() <= RADIUS * 3 && near(running.start, running.finish[0], running.finish[1], running.finish[2])) return null;
		Result result = new Result(running, time, running.bestTime());
		running.runs++;
		if (result.record()) running.best = samples;
		running = null;
		return result;
	}

	private double farthest() {
		double farthest = 0;
		for (Sample sample : samples) farthest = Math.max(farthest, sample.distance(running.start[0], running.start[1], running.start[2]));
		return farthest;
	}

	public void cancel() {
		armed = null;
		running = null;
	}

	public Course running() {
		return running;
	}

	public Course armed() {
		return armed;
	}

	public long elapsed(long now) {
		return now - startTime;
	}

	/** The ghost's place between two samples, or null once it has finished. */
	public Sample ghost(long now) {
		if (running == null || running.best.isEmpty()) return null;
		double time = now - startTime;
		List<Sample> best = running.best;
		if (time > best.getLast().time) return null;
		int low = 0;
		int high = best.size() - 1;
		while (low < high) {
			int middle = (low + high) / 2;
			if (best.get(middle).time < time) low = middle + 1;
			else high = middle;
		}
		Sample b = best.get(low);
		Sample a = best.get(Math.max(0, low - 1));
		float t = b.time == a.time ? 1 : (float) ((time - a.time) / (b.time - a.time));
		float turn = ((b.yaw - a.yaw) % 360 + 540) % 360 - 180;
		return new Sample((int) time, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, a.yaw + turn * t);
	}

	/** Milliseconds behind (positive) or ahead of the best run at the spot the player is at now; NaN without one. */
	public double gap(double x, double y, double z, long now) {
		if (running == null || running.best.isEmpty()) return Double.NaN;
		List<Sample> best = running.best;
		// Look only a little ahead, so that a route crossing itself doesn't jump forward.
		double closest = Double.MAX_VALUE;
		int from = nearest;
		for (int i = from; i < Math.min(best.size(), from + 100); i++) {
			double distance = best.get(i).distance(x, y, z);
			if (distance < closest) {
				closest = distance;
				nearest = i;
			}
		}
		return now - startTime - best.get(nearest).time;
	}
}
