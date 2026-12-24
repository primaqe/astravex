package dev.astravex;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/** Everything on the Customize page. Each group has its own switch; colors are 0xRRGGBB. */
public final class Style {
	/** Where the player wants something on the screen: 0 to 1 of the free space, -1 for its natural place. */
	public static final class Spot {
		public double x = -1;
		public double y = -1;
		public float size = 1;
	}

	/** What is drawn on one kind of thing. */
	public static final class Group {
		public boolean on;
		/** 0 nothing, 1 a box in the world, 2 a frame on the screen. */
		public int shape = 1;
		public int color;
		public float opacity = 1;
		public float fill = 0.12f;
		public float width = 2;
		public float range = 48;
		public boolean names;
		public boolean health;
		public boolean distance;
		public boolean tracers;

		public Group() {
			this(0xFFFFFF);
		}

		Group(int color) {
			this.color = color;
		}
	}

	/** One kind of ore. */
	public static final class Ore {
		public boolean on = true;
		public int color;
	}

	/** The overlay in the world. The maps lead from an id or a part of a name to a color. */
	public static final class Boxes {
		public boolean on = true;
		/** Only has an effect in the player's own world. */
		public boolean through = true;
		/** SkyBlock's characters are players for the game. */
		public boolean npcs;
		/** Switches for the ticked mobs and names, and the ticked blocks. */
		public boolean chosenMobs = true;
		public boolean chosenBlocks = true;
		public Group players = new Group(0x6BB5FF);
		public Group hostile = new Group(0xFF6B6B);
		public Group passive = new Group(0x7DFF8A);
		public Group items = new Group(0xFFF06B);
		public Group blocks = new Group(0x5EEAD4);
		public Map<String, Ore> ores = new LinkedHashMap<>();
		public Map<String, Integer> entities = new LinkedHashMap<>();
		public Map<String, Integer> names = new LinkedHashMap<>();
		public Map<String, Integer> picked = new LinkedHashMap<>();
	}

	/** Which helpers appear by themselves where they are of use. */
	public static final class Helpers {
		public boolean on = true;
		public boolean accessories = true;
		public boolean museum = true;
		public boolean bestiary = true;
		public boolean collections = true;
		public boolean skills = true;
		public boolean orders = true;
		public boolean shopping = true;
		public boolean storage = true;
		public boolean forge = true;
		/** Also as a card while standing at the right place. */
		public boolean world = true;
		public float lines = 8;
	}

	public static final class Theme {
		public boolean on = true;
		public int preset;
		public int color = 0xA05CFF;
		public int background;
		public float panels = 0.77f;
	}

	/** Offsets in blocks, turns in degrees. */
	public static final class HandPlace {
		public float x;
		public float y;
		public float z;
		public float turnX;
		public float turnY;
		public float turnZ;
		public float size = 1;

		public HandPlace copy() {
			HandPlace copy = new HandPlace();
			copy.x = x;
			copy.y = y;
			copy.z = z;
			copy.turnX = turnX;
			copy.turnY = turnY;
			copy.turnZ = turnZ;
			copy.size = size;
			return copy;
		}
	}

	public static final class Hand {
		public boolean on = true;
		public HandPlace all = new HandPlace();
		/** By item, for weapons with a place of their own. */
		public Map<String, HandPlace> own = new HashMap<>();
	}

	public static final class Swing {
		public boolean on = true;
		public float speed = 1;
		public int kind;
		public boolean steady = true;
	}

	/** null and -1 keep the original. */
	public static final class Skin {
		public String name;
		public String item;
		public int color = -1;
	}

	public static final class Skins {
		public boolean on = true;
		public Map<String, Skin> items = new HashMap<>();
	}

	public static final class Trail {
		public boolean on;
		public int kind;
		public int color = 0x7FEBDC;
		public boolean rainbow;
		public float size = 0.8f;
	}

	public static final class Pet {
		public boolean on = true;
		public boolean hide;
		public boolean glow;
		public float size = 1;
	}

	public static final class View {
		public boolean on = true;
		public boolean follow = true;
		public float distance = 1;
	}

	public static final class Board {
		public boolean on = true;
		public boolean tab = true;
		public boolean date = true;
		public boolean time = true;
		public boolean place = true;
		public boolean coins = true;
		public boolean bits = true;
		public boolean website;
		/** Words that hide a line, separated by commas. */
		public String hidden = "";
	}

	public static final class Tooltips {
		public boolean on = true;
		public boolean price = true;
		public boolean craft = true;
		public boolean upgrades = true;
		public boolean scroll = true;
		/** Everything an item lacks while Shift is held. */
		public boolean missing = true;
		public boolean hint = true;
	}

	public record Shortcut(String name, String command) {
	}

