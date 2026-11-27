// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayBoardTarget;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.content.redstone.displayLink.target.LecternDisplayTarget;
import com.simibubi.create.content.redstone.displayLink.target.SignDisplayTarget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.SignBlockEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

abstract class MultilineDisplaySource extends DisplaySource {
    private static final String SIGN_OUTPUT = "create_aerofreight:sign_output";

    protected abstract String readText(DisplayLinkContext context);

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        String text = readText(context);
        if (stats.type() instanceof LecternDisplayTarget) {
            // A display line on a lectern is a page, which can already render newlines.
            return List.of(Component.literal(text));
        }
        if (stats.maxRows() <= 1 && !(stats.type() instanceof DisplayBoardTarget)) {
            return List.of(Component.literal(text.replace('\n', ' ')));
        }
        int available = Math.max(0, stats.maxRows() - context.blockEntity().targetLine);
        return Arrays.stream(text.split("\n", -1)).limit(available).map(Component::literal).toList();
    }

    @Override
    public void transferData(DisplayLinkContext context, DisplayTarget target, int start) {
        if (!(target instanceof SignDisplayTarget) || !(context.getTargetBlockEntity() instanceof SignBlockEntity sign)) {
            super.transferData(context, target, start);
            return;
        }

        DisplayTargetStats stats = target.provideStats(context);
        if (start < 0 || start >= stats.maxRows()) return;
        int capacity = 1;
        while (start + capacity < stats.maxRows() && !target.isReserved(start + capacity, sign, context)) capacity++;
        List<MutableComponent> lines = new ArrayList<>(provideText(context, stats));
        if (lines.size() > capacity) lines.subList(capacity, lines.size()).clear();
        int messageRows = lines.size();

        // Signs leave unmentioned rows intact. Clear only unchanged rows written by this link.
        var link = context.blockEntity();
        CompoundTag data = link.getPersistentData();
        CompoundTag last = data.getCompound(SIGN_OUTPUT);
        long position = sign.getBlockPos().asLong();
        if (last.contains("Rows") && last.getLong("Target") == position && last.getInt("Start") == start) {
            ListTag previous = last.getList("Rows", Tag.TAG_STRING);
            while (lines.size() < Math.min(capacity, previous.size())) {
                int row = start + lines.size();
                String old = previous.getString(lines.size());
                if (!sign.getFrontText().getMessage(row, false).getString().equals(old)
                        || !sign.getBackText().getMessage(row, false).getString().equals(old)) break;
                lines.add(Component.empty());
            }
        }
        // All supplied components are literals, with no click or hover events.
        target.acceptText(start, lines, context);
        CompoundTag next = new CompoundTag();
        next.putLong("Target", position);
        next.putInt("Start", start);
        ListTag rows = new ListTag();
        for (int i = 0; i < messageRows; i++) {
            rows.add(StringTag.valueOf(sign.getFrontText().getMessage(start + i, false).getString()));
        }
        next.put("Rows", rows);
        if (!next.equals(last)) {
            data.put(SIGN_OUTPUT, next);
            link.setChanged();
        }
    }
}
