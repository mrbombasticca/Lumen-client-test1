package dev.lumen;

import dev.lumen.config.ConfigStore;
import dev.lumen.gui.ClickGuiScreen;
import dev.lumen.gui.Hud;
import dev.lumen.module.ModuleManager;
import dev.lumen.module.impl.AutoCrafter;
import dev.lumen.module.impl.Zoom;
import dev.lumen.module.impl.Fullbright;
import dev.lumen.module.impl.AutoTool;
import dev.lumen.module.impl.AutoSprint;
import dev.lumen.module.impl.AutoFish;
import dev.lumen.module.impl.AutoEat;
import dev.lumen.module.impl.AutoClicker;
import dev.lumen.module.impl.AntiAfk;
import dev.lumen.module.impl.AimAssist;
import dev.lumen.module.impl.BlockEsp;
import dev.lumen.module.impl.BlockRadar;
import dev.lumen.module.impl.CrystalAura;
import dev.lumen.module.impl.Aura;
import dev.lumen.module.impl.EntityEsp;
import dev.lumen.module.impl.FakeStats;
import dev.lumen.module.impl.FreeLook;
import dev.lumen.module.impl.StaffWatch;
import dev.lumen.module.impl.StashFinder;
import dev.lumen.module.impl.TargetInfo;
import dev.lumen.module.impl.Wings;
import dev.lumen.module.impl.Flight;
import dev.lumen.module.impl.Freecam;
import dev.lumen.module.impl.HoverTotem;
import dev.lumen.module.impl.TreeFarmer;
import dev.lumen.util.Keys;
import dev.lumen.util.Projection;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LumenClient implements ClientModInitializer {
    public static final String ID = "lumen";
    public static final Logger LOGGER = LoggerFactory.getLogger("Lumen");

    private static ModuleManager modules;
    private static KeyBinding openGui;

    public static ModuleManager modules() {
        return modules;
    }

    @Override
    public void onInitializeClient() {
        modules = new ModuleManager();

        // To add a module: write a class extending Module and register it here.
        // Order here is the order inside each panel.
        modules.register(new CrystalAura());
        modules.register(new HoverTotem());
        modules.register(new AutoClicker());
        modules.register(new AimAssist());
        modules.register(new Flight());
        modules.register(new AutoSprint());
        modules.register(new AutoCrafter());
        modules.register(new TreeFarmer());
        modules.register(new AutoEat());
        modules.register(new AutoTool());
        modules.register(new AutoFish());
        modules.register(new Freecam());
        modules.register(new Fullbright());
        modules.register(new Zoom());
        modules.register(new EntityEsp());
        modules.register(new BlockEsp());
        modules.register(new BlockRadar());
        modules.register(new StashFinder());
        modules.register(new FreeLook());
        modules.register(new Wings());
        modules.register(new Aura());
        modules.register(new TargetInfo());
        modules.register(new StaffWatch());
        modules.register(new FakeStats());
        modules.register(new AntiAfk());

        ConfigStore.load(modules);
        Hud.register();
        modules.rebuildActive();

        openGui = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumen.open_gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, Keys.CATEGORY));

        // Single registration per event; modules are only called while enabled (see ModuleManager).
        ClientTickEvents.START_CLIENT_TICK.register(client -> modules.preTick());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGui.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new ClickGuiScreen(modules));
                }
            }
            Projection.markTick();
            modules.pollBinds();
            modules.tick();
        });
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> modules.entityLoad(entity));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient() && player == MinecraftClient.getInstance().player) {
                modules.useBlock(player, hand, hit);
            }
            return ActionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && player == MinecraftClient.getInstance().player) {
                modules.attack(entity);
            }
            return ActionResult.PASS;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> modules.worldLeave());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigStore.saveNow());
    }
}
