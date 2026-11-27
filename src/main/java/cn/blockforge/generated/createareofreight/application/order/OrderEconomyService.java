// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Journals external account operations before invoking adapters. All mutations happen on the server thread. */
public final class OrderEconomyService {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static final Map<MinecraftServer, Journal> JOURNALS = new WeakHashMap<>();
    private static final int RETRY_INTERVAL = 100;
    private static final int RETRIES_PER_PASS = 8;

    private OrderEconomyService() {}

    private enum Phase { ACCEPTING, REFUNDING, DELIVERING, PAYING, DONE }
    private enum Status { READY, UNKNOWN, SUCCESS, FAILED, INSUFFICIENT_FUNDS }

    private record Line(ResourceLocation provider, List<Amount> amounts) {
        Line { amounts = List.copyOf(amounts); }
    }

    private static final class Step {
        final UUID id;
        final Line line;
        Status status;
        Step(UUID id, Line line, Status status) {
            this.id = id;
            this.line = line;
            this.status = status;
        }
        Step(Line line) { this(UUID.randomUUID(), line, Status.READY); }
    }

    private static final class Batch {
        final UUID id;
        final UUID account;
        final String offer;
        final List<Step> steps;
        Phase phase;

        Batch(UUID id, UUID account, String offer, List<Step> steps, Phase phase) {
            this.id = id;
            this.account = account;
            this.offer = offer;
            this.steps = new ArrayList<>(steps);
            this.phase = phase;
        }
    }