	public static final class Wheel {
		public boolean on = true;
		public List<Shortcut> entries = new ArrayList<>(List.of(new Shortcut("Hub", "hub"), new Shortcut("Bazaar", "bz"), new Shortcut("Dungeon Hub", "warp dungeon_hub"),
				new Shortcut("Auctions", "ah"), new Shortcut("Garden", "warp garden"), new Shortcut("Storage", "storage"), new Shortcut("Island", "is"), new Shortcut("Wardrobe", "wardrobe")));
	}

	public static final class Damage {
		public boolean on = true;
		public boolean shorten = true;
		public int normal = 0xAAB4C8;
		public int crit = 0xFFB13D;
		public boolean records = true;
	}

	public static final class Ring {
		public boolean on = true;
		public float size = 10;
		public boolean ready = true;
	}

	public static final class SlayerCard {
		public boolean on = true;
	}

	public static final class Hits {
		public boolean on;
		public int sound = 1;
		public float volume = 0.5f;
		public boolean marker = true;
		public boolean streak = true;
	}

	public static final class Sky {
		public boolean on;
		public boolean ownColor = true;
		public int color = 0xB06CFF;
		public boolean ownTime = true;
		public float time = 18.5f;
		public int fog;
		public boolean outline = true;
		public int outlineColor = 0x7FEBDC;
		public float outlineWidth = 3;
	}

	public static final class Saver {
		public boolean on;
		public float below = 60;
		public boolean always;
		public boolean players = true;
		public float playerDistance = 16;
		public boolean particles = true;
		public boolean numbers = true;
	}

	public static final class Island {
		public boolean on = true;
		public boolean contests = true;
		public boolean auction = true;
		public boolean big = true;
		public boolean forge = true;
		public boolean invites = true;
	}

	/** Pictures are named like their file, or like one of the mod's own designs. */
	public static final class Cape {
		public boolean on;
		public String cape = "Aurora";
		public int capeColor = 0x25BFAE;
		public float speed = 1;
		public String wings = "None";
		public int wingColor = 0xF4F4F7;
		public float wingSize = 1;
		public float flap = 1;
	}

	public static final class Emotes {
		public boolean on = true;
		public boolean camera = true;
	}

	public static final class Inspect {
		public boolean on = true;
		public int kind;
		public boolean sounds = true;
		public float speed = 1;
		public float size = 1.2f;
	}

	/** One saved look; null parts have never been saved. */
	public static final class Outfit {
		public String name = "";
		public Hand hand;
		public Swing swing;
		public Skins skins;
		public Trail trail;
		public Pet pet;
		public Cape cape;
		public Hat hat;
		public Glint glint;
		public Buddy buddy;
		public float sizeX = 1;
		public float sizeY = 1;
		public float sizeZ = 1;
	}

	public static final class Outfits {
		public boolean on = true;
		public List<Outfit> saved = new ArrayList<>();
	}

	public static final class Vignette {
		public boolean on = true;
		public float below = 40;
		public int color = 0xFF2233;
		public boolean pulse = true;
	}

	public static final class Combo {
		public boolean on = true;
		public float size = 1;
	}

	public static final class PetCard {
		public boolean on = true;
	}

	public static final class Bestiary {
		public boolean on = true;
		public boolean card = true;
	}

	public static final class Hat {
		public boolean on;
		public int kind;
		public int color = 0xFFC94A;
		public int second = 0xE0355E;
		public boolean rainbow;
		public float size = 1;
		public float height;
	}

	public static final class Glint {
		public boolean on;
		public int color = 0x2FE6C8;
		public boolean rainbow;
		public float speed = 1;
	}

	public static final class Buddy {
		public boolean on;
		public int side;
		public float size = 1;
	}

	/** The look of chests and the inventory. */
	public static final class Menu {
		public boolean on;
		public String picture = "Galaxy";
		public int color = 0x1B2440;
		public float dark = 0.55f;
		public float cells = 0.12f;
		public boolean inventory = true;
	}

	public static final class Locks {
		public boolean on = true;
		public boolean binding = true;
		/** Tied slots can't be emptied either. */
		public boolean boundToo;
		public boolean trade = true;
		public boolean storage = true;
		public float swapDelay = 100;
		public float sound = 0.4f;
	}

	public static final class Buffs {
		public boolean on = true;
		public boolean potions = true;
		public boolean orbs = true;
		public boolean flares = true;
		/** Longer potions are not shown yet, in minutes. */
		public float below = 60;
		public int side;
	}

	public static final class Mana {
		public boolean on = true;
		public float below = 30;
		public boolean dry = true;
	}

	/** Pages that can be left out of the menu, and their cards on the screen. */
	public static final class Goals {
		public boolean flips = true;
		public boolean collections = true;
		public boolean collectionCard = true;
		public boolean skills = true;
		public boolean skillCard = true;
		public boolean accessories = true;
		public boolean museum = true;
	}

