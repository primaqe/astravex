package dev.astravex;

import dev.astravex.feature.Alerts;
import dev.astravex.feature.Bestiary;
import dev.astravex.feature.Buffs;
import dev.astravex.feature.Callouts;
import dev.astravex.feature.Collections;
import dev.astravex.feature.Mana;
import dev.astravex.feature.Museum;
import dev.astravex.feature.Skills;
import dev.astravex.feature.Combo;
import dev.astravex.feature.Cooldowns;
import dev.astravex.feature.Forge;
import dev.astravex.feature.GearLab;
import dev.astravex.feature.GhostRuns;
import dev.astravex.feature.Health;
import dev.astravex.feature.ItemHistory;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.Loans;
import dev.astravex.feature.MoneyCoach;
import dev.astravex.feature.Orders;
import dev.astravex.feature.PetXp;
import dev.astravex.feature.PriceJumps;
import dev.astravex.feature.ShoppingList;
import dev.astravex.feature.ReadyCheck;
import dev.astravex.feature.ReadyCheck.Gear;
import dev.astravex.feature.SlayerLog;
import dev.astravex.feature.Trades;
import dev.astravex.game.Catalog;
import dev.astravex.game.Items;
import dev.astravex.game.Look;
import dev.astravex.game.Text;
import dev.astravex.ui.Crosshair;
import dev.astravex.ui.Hud;
import dev.astravex.ui.Island;
import dev.astravex.update.Updater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Looks at the game every tick and tells the features what happened. */
public final class Watcher {
	private static final Pattern REWARD_CHEST = Pattern.compile("(Wood|Gold|Diamond|Emerald|Obsidian|Bedrock|Free|Paid)( Chest)?( Chest)?");
	private static final Pattern SACK_CHANGE = Pattern.compile("\\s*([+-][\\d,]+) (.+) \\((.+)\\)\\s*");
	private static final Pattern ARROWS = Pattern.compile("(?:Active Arrow: .+ \\(|Arrows Remaining: )([\\d,]+)\\)?");
	private static final Pattern INVITE = Pattern.compile("(?:\\[.+?] )?(\\w{2,16}) has invited you to join (?:their|.+'s?) party!");
	private static final int MENU_GRACE_TICKS = 40;
	private static final int WORLD_GRACE_TICKS = 100;
	private static final long FISHING_MS = 45_000;
	/** Flares by the picture on their head. */
	private static final Map<String, String> FLARES = Map.of("22e2bf6c1ec330247927ba63479e5872ac66b06903c86c82b52dac9f1c971458", "Warning Flare",
			"9d2bf9864720d87fd06b84efa80b795c48ed539b16523c3b1f1990b40c003f6b", "Alert Flare", "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b", "SOS Flare");

	private final Astravex mod;
	private ClientLevel level;
	private int ticks;
	private int quietUntil;
	private int sackMenuTick = -10_000;

	private Map<String, Integer> carried = Map.of();
	private double purse = -1;
	private double menuLoss;
	private long menuLossTime;
	private long questStarted;
	private long lastFishing;
	private String activity;
	private String lastReward = "Dungeons";
	private Vec3 lastPosition = Vec3.ZERO;
	private float lastYaw;

	private String checkedFight;
	private long checkedAt;

	private BlockPos usedBlock;
	private long usedBlockTime;

	private GearLab.Trial recording;
	private final Set<Integer> seenSplashes = new HashSet<>();
	private Entity attacked;
	private long attackTime;
	private LivingEntity victim;
	private long lastAction;
	private final Set<Integer> seenDead = new HashSet<>();

	private record NameTag(String mob, Vec3 at) {
	}

	private final List<NameTag> nameTags = new ArrayList<>();
	private String foughtLast;
	private long foughtTime;
	private final Combo combo = new Combo();
	private final PetXp petXp = new PetXp();
	private final Health health = new Health();
	private final Cooldowns cooldowns = new Cooldowns();
	private final Buffs buffs = new Buffs();
	private final Mana mana = new Mana();
	private List<String> heldLore = List.of();
	private final SlayerLog slayer = new SlayerLog();
	private final Updater updater;

	public Watcher(Astravex mod, Updater updater) {
		this.mod = mod;
		this.updater = updater;
	}

	// ---- events

