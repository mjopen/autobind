package cn.autobind.api;

import cn.autobind.core.AutoBindField;
import cn.autobind.core.config.ResolveConfigs;
import cn.autobind.core.result.Result;
import org.junit.Assert;
import org.junit.Test;

/**
 * SpEL 条件校验端到端测试（第二批：SpEL 拆分为可选模块的语义验证）。
 *
 * <p>condition 经 ConditionEvaluator SPI 求值（autobind-validation-spel 模块提供 SpEL 实现，
 * autobind-api 依赖该模块故开箱即用）。core 不再强依赖 spring-expression。</p>
 *
 * <p>覆盖：condition 通过/失败、errorMsg 自定义/默认、嵌套属性表达式、无 condition 字段不受影响。</p>
 *
 * @author houqq
 */
public class ConditionValidationTest {

    @Test
    public void testConditionPassWhenTrue() {
        AgeSource source = new AgeSource();
        source.setAge(20);
        // condition="age >= 18"，age=20 满足：校验通过，正常转换
        AgeTarget target = AutoBind.convert(source, AgeTarget.class,
                ResolveConfigs.defaultConfig().withValidation());
        Assert.assertNotNull(target);
        Assert.assertEquals(20, target.getAge());
    }

    @Test
    public void testConditionFailsWhenFalse() {
        AgeSource source = new AgeSource();
        source.setAge(15);
        // condition="age >= 18"，age=15 不满足：校验失败
        Result<AgeTarget> result = AutoBind.safeConvert(source, AgeTarget.class,
                ResolveConfigs.defaultConfig().withValidation());
        Assert.assertFalse("age < 18 should fail condition validation", result.success());
        Assert.assertTrue("error message should contain field error: " + result.resultMsg(),
                result.resultMsg() != null && result.resultMsg().contains("age"));
    }

    @Test
    public void testConditionCustomErrorMsg() {
        MsgSource source = new MsgSource();
        source.setScore(50);
        // condition="score >= 60" 不满足，errorMsg 自定义为 "score too low"
        Result<MsgTarget> result = AutoBind.safeConvert(source, MsgTarget.class,
                ResolveConfigs.defaultConfig().withValidation());
        Assert.assertFalse(result.success());
        Assert.assertTrue("should use custom errorMsg: " + result.resultMsg(),
                result.resultMsg() != null && result.resultMsg().contains("score too low"));
    }

    @Test
    public void testNestedPropertyCondition() {
        NestedSource source = new NestedSource();
        NestedSource.Inner inner = new NestedSource.Inner();
        inner.setCount(5);
        source.setInner(inner);
        // condition="inner.count > 3" 嵌套属性表达式，count=5 满足
        NestedTarget target = AutoBind.convert(source, NestedTarget.class,
                ResolveConfigs.defaultConfig().withValidation());
        Assert.assertNotNull(target);
    }

    @Test
    public void testNoConditionFieldUnaffected() {
        PlainSource source = new PlainSource();
        source.setName("plain");
        // 无 condition 字段：validationEnable 也不影响正常转换
        PlainTarget target = AutoBind.convert(source, PlainTarget.class,
                ResolveConfigs.defaultConfig().withValidation());
        Assert.assertEquals("plain", target.getName());
    }

    // ==================== 测试 POJO ====================

    public static class AgeSource {
        private int age;
        public int getAge() { return age; }
        public void setAge(int age) { this.age = age; }
    }

    public static class AgeTarget {
        @AutoBindField(condition = "age >= 18")
        private int age;
        public int getAge() { return age; }
        public void setAge(int age) { this.age = age; }
    }

    public static class MsgSource {
        private int score;
        public int getScore() { return score; }
        public void setScore(int score) { this.score = score; }
    }

    public static class MsgTarget {
        @AutoBindField(condition = "score >= 60", errorMsg = "score too low")
        private int score;
        public int getScore() { return score; }
        public void setScore(int score) { this.score = score; }
    }

    public static class NestedSource {
        private Inner inner;

        public Inner getInner() { return inner; }
        public void setInner(Inner inner) { this.inner = inner; }

        public static class Inner {
            private int count;
            public int getCount() { return count; }
            public void setCount(int count) { this.count = count; }
        }
    }

    public static class NestedTarget {
        @AutoBindField(condition = "inner.count > 3")
        private NestedSource.Inner inner;

        public NestedSource.Inner getInner() { return inner; }
        public void setInner(NestedSource.Inner inner) { this.inner = inner; }
    }

    public static class PlainSource {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class PlainTarget {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
