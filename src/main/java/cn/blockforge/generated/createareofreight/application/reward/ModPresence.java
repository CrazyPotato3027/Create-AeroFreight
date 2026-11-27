// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

/** 可选模组是否存在的查询端口。 */
@FunctionalInterface
public interface ModPresence {
    boolean isLoaded(String modId);
}
