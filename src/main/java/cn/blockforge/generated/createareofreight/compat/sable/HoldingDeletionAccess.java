// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.sable;

import java.util.UUID;

/** Implemented by the existing holding-map mixin; uses its existing map, without another injection target. */
public interface HoldingDeletionAccess {
    boolean createAeroFreight$isDeletionQueued(UUID uuid);
    void createAeroFreight$retryDeletions(long gameTime);
}
