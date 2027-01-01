package cn.autobind.validation.spel;

import cn.autobind.core.validator.ConditionEvaluator;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.util.concurrent.ConcurrentHashMap;

/**
 * SpEL {@link ConditionEvaluator} 实现：用 Spring SpEL 对字段 condition 表达式求值。
 * 表达式按文本缓存（SpEL 解析开销大），每次求值按 target 创建独立的 StandardEvaluationContext
 * （SpEL 上下文不可线程共享，与 BeanValidator 的按调用隔离语义一致）。
 *
 * <p>通过 META-INF/services/cn.autobind.core.validator.ConditionEvaluator 注册，
 * 引入本模块即自动被 core 的 ServiceLoader 发现。</p>
 *
 * @author houqq
 */
public class SpelConditionEvaluator implements ConditionEvaluator {

    private static final ConcurrentHashMap<String, Expression> EXPRESSION_CACHE = new ConcurrentHashMap<>();

    private final ExpressionParser parser = new SpelExpressionParser();

    @Override
    public boolean evaluate(String condition, Object target) {
        StandardEvaluationContext context = new StandardEvaluationContext(target);
        Expression expression = EXPRESSION_CACHE.computeIfAbsent(condition, parser::parseExpression);
        // 非 FALSE 即视为通过（含 true、null、非布尔值），与原 FieldConditionValidator 的 SpEL 语义一致
        return !Boolean.FALSE.equals(expression.getValue(context, Boolean.class));
    }
}
