package dev.astravex;

import dev.astravex.feature.Alerts;
import dev.astravex.feature.GearLab;
import dev.astravex.feature.GhostRuns;

import java.util.ArrayList;
import java.util.List;

/** Settings and everything that doesn't belong to a single profile. */
public final class SharedData {
	public Settings settings = new Settings();
	public List<Alerts.Alert> alerts = new ArrayList<>();
	public List<GhostRuns.Course> courses = new ArrayList<>();
	public GearLab.Trial labA = new GearLab.Trial();
	public GearLab.Trial labB = new GearLab.Trial();
	public double bestHit;
}
