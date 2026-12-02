// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import java.util.UUID;

/** Both holding load paths share the same bounded retry queue. */
public interface HoldingDeletionAccess {
    boolean createAeroFreight$isDeletionQueued(UUID uuid);
    void createAeroFreight$queueDeletionRetry(UUID uuid);
    void createAeroFreight$retryDeletions(long gameTime);
}
