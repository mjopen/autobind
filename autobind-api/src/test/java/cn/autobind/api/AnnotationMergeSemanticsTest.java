package cn.autobind.api;

import cn.autobind.core.AutoBindField;
import cn.autobind.core.config.ResolveConfigs;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 注解合并语义回归测试：非哨兵值才覆盖全局配置。
 *
 * <p>修复前：字段有 @AutoBindField 注解时，所有格式化属性全取注解值（包括默认值），
 * 导致 fieldName-only 注解意外屏蔽全局 scale/dateFormat。</p>
 *
 * <p>修复后：注解默认值（scale=-1, dateFormat="", charset=""）视为"未设置"，
 * 不覆盖全局配置；显式设置的值才覆盖。</p>
 *
 * @author houqq
 */
public class AnnotationMergeSemanticsTest {

    // ==================== fieldName-only 不屏蔽全局配置 ====================

    @Test
    public void testFieldNameOnlyDoesNotBlockGlobalScale() {
        // target 侧只有 fieldName 注解，全局 scale=2 应生效
        ScaleSource source = new ScaleSource();
        source.setAmount("27.638");
        ScaleTarget target = AutoBind.convert(source, ScaleTarget.class,
                ResolveConfigs.defaultConfig().withScale(2));
        Assert.assertEquals(new BigDecimal("27.64"), target.getAmount());
    }

    @Test
    public void testFieldNameOnlyDoesNotBlockGlobalDateFormat() {
        // target 侧只有 fieldName 注解，全局 dateFormat 应生效
        DateSource source = new DateSource();
        source.setBirthday(parseDate("2026-05-15 12:34:56"));
        DateTarget target = AutoBind.convert(source, DateTarget.class,
                ResolveConfigs.defaultConfig().withDateFormat("yyyy/MM/dd"));
        Assert.assertEquals("2026/05/15", target.getBirthday());
    }

    // ==================== 裸 @AutoBindField 不屏蔽全局配置 ====================

    @Test
    public void testBareAnnotationDoesNotBlockGlobalScale() {
        BareSource source = new BareSource();
        source.setAmount("27.638");
        BareTarget target = AutoBind.convert(source, BareTarget.class,
                ResolveConfigs.defaultConfig().withScale(2));
        Assert.assertEquals(new BigDecimal("27.64"), target.getAmount());
    }

    // ==================== 显式设置覆盖全局配置 ====================

    @Test
    public void testExplicitScaleOverridesGlobal() {
        // 字段 scale=3 覆盖全局 scale=2
        OverrideSource source = new OverrideSource();
        source.setAmount("27.6385");
        OverrideTarget target = AutoBind.convert(source, OverrideTarget.class,
                ResolveConfigs.defaultConfig().withScale(2));
        Assert.assertEquals(new BigDecimal("27.639"), target.getAmount());
    }

    @Test
    public void testExplicitDateFormatOverridesGlobal() {
        // 字段 dateFormat="yyyy/MM/dd" 覆盖全局 "yyyy-MM-dd"
        DateOverrideSource source = new DateOverrideSource();
        source.setBirthday(parseDate("2026-05-15 12:34:56"));
        DateOverrideTarget target = AutoBind.convert(source, DateOverrideTarget.class,
                ResolveConfigs.defaultConfig().withDateFormat("yyyy-MM-dd"));
        Assert.assertEquals("2026/05/15", target.getBirthday());
    }

    // ==================== scale=0 显式设置（合法值） ====================

    @Test
    public void testExplicitScaleZeroOverridesGlobal() {
        // 字段 scale=0（显式不保留小数）覆盖全局 scale=2
        ZeroScaleSource source = new ZeroScaleSource();
        source.setAmount("27.638");
        ZeroScaleTarget target = AutoBind.convert(source, ZeroScaleTarget.class,
                ResolveConfigs.defaultConfig().withScale(2));
        // scale=0 时 NumberConverter 的 scale>0 判断不触发 setScale，返回原值
        Assert.assertEquals(new BigDecimal("27.638"), target.getAmount());
    }

    // ==================== 测试 POJO ====================

    public static class ScaleSource {
        private String amount;
        public String getAmount() { return amount; }
        public void setAmount(String amount) { this.amount = amount; }
    }

    public static class ScaleTarget {
        @AutoBindField(fieldName = "amount")
        private BigDecimal amount;
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }

    public static class DateSource {
        private Date birthday;
        public Date getBirthday() { return birthday; }
        public void setBirthday(Date birthday) { this.birthday = birthday; }
    }

    public static class DateTarget {
        @AutoBindField(fieldName = "birthday")
        private String birthday;
        public String getBirthday() { return birthday; }
        public void setBirthday(String birthday) { this.birthday = birthday; }
    }

    public static class BareSource {
        private String amount;
        public String getAmount() { return amount; }
        public void setAmount(String amount) { this.amount = amount; }
    }

    public static class BareTarget {
        @AutoBindField
        private BigDecimal amount;
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }

    public static class OverrideSource {
        private String amount;
        public String getAmount() { return amount; }
        public void setAmount(String amount) { this.amount = amount; }
    }

    public static class OverrideTarget {
        @AutoBindField(scale = 3)
        private BigDecimal amount;
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }

    public static class DateOverrideSource {
        private Date birthday;
        public Date getBirthday() { return birthday; }
        public void setBirthday(Date birthday) { this.birthday = birthday; }
    }

    public static class DateOverrideTarget {
        @AutoBindField(dateFormat = "yyyy/MM/dd")
        private String birthday;
        public String getBirthday() { return birthday; }
        public void setBirthday(String birthday) { this.birthday = birthday; }
    }

    public static class ZeroScaleSource {
        private String amount;
        public String getAmount() { return amount; }
        public void setAmount(String amount) { this.amount = amount; }
    }

    public static class ZeroScaleTarget {
        @AutoBindField(scale = 0)
        private BigDecimal amount;
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }

    private static Date parseDate(String text) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(text);
        } catch (ParseException e) {
            throw new IllegalStateException(e);
        }
    }
}