    private static final class Journal {
        final Path root;
        final Map<UUID, Batch> pending = new java.util.LinkedHashMap<>();
        final Set<String> accepting = new HashSet<>();
        final Set<UUID> delivering = new HashSet<>();
        boolean healthy = true;
        Journal(Path root) {
            this.root = root;
            if (!Files.exists(root)) return;
            try (var files = Files.list(root)) {
                for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".nbt")).toList()) {
                    Batch batch = decode(NbtIo.readCompressed(file, NbtAccounter.create(256 * 1024)));
                    if (!file.equals(path(batch))) throw new IOException("Transaction ID does not match filename " + file);
                    if (batch.phase != Phase.DONE && !Files.exists(receipt(batch))) {
                        pending.put(batch.id, batch);
                        if (batch.phase == Phase.ACCEPTING || batch.phase == Phase.DELIVERING) {
                            LOGGER.warn("Interrupted freight transaction {} for account {} needs order-state reconciliation",
                                    batch.id, batch.account);
                        }
                    }
                }
            } catch (IOException | RuntimeException failure) {
                healthy = false;
                LOGGER.error("Cannot recover freight economy journal {}", root, failure);
            }
        }
        Path path(Batch batch) { return root.resolve(batch.id + ".nbt"); }
        Path receipt(Batch batch) { return receipt(batch.id); }
        Path receipt(UUID id) { return root.resolve("receipts").resolve(id + ".nbt"); }

        void write(Batch batch) throws IOException { write(batch, path(batch)); }

        void write(Batch batch, Path target) throws IOException {
            Files.createDirectories(target.getParent());
            Path temp = target.resolveSibling(batch.id + ".tmp");
            NbtIo.writeCompressed(encode(batch), temp);
            try (FileChannel file = FileChannel.open(temp, StandardOpenOption.WRITE)) { file.force(true); }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }

        void finish(Batch batch) throws IOException {
            Phase previous = batch.phase;
            batch.phase = Phase.DONE;
            try {
                if (previous == Phase.ACCEPTING || previous == Phase.PAYING) write(batch, receipt(batch));
                else write(batch);
            } catch (IOException failure) {
                batch.phase = previous;
                throw failure;
            }
            pending.remove(batch.id);
            Files.deleteIfExists(path(batch));
        }
    }

    private static Journal journal(MinecraftServer server) {
        return JOURNALS.computeIfAbsent(server, key -> new Journal(key.getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("create_aerofreight_economy")));
    }

    public static final class Acceptance implements AutoCloseable {
        private final ServerPlayer player;
        private final Journal journal;
        private final Batch batch;
        private final String offer;
        private boolean committed;

        private Acceptance(ServerPlayer player, Journal journal, Batch batch, String offer) {
            this.player = player;
            this.journal = journal;
            this.batch = batch;
            this.offer = offer;
        }

        public void commit() {
            committed = true;
            if (batch == null) return;
            try { journal.finish(batch); }
            catch (IOException failure) { logFailure(batch, failure); }
        }

        @Override public void close() {
            if (journal == null) return;
            try {
                if (!committed && batch != null) {
                    batch.phase = Phase.REFUNDING;
                    journal.write(batch);
                    processPending(player.server, journal, batch);
                    if (journal.pending.containsKey(batch.id)) notifyPlayer(player, "economy_pending");
                }
            } catch (IOException failure) {
                logFailure(batch, failure);
                notifyPlayer(player, "economy_pending");
            } finally {
                journal.accepting.remove(offer);
            }
        }
    }

    /** Returns null when the offer cannot be accepted. An uncommitted handle refunds successful debits. */
    public static Acceptance beginAcceptance(ServerPlayer player, BlockPos source, StationWorldData.FreightOrder order) {
        OrderEconomyQuote quote = order.economy();
        if (!quote.present()) return new Acceptance(player, null, null, "");
        if (quote.unavailable() || quote.fees().stream().anyMatch(line -> !OrderEconomyRegistry.available(line.currency()))
                || quote.rewards().stream().anyMatch(line -> !OrderEconomyRegistry.available(line.currency()))) {
            notifyPlayer(player, "economy_unavailable");
            return null;
        }

        List<Line> feeLines = new ArrayList<>();
        if (quote.fees().size() > 1 && OrderEconomyRegistry.atomic(quote.fees())) {
            feeLines.add(new Line(quote.fees().getFirst().currency().provider(),
                    quote.fees().stream().map(OrderEconomyQuote.Line::asAmount).toList()));
        } else {
            if (quote.fees().size() > 1 && quote.feeMode() == FeeMode.ATOMIC) {
                notifyPlayer(player, "economy_unavailable");
                return null;
            }
            quote.fees().forEach(line -> feeLines.add(new Line(line.currency().provider(), List.of(line.asAmount()))));
        }
        Journal journal = journal(player.server);
        String key = player.level().dimension().location() + "/" + source.asLong() + "/"
                + order.id() + "/" + order.createdAt() + "/" + order.rewardSeed();
        boolean unresolved = journal.pending.values().stream().anyMatch(batch -> batch.offer.equals(key)
                && (batch.phase == Phase.ACCEPTING
                || batch.phase == Phase.REFUNDING && batch.account.equals(player.getUUID())));
        if (!journal.healthy || unresolved || !journal.accepting.add(key)) {
            notifyPlayer(player, "economy_unavailable");
            return null;
        }
        if (feeLines.isEmpty()) return new Acceptance(player, journal, null, key);

        Batch batch = new Batch(UUID.randomUUID(), player.getUUID(), key, feeLines.stream().map(Step::new).toList(),
                Phase.ACCEPTING);
        Acceptance handle = new Acceptance(player, journal, batch, key);
        boolean accepted = false;
        try {
            journal.write(batch);
            journal.pending.put(batch.id, batch);
            for (Step step : batch.steps) {
                Status status = invoke(player.server, journal, batch, step, Action.DEBIT);
                if (status == Status.SUCCESS) continue;
                notifyPlayer(player, status == Status.INSUFFICIENT_FUNDS ? "economy_insufficient" : "economy_unavailable");
                return null;
            }
            accepted = true;
            return handle;
        } catch (IOException failure) {
            logFailure(batch, failure);
            notifyPlayer(player, "economy_unavailable");
            return null;
        } finally {
            if (!accepted) handle.close();
        }
    }

    public static final class Delivery implements AutoCloseable {
        private final ServerPlayer recipient;
        private final Journal journal;
        private final Batch batch;
        private boolean committed;

        private Delivery(ServerPlayer recipient, Journal journal, Batch batch) {
            this.recipient = recipient;
            this.journal = journal;
            this.batch = batch;
        }

        public void complete() {
            committed = true;
            if (batch == null) return;
            try {
                batch.phase = Phase.PAYING;
                journal.write(batch);
                processPending(recipient.server, journal, batch);
                if (journal.pending.containsKey(batch.id)) notifyPlayer(recipient, "economy_pending");
            } catch (IOException failure) {
                logFailure(batch, failure);
                notifyPlayer(recipient, "economy_pending");
            }
        }

        @Override public void close() {
            if (batch == null) return;
            try { if (!committed) journal.finish(batch); }
            catch (IOException failure) { logFailure(batch, failure); }
            finally { journal.delivering.remove(batch.id); }
        }
    }

    public static Delivery beginDelivery(ServerPlayer recipient, UUID id, List<OrderEconomyQuote.Line> rewards) {
        if (rewards.isEmpty()) return new Delivery(recipient, null, null);
        Journal journal = journal(recipient.server);
        Batch existing = journal.pending.get(id);
        if (id == null || !journal.healthy || existing != null || Files.exists(journal.receipt(id))
                || !journal.delivering.add(id)) {
            notifyPlayer(recipient, "economy_unavailable");
            return null;
        }
        Batch batch = new Batch(id, recipient.getUUID(), "", rewards.stream()
                .map(line -> new Step(new Line(line.currency().provider(), List.of(line.asAmount())))).toList(), Phase.DELIVERING);
        try {
            journal.write(batch);
            journal.pending.put(batch.id, batch);
            return new Delivery(recipient, journal, batch);
        } catch (IOException failure) {
            journal.delivering.remove(id);
            logFailure(batch, failure);
            notifyPlayer(recipient, "economy_unavailable");
            return null;
        }
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % RETRY_INTERVAL != 0) return;
        Journal journal = journal(server);
        if (!journal.healthy) return;
        List<Batch> candidates = journal.pending.values().stream().filter(batch ->
                batch.phase == Phase.REFUNDING && !journal.accepting.contains(batch.offer)
                        || batch.phase == Phase.PAYING && !journal.delivering.contains(batch.id)).limit(RETRIES_PER_PASS).toList();
        for (Batch batch : candidates) {
            try { processPending(server, journal, batch); }
            catch (IOException failure) { logFailure(batch, failure); }
            if (journal.pending.remove(batch.id) != null) journal.pending.put(batch.id, batch);
        }
    }

    private static void processPending(MinecraftServer server, Journal journal, Batch batch) throws IOException {
        if (batch.phase == Phase.PAYING) {
            for (Step step : batch.steps) retry(server, journal, batch, step, Action.REWARD);
            if (batch.steps.stream().allMatch(step -> step.status == Status.SUCCESS)) journal.finish(batch);
            return;
        }
        for (int i = 0, originalSize = batch.steps.size(); i < originalSize; i++) {
            Step step = batch.steps.get(i);
            if (step.status == Status.UNKNOWN && !isRefund(batch, step)) {
                Status current = query(server, batch, step, Action.DEBIT);
                if (current != Status.UNKNOWN) {
                    step.status = current;
                    journal.write(batch);
                }
            }
            if (step.status != Status.SUCCESS || isRefund(batch, step)) continue;
            // Refund each currency independently, even if an adapter supports only atomic multi-currency debits.
            boolean added = false;
            for (int index = 0; index < step.line.amounts.size(); index++) {
                UUID refundId = refundId(step.id, index);
                if (batch.steps.stream().noneMatch(candidate -> candidate.id.equals(refundId))) {
                    added = true;
                    batch.steps.add(new Step(refundId,
                            new Line(step.line.provider, List.of(step.line.amounts.get(index))), Status.READY));
                }
            }
            if (added) journal.write(batch);
        }
        for (Step step : batch.steps) {
            if (isRefund(batch, step)) retry(server, journal, batch, step, Action.REFUND);
        }
        if (batch.steps.stream().noneMatch(step -> step.status == Status.UNKNOWN
                || isRefund(batch, step) && step.status != Status.SUCCESS)) journal.finish(batch);
    }

    private static UUID refundId(UUID debit, int index) {
        return UUID.nameUUIDFromBytes((debit + "/refund/" + index).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static boolean isRefund(Batch batch, Step step) {
        // The debit group is written before any refund is appended. Refunds likewise survive restarts.
        return batch.steps.stream().anyMatch(debit -> {
            if (debit == step || debit.status != Status.SUCCESS) return false;
            for (int i = 0; i < debit.line.amounts.size(); i++) if (refundId(debit.id, i).equals(step.id)) return true;
            return false;
        });
    }

    private static void retry(MinecraftServer server, Journal journal, Batch batch, Step step, Action action) throws IOException {
        if (step.status == Status.UNKNOWN) {
            Status result = query(server, batch, step, action);
            if (result == Status.UNKNOWN) return;
            step.status = result;
            journal.write(batch);
        }
        if (step.status != Status.SUCCESS && OrderEconomyRegistry.provider(step.line.provider) != null)
            invoke(server, journal, batch, step, action);
    }

    private static Status query(MinecraftServer server, Batch batch, Step step, Action action) {
        Provider provider = OrderEconomyRegistry.provider(step.line.provider);
        if (provider == null || !registered(step.line)) return Status.UNKNOWN;
        try { return Status.valueOf(provider.query(transaction(server, batch, step, action)).name()); }
        catch (RuntimeException failure) { logFailure(batch, failure); return Status.UNKNOWN; }
    }

    private static Status invoke(MinecraftServer server, Journal journal, Batch batch, Step step, Action action)
            throws IOException {
        Provider provider = OrderEconomyRegistry.provider(step.line.provider);
        if (provider == null || !registered(step.line)) return Status.FAILED;
        step.status = Status.UNKNOWN;
        journal.write(batch);
        try {
            Result result = provider.transact(transaction(server, batch, step, action));
            step.status = result == null ? Status.UNKNOWN : Status.valueOf(result.name());
        } catch (RuntimeException failure) {
            logFailure(batch, failure);
        }
        journal.write(batch);
        return step.status;
    }

    private static boolean registered(Line line) {
        return line.amounts.stream().allMatch(amount -> OrderEconomyRegistry.owns(line.provider, amount));
    }

    private static Transaction transaction(MinecraftServer server, Batch batch, Step step, Action action) {
        return new Transaction(server, step.id, batch.account, action, step.line.amounts);
    }

    private static void notifyPlayer(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.create_aerofreight." + key), false);
    }

    private static void logFailure(Batch batch, Throwable error) {
        LOGGER.error("Freight economy transaction {} for {} needs attention", batch.id, batch.account, error);
    }

    private static CompoundTag encode(Batch batch) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", batch.id);
        tag.putUUID("Account", batch.account);
        tag.putString("Offer", batch.offer);
        tag.putString("Phase", batch.phase.name());
        ListTag steps = new ListTag();
        for (Step step : batch.steps) {
            CompoundTag line = new CompoundTag();
            line.putUUID("Id", step.id);
            line.putString("Provider", step.line.provider.toString());
            line.putString("Status", step.status.name());
            ListTag values = new ListTag();
            for (Amount amount : step.line.amounts) {
                CompoundTag value = new CompoundTag();
                value.putString("Currency", amount.currency().toString());
                value.putLong("Amount", amount.amount());
                values.add(value);
            }
            line.put("Amounts", values);
            steps.add(line);
        }
        tag.put("Steps", steps);
        return tag;
    }

    private static Batch decode(CompoundTag tag) {
        List<Step> result = new ArrayList<>();
        for (Tag element : tag.getList("Steps", Tag.TAG_COMPOUND)) {
            CompoundTag line = (CompoundTag) element;
            List<Amount> amounts = new ArrayList<>();
            for (Tag entry : line.getList("Amounts", Tag.TAG_COMPOUND)) {
                CompoundTag value = (CompoundTag) entry;
                amounts.add(new Amount(ResourceLocation.parse(value.getString("Currency")), value.getLong("Amount")));
            }
            result.add(new Step(line.getUUID("Id"), new Line(ResourceLocation.parse(line.getString("Provider")), amounts),
                    Status.valueOf(line.getString("Status"))));
        }
        return new Batch(tag.getUUID("Id"), tag.getUUID("Account"), tag.getString("Offer"), result,
                Phase.valueOf(tag.getString("Phase")));
    }
}
