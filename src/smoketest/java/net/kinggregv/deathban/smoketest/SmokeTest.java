package net.kinggregv.deathban.smoketest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

public final class SmokeTest implements ModInitializer {
	private TestKit.Fake steve;
	private TestKit.Fake alex;
	private TestKit.Fake killer;

	@Override
	public void onInitialize() {
		TestKit t = new TestKit();
		t.step(20, s -> {
			steve = t.join("Steve", 0, -50, 0);
			alex = t.join("Alex", 5, -50, 0);
			killer = t.join("Killer", 3, -50, 0);
			steve.player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
			alex.player.getInventory().add(new ItemStack(Items.TOTEM_OF_UNDYING));
			alex.player.getInventory().setSelectedSlot(0);
		});
		// new players can't be hurt for their first 3 seconds
		t.step(100, s -> {
			t.check(alex.player.hurtServer(alex.player.level(), alex.player.damageSources().playerAttack(killer.player), 1000), "Alex wasn't hurt");
			t.check(alex.player.isAlive(), "the totem should have saved Alex");
			t.check(steve.player.hurtServer(steve.player.level(), steve.player.damageSources().playerAttack(killer.player), 1000), "Steve wasn't hurt");
			t.check(!steve.player.isAlive(), "Steve should be dead");
		});
		t.step(3, s -> {
			var list = s.getPlayerList();
			t.check(!list.getBans().isBanned(alex.player.nameAndId()), "Alex used a totem and shouldn't be banned");
			t.check(list.getPlayer(alex.player.getUUID()) != null, "Alex should still be on");
			t.check(list.getBans().isBanned(steve.player.nameAndId()), "Steve should be banned");
			t.check(list.getPlayer(steve.player.getUUID()) == null, "Steve should be off the server");
			t.check(!steve.connected(), "Steve should be disconnected");
			String why = list.getBans().get(steve.player.nameAndId()).getReasonMessage().getString();
			t.check(why.equals("Steve was slain by Killer"), "ban reason: " + why);
			t.check(list.canPlayerLogin(new java.net.InetSocketAddress("127.0.0.1", 1), steve.player.nameAndId()) != null, "Steve could log in again");
			int diamonds = steve.player.level().getEntitiesOfClass(ItemEntity.class, new AABB(steve.player.blockPosition()).inflate(20)).stream()
					.map(ItemEntity::getItem).filter(i -> i.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
			t.check(diamonds == 7, "Steve's items should have dropped, found " + diamonds);

			t.command(null, "pardon Steve");
			var refused = list.canPlayerLogin(new java.net.InetSocketAddress("127.0.0.1", 1), steve.player.nameAndId());
			t.check(refused == null, "Steve was pardoned but can't log in: " + refused);

			killer.player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 1000));
		});
		t.step(60, s -> t.check(alex.player.hurtServer(alex.player.level(), alex.player.damageSources().playerAttack(killer.player), 1000), "Alex wasn't hurt"));
		t.step(3, s -> {
			String why = s.getPlayerList().getBans().get(alex.player.nameAndId()).getReasonMessage().getString();
			boolean secret = FabricLoader.getInstance().isModLoaded("invisiblekiller");
			t.check(why.equals(secret ? "Alex died" : "Alex was slain by Killer"), "ban reason: " + why);
		});
		if (FabricLoader.getInstance().isModLoaded("carpet")) {
			t.step(1, s -> t.command(null, "player Bot spawn at 0 -50 0 facing 0 0 in minecraft:overworld in survival"));
			t.step(100, s -> {
				var bot = s.getPlayerList().getPlayerByName("Bot");
				t.check(bot != null, "Carpet's bot didn't spawn");
				t.check(bot.hurtServer(bot.level(), bot.damageSources().lava(), 1000), "Bot wasn't hurt");
			});
			t.step(3, s -> t.check(s.getPlayerList().getBans().getEntries().stream()
					.anyMatch(ban -> ban.getReasonMessage().getString().startsWith("Bot tried to swim in lava")), "the bot's player should be banned"));
		}
		t.start();
	}
}