	void tick(Minecraft client) {
		mod.skyBlock.tick(client);
		if (!mod.skyBlock.on()) {
			level = null;
			mod.ghosts.cancel();
			purse = -1;
			return;
		}
		ticks++;
		long now = System.currentTimeMillis();
		mod.selectProfile(mod.skyBlock.profile());
		if (client.level != level) {
			level = client.level;
			quietUntil = ticks + WORLD_GRACE_TICKS;
			arriving = quietUntil;
			context = null;
			seenSplashes.clear();
			seenDead.clear();
			buffs.clear();
			mod.ghosts.cancel();
		}
		AbstractContainerScreen<?> menu = client.gui.screen() instanceof AbstractContainerScreen<?> screen ? screen : null;
		String title = menu == null ? null : Text.plain(menu.getTitle());

		watchIncome(client, menu, title, now);
		watchLoans(title, now);
		if (ticks % 20 == 0) {
			activity(client, now);
			readInventory(client.player, now);
		}
		if (menu != null && ticks % 10 == 0) {
			readStorage(client, menu, title, now);
			readBestiary(menu, title);
			readGoals(menu, title, now);
			readOrders(menu, title, now);
		}
		if (ticks % 10 == 0) checkReady(client, title, now);
		slayer.sidebar(mod.skyBlock.sidebar(), now);
		heldLore = Items.lore(client.player.getMainHandItem());
		watchKills(client, now);
		if (ticks % 10 == 0) watchBuffs(client, now);
		if (ticks % 20 == 0) {
			if (mod.settings().style.goals.skills && mod.skills().tab(mod.skyBlock.list(), now)) mod.changed();
			watchForge(now);
			petXp.read(mod.skyBlock.petLines(), now);
		}
		runGhosts(client.player, now);
		watchDamage(client, now);
		if (ticks % 600 == 0) mod.save();
	}

	void onMessage(Component message) {
		if (!mod.skyBlock.on()) return;
		String text = Text.plain(message);
		long now = System.currentTimeMillis();
		mod.skyBlock.onMessage(text);
		slayer.chat(text);
		cooldowns.chat(text, heldLore, now);
		if (mod.settings().style.island.invites) {
			Matcher invite = INVITE.matcher(text);
			if (invite.find()) Island.invite(invite.group(1));
			else if (text.contains("has expired") && text.contains("party invite") || text.matches("You have joined .+ party!")) Island.hide(Island.INVITE);
		}
		dev.astravex.Style style = mod.settings().style;
		String callout = style.callouts.on ? Callouts.match(text, style.callouts.rules) : null;
		if (callout != null) Hud.callout(callout, false);
		if (style.orders.on && mod.orders().chat(text, mod.market, now)) mod.changed();
		if (style.belongings.loans && Loans.joined(text) != null) remind(Loans.joined(text), now);
		if (text.startsWith("[Sacks]")) readSacks(message, now);
		if (text.equals("SLAYER QUEST STARTED!")) {
			questStarted = now;
			if (now - menuLossTime < 5000) payQuest(menuLoss, now);
		}
		Trades.Trade trade = Trades.parse(text);
		if (trade == null) return;
		Trades.Sale sale = mod.trades().record(trade, now);
		mod.changed();
		if (sale != null && Math.abs(sale.profit()) >= 1000) {
			Hud.notice(sale.profit() >= 0 ? "Sold with a profit" : "Sold at a loss", List.of(sale.item().replaceAll("[^\\p{ASCII}]", "").strip() + ": " + Text.signed(sale.profit()) + " coins"), sale.profit() >= 0, false);
		}
	}

	/** The text above the hotbar. */
	void onActionBar(Component message) {
		if (!mod.skyBlock.on()) return;
		String text = Text.plain(message);
		long now = System.currentTimeMillis();
		cooldowns.actionBar(text, heldLore, now);
		health.actionBar(text, now);
		mana.actionBar(text, now);
		if (mod.settings().style.goals.skills && mod.skills().actionBar(text, now)) mod.changed();
	}

	/** @return the cooldown of the held item, or null */
	public Cooldowns.Running cooldown() {
		return heldLore.isEmpty() ? null : cooldowns.of(heldLore, System.currentTimeMillis(), Crosshair.READY_MS);
	}

	/** @return how often the held item can still be used, or null */
	public Mana.Forecast mana() {
		return heldLore.isEmpty() ? null : mana.forecast(heldLore, System.currentTimeMillis());
	}

	public List<Buffs.Buff> buffs() {
		dev.astravex.Style.Buffs style = mod.settings().style.buffs;
		return buffs.list(System.currentTimeMillis(), style.potions, style.orbs, style.flares, style.below);
	}

	public SlayerLog slayer() {
		return slayer;
	}

	public Updater updater() {
		return updater;
	}

	void onUseBlock(BlockPos position) {
		usedBlock = position;
		usedBlockTime = System.currentTimeMillis();
	}

	void onAttack(Entity entity) {
		attacked = entity;
		attackTime = System.currentTimeMillis();
		if (!mod.skyBlock.on() || !(entity instanceof LivingEntity living) || entity instanceof ArmorStand || living.isDeadOrDying()) return;
		victim = living;
		Crosshair.hit();
	}