	/** What happens to the player's items. */
	public static final class Belongings {
		public boolean history = true;
		public boolean loans = true;
		public boolean reminder = true;
		public boolean story = true;
		public boolean kills = true;
		public boolean finish = true;
		public boolean tidy = true;
	}

	public static final class Shopping {
		public boolean on = true;
		public boolean card = true;
		public float lines = 5;
	}

	public static final class Orders {
		public boolean on = true;
		public boolean notice = true;
	}

	/** Loud changes of what the player owns. */
	public static final class Jumps {
		public boolean on = true;
		public float percent = 25;
		/** In millions. */
		public float worth = 1;
	}

	public static final class Chests {
		public boolean on = true;
		public boolean best = true;
	}

	public static final class Callouts {
		public boolean on = true;
		public int size = 1;
		public float seconds = 2.5f;
		public int color = 0xFFFFFF;
		public float height = 0.38f;
		public boolean sound = true;
		/** "part of the message = what to show". */
		public List<String> rules = new ArrayList<>(List.of("[BOSS] The Watcher: That will be enough = &eAll blood mobs are out", "[BOSS] The Watcher: You have proven = &aBlood room done",
				"[BOSS] Storm: Pathetic Maxor = &bStorm", "[BOSS] Storm: ENERGY HEED MY CALL = &eLightning!", "[BOSS] Storm: THUNDER LET ME BE = &eLightning!",
				"[BOSS] Goldor: Who dares trespass = &6Terminals", "[BOSS] Necron: You went further = &cNecron", "Bonzo's Mask saved your life = &cBonzo's Mask used",
				"Your Spirit Mask saved your life = &cSpirit Mask used", "Phoenix Pet saved you = &cPhoenix used", "", ""));
	}

	public static final class NameTag {
		public boolean on;
		/** One color, two colors or a rainbow. */
		public int kind = 1;
		public int first = 0x7FEBDC;
		public int second = 0xB06CFF;
		public boolean moving = true;
		public boolean bold;
		public boolean glow = true;
		public int icon;
		public boolean chat = true;
		public boolean list = true;
		public boolean head = true;
	}

	/** Colors other features by the armor. */
	public static final class Match {
		public boolean on;
		public boolean cape = true;
		public boolean wings = true;
		public boolean hat = true;
		public boolean trail = true;
		public boolean glint = true;
		public boolean menu = true;
		public boolean theme = true;
		/** The looks before, to go back to; null if nothing is matched now. */
		public String before;
	}

	public static final class Chat {
		public boolean on = true;
		public boolean stack = true;
		public float within = 60;
		public boolean time;
		public boolean copy = true;
		public boolean lobby;
		public boolean travel;
		public boolean bazaar;
		public boolean abilities;
		public boolean combo;
		public boolean ads;
		/** Words that hide a message, separated by commas. */
		public String words = "";
	}

	public Theme theme = new Theme();
	public Hand hand = new Hand();
	public Swing swing = new Swing();
	public Skins skins = new Skins();
	public Trail trail = new Trail();
	public Pet pet = new Pet();
	public View view = new View();
	public Board board = new Board();
	public Tooltips tooltips = new Tooltips();
	public Wheel wheel = new Wheel();
	public Damage damage = new Damage();
	public Ring ring = new Ring();
	public SlayerCard slayer = new SlayerCard();
	public Hits hits = new Hits();
	public Sky sky = new Sky();
	public Saver saver = new Saver();
	public Island island = new Island();
	public Cape cape = new Cape();
	public Emotes emotes = new Emotes();
	public Inspect inspect = new Inspect();
	public Outfits outfits = new Outfits();
	public Vignette vignette = new Vignette();
	public Combo combo = new Combo();
	public PetCard petCard = new PetCard();
	public Bestiary bestiary = new Bestiary();
	public Hat hat = new Hat();
	public Glint glint = new Glint();
	public Buddy buddy = new Buddy();
	public Menu menu = new Menu();
	public Locks locks = new Locks();
	public Buffs buffs = new Buffs();
	public Mana mana = new Mana();
	public Goals goals = new Goals();
	public Belongings belongings = new Belongings();
	public Shopping shopping = new Shopping();
	public Orders orders = new Orders();
	/** Compares the ways to sell something. */
	public boolean seller = true;
	public Jumps jumps = new Jumps();
	public Chests chests = new Chests();
	public Callouts callouts = new Callouts();
	public boolean fitting = true;
	public NameTag nameTag = new NameTag();
	public Match match = new Match();
	public Chat chat = new Chat();
	public Helpers helpers = new Helpers();
	public Boxes boxes = new Boxes();
	public Map<String, Spot> places = new HashMap<>();
}
