package cn.autobind.core.validator;

/**
 * 条件求值引擎 SPI：将字段条件（condition）的表达式求值从 core 解耦，
 * 具体表达式语言（如 SpEL）由可选模块提供实现，core 不再强依赖某一表达式引擎。
 *
 * <p>实现通过 {@link java.util.ServiceLoader} 发现（META-INF/services 注册）。
 * 默认实现见 autobind-validation-spel 模块（Spring SpEL）。</p>
 *
 * @author houqq
 */
public interface ConditionEvaluator {

    /**
     * 对 target 求值条件表达式。
     *
     * @param condition 条件表达式文本（如 "userAge >= 18"）
     * @param target    求值根对象（正在校验的 bean）
     * @return true 表示条件满足（校验通过），false 表示条件不满足（校验失败）
     */
    boolean evaluate(String condition, Object target);
}
