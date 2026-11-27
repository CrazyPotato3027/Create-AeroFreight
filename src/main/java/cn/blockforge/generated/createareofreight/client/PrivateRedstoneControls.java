// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.ControllerInput;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.LecternInput;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.TypewriterInput;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.CopyController;
import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternEntity;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.foundation.utility.ControlsUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class PrivateRedstoneControls {
    private static InteractionHand remote;
    private static ItemStack remoteStack;
    private static ItemStack animatedStack;
    private static final LerpedFloat RAISE = LerpedFloat.linear();
    private static final Set<InputConstants.Key> capturedTypewriterKeys = new HashSet<>();
    private static BlockPos typewriter;
    private static BlockPos lectern;
    private static int lecternGrace;
    private static boolean waitForUseRelease;
    private static int buttons;
    private static int ticks;

    private PrivateRedstoneControls() {}

    public static void setup() {
        PrivateControllerItem.setClientCopy((pos, hand) -> PacketDistributor.sendToServer(new CopyController(pos,
                hand == InteractionHand.OFF_HAND, ControlsUtil.getControls().stream().map(key -> key.getKey().getValue()).toList())));
        PrivateControllerItem.setClientToggle(hand -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            if (remote != null) stopRemote();
            else {
                stopTypewriter();
                remote = hand;
                remoteStack = player.getItemInHand(hand);
                animatedStack = remoteStack;
                waitForUseRelease = ControlsUtil.isActuallyPressed(Minecraft.getInstance().options.keyUse);
            }
        });
        PrivateRedstonePackets.setClientMode(mode -> {
            if (mode.active()) {
                stopRemote();
                typewriter = mode.pos();
                waitForUseRelease = ControlsUtil.isActuallyPressed(Minecraft.getInstance().options.keyUse);
                KeyMapping.releaseAll();
            } else if (mode.pos().equals(typewriter)) typewriter = null;
        });
        PrivateRedstonePackets.setClientLecternMode(mode -> {
            if (mode.active()) {
                stopRemote();
                stopTypewriter();
                lectern = mode.pos();
                lecternGrace = 10;
                waitForUseRelease = ControlsUtil.isActuallyPressed(Minecraft.getInstance().options.keyUse);
            } else if (mode.pos().equals(lectern)) {
                clearLectern();
            }
        });
    }

    public static int renderedButtons(ItemStack stack) { return remoteStack == stack && remote != null ? buttons : 0; }
    public static boolean remoteActive(ItemStack stack) { return remote != null && remoteStack == stack; }
    public static float raiseProgress(ItemStack stack, float partial) { return animatedStack == stack ? RAISE.getValue(partial) : 0; }

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || !waitForUseRelease && typewriter == null && remote == null && lectern == null) return;
        if (event.getHand() == InteractionHand.MAIN_HAND && !waitForUseRelease) {
            if (lectern != null) {
                var mc = Minecraft.getInstance();
                if (ControlsUtil.isActuallyPressed(mc.options.keyShift)
                        && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(lectern)) {
                    PacketDistributor.sendToServer(new LecternInput(lectern, LecternInput.DISMOUNT));
                    clearLectern();
                } else stopLectern();
            } else if (typewriter != null) stopTypewriter();
            else stopRemote();
            waitForUseRelease = ControlsUtil.isActuallyPressed(Minecraft.getInstance().options.keyUse);
        }
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        RAISE.chase(remote == null ? 0 : 1, .2, LerpedFloat.Chaser.EXP);
        RAISE.tickChaser();
        if (waitForUseRelease && !ControlsUtil.isActuallyPressed(mc.options.keyUse)) waitForUseRelease = false;
        if (mc.player == null || mc.level == null || mc.getConnection() == null) {
            remote = null;
            remoteStack = null;
            animatedStack = null;
            typewriter = null;
            clearLectern();
            buttons = 0;
            waitForUseRelease = false;
            return;
        }
        if (mc.screen != null || !mc.isWindowActive()) {
            stopRemote();
            stopTypewriter();
            stopLectern();
            return;
        }
        if (lectern != null) {
            // The mode packet may arrive before the lectern's block entity update.
            if (lecternGrace > 0) lecternGrace--;
            else if (!(mc.level.getBlockEntity(lectern) instanceof PrivateControllerLecternEntity mounted) || !mounted.active()) {
                stopLectern();
                return;
            }
        } else {
            if (remote == null) return;
            ItemStack held = mc.player.getItemInHand(remote);
            if (!held.is(PrivateRedstone.CONTROLLER.get()) || held != remoteStack) {
                stopRemote();
                return;
            }
        }
        int mask = 0;
        var keys = ControlsUtil.getControls();
        for (int i = 0; i < Math.min(keys.size(), PrivateControllerItem.BUTTONS); i++) {
            if (ControlsUtil.isActuallyPressed(keys.get(i))) mask |= 1 << i;
        }
        if (buttons != mask || mask != 0 && ++ticks >= 5) {
            if (lectern != null) PacketDistributor.sendToServer(new LecternInput(lectern, mask));
            else PacketDistributor.sendToServer(new ControllerInput(remote == InteractionHand.OFF_HAND, mask));
            ticks = 0;
        }
        buttons = mask;
    }

    /** Receives keyboard input before Minecraft updates its shortcuts. */
    public static boolean captureTypewriterKey(Minecraft mc, int key, int scanCode, int action) {
        boolean operating = typewriter != null && mc.screen == null && mc.getConnection() != null;
        if (!operating && capturedTypewriterKeys.isEmpty()) return false;

        var input = InputConstants.getKey(key, scanCode);
        if (!operating) {
            // A key held at exit must not start repeating as a game shortcut.
            if (action == GLFW.GLFW_REPEAT) return capturedTypewriterKeys.contains(input);
            boolean captured = capturedTypewriterKeys.remove(input);
            return captured && action == GLFW.GLFW_RELEASE;
        }

        if (action == GLFW.GLFW_RELEASE) capturedTypewriterKeys.remove(input);
        else capturedTypewriterKeys.add(input);

        if (action == GLFW.GLFW_PRESS && key == GLFW.GLFW_KEY_ESCAPE) {
            stopTypewriter();
        } else if (mc.options.keyUse.isActiveAndMatches(input)) {
            if (action == GLFW.GLFW_RELEASE) waitForUseRelease = false;
            else if (action == GLFW.GLFW_PRESS && !waitForUseRelease) stopTypewriter();
        } else if (action != GLFW.GLFW_REPEAT && key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_LAST) {
            PacketDistributor.sendToServer(new TypewriterInput(typewriter, key, action == GLFW.GLFW_PRESS));
        }
        return true;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && Minecraft.getInstance().screen == null) {
            stopRemote();
            stopLectern();
        }
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (remote == null && typewriter == null && lectern == null) return;
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    private static void stopRemote() {
        if (remote != null && buttons != 0 && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new ControllerInput(remote == InteractionHand.OFF_HAND, 0));
        }
        remote = null;
        remoteStack = null;
        buttons = 0;
        ticks = 0;
    }

    private static void stopTypewriter() {
        if (typewriter != null && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new TypewriterInput(typewriter, -1, false));
        }
        typewriter = null;
    }

    private static void stopLectern() {
        if (lectern != null && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new LecternInput(lectern, LecternInput.STOP));
        }
        clearLectern();
    }

    private static void clearLectern() {
        if (lectern == null) return;
        lectern = null;
        buttons = 0;
        ticks = 0;
    }
}