	/** Mobs that begin to die: the one just hit, or any close one while nobody else is around who could have done it. */
	private void watchKills(Minecraft client, long now) {
		if (client.options.keyAttack.isDown() || client.options.keyUse.isDown() || client.player.swinging) lastAction = now;
		boolean acting = now - lastAction < 3000;
		if (ticks % 4 == 0) {
			nameTags.clear();
			if (acting) {
				for (Entity entity : client.level.entitiesForRendering()) {
					String mob = entity.getCustomName() == null || entity.distanceToSqr(client.player) > 30 * 30 ? null : Bestiary.mob(Text.plain(entity.getCustomName()));
					if (mob != null) nameTags.add(new NameTag(mob, entity.position()));
				}
			}
		}
		if (!acting) return;
		boolean alone = alone(client);
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity mob) || entity instanceof ArmorStand || !mob.isDeadOrDying() || entity == client.player) continue;
			// Hypixel also builds mobs from players, but gives them other ids than real ones.
			if (entity instanceof Player && entity.getUUID().version() == 4 || !seenDead.add(entity.getId())) continue;
			if (entity == victim && now - attackTime < 3000 || alone && entity.distanceToSqr(client.player) < 25 * 25) killed(mob, now);
		}
	}

	private void killed(LivingEntity mob, long now) {
		Crosshair.kill();
		combo.kill(now);
		if (mod.settings().style.belongings.story && mod.settings().style.belongings.kills && mod.stories().kill(uuid(Minecraft.getInstance().player.getMainHandItem()))) mod.changed();
		if (!mod.settings().style.bestiary.on) return;
		NameTag tag = nameTags.stream().filter(name -> name.at.distanceToSqr(mob.position()) < 16).min(java.util.Comparator.comparingDouble(name -> name.at.distanceToSqr(mob.position()))).orElse(null);
		if (tag == null) return;
		nameTags.remove(tag);
		Bestiary.Family family = Bestiary.kill(mod.profile().bestiary, tag.mob);
		if (family == null) return;
		foughtLast = family.name;
		foughtTime = now;
		mod.changed();
		if (family.have == family.need) Hud.notice("Bestiary: " + family.name + " " + family.tier, List.of("Open your bestiary to see the next tier"), true, mod.settings().sounds);
	}

	/** @return the family for the card on the screen, or null */
	public Bestiary.Family bestiaryCard(long now) {
		String followed = mod.profile().followed;
		String name = followed != null ? followed : now - foughtTime < 5 * 60_000 ? foughtLast : null;
		Bestiary.Family family = name == null ? null : mod.profile().bestiary.get(name);
		return family == null || family.need <= 0 ? null : family;
	}

	private void readBestiary(AbstractContainerScreen<?> menu, String title) {
		String place = mod.settings().style.bestiary.on ? Bestiary.place(title) : null;
		if (place == null) return;
		for (Slot slot : menu.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (slot.container instanceof Inventory || stack.isEmpty()) continue;
			if (Bestiary.read(mod.profile().bestiary, place, Items.name(stack), Items.lore(stack))) mod.changed();
		}
	}

	/** Orbs, lanterns and flares are armor stands: some carry their time as a name, flares only a head. */
	private void watchBuffs(Minecraft client, long now) {
		if (!mod.settings().style.buffs.on) return;
		if (ticks % 20 == 0) buffs.effects(mod.skyBlock.effects(), now);
		String owner = "Owner: " + client.player.getGameProfile().name();
		List<ArmorStand> times = new ArrayList<>();
		ArmorStand totem = null;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand)) continue;
			double distance = stand.distanceToSqr(client.player);
			if (distance > 40 * 40) continue;
			String flare = FLARES.get(Look.texture(stand.getItemBySlot(EquipmentSlot.HEAD)));
			if (flare != null) buffs.flare(stand.getId(), flare, now);
			if (stand.getCustomName() == null) continue;
			String name = Text.plain(stand.getCustomName());
			if (distance < 20 * 20 || distance < 30 * 30 && !name.matches("(Radiant|Mana Flux|Overflux|Plasmaflux|Black Hole) .*")) buffs.placed(name, now);
			if (name.startsWith("Remaining: ")) times.add(stand);
			if (name.equals(owner)) totem = stand;
		}
		for (ArmorStand time : times) {
			if (totem != null && time.distanceToSqr(totem) < 4) buffs.totem(Text.plain(time.getCustomName()), now);
		}
	}

	private void readGoals(AbstractContainerScreen<?> menu, String title, long now) {
		dev.astravex.Style.Goals goals = mod.settings().style.goals;
		boolean collections = goals.collections && Collections.menu(title);
		boolean skills = goals.skills && title.equals("Your Skills");
		boolean museum = goals.museum && Museum.menu(title);
		if (!collections && !skills && !museum) return;
		for (Slot slot : menu.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (slot.container instanceof Inventory || stack.isEmpty()) continue;
			String name = Items.name(stack);
			boolean changed = false;
			if (collections) changed = mod.collections().read(title, name, Items.lore(stack));
			if (skills) changed = mod.skills().menu(name, Items.lore(stack), now);
			if (museum) {
				Catalog.Item item = mod.catalog.byName(name);
				String id = Items.id(stack) != null ? Items.id(stack) : item == null ? null : item.id();
				changed = mod.museum().read(id, name, stack.is(net.minecraft.world.item.Items.DYE.pick(net.minecraft.world.item.DyeColor.GRAY)));
			}
			if (changed) mod.changed();
		}
	}

	/** @return the collection for the card on the screen, or null */
	public Collections.Goal collectionCard(long now) {
		String followed = mod.profile().followedCollection;
		return mod.collections().goal(followed != null ? followed : mod.collections().last(now), now);
	}

	/** @return the skill for the card on the screen, or null */
	public Skills.Goal skillCard(long now) {
		String last = mod.skills().last(now);
		return last == null ? null : mod.skills().of(last, now);
	}

	private static boolean alone(Minecraft client) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof Player other && other != client.player && other.distanceToSqr(client.player) < 40 * 40
					&& client.player.connection.getPlayerInfo(other.getUUID()) != null && other.getUUID().version() == 4) return false;
		}
		return true;
	}

	public Combo combo() {
		return combo;
	}

	public PetXp petXp() {
		return petXp;
	}

	/** @return the part of the health that is left */
	public double health(Player player, long now) {
		return health.part(player.getHealth() / Math.max(1, player.getMaxHealth()), now);
	}

	private void watchForge(long now) {
		if (Forge.read(mod.profile().forges, mod.skyBlock.forges(), now)) mod.changed();
		List<String> done = Forge.finished(mod.profile().forges, now);
		if (done.isEmpty()) return;
		mod.changed();
		if (mod.settings().style.island.on && mod.settings().style.island.forge) Island.forge(done);
	}

	void onMarket() {
		mod.market.teach(mod.catalog);
		watchPrices(System.currentTimeMillis());
		for (Alerts.Alert alert : Alerts.reached(mod.shared.alerts, mod.market)) {
			mod.changed();
			Hud.notice("Price alert", List.of(mod.catalog.name(alert.id()) + (alert.below() ? " costs " : " sells for ") + Text.coins(alert.price(mod.market)) + " coins",
					"You waited for " + Text.coins(alert.target())), true, mod.settings().sounds);
		}
	}

	// ---- money coach

	private void activity(Minecraft client, long now) {
		Player player = client.player;
		if (player.fishing != null) lastFishing = now;
		activity = MoneyCoach.activity(mod.skyBlock.sidebar(), mod.skyBlock.area(), now - lastFishing < FISHING_MS);
		if (activity != null && activity.matches("(Dungeons|Kuudra) .*")) lastReward = activity;
		boolean busy = player.position().distanceToSqr(lastPosition) > 0.01 || player.getYRot() != lastYaw || player.swinging;
		lastPosition = player.position();
		lastYaw = player.getYRot();
		mod.coach().tick(activity, busy, now);
		if (activity != null) mod.changed();
	}

	private void watchIncome(Minecraft client, AbstractContainerScreen<?> menu, String title, long now) {
		Map<String, Integer> counts = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		Inventory inventory = client.player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) count(inventory.getItem(i), counts, names);
		// What the mouse holds is still the player's.
		count(client.player.containerMenu.getCarried(), counts, names);
		double nowPurse = mod.skyBlock.purse();
		double purseChange = purse < 0 || nowPurse < 0 ? 0 : nowPurse - purse;
		purse = nowPurse;

		boolean reward = title != null && REWARD_CHEST.matcher(title).matches();
		if (menu != null) quietUntil = Math.max(quietUntil, ticks + MENU_GRACE_TICKS);
		boolean quiet = ticks < quietUntil && !reward;
		if (quiet && purseChange < 0) {
			menuLoss = -purseChange;
			menuLossTime = now;
			if (now - questStarted < 5000) payQuest(menuLoss, now);
		}
		if (!quiet) {
			String target = reward ? lastReward : activity;
			if (purseChange != 0) mod.coach().earned(target, "Coins", purseChange, now);
			Set<String> ids = new HashSet<>(counts.keySet());
			ids.addAll(carried.keySet());
			for (String id : ids) {
				int change = counts.getOrDefault(id, 0) - carried.getOrDefault(id, 0);
				if (change == 0) continue;
				// What comes out of a sack or a menu was collected before.
				if (change > 0 && menu == null && (now - lastAction < 3000 || now - lastFishing < 3000)) gathered(id, change, now);
				String name = names.getOrDefault(id, mod.catalog.name(id));
				mod.coach().earned(target, mod.catalog.name(id), change * mod.market.sell(id, name), now);
			}
		}
		watchItems(client, menu, title, counts, names, now);
		carried = counts;
	}

	// ---- where items come from and go to

	/** Things arrive a moment after their menu has closed, so this remembers it for a while. */
	private ItemHistory.Where context;
	private int contextTick;
	/** Until then the inventory is still being filled after changing servers. */
	private int arriving;
	/** The last known picture of each kind of item. */
	private final Map<String, ItemStack> pictures = new HashMap<>();
	private final Map<String, Arrival> arrivals = new HashMap<>();

	private record Arrival(ItemHistory.Where where, long time) {
	}

	private ItemHistory.Where where(String title) {
		ItemIndex.Storage storage = ItemIndex.storage(title);
		if (storage != null) return new ItemHistory.Where(ItemHistory.Way.STORAGE, storage.label());
		if (title.matches("(Large )?Chest")) return new ItemHistory.Where(ItemHistory.Way.STORAGE, mod.skyBlock.onOwnIsland() ? "a chest on your island" : "a chest");
		String partner = Loans.partner(title);
		return new ItemHistory.Where(ItemHistory.Way.MENU, partner != null ? "a trade with " + partner : title.isEmpty() ? "a menu" : title);
	}

	private void watchItems(Minecraft client, AbstractContainerScreen<?> menu, String title, Map<String, Integer> counts, Map<String, String> names, long now) {
		if (menu != null && !(menu instanceof InventoryScreen)) {
			context = where(title);
			contextTick = ticks;
		}
		Inventory inventory = client.player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			String id = counts.equals(carried) ? null : Items.id(inventory.getItem(i));
			if (id != null) pictures.put(id, inventory.getItem(i));
		}
		if (counts.equals(carried) || ticks < arriving || mod.skyBlock.area().equals("The Rift")) return;
		dev.astravex.Style.Belongings style = mod.settings().style.belongings;
		String partner = context == null || !context.name().startsWith("a trade with ") ? null : context.name().substring(13);
		boolean near = context != null && ticks - contextTick <= (partner == null ? 10 : 30);
		ItemHistory.Where where = near ? context : new ItemHistory.Where(ItemHistory.Way.WORLD, mod.skyBlock.area());
		Set<String> ids = new HashSet<>(counts.keySet());
		ids.addAll(carried.keySet());
		for (String id : ids) {
			int change = counts.getOrDefault(id, 0) - carried.getOrDefault(id, 0);
			// The star that opens the SkyBlock menu comes and goes on its own.
			if (change == 0 || id.equals("SKYBLOCK_MENU")) continue;
			ItemStack picture = pictures.getOrDefault(id, ItemStack.EMPTY);
			String name = names.getOrDefault(id, picture.isEmpty() ? mod.catalog.name(id) : Items.name(picture));
			if (style.history) {
				mod.history().add(id, name, picture.isEmpty() ? 0xFFFFFF : Items.color(picture), picture.isEmpty() ? null : Look.of(picture), change, where, now);
				mod.changed();
			}
			if (near && partner != null && style.loans) mod.loans().moved(partner, id, name, change);
			if (change > 0) {
				arrivals.put(id, new Arrival(where, now));
				// What comes out of a storage was there before.
				if (where.way() != ItemHistory.Way.STORAGE) shopped(id, change);
			}
		}
	}

	private void shopped(String id, long count) {
		if (!mod.settings().style.shopping.on || !mod.shopping().wants(id)) return;
		ShoppingList.Need done = mod.shopping().got(id, count);
		mod.changed();
		if (done == null) return;
		long left = mod.shopping().left();
		Hud.notice("Got it: " + mod.catalog.name(id), List.of(left == 0 ? "Your shopping list is done" : left + (left == 1 ? " thing" : " things") + " left on your list"), true, mod.settings().sounds);
	}

	private static String uuid(ItemStack stack) {
		net.minecraft.world.item.component.CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		String uuid = data == null ? "" : data.copyTag().getStringOr("uuid", "");
		return uuid.isEmpty() ? null : uuid;
	}

	private void readStories(Inventory inventory, long now) {
		if (!mod.settings().style.belongings.story || ticks < arriving) return;
		arrivals.values().removeIf(arrival -> now - arrival.time > 4000);
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			String uuid = uuid(stack);
			if (uuid == null) continue;
			Arrival arrival = arrivals.get(Items.id(stack));
			if (mod.stories().seen(uuid, Items.name(stack), arrival == null ? null : arrival.where, mod.trades().lots(), now)) mod.changed();
		}
	}

	private void watchLoans(String title, long now) {
		if (!mod.settings().style.belongings.loans) return;
		List<String> back = mod.loans().tick(Loans.partner(title), now);
		if (!back.isEmpty()) Hud.notice("Loan book", back, true, mod.settings().sounds);
		if (ticks % 100 != 0 || mod.loans().loans().isEmpty()) return;
		Loans.nearby(mod.skyBlock.list()).forEach(player -> remind(player, now));
	}

	private void remind(String player, long now) {
		if (!mod.settings().style.belongings.reminder) return;
		List<Loans.Loan> loans = mod.loans().remind(player, now);
		if (loans.isEmpty()) return;
		Hud.notice(player + " is online", loans.stream().map(loan -> (loan.lent ? "Has your " : "You still have their ") + (loan.count > 1 ? loan.count + "x " : "") + loan.item).toList(), true, mod.settings().sounds);
	}

	// ---- orders and prices

	private void readOrders(AbstractContainerScreen<?> menu, String title, long now) {
		if (!mod.settings().style.orders.on || !Orders.menu(title)) return;
		List<Orders.Order> orders = new ArrayList<>();
		boolean loaded = false;
		for (Slot slot : menu.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (slot.container instanceof Inventory || stack.isEmpty()) continue;
			loaded = true;
			Orders.Order order = Orders.parse(Items.name(stack), Items.lore(stack), now);
			if (order != null) orders.add(order);
		}
		if (loaded && mod.orders().read(orders, mod.market)) mod.changed();
	}

	private void watchPrices(long now) {
		dev.astravex.Style style = mod.settings().style;
		if (!mod.hasProfile()) return;
		if (style.orders.on) {
			List<String> lines = new ArrayList<>();
			for (Orders.Order order : mod.orders().outbid(mod.market)) {
				lines.add((order.buy ? "Buy order " : "Sell offer ") + order.item + ": " + Text.coins(order.price) + ", now " + Text.coins(order.told));
			}
			if (!lines.isEmpty()) {
				mod.changed();
				if (style.orders.notice) Hud.notice(lines.size() == 1 ? "Probably outbid" : lines.size() + " orders probably outbid", lines, false, mod.settings().sounds);
			}
		}
		if (style.jumps.on) {
			List<PriceJumps.Jump> jumps = mod.jumps().update(mod.index().owned(), id -> mod.market.sell(id, null), style.jumps.percent, style.jumps.worth * 1e6, now);
			mod.changed();
			if (jumps.isEmpty()) return;
			List<String> lines = new ArrayList<>();
			for (PriceJumps.Jump jump : jumps.subList(0, Math.min(3, jumps.size()))) {
				lines.add(String.format(java.util.Locale.ROOT, "%s %+.0f%%: ", mod.catalog.name(jump.id()), jump.change()) + Text.coins(jump.from()) + " to " + Text.coins(jump.to()) + (jump.count() > 1 ? ", you have " + Text.count(jump.count()) : ""));
			}
			if (jumps.size() > 3) lines.add("and " + (jumps.size() - 3) + " more");
			Hud.notice("Price jump", lines, jumps.getFirst().to() > jumps.getFirst().from(), mod.settings().sounds);
		}
	}

	private void gathered(String id, long count, long now) {
		if (mod.settings().style.goals.collections && mod.collections().gathered(id, count, now)) mod.changed();
	}

	private static void count(ItemStack stack, Map<String, Integer> counts, Map<String, String> names) {
		String id = Items.id(stack);
		if (id == null) return;
		counts.merge(id, stack.getCount(), Integer::sum);
		names.putIfAbsent(id, Items.name(stack));
	}

	private void payQuest(double cost, long now) {
		// The sidebar names the boss a moment after the quest has started.
		String boss = ReadyCheck.slayer(mod.skyBlock.sidebar());
		if (boss == null || cost <= 0) return;
		mod.coach().earned("Slayer: " + boss, "Quest", -cost, now);
		slayer.paid(cost);
		menuLoss = 0;
		questStarted = 0;
	}

	/** The message only gives totals; the items are in the text that shows when pointing at it. */
	private void readSacks(Component message, long now) {
		Set<String> lines = new HashSet<>();
		message.visit((style, part) -> {
			if (style.getHoverEvent() instanceof HoverEvent.ShowText hover) lines.addAll(List.of(hover.value().getString().split("\n")));
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		// Someone who just emptied their inventory into the sacks hasn't earned it now.
		boolean moved = ticks - sackMenuTick < 700;
		for (String line : lines) {
			Matcher matcher = SACK_CHANGE.matcher(Text.plain(line));
			if (!matcher.matches()) continue;
			long change = Long.parseLong(matcher.group(1).replace(",", "").replace("+", ""));
			Catalog.Item item = mod.catalog.byName(matcher.group(2));
			if (item == null || moved && change > 0) continue;
			if (change > 0) {
				gathered(item.id(), change, now);
				shopped(item.id(), change);
			}
			mod.coach().earned(activity, item.name(), change * mod.market.sell(item.id(), item.name()), now);
		}
	}

	// ---- item finder

	private static List<ItemIndex.Entry> entries(List<Slot> slots) {
		List<ItemIndex.Entry> entries = new ArrayList<>();
		for (Slot slot : slots) {
			String id = Items.id(slot.getItem());
			if (id != null) entries.add(entry(slot.index, id, slot.getItem()));
		}
		return entries;
	}

	private static ItemIndex.Entry entry(int slot, String id, ItemStack stack) {
		return new ItemIndex.Entry(slot, id, Items.name(stack), stack.getCount(), Items.color(stack), Look.of(stack));
	}

	private void readInventory(Player player, long now) {
		List<ItemIndex.Entry> entries = new ArrayList<>();
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			String id = Items.id(stack);
			if (id != null) entries.add(entry(i, id, stack));
		}
		// In the Rift the player has a different inventory.
		if (mod.skyBlock.area().equals("The Rift")) return;
		readStories(player.getInventory(), now);
		if (mod.index().put("inventory", "Inventory", null, null, entries, now)) mod.changed();
	}

	private void readStorage(Minecraft client, AbstractContainerScreen<?> menu, String title, long now) {
		if (title.endsWith(" Sack") || title.equals("Sack of Sacks")) sackMenuTick = ticks;
		List<Slot> slots = menu.getMenu().slots.stream().filter(slot -> !(slot.container instanceof Inventory)).toList();
		ItemIndex.Storage storage = ItemIndex.storage(title);
		if (storage != null) {
			List<ItemIndex.Entry> entries = new ArrayList<>();
			if (storage.sack()) {
				for (Slot slot : slots) {
					ItemStack stack = slot.getItem();
					if (!stack.isEmpty()) entries.addAll(ItemIndex.sackEntries(slot.index, Items.name(stack), Items.lore(stack), Items.id(stack), Items.color(stack), Look.of(stack), mod.catalog));
				}
			} else {
				entries = entries(slots);
			}
			if (storage.key().startsWith("pets:")) {
				for (Slot slot : slots) {
					if (Items.lore(slot.getItem()).stream().anyMatch(line -> line.contains("Click to despawn"))) mod.skyBlock.onPetMenu(Items.name(slot.getItem()));
				}
			}
			// Menus arrive empty and fill a moment later; an empty one that stays is really empty.
			if (entries.isEmpty() && slots.stream().allMatch(slot -> slot.getItem().isEmpty())) return;
			if (mod.index().put(storage.key(), storage.label(), storage.command(), null, entries, now)) mod.changed();
			return;
		}
		if (!mod.settings().chests || !(menu instanceof ContainerScreen) || !title.matches("(Large )?Chest") || !mod.skyBlock.onOwnIsland()) return;
		if (usedBlock == null || now - usedBlockTime > 5000 && !(client.level.getBlockState(usedBlock).getBlock() instanceof ChestBlock)) return;
		BlockState state = client.level.getBlockState(usedBlock);
		if (!(state.getBlock() instanceof ChestBlock)) return;
		BlockPos position = usedBlock;
		if (slots.size() > 27) {
			// Both halves of a large chest are one place, whichever was clicked.
			BlockPos other = ChestBlock.getConnectedBlockPos(usedBlock, state);
			if (other.compareTo(position) < 0) position = other;
		}
		String key = "chest:" + position.getX() + "," + position.getY() + "," + position.getZ();
		int[] at = {position.getX(), position.getY(), position.getZ()};
		if (mod.index().put(key, "Island chest at " + at[0] + ", " + at[1] + ", " + at[2], null, at, entries(slots), now)) mod.changed();
	}

	// ---- ready check

	/** What the player wears and carries right now. */
	public ReadyCheck.State state() {
		Player player = Minecraft.getInstance().player;
		Set<String> ids = new HashSet<>();
		int arrows = -1;
		boolean bow = false;
		for (int i = 0; i < 36; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			String id = Items.id(stack);
			if (id != null) ids.add(id);
			if (i < 9 && stack.is(net.minecraft.world.item.Items.BOW)) bow = true;
			for (String line : i == 8 || stack.is(net.minecraft.world.item.Items.ARROW) ? Items.lore(stack) : List.<String>of()) {
				Matcher matcher = ARROWS.matcher(line);
				if (matcher.matches()) arrows = Integer.parseInt(matcher.group(1).replace(",", ""));
			}
		}
		int free = (int) player.getInventory().getNonEquipmentItems().stream().filter(ItemStack::isEmpty).count();
		return new ReadyCheck.State(armor(player), ids, mod.skyBlock.pet(), mod.skyBlock.potion(), arrows, bow, free);
	}

	private static List<Gear> armor(Player player) {
		List<Gear> armor = new ArrayList<>();
		for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack stack = player.getItemBySlot(slot);
			String id = Items.id(stack);
			armor.add(id == null ? null : new Gear(id, Items.name(stack)));
		}
		return armor;
	}

	/** Remembers what the player wears and has in the hotbar as the right setup for a fight. */
	public void saveSetup(String fight) {
		Player player = Minecraft.getInstance().player;
		List<Gear> items = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			String id = Items.id(stack);
			// Things that get used up would be missing all the time.
			if (id != null && stack.getMaxStackSize() == 1) items.add(new Gear(id, Items.name(stack)));
		}
		mod.profile().setups.put(fight, new ReadyCheck.Setup(armor(player), items, mod.skyBlock.pet(), Boolean.TRUE.equals(mod.skyBlock.potion())));
		mod.changed();
	}

	private void checkReady(Minecraft client, String title, long now) {
		if (!mod.settings().readyCheck) return;
		String fight = ReadyCheck.fight(title, mod.skyBlock.sidebar());
		if (fight == null) {
			// Changing servers empties the sidebar for a moment; that is no new fight.
			if (now - checkedAt > 20_000) checkedFight = null;
			return;
		}
		boolean known = fight.equals(checkedFight);
		if (known) {
			checkedAt = now;
			return;
		}
		// Armor arrives a moment after the world does.
		if (title == null && ticks < quietUntil - 40) return;
		checkedFight = fight;
		checkedAt = now;
		ReadyCheck.Setup setup = mod.profile().setups.get(fight);
		List<String> problems = ReadyCheck.problems(setup, state());
		if (!problems.isEmpty()) {
			Hud.notice("Not ready for " + fight, problems, false, mod.settings().sounds);
		} else if (setup != null) {
			Hud.notice("Ready for " + fight, List.of("Your setup is complete"), true, false);
		}
	}

	// ---- ghost runs

	private void runGhosts(Player player, long now) {
		if (!mod.settings().ghosts) return;
		GhostRuns.Result result = mod.ghosts.tick(mod.shared.courses, mod.skyBlock.area(), player.getX(), player.getY(), player.getZ(), player.getYRot(), now);
		if (result == null) return;
		mod.changed();
		String time = Text.clock(result.time());
		if (result.previous() < 0) {
			Hud.notice(result.course().name + ": " + time, List.of("First run saved. Now race your ghost!"), true, mod.settings().sounds);
		} else {
			double difference = (result.time() - result.previous()) / 1000.0;
			Hud.notice(result.course().name + ": " + time, List.of(result.record() ? String.format(java.util.Locale.ROOT, "New best, %.2fs faster", -difference)
					: String.format(java.util.Locale.ROOT, "%.2fs behind your best of %s", difference, Text.clock(result.previous()))), result.record(), mod.settings().sounds);
		}
	}

	// ---- gear lab

	public GearLab.Trial recording() {
		return recording;
	}

	/** Starts a fresh recording, or stops the running one. */
	public void record(boolean first) {
		GearLab.Trial trial = first ? mod.shared.labA : mod.shared.labB;
		if (recording == trial) {
			recording = null;
			mod.changed();
			return;
		}
		trial.hits = new ArrayList<>();
		ItemStack weapon = Minecraft.getInstance().player.getMainHandItem();
		String pet = mod.skyBlock.pet();
		Gear chest = armor(Minecraft.getInstance().player).get(1);
		List<String> parts = new ArrayList<>();
		if (!weapon.isEmpty()) parts.add(Items.name(weapon));
		if (chest != null) parts.add(chest.name());
		if (pet != null && !pet.isEmpty()) parts.add(pet);
		trial.label = parts.isEmpty() ? "Bare hands" : String.join("  ·  ", parts);
		recording = trial;
		seenSplashes.clear();
		for (Entity entity : level == null ? List.<Entity>of() : level.entitiesForRendering()) seenSplashes.add(entity.getId());
		mod.changed();
	}

	private void watchDamage(Minecraft client, long now) {
		boolean records = mod.settings().style.damage.on && mod.settings().style.damage.records;
		if (recording == null && !records) return;
		List<ArmorStand> splashes = new ArrayList<>();
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof ArmorStand stand) {
				if (stand.getCustomName() != null && !seenSplashes.contains(stand.getId())) splashes.add(stand);
			}
		}
		if (splashes.isEmpty()) return;
		boolean alone = alone(client);
		for (ArmorStand splash : splashes) {
			GearLab.Hit hit = GearLab.parse(Text.plain(splash.getCustomName()), now);
			if (hit == null) continue;
			seenSplashes.add(splash.getId());
			// Nobody can tell whose damage a number shows; next to others only count what appears at the mob just hit.
			boolean mine = alone ? splash.distanceToSqr(client.player) < 30 * 30
					: attacked != null && now - attackTime < 1500 && splash.distanceToSqr(attacked) < 9;
			if (!mine) continue;
			if (recording != null) recording.hits.add(hit);
			if (records && hit.damage() > mod.shared.bestHit) {
				if (mod.shared.bestHit > 0 && hit.damage() > mod.shared.bestHit * 1.02) Hud.notice("New record hit", List.of(Text.count((long) hit.damage()) + " damage, " + Text.count((long) mod.shared.bestHit) + " before"), true, mod.settings().sounds);
				mod.shared.bestHit = hit.damage();
				mod.changed();
			}
		}
	}
}
