package dev.astravex;

import dev.astravex.feature.Accessories;
import dev.astravex.feature.Collections;
import dev.astravex.feature.CraftPlanner;
import dev.astravex.feature.GhostRuns;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.MoneyCoach;
import dev.astravex.feature.Museum;
import dev.astravex.feature.Skills;
import dev.astravex.feature.SlotLocks;
import dev.astravex.feature.Trades;
import dev.astravex.game.Catalog;
import dev.astravex.game.JsonFile;
import dev.astravex.game.Market;
import dev.astravex.game.SkyBlock;
import dev.astravex.game.Tables;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Holds all parts of the mod and loads and saves what they remember. */
public final class Astravex {
	public static final Logger LOGGER = LoggerFactory.getLogger("Astravex");

	public final Catalog catalog;
	public final Market market;
	public final CraftPlanner planner;
	public final Tables tables;
	public final Accessories accessories;
	public final SkyBlock skyBlock = new SkyBlock();
	public final GhostRuns ghosts = new GhostRuns();
	public final SharedData shared;
	private final Path folder;
	private final JsonFile<SharedData> sharedFile;
	private String profileName;
	private ProfileData profile = new ProfileData();
	private ItemIndex index;
	private MoneyCoach coach;
	private Trades trades;
	private SlotLocks locks;
	private SlotLocks riftLocks;
	private Collections collections;
	private Skills skills;
	private Museum museum;
	private boolean dirty;

	Astravex(Catalog catalog, Market market, Map<String, List<CraftPlanner.Recipe>> recipes, Tables tables, Path folder) throws IOException {
		this.tables = tables;
		this.accessories = new Accessories(tables);
		this.catalog = catalog;
		this.market = market;
		this.planner = new CraftPlanner(recipes, market);
		this.folder = folder;
		sharedFile = new JsonFile<>(folder.resolve("shared.json"), SharedData.class);
		SharedData loaded = sharedFile.read(d -> d.settings != null && d.alerts != null && d.courses != null && d.labA != null && d.labB != null);
		shared = loaded == null ? new SharedData() : loaded;
		use(new ProfileData());
	}

	private void use(ProfileData data) {
		profile = data;
		index = new ItemIndex(data.places);
		coach = new MoneyCoach(data.sessions);
		trades = new Trades(data.lots, data.sales);
		locks = new SlotLocks(data.slots);
		riftLocks = new SlotLocks(data.riftSlots);
		collections = new Collections(tables, data.collections);
		skills = new Skills(tables, data.skills, data.skillGoals);
		museum = new Museum(tables, data.museum);
	}

	private JsonFile<ProfileData> file(String name) {
		return new JsonFile<>(folder.resolve(name + ".json"), ProfileData.class);
	}

	/** Items, trades and setups belong to one profile, so everything is swapped when the player changes it. */
	void selectProfile(String name) {
		if (name.isEmpty() || name.equals(profileName)) return;
		save();
		try {
			ProfileData data = file(name).read(d -> d.places != null && d.setups != null && d.lots != null && d.sales != null && d.sessions != null);
			use(data == null ? new ProfileData() : data);
			profileName = name;
		} catch (IOException e) {
			LOGGER.error("Could not load the profile {}", name, e);
		}
	}

	public ProfileData profile() {
		return profile;
	}

	public boolean hasProfile() {
		return profileName != null;
	}

	public ItemIndex index() {
		return index;
	}

	public MoneyCoach coach() {
		return coach;
	}

	public Trades trades() {
		return trades;
	}

	public Collections collections() {
		return collections;
	}

	public Skills skills() {
		return skills;
	}

	public Museum museum() {
		return museum;
	}

	/** The locked slots of the inventory the player has right now. */
	public SlotLocks locks() {
		return skyBlock.area().equals("The Rift") ? riftLocks : locks;
	}

	public Settings settings() {
		return shared.settings;
	}

	/** Everything is written together, at most every half minute and when leaving. */
	public void changed() {
		dirty = true;
	}

	public void save() {
		if (!dirty) return;
		dirty = false;
		try {
			sharedFile.write(shared);
			if (profileName != null) file(profileName).write(profile);
		} catch (IOException e) {
			LOGGER.error("Could not save", e);
		}
	}
}
