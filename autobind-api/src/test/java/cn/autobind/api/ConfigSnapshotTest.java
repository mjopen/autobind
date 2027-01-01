package cn.autobind.api;

import cn.autobind.core.AutoBindField;
import cn.autobind.core.ResolveConfig;
import cn.autobind.core.config.ResolveConfigs;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;

/**
 * 可变配置快照语义回归测试（P0-3）。
 *
 * <p>ResolveConfig 的 with* 方法原地修改对象。修复前 mapper 直接保存调用方 config 引用，
 * 外部后续修改会改变 mapper 内部 config，与已构建的 FieldPlan 快照（merge 时创建）产生不一致
 * （如 beanToBean 中间 map 渲染读 this.config 新值，目标字段转换读 FieldPlan 旧值）。</p>
 *
 * <p>修复后 setConfig 做防御性快照（new AutoBindFieldResolveConfig(config)），
 * mapper 持有独立副本：每次 convert 按调用时 config 当前值经指纹缓存键取 mapper，
 * mapper 内部不再受外部原地修改影响。</p>
 *
 * <p>验证：同一可变 config 反复修改后，各次 convert 结果与调用时 scale 一致，
 * 回退到先前值时缓存命中的 mapper 结果仍正确（未被后续修改污染）。</p>
 *
 * @author houqq
 */
public class ConfigSnapshotTest {

    @Test
    public void testMutableConfigSnapshotSemantics() {
        SnapshotSource source = new SnapshotSource();
        source.setAmount("27.6385");
        ResolveConfig config = ResolveConfigs.defaultConfig().withScale(2);

        // scale=2：27.6385 → 27.64
        SnapshotTarget first = AutoBind.convert(source, SnapshotTarget.class, config);
        Assert.assertEquals(new BigDecimal("27.64"), first.getAmount());

        // 同一对象原地改为 scale=3：按调用时新值生效 27.6385 → 27.639（四舍五入到 3 位）
        config.withScale(3);
        SnapshotTarget second = AutoBind.convert(source, SnapshotTarget.class, config);
        Assert.assertEquals(new BigDecimal("27.639"), second.getAmount());

        // 回退 scale=2：缓存命中的 mapper 结果仍为 27.64，未被 scale=3 的修改污染
        config.withScale(2);
        SnapshotTarget third = AutoBind.convert(source, SnapshotTarget.class, config);
        Assert.assertEquals(new BigDecimal("27.64"), third.getAmount());
    }

    @Test
    public void testConfigMutationAfterFirstConvertDoesNotAffectCachedMapper() {
        SnapshotSource source = new SnapshotSource();
        source.setAmount("27.638");
        ResolveConfig config = ResolveConfigs.defaultConfig().withScale(2);

        SnapshotTarget before = AutoBind.convert(source, SnapshotTarget.class, config);
        Assert.assertEquals(new BigDecimal("27.64"), before.getAmount());

        // 首次转换后外部把 scale 改为 0：再用 scale=2 的等效配置转换，
        // 结果必须与首次一致（旧 mapper 内部 config 为快照，不受外部 withScale(0) 影响）
        config.withScale(0);
        ResolveConfig equivalent = ResolveConfigs.defaultConfig().withScale(2);
        SnapshotTarget after = AutoBind.convert(source, SnapshotTarget.class, equivalent);
        Assert.assertEquals(new BigDecimal("27.64"), after.getAmount());
    }

    // ==================== 测试 POJO ====================

    public static class SnapshotSource {
        private String amount;

        public String getAmount() { return amount; }
        public void setAmount(String amount) { this.amount = amount; }
    }

    public static class SnapshotTarget {
        @AutoBindField
        private BigDecimal amount;

        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }
}
